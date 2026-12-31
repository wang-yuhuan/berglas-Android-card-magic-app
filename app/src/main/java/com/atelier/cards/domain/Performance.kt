package com.atelier.cards.domain

import kotlin.random.Random

/** Pure Kotlin rules: independently testable, with no Android clock or UI dependencies. */
object SecretClock {
    const val FIRST_SECOND = 11
    const val RANK_COUNT = 13
    const val STEP_MILLIS = 1_300L
    fun secondAt(elapsedMillis: Long): Int =
        FIRST_SECOND + ((elapsedMillis.coerceAtLeast(0) / STEP_MILLIS) % RANK_COUNT).toInt()

    fun delayToNextTick(elapsedMillis: Long) =
        STEP_MILLIS - elapsedMillis.coerceAtLeast(0) % STEP_MILLIS

    fun rankFor(second: Int): Rank {
        require(second in FIRST_SECOND until FIRST_SECOND + RANK_COUNT)
        return Rank.entries[second - FIRST_SECOND]
    }
}

private val fullDeck = Rank.entries.flatMap { rank -> Suit.entries.map { PlayingCard(rank, it) } }

enum class Phase { BOXED, EXTRACTING, READY, REVEALED }

data class PerformanceState(
    val phase: Phase = Phase.BOXED,
    val target: PlayingCard? = null,
    val cards: List<TableCard> = TableCard.freshDeck(),
) {
    init {
        require(phase == Phase.BOXED || target != null)
        require(cards.size == TableCard.COUNT && cards.indices.all { cards[it].id == it })
    }

    fun extract(visibleSecond: Int, touch: Quadrant, mapping: SuitMapping): PerformanceState {
        if (phase != Phase.BOXED) return this
        return copy(phase = Phase.EXTRACTING, target = PlayingCard(SecretClock.rankFor(visibleSecond), mapping[touch]))
    }

    fun extractionFinished() = if (phase == Phase.EXTRACTING) copy(phase = Phase.READY) else this
    val canInteract get() = phase == Phase.READY || phase == Phase.REVEALED

    fun reveal(cardId: Int, random: Random = Random.Default): PerformanceState {
        if (!canInteract) return this
        val card = cards.getOrNull(cardId) ?: return this
        if (card.face != null) return this
        val face = if (phase == Phase.READY) target!! else {
            val used = cards.mapNotNullTo(mutableSetOf()) { it.face }
            fullDeck.filterNot { it in used }.random(random)
        }
        return copy(phase = Phase.REVEALED,
            cards = cards.toMutableList().apply { this[cardId] = card.copy(face = face) })
    }

    fun bringToFront(cardId: Int): PerformanceState {
        if (!canInteract) return this
        val picked = cards.getOrNull(cardId) ?: return this
        if (picked.z == cards.lastIndex) return this
        return copy(cards = cards.map {
            when {
                it.id == cardId -> it.copy(z = cards.lastIndex)
                it.z > picked.z -> it.copy(z = it.z - 1)
                else -> it
            }
        })
    }

    fun move(cardId: Int, x: Float, y: Float): PerformanceState {
        if (!canInteract || !x.isFinite() || !y.isFinite()) return this
        val card = cards.getOrNull(cardId) ?: return this
        if (card.x == x && card.y == y) return this
        return copy(cards = cards.toMutableList().apply { this[cardId] = card.copy(x = x, y = y) })
    }

    /** Double-tapping blank table spreads the deck to expose an edge of all 52 cards. */
    fun spread(): PerformanceState {
        if (!canInteract) return this
        // Keep list order stable for Compose. Each row follows a shallow arc and
        // exposes the upper left corner, including the shorter final row.
        return copy(cards = cards.map { card ->
            val row = card.z / 6
            val columns = minOf(6, cards.size - row * 6)
            val u = 2f * (card.z % 6) / (columns - 1) - 1f
            card.copy(x = .5f + u * .25f,
                y = .235f + row * .064f + .013f * u * u,
                angle = u * 4f)
        })
    }
}
