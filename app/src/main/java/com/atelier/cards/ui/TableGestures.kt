package com.atelier.cards.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import com.atelier.cards.domain.ExtractionGesture
import com.atelier.cards.domain.ExtractionZone

fun Modifier.extractDownward(
    enabled: Boolean, zone: ExtractionZone, onPull: (Float) -> Unit, onRelease: () -> Unit,
    onExtract: (Float, Float) -> Unit,
) = pointerInput(enabled, zone) {
    if (!enabled) return@pointerInput
    awaitEachGesture {
        val down = awaitFirstDown()
        val start = down.position
        val x = start.x / size.width
        val y = start.y / size.height
        if (!zone.contains(x, y)) return@awaitEachGesture
        var committed = false
        try {
            while (true) {
                val pointer = awaitPointerEvent().changes.singleOrNull() ?: break
                if (pointer.id != down.id || pointer.isConsumed || !pointer.pressed) break
                val delta = pointer.position - start
                pointer.consume()
                val dx = delta.x / density
                val dy = delta.y / density
                val vertical = dy >= kotlin.math.abs(dx) * ExtractionGesture.VERTICAL_DOMINANCE
                onPull(if (vertical) (dy / ExtractionGesture.DISTANCE_DP).coerceIn(0f, 1f) else 0f)
                if (ExtractionGesture.accepts(zone, x, y, dx, dy)) {
                    committed = true
                    onExtract(x, y)
                    break
                }
            }
        } finally {
            if (!committed) onRelease()
        }
    }
}

/** Card gesture handlers consume their own touches; only blank table touches reach this. */
fun Modifier.spreadOnDoubleTap(enabled: Boolean, onSpread: () -> Unit) =
    pointerInput(enabled) {
        if (enabled) detectTapGestures(onDoubleTap = { onSpread() })
    }

/** A second finger resting on another card must not start a competing gesture. */
fun Modifier.singleCardTouch(enabled: Boolean) = pointerInput(enabled) {
    if (!enabled) return@pointerInput
    awaitEachGesture {
        val first = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        do {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            for (change in event.changes) if (change.id != first.id) change.consume()
        } while (event.changes.any { it.pressed })
    }
}
