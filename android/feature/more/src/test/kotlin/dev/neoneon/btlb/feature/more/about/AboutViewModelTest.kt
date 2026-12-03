package dev.neoneon.btlb.feature.more.about

import dev.neoneon.btlb.core.model.Library
import dev.neoneon.btlb.core.testing.FakePaperGateway
import dev.neoneon.btlb.core.testing.MainDispatcherRule
import dev.neoneon.btlb.core.testing.TestData
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.util.Locale

/**
 * [AboutViewModel] with the fake gateway: the supported libraries come from paper's list.
 */
class AboutViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun listsTheLibrariesPeopleCanSignInToByName() = runTest {
        val zittau = Library("ZITTAU", "Zittau", "Hochschulbibliothek", enabledForLogin = true, enabledForSearch = false)
        val gateway = FakePaperGateway(knownLibraries = TestData.libraries + zittau)

        val state = AboutViewModel(gateway, Locale.GERMAN).libraries.first { it !is SupportedLibraries.Loading }

        assertEquals(
            listOf("Berlin", "Hamburg", "Zittau"),
            (state as SupportedLibraries.Loaded).libraries.map { it.name },
        )
    }

    @Test
    fun withoutPapersListTheLibrariesAreUnavailable() = runTest {
        val gateway = FakePaperGateway().apply { librariesError = IllegalStateException("no list") }

        val state = AboutViewModel(gateway).libraries.first { it !is SupportedLibraries.Loading }

        assertEquals(SupportedLibraries.Unavailable, state)
    }
}
