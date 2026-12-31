package com.atelier.cards.domain

/** Stable physical identity; its face is assigned only when this particular card is revealed. */
data class TableCard(
    val id: Int,
    val x: Float,
    val y: Float,
    val angle: Float,
    val z: Int,
    val face: PlayingCard? = null,
) {
    companion object {
        const val COUNT = 52
        const val STEP_X = .00024f
        const val STEP_Y = .00055f
        fun freshDeck() = List(COUNT) { id ->
            val depth = COUNT - 1 - id
            TableCard(id, .5f + depth * STEP_X, .48f + depth * STEP_Y,
                -3f + (id % 5 - 2) * .10f, id)
        }
    }
}

/** Invisible extraction zone, expressed in full-table fractions for any phone size. */
data class ExtractionZone(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    fun contains(x: Float, y: Float) = x in left..right && y in top..bottom
}

object ExtractionGesture {
    const val DISTANCE_DP = 64f
    const val VERTICAL_DOMINANCE = 1.5f
    fun accepts(zone: ExtractionZone, startX: Float, startY: Float, dxDp: Float, dyDp: Float): Boolean =
        zone.contains(startX, startY) && dyDp >= DISTANCE_DP &&
            dyDp >= kotlin.math.abs(dxDp) * VERTICAL_DOMINANCE
}

/** Continue an edge-directed drop beyond the glass; a finger cannot travel beyond a real screen. */
object OffscreenPlacement {
    fun destination(x: Float, y: Float, halfWidth: Float, halfHeight: Float): Pair<Float, Float> {
        val outX = when {
            x < .045f -> minOf(x, -halfWidth - .06f)
            x > .955f -> maxOf(x, 1f + halfWidth + .06f)
            else -> x
        }
        val outY = when {
            y < .045f -> minOf(y, -halfHeight - .06f)
            y > .955f -> maxOf(y, 1f + halfHeight + .06f)
            else -> y
        }
        return outX to outY
    }
}

/** Check each pair once. Keep the next card below a flip fully painted,
 * and let only the lowest card in each stack cast its contact shadow. */
internal class DeckLayers(cards: List<TableCard>, active: Int?) {
    val covered = BooleanArray(TableCard.COUNT)
    val paperCount = IntArray(TableCard.COUNT)
    val shadow = BooleanArray(TableCard.COUNT) { true }

    init {
        val above = IntArray(TableCard.COUNT)
        for (i in cards.indices) {
            val a = cards[i]
            if (a.id == active) continue
            for (j in 0 until i) {
                val b = cards[j]
                if (b.id == active) continue
                val dx = kotlin.math.abs(a.x - b.x)
                if (dx >= .025f) continue
                val dy = kotlin.math.abs(a.y - b.y)
                if (dy >= .035f) continue
                val lower = if (a.z < b.z) a else b
                shadow[if (a.z < b.z) b.id else a.id] = false
                if (lower.face == null && dx < .002f && dy < .003f && ++above[lower.id] >= 2) {
                    covered[lower.id] = true
                }
            }
        }
        // Coalesce only consecutive, still-aligned layers. Moved cards and
        // revealed cards break the run and keep their own rendering.
        var start = -1
        for (i in cards.indices) {
            val card = cards[i]
            if (!covered[card.id]) {
                start = -1
                continue
            }
            if (start >= 0) {
                val prev = cards[i - 1]
                if (card.z != prev.z + 1 || kotlin.math.abs(prev.x - card.x - TableCard.STEP_X) > .00001f ||
                    kotlin.math.abs(prev.y - card.y - TableCard.STEP_Y) > .00001f ||
                    kotlin.math.abs(prev.angle - card.angle) > .5f) start = -1
            }
            if (start < 0) start = card.id
            paperCount[start]++
        }
    }
}
