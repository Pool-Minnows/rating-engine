package com.poolminnows.rating

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class RatingCalculatorTest {

    private val calculator = RatingCalculator()

    private val established = PlayerRating(value = 1200.0, gamesPlayed = 100)
    private val provisional = PlayerRating(value = 1200.0, gamesPlayed = 0)

    @Test
    fun `single casual game between equal established players moves 4 points`() {
        val update = calculator.calculate(established, established, Winner.PLAYER_A)

        assertEquals(1204.0, update.playerA.value, 1e-9)
        assertEquals(1196.0, update.playerB.value, 1e-9)
        assertEquals(101, update.playerA.gamesPlayed)
        assertEquals(101, update.playerB.gamesPlayed)
    }

    @Test
    fun `winner overload is the same as a 1-0 match`() {
        val a = PlayerRating(1350.0, 70)
        val b = PlayerRating(1180.0, 12)

        assertEquals(
            calculator.calculate(a, b, gamesWonA = 0, gamesWonB = 1),
            calculator.calculate(a, b, Winner.PLAYER_B),
        )
    }

    @Test
    fun `equal players 7-5 match moves by one game over expectation`() {
        val update = calculator.calculate(established, established, gamesWonA = 7, gamesWonB = 5)

        // Expected 6 of 12 each; A won one more than expected.
        assertEquals(1208.0, update.playerA.value, 1e-9)
        assertEquals(1192.0, update.playerB.value, 1e-9)
        assertEquals(112, update.playerA.gamesPlayed)
    }

    @Test
    fun `hill-hill loss costs far less than a shutout`() {
        val hillHill = calculator.calculate(established, established, gamesWonA = 6, gamesWonB = 7)
        val shutout = calculator.calculate(established, established, gamesWonA = 0, gamesWonB = 7)

        // 6-7: half a game under expectation. 0-7: three and a half under.
        assertEquals(1196.0, hillHill.playerA.value, 1e-9)
        assertEquals(1172.0, shutout.playerA.value, 1e-9)
    }

    @Test
    fun `favorite who wins by less than expected still loses rating`() {
        // At a 200 point gap the favorite should win ~76% of games, i.e. ~9 of 12.
        val favorite = PlayerRating(1400.0, 100)
        val underdog = PlayerRating(1200.0, 100)

        val update = calculator.calculate(favorite, underdog, gamesWonA = 7, gamesWonB = 5)

        assertTrue(update.playerA.value < favorite.value)
        assertTrue(update.playerB.value > underdog.value)
    }

    @Test
    fun `provisional players move twice as fast`() {
        val update = calculator.calculate(provisional, established, Winner.PLAYER_A)

        assertEquals(1208.0, update.playerA.value, 1e-9)
        assertEquals(1196.0, update.playerB.value, 1e-9)
    }

    @Test
    fun `whole match uses K from before the match`() {
        val almostEstablished = PlayerRating(1200.0, 49)

        val update = calculator.calculate(almostEstablished, established, gamesWonA = 7, gamesWonB = 5)

        assertEquals(1216.0, update.playerA.value, 1e-9)
        assertEquals(61, update.playerA.gamesPlayed)
    }

    @Test
    fun `rating points are conserved between equal-K players`() {
        val a = PlayerRating(1312.0, 100)
        val b = PlayerRating(1187.0, 100)

        val update = calculator.calculate(a, b, gamesWonA = 4, gamesWonB = 7)

        assertEquals(a.value + b.value, update.playerA.value + update.playerB.value, 1e-9)
    }

    @Test
    fun `rejects negative or empty scores`() {
        assertFailsWith<IllegalArgumentException> {
            calculator.calculate(established, established, gamesWonA = -1, gamesWonB = 3)
        }
        assertFailsWith<IllegalArgumentException> {
            calculator.calculate(established, established, gamesWonA = 0, gamesWonB = 0)
        }
    }
}
