pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "BTLB"

// Modules are added with the step that fills them (ADR 0003).
include(":app")
include(":core:model")
include(":core:paper")
include(":core:data")
include(":core:testing")
include(":core:ui")
include(":feature:accounts")
include(":feature:bookmarks")
include(":feature:loans")
include(":feature:more")
include(":feature:search")
include(":widget")
