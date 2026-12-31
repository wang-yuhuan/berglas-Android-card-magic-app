package com.atelier.cards

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.atelier.cards.data.Preferences
import com.atelier.cards.domain.*
import java.time.LocalTime
import java.util.Locale
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TableState(
    val performance: PerformanceState = PerformanceState(),
    val color: DeckColor = DeckColor.RED,
    val mapping: SuitMapping = SuitMapping(),
    val secretSecond: Int = SecretClock.FIRST_SECOND,
    val realHour: Int = LocalTime.now().hour,
    val realMinute: Int = LocalTime.now().minute,
    val settingsOpen: Boolean = false,
    val spreadEnabled: Boolean = true,
    val rehearsal: Boolean = false,
) {
    val boxed get() = performance.phase == Phase.BOXED
    val preparing get() = boxed && settingsOpen
    val clockText get() = String.format(Locale.ROOT, "%02d:%02d:%02d", realHour, realMinute, secretSecond)
}

// A live performance belongs to this ViewModel. Only deck preferences survive a cold start.
class PerformanceViewModel(application: Application) : AndroidViewModel(application) {
    private val preferences = Preferences(application)
    private val mutableState = MutableStateFlow(TableState(
        color = preferences.color, mapping = preferences.mapping,
    ))
    val state = mutableState.asStateFlow()
    private val epoch = SystemClock.elapsedRealtime()
    private var ticker: Job? = null

    fun resumeClock() {
        if (!state.value.boxed || ticker?.isActive == true) return
        ticker = viewModelScope.launch {
            while (state.value.boxed) {
                val elapsed = SystemClock.elapsedRealtime() - epoch
                val now = LocalTime.now()
                mutableState.update { it.copy(
                    secretSecond = SecretClock.secondAt(elapsed),
                    realHour = now.hour, realMinute = now.minute,
                ) }
                delay(SecretClock.delayToNextTick(elapsed))
            }
        }
    }

    fun pauseClock() {
        ticker?.cancel()
        ticker = null
    }

    /** The UI passes the currently rendered second, preventing a tick/input boundary race. */
    fun extract(renderedSecond: Int, x: Float, y: Float) {
        val before = state.value
        if (!before.boxed || before.settingsOpen) return
        pauseClock()
        transition { it.extract(renderedSecond, Quadrant.at(x, y), before.mapping) }
    }

    fun extractionFinished() = transition { it.extractionFinished() }
    fun reveal(cardId: Int) = transition { it.bringToFront(cardId).reveal(cardId) }
    fun bringToFront(cardId: Int) = transition { it.bringToFront(cardId) }
    fun moveCard(cardId: Int, x: Float, y: Float) = transition { it.move(cardId, x, y) }
    fun spreadCards() {
        if (state.value.spreadEnabled) transition { it.spread() }
    }

    private inline fun transition(reduce: (PerformanceState) -> PerformanceState) {
        val current = state.value
        val next = reduce(current.performance)
        if (next !== current.performance) mutableState.value = current.copy(performance = next)
    }

    fun openSettings() {
        mutableState.update { if (it.boxed) it.copy(settingsOpen = true) else it }
    }

    fun closeSettings() { mutableState.update { it.copy(settingsOpen = false) } }

    // Ignore late callbacks from a dismissed sheet, including persistent writes.
    fun setColor(color: DeckColor) {
        if (!state.value.preparing) return
        preferences.color = color
        mutableState.update { it.copy(color = color) }
    }

    fun assignSuit(quadrant: Quadrant, suit: Suit) {
        if (!state.value.preparing) return
        val mapping = state.value.mapping.assigning(quadrant, suit)
        preferences.mapping = mapping
        mutableState.update { it.copy(mapping = mapping) }
    }

    fun setSpreadEnabled(enabled: Boolean) {
        if (state.value.preparing) mutableState.update { it.copy(spreadEnabled = enabled) }
    }

    fun setRehearsal(enabled: Boolean) {
        if (state.value.preparing) mutableState.update { it.copy(rehearsal = enabled) }
    }
}
