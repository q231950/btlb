package dev.neoneon.btlb.feature.more.about

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.neoneon.btlb.core.model.Library
import dev.neoneon.btlb.core.paper.PaperGateway
import dev.neoneon.btlb.feature.more.MoreDependencies
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.Collator
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException

/** The supported libraries About lists */
sealed interface SupportedLibraries {

    /** paper's list is being read. */
    data object Loading : SupportedLibraries

    /** The libraries people can sign in to, by name */
    data class Loaded(val libraries: List<Library>) : SupportedLibraries

    /** paper's list couldn't be read; About says so in general terms (LIBRARIES_TEXT). */
    data object Unavailable : SupportedLibraries
}

/**
 * About (ADR 0004): the libraries BTLB supports, from paper's library list (ADR 0016), as iOS's
 * `AboutSectionView` lists them.
 */
class AboutViewModel(
    private val paperGateway: PaperGateway,
    private val locale: Locale = Locale.getDefault(),
) : ViewModel() {

    private val _libraries = MutableStateFlow<SupportedLibraries>(SupportedLibraries.Loading)
    val libraries: StateFlow<SupportedLibraries> = _libraries.asStateFlow()

    init {
        viewModelScope.launch {
            _libraries.value = try {
                val collator = Collator.getInstance(locale)
                SupportedLibraries.Loaded(
                    paperGateway.libraries()
                        .filter { it.enabledForLogin }
                        .sortedWith(compareBy(collator) { it.name }),
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                SupportedLibraries.Unavailable
            }
        }
    }

    companion object {

        /** Creates the view model with the app's dependencies (ADR 0004). */
        fun factory(dependencies: MoreDependencies): ViewModelProvider.Factory = viewModelFactory {
            initializer { AboutViewModel(paperGateway = dependencies.paperGateway) }
        }
    }
}
