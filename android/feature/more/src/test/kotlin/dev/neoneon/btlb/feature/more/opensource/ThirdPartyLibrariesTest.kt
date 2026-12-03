package dev.neoneon.btlb.feature.more.opensource

import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.neoneon.btlb.core.testing.MainDispatcherRule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * [ThirdPartyLibraries] reading the AboutLibraries list with Android's org.json, on Robolectric.
 */
@RunWith(AndroidJUnit4::class)
class ThirdPartyLibrariesTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val json = """
        {
          "metadata": { "generated": "2026-12-03T10:00:00.000Z" },
          "libraries": [
            {
              "uniqueId": "androidx.work:work-runtime",
              "artifactVersion": "2.12.0",
              "name": "WorkManager Runtime",
              "website": "https://developer.android.com/jetpack/androidx/releases/work",
              "licenses": ["Apache-2.0"]
            },
            {
              "uniqueId": "net.java.dev.jna:jna",
              "artifactVersion": "5.19.1",
              "name": "Java Native Access",
              "licenses": ["LGPL-2.1-or-later", "Apache-2.0"]
            },
            { "uniqueId": "org.example:nameless" }
          ],
          "licenses": {
            "Apache-2.0": { "name": "Apache License 2.0", "url": "https://spdx.org/licenses/Apache-2.0.html" },
            "LGPL-2.1-or-later": { "name": "GNU Lesser General Public License v2.1 or later" }
          }
        }
    """.trimIndent()

    @Test
    fun readsTheLibrariesWithTheirLicencesByName() {
        val libraries = ThirdPartyLibraries.parse(json)

        assertEquals(
            listOf("Java Native Access", "org.example:nameless", "WorkManager Runtime"),
            libraries.map { it.name },
        )
        val work = libraries.single { it.id == "androidx.work:work-runtime" }
        assertEquals("2.12.0", work.version)
        assertEquals(
            listOf(ThirdPartyLicense("Apache License 2.0", "https://spdx.org/licenses/Apache-2.0.html")),
            work.licenses,
        )
        val jna = libraries.single { it.id == "net.java.dev.jna:jna" }
        assertEquals(
            listOf("GNU Lesser General Public License v2.1 or later", "Apache License 2.0"),
            jna.licenses.map { it.name },
        )
        assertEquals(null, jna.website)
    }

    @Test
    fun aListThatCantBeReadIsEmpty() {
        assertTrue(ThirdPartyLibraries.parse("not json").isEmpty())
        assertTrue(ThirdPartyLibraries.parse("{}").isEmpty())
    }

    @Test
    fun paperComesFirstThenTheLibrariesOfTheApp() = runTest {
        val viewModel = ThirdPartyLicensesViewModel(readJson = { json })

        val libraries = viewModel.libraries.first { it != null }!!

        assertEquals(ThirdPartyLibraries.paper, libraries.first())
        assertEquals(4, libraries.size)
    }

    @Test
    fun withoutTheListOnlyPaperIsShown() = runTest {
        val viewModel = ThirdPartyLicensesViewModel(readJson = { null })

        assertEquals(listOf(ThirdPartyLibraries.paper), viewModel.libraries.first { it != null })
    }
}
