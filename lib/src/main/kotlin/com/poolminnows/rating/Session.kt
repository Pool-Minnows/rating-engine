package com.poolminnows.rating

enum class SessionOutcome { WON, LOST, TIED }

/**
 * A run of games between the same two players, e.g. one night at a bar.
 * Nobody declares it up front: the server groups games after the fact.
 * Sides are named as in the session's first result.
 */
data class Session(
    val playerA: PlayerId,
    val playerB: PlayerId,
    val gamesWonA: Int,
    val gamesWonB: Int,
    val startedAtEpochMillis: Long,
    val endedAtEpochMillis: Long,
    /** In played order. */
    val resultIds: List<String>,
) {
    /** Stable as long as the session's first result doesn't change. */
    val id: String get() = resultIds.first()

    fun involves(player: PlayerId) = player == playerA || player == playerB

    fun opponentOf(player: PlayerId): PlayerId = if (player == playerA) playerB else playerA

    fun gamesWonBy(player: PlayerId): Int = if (player == playerA) gamesWonA else gamesWonB

    fun gamesLostBy(player: PlayerId): Int = if (player == playerA) gamesWonB else gamesWonA

    fun outcomeFor(player: PlayerId): SessionOutcome {
        val won = gamesWonBy(player)
        val lost = gamesLostBy(player)
        return when {
            won > lost -> SessionOutcome.WON
            won < lost -> SessionOutcome.LOST
            else -> SessionOutcome.TIED
        }
    }
}

/**
 * Groups results into sessions. Results between the same two players join one
 * session while each is played within [maxGapMillis] of that pair's previous
 * result (the window restarts with every game). A session ends early as soon
 * as either player records a game against someone else.
 */
class SessionGrouper(
    private val maxGapMillis: Long = DEFAULT_MAX_GAP_MILLIS,
) {
    fun group(results: Iterable<MatchResult>): List<Session> {
        val open = mutableMapOf<Set<PlayerId>, Session>()
        val closed = mutableListOf<Session>()

        for (result in results.sortedWith(compareBy({ it.playedAtEpochMillis }, { it.id }))) {
            val pair = setOf(result.playerA, result.playerB)

            // Either player moving on to a different opponent ends their other open sessions.
            val superseded = open.keys.filter { it != pair && (result.playerA in it || result.playerB in it) }
            superseded.forEach { closed += open.remove(it)!! }

            val current = open[pair]

            if (current != null && result.playedAtEpochMillis - current.endedAtEpochMillis <= maxGapMillis) {
                // Orient the result to the session's sides.
                val sameSides = result.playerA == current.playerA
                open[pair] = current.copy(
                    gamesWonA = current.gamesWonA + if (sameSides) result.gamesWonA else result.gamesWonB,
                    gamesWonB = current.gamesWonB + if (sameSides) result.gamesWonB else result.gamesWonA,
                    endedAtEpochMillis = result.playedAtEpochMillis,
                    resultIds = current.resultIds + result.id,
                )
            } else {
                current?.let(closed::add)
                open[pair] = Session(
                    playerA = result.playerA,
                    playerB = result.playerB,
                    gamesWonA = result.gamesWonA,
                    gamesWonB = result.gamesWonB,
                    startedAtEpochMillis = result.playedAtEpochMillis,
                    endedAtEpochMillis = result.playedAtEpochMillis,
                    resultIds = listOf(result.id),
                )
            }
        }

        return (closed + open.values).sortedWith(compareBy({ it.startedAtEpochMillis }, { it.id }))
    }

    companion object {
        const val DEFAULT_MAX_GAP_MILLIS: Long = 60 * 60 * 1000
    }
}
