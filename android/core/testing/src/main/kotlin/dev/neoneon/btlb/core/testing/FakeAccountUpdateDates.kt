package dev.neoneon.btlb.core.testing

import dev.neoneon.btlb.core.data.updates.AccountUpdateDates
import dev.neoneon.btlb.core.data.updates.UpdateTrigger
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.Instant

/**
 * [AccountUpdateDates] in memory, for tests that aren't about DataStore.
 */
class FakeAccountUpdateDates(
    manual: Instant? = null,
    automatic: Instant? = null,
) : AccountUpdateDates {

    private val manualState = MutableStateFlow(manual)
    private val automaticState = MutableStateFlow(automatic)

    override val lastManualUpdate: Flow<Instant?> = manualState

    override val lastAutomaticUpdate: Flow<Instant?> = automaticState

    /** The last manual update, as stored */
    val manual: Instant? get() = manualState.value

    /** The last automatic update, as stored */
    val automatic: Instant? get() = automaticState.value

    override suspend fun setLastUpdate(trigger: UpdateTrigger, instant: Instant) {
        when (trigger) {
            UpdateTrigger.MANUAL -> manualState.value = instant
            UpdateTrigger.AUTOMATIC -> automaticState.value = instant
        }
    }
}
