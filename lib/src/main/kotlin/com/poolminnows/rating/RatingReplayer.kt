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
    private val sessionGrouper: SessionGrouper = SessionGrouper(),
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
                record = a.record.addGames(won = match.gamesWonA, lost = match.gamesWonB),
            )
            players[b.playerId] = b.copy(
                rating = update.playerB,
                record = b.record.addGames(won = match.gamesWonB, lost = match.gamesWonA),
            )

            changes += RatingChange(match.id, a.playerId, match.playedAtEpochMillis, a.rating.value, update.playerA.value)
            changes += RatingChange(match.id, b.playerId, match.playedAtEpochMillis, b.rating.value, update.playerB.value)
        }

        // Ratings are per game, so sessions don't affect them: they only shape the record.
        val sessions = sessionGrouper.group(ordered)
        for (session in sessions) {
            for (player in listOf(session.playerA, session.playerB)) {
                val standing = players.getValue(player)
                players[player] = standing.copy(record = standing.record.addSession(session.outcomeFor(player)))
            }
        }

        return Standings(players.toMap(), changes.toList(), sessions)
    }

    private fun Record.addGames(won: Int, lost: Int) = copy(gamesWon = gamesWon + won, gamesLost = gamesLost + lost)

    private fun Record.addSession(outcome: SessionOutcome) = when (outcome) {
        SessionOutcome.WON -> copy(sessionsWon = sessionsWon + 1)
        SessionOutcome.LOST -> copy(sessionsLost = sessionsLost + 1)
        SessionOutcome.TIED -> copy(sessionsTied = sessionsTied + 1)
    }
}
