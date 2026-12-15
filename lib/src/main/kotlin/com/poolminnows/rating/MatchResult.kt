package com.poolminnows.rating

import kotlin.jvm.JvmInline

@JvmInline
value class PlayerId(val value: String)

/**
 * One recorded result. A casual bar game is a 1-0 match ([singleGame]);
 * a league match carries the racks each player won.
 */
data class MatchResult(
    val id: String,
    val playerA: PlayerId,
    val playerB: PlayerId,
    val gamesWonA: Int,
    val gamesWonB: Int,
    val playedAtEpochMillis: Long,
) {
    init {
        require(playerA != playerB) { "A player cannot play themselves" }
        require(gamesWonA >= 0 && gamesWonB >= 0) { "Games won cannot be negative" }
        require(gamesWonA != gamesWonB) { "A match must have a winner" }
    }

    val winner: PlayerId get() = if (gamesWonA > gamesWonB) playerA else playerB
    val loser: PlayerId get() = if (gamesWonA > gamesWonB) playerB else playerA
    val isSingleGame: Boolean get() = gamesWonA + gamesWonB == 1

    companion object {
        fun singleGame(id: String, winner: PlayerId, loser: PlayerId, playedAtEpochMillis: Long) =
            MatchResult(id, winner, loser, gamesWonA = 1, gamesWonB = 0, playedAtEpochMillis)
    }
}
