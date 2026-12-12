package com.poolminnows.rating

import kotlin.math.pow

/**
 * Per-game Elo rating.
 *
 * Every rack counts as one game, so a casual single game (1-0) and a league
 * match (e.g. 7-5) feed the same rating. A match moves ratings by
 * K * (games won - games expected), which means a hill-hill loss costs far
 * less than a shutout.
 *
 * K factors are per game, so they are much smaller than classic chess Elo.
 */
class RatingCalculator(
    private val establishedKFactor: Double = 8.0,
    private val provisionalKFactor: Double = 16.0,
    private val provisionalGameLimit: Int = 50,
) {
    /** A single game: casual mode. */
    fun calculate(
        playerA: PlayerRating,
        playerB: PlayerRating,
        winner: Winner,
    ): RatingUpdate = calculate(
        playerA = playerA,
        playerB = playerB,
        gamesWonA = if (winner == Winner.PLAYER_A) 1 else 0,
        gamesWonB = if (winner == Winner.PLAYER_B) 1 else 0,
    )

    /** A match scored in games/racks won by each player: league mode. */
    fun calculate(
        playerA: PlayerRating,
        playerB: PlayerRating,
        gamesWonA: Int,
        gamesWonB: Int,
    ): RatingUpdate {
        require(gamesWonA >= 0 && gamesWonB >= 0) { "Games won cannot be negative" }
        val totalGames = gamesWonA + gamesWonB
        require(totalGames > 0) { "A match must include at least one game" }

        // Probability that A wins any single game.
        val expectedA = expectedScore(rating = playerA.value, opponentRating = playerB.value)
        val expectedB = 1.0 - expectedA

        return RatingUpdate(
            playerA = playerA.updated(gamesWonA - expectedA * totalGames, totalGames),
            playerB = playerB.updated(gamesWonB - expectedB * totalGames, totalGames),
        )
    }

    /** Probability that a player with [rating] wins a single game against [opponentRating]. */
    fun expectedScore(
        rating: Double,
        opponentRating: Double,
    ): Double = 1.0 / (1.0 + 10.0.pow((opponentRating - rating) / 400.0))

    // K is chosen from the games played *before* this match, so a whole match
    // is rated with one K even if it carries the player past the provisional limit.
    private fun PlayerRating.updated(surplus: Double, games: Int) = copy(
        value = value + kFactorFor(this) * surplus,
        gamesPlayed = gamesPlayed + games,
    )

    private fun kFactorFor(player: PlayerRating): Double =
        if (player.gamesPlayed < provisionalGameLimit) provisionalKFactor else establishedKFactor
}
