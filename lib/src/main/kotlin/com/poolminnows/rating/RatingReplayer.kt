package com.poolminnows.rating

/**
 * Rebuilds every player's rating and record from the full list of results.
 *
 * Ratings are never stored as the source of truth: replaying the history
 * means a deleted or corrected result, or a change to the K factors,
 * fixes every rating after it.
 */
class RatingReplayer(
    private val calculator: RatingCalculator = RatingCalculator(),
) {
    fun replay(matches: Iterable<MatchResult>): Standings {
        val ordered = matches.sortedWith(compareBy({ it.playedAtEpochMillis }, { it.id }))
        val duplicate = ordered.groupBy { it.id }.entries.firstOrNull { it.value.size > 1 }
        require(duplicate == null) { "Duplicate match id: ${duplicate?.key}" }

        val players = mutableMapOf<PlayerId, PlayerStanding>()
        val changes = mutableListOf<RatingChange>()

        for (match in ordered) {
            val a = players[match.playerA] ?: PlayerStanding(match.playerA)
            val b = players[match.playerB] ?: PlayerStanding(match.playerB)

            val update = calculator.calculate(a.rating, b.rating, match.gamesWonA, match.gamesWonB)

            players[a.playerId] = a.copy(
                rating = update.playerA,
                record = a.record.add(match, won = match.winner == a.playerId, gamesWon = match.gamesWonA, gamesLost = match.gamesWonB),
            )
            players[b.playerId] = b.copy(
                rating = update.playerB,
                record = b.record.add(match, won = match.winner == b.playerId, gamesWon = match.gamesWonB, gamesLost = match.gamesWonA),
            )

            changes += RatingChange(match.id, a.playerId, match.playedAtEpochMillis, a.rating.value, update.playerA.value)
            changes += RatingChange(match.id, b.playerId, match.playedAtEpochMillis, b.rating.value, update.playerB.value)
        }

        return Standings(players.toMap(), changes.toList())
    }

    private fun Record.add(match: MatchResult, won: Boolean, gamesWon: Int, gamesLost: Int): Record {
        val withGames = copy(gamesWon = this.gamesWon + gamesWon, gamesLost = this.gamesLost + gamesLost)
        return when {
            match.isSingleGame && won -> withGames.copy(singleGamesWon = singleGamesWon + 1)
            match.isSingleGame -> withGames.copy(singleGamesLost = singleGamesLost + 1)
            won -> withGames.copy(matchesWon = matchesWon + 1)
            else -> withGames.copy(matchesLost = matchesLost + 1)
        }
    }
}
