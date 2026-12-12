package com.poolminnows.rating

/** Wins and losses. Single casual games and multi-game matches are counted separately. */
data class Record(
    val singleGamesWon: Int = 0,
    val singleGamesLost: Int = 0,
    val matchesWon: Int = 0,
    val matchesLost: Int = 0,
    /** Every rack, from casual games and matches alike. */
    val gamesWon: Int = 0,
    val gamesLost: Int = 0,
)

data class PlayerStanding(
    val playerId: PlayerId,
    val rating: PlayerRating = PlayerRating(),
    val record: Record = Record(),
)

/** One player's rating before and after one match: a point on their rating graph. */
data class RatingChange(
    val matchId: String,
    val playerId: PlayerId,
    val playedAtEpochMillis: Long,
    val before: Double,
    val after: Double,
) {
    val delta: Double get() = after - before
}

data class Standings(
    val players: Map<PlayerId, PlayerStanding>,
    /** In the order the matches were rated: two entries per match. */
    val changes: List<RatingChange>,
) {
    /** A player with no matches gets a fresh standing. */
    operator fun get(playerId: PlayerId): PlayerStanding =
        players[playerId] ?: PlayerStanding(playerId)

    fun ratingHistory(playerId: PlayerId): List<RatingChange> =
        changes.filter { it.playerId == playerId }

    /** Highest rating first; ties broken by more games played, then id for a stable order. */
    fun leaderboard(): List<PlayerStanding> =
        players.values.sortedWith(
            compareByDescending<PlayerStanding> { it.rating.value }
                .thenByDescending { it.rating.gamesPlayed }
                .thenBy { it.playerId.value },
        )
}
