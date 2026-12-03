import org.gradle.process.CommandLineArgumentProvider
import org.gradle.process.ExecOperations
import javax.inject.Inject

// Builds paper from the Packages/shared/paper submodule, the same commit the iOS app uses, and
// wraps it in PaperGateway (ADR 0005). Only this module sees the generated dev.neoneon.paper types.
plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "dev.neoneon.btlb.core.paper"
    compileSdk = libs.versions.android.compileSdk.get().toInt()
    compileSdkMinor = libs.versions.android.compileSdkMinor.get().toInt()
    ndkVersion = libs.versions.ndk.get()

    defaultConfig {
        minSdk = libs.versions.android.minSdk.get().toInt()
        consumerProguardFiles("consumer-rules.pro")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    api(project(":core:model"))

    // The uniffi bindings load libpaper through JNA. The AAR has JNA's native parts for Android.
    implementation("net.java.dev.jna:jna:${libs.versions.jna.get()}@aar")
    implementation(libs.kotlinx.coroutines.core)

    // JVM unit tests load the build machine's libpaper with the JAR, which has JNA's native parts
    // for desktop systems.
    testImplementation(libs.jna)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}

/**
 * Runs a target of paper's Makefile (paper/Makefile in the paper repository) and copies what it
 * builds into this task's outputs. See paper's README, "Make Kotlin bindings".
 */
@CacheableTask
abstract class PaperMakeTask : DefaultTask() {

    /** The sources of paper, so the task runs again when the submodule moves */
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val paperSources: ConfigurableFileCollection

    /** The directory of paper's Makefile, the `paper` crate in the paper repository */
    @get:Internal
    abstract val crateDirectory: DirectoryProperty

    /** `kotlin-bindings`, `android`, `android-release` or `host` */
    @get:Input
    abstract val makeTarget: Property<String>

    /** The build machine, as the host library is built for it */
    @get:Input
    abstract val buildMachine: Property<String>

    /** The NDK to use if ANDROID_NDK_HOME isn't set; only the Android targets need it */
    @get:Internal
    abstract val ndkDirectory: DirectoryProperty

    /** Where make writes to before the outputs are copied */
    @get:Internal
    abstract val stagingDirectory: DirectoryProperty

    /** The Kotlin bindings, package dev.neoneon.paper */
    @get:OutputDirectory
    @get:Optional
    abstract val kotlinDirectory: DirectoryProperty

    /** `<abi>/libpaper.so` for every ABI */
    @get:OutputDirectory
    @get:Optional
    abstract val jniLibsDirectory: DirectoryProperty

    /** libpaper for the build machine, for JVM tests */
    @get:OutputDirectory
    @get:Optional
    abstract val hostLibraryDirectory: DirectoryProperty

    @get:Inject
    abstract val execOperations: ExecOperations

    @get:Inject
    abstract val fileSystemOperations: FileSystemOperations

    @TaskAction
    fun make() {
        val crate = crateDirectory.get().asFile
        if (!crate.resolve("Makefile").isFile) {
            throw GradleException(
                "paper isn't checked out in ${crate.parentFile}. " +
                    "Run `git submodule update --init Packages/shared/paper` in the btlb repository.",
            )
        }

        val staging = stagingDirectory.get().asFile
        fileSystemOperations.delete { delete(staging) }
        val androidOut = staging.resolve("android")
        val hostOut = hostLibraryDirectory.orNull?.asFile ?: staging.resolve("host")
        val ndk = if (System.getenv("ANDROID_NDK_HOME") == null) ndkDirectory.orNull?.asFile else null

        execOperations.exec {
            workingDir = crate
            commandLine(
                "make",
                makeTarget.get(),
                "ANDROID_OUT=${androidOut.absolutePath}",
                "HOST_OUT=${hostOut.absolutePath}",
            )
            if (ndk != null) {
                environment("ANDROID_NDK_HOME", ndk.absolutePath)
            }
            // rustup's default place for cargo, which a Gradle daemon started from Android Studio
            // may not have on its PATH
            val cargoBin = File(System.getProperty("user.home"), ".cargo/bin")
            if (cargoBin.isDirectory) {
                environment("PATH", cargoBin.absolutePath + File.pathSeparator + System.getenv("PATH"))
            }
        }

        kotlinDirectory.orNull?.let { directory ->
            fileSystemOperations.sync {
                from(androidOut.resolve("kotlin"))
                into(directory)
                filter { line -> qualifyJnaLibrary(line) }
            }
        }
        jniLibsDirectory.orNull?.let { directory ->
            fileSystemOperations.sync {
                from(androidOut.resolve("jniLibs"))
                into(directory)
            }
        }
    }

