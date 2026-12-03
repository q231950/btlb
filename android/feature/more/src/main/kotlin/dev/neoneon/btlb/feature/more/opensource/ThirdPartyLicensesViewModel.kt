package dev.neoneon.btlb.feature.more.opensource

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.neoneon.btlb.feature.more.MoreDependencies
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException

/**
 * The third-party libraries and their licences (ADR 0004): paper first, then the libraries the
 * app is built with, `null` while they are read.
 *
 * @param readJson reads the AboutLibraries list, see [MoreDependencies.thirdPartyLibrariesJson]
 */
class ThirdPartyLicensesViewModel(
    private val readJson: suspend () -> String?,
) : ViewModel() {

    private val _libraries = MutableStateFlow<List<ThirdPartyLibrary>?>(null)
    val libraries: StateFlow<List<ThirdPartyLibrary>?> = _libraries.asStateFlow()

    init {
        viewModelScope.launch {
            val libraries = try {
                withContext(Dispatchers.Default) { readJson()?.let(ThirdPartyLibraries::parse).orEmpty() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                emptyList()
            }
            _libraries.value = listOf(ThirdPartyLibraries.paper) + libraries
        }
    }

    companion object {

        /** Creates the view model with the app's dependencies (ADR 0004). */
        fun factory(dependencies: MoreDependencies): ViewModelProvider.Factory = viewModelFactory {
            initializer { ThirdPartyLicensesViewModel(readJson = dependencies::thirdPartyLibrariesJson) }
        }
    }
}
