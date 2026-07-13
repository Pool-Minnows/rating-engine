package com.poolminnows.rating

import kotlin.math.pow

class RatingCalculator(
    private val establishedKFactor: Double = 32.0,
    private val provisionalKFactor: Double = 48.0,
    private val provisionalGameLimit: Int = 20,
) {
    fun calculate(
        playerA: PlayerRating,
        playerB: PlayerRating,
        winner: Winner,
    ): RatingUpdate {

        val expectedA = expectedScore(
            rating = playerA.value,
            opponentRating = playerB.value,
        )

        val expectedB = expectedScore(
            rating = playerB.value,
            opponentRating = playerA.value,
        )

        val actualA = if (winner == Winner.PLAYER_A) 1.0 else 0.0
        val actualB = if (winner == Winner.PLAYER_B) 1.0 else 0.0

        val updatedA = playerA.copy(
            value = playerA.value + kFactorFor(playerA) * (actualA - expectedA),
            gamesPlayed = playerA.gamesPlayed + 1,
        )

        val updatedB = playerB.copy(
            value = playerB.value + kFactorFor(playerB) * (actualB - expectedB),
            gamesPlayed = playerB.gamesPlayed + 1,
        )

        return RatingUpdate(
            playerA = updatedA,
            playerB = updatedB,
        )

    }

    private fun expectedScore(
        rating: Double,
        opponentRating: Double,
    ): Double {
        return 1.0 / (1.0 + 10.0.pow((opponentRating - rating) / 400.0))
    }

     private fun kFactorFor(player: PlayerRating): Double {
        return if (player.gamesPlayed < provisionalGameLimit) {
            provisionalKFactor
        } else {
            establishedKFactor
        }
    }
}