    /**
     * uniffi 0.29 imports `com.sun.jna.Library`, which shadows paper's own `Library` record in the
     * generated file (an explicit import wins over a class in the same package), so the converters
     * for the record don't compile. This drops the import and names JNA's interface in full where
     * the bindings extend it, so `Library` is paper's record everywhere else.
     */
    private fun qualifyJnaLibrary(line: String): String = when {
        line == "import com.sun.jna.Library" -> ""
        else -> line
            .replace(Regex("""^(internal interface \w+ : )Library \{$"""), "$1com.sun.jna.Library {")
            .replace("<reified Lib : Library>", "<reified Lib : com.sun.jna.Library>")
    }
}

// btlb/Packages/shared/paper, relative to btlb/android
val paperRepository: File = rootDir.resolve("../Packages/shared/paper").normalize()

val paperSourceFiles = files(
    fileTree(paperRepository) {
        include(
            "Cargo.toml",
            "Cargo.lock",
            "uniffi-bindgen/**",
            "paper/Cargo.toml",
            "paper/Makefile",
            "paper/build.rs",
            "paper/uniffi.toml",
            "paper/include/**",
            "paper/src/**",
        )
        exclude("**/target/**", "paper/generated/**")
    },
)

val buildMachineName = "${System.getProperty("os.name")} ${System.getProperty("os.arch")}"

fun PaperMakeTask.configurePaper(target: String) {
    group = "paper"
    makeTarget.set(target)
    paperSources.from(paperSourceFiles)
    crateDirectory.set(paperRepository.resolve("paper"))
    buildMachine.set(buildMachineName)
    stagingDirectory.set(layout.buildDirectory.dir("paper/staging/$name"))
}

androidComponents {
    onVariants { variant ->
        val variantName = variant.name.replaceFirstChar { it.uppercase() }

        // The bindings are generated from the host library, so compiling and unit tests don't
        // need the NDK.
        val bindings = tasks.register<PaperMakeTask>("paperKotlinBindings$variantName") {
            description = "Generates paper's Kotlin bindings for the $variantName build."
            configurePaper("kotlin-bindings")
        }
        variant.sources.kotlin?.addGeneratedSourceDirectory(bindings, PaperMakeTask::kotlinDirectory)

        val jniLibs = tasks.register<PaperMakeTask>("paperJniLibs$variantName") {
            description = "Builds libpaper.so for every ABI for the $variantName build."
            configurePaper(if (variant.buildType == "release") "android-release" else "android")
            ndkDirectory.set(sdkComponents.ndkDirectory)
        }
        variant.sources.jniLibs?.addGeneratedSourceDirectory(jniLibs, PaperMakeTask::jniLibsDirectory)
    }
}

val paperHostLibrary = tasks.register<PaperMakeTask>("paperHostLibrary") {
    description = "Builds libpaper for this machine, for JVM tests."
    configurePaper("host")
    hostLibraryDirectory.set(layout.buildDirectory.dir("paper/host"))
}

// JVM tests load the host libpaper through JNA
tasks.withType<Test>().configureEach {
    val hostLibraryDirectory = paperHostLibrary.flatMap { it.hostLibraryDirectory }
    inputs.files(hostLibraryDirectory)
        .withPropertyName("paperHostLibrary")
        .withPathSensitivity(PathSensitivity.RELATIVE)
    jvmArgumentProviders.add(
        CommandLineArgumentProvider {
            listOf("-Djna.library.path=${hostLibraryDirectory.get().asFile.absolutePath}")
        },
    )
}
