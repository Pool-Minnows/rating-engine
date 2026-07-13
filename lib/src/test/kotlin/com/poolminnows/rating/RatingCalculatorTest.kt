package com.poolminnows.rating

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

class RatingCalculatorTest {

    private val calculator = RatingCalculator()

    @Test
    fun `equal established players exchange 16 rating points`() {
        val playerA = PlayerRating(
            value = 1200.0,
            gamesPlayed = 20,
        )

        val playerB = PlayerRating(
            value = 1200.0,
            gamesPlayed = 20,
        )

        val update = calculator.calculate(
            playerA = playerA,
            playerB = playerB,
            winner = Winner.PLAYER_A,
        )

        assertEquals(1216.0, update.playerA.value)
        assertEquals(1184.0, update.playerB.value)
        assertEquals(21, update.playerA.gamesPlayed)
        assertEquals(21, update.playerB.gamesPlayed)
    }
}
