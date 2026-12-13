package com.poolminnows.rating

import kotlin.test.Test
import kotlin.test.assertEquals

class SessionGrouperTest {

    private val grouper = SessionGrouper(maxGapMillis = 60 * 60_000L)
    private val sam = PlayerId("sam")
    private val alex = PlayerId("alex")
    private val jo = PlayerId("jo")
    private fun minutes(m: Int) = m * 60_000L

    @Test
    fun `games between the same pair close together form one session`() {
        // The bar night: win, lose, win.
        val sessions = grouper.group(
            listOf(
                MatchResult.singleGame("g1", winner = sam, loser = alex, playedAtEpochMillis = minutes(0)),
                MatchResult.singleGame("g2", winner = alex, loser = sam, playedAtEpochMillis = minutes(15)),
                MatchResult.singleGame("g3", winner = sam, loser = alex, playedAtEpochMillis = minutes(30)),
            ),
        )

        val session = sessions.single()
        assertEquals(2, session.gamesWonBy(sam))
        assertEquals(1, session.gamesWonBy(alex))
        assertEquals(SessionOutcome.WON, session.outcomeFor(sam))
        assertEquals(SessionOutcome.LOST, session.outcomeFor(alex))
        assertEquals(listOf("g1", "g2", "g3"), session.resultIds)
        assertEquals(minutes(0), session.startedAtEpochMillis)
        assertEquals(minutes(30), session.endedAtEpochMillis)
    }

    @Test
    fun `the gap is measured from the pair's previous game, not the first`() {
        val sessions = grouper.group(
            (0..4).map { MatchResult.singleGame("g$it", winner = sam, loser = alex, playedAtEpochMillis = minutes(it * 50)) },
        )
        assertEquals(5, sessions.single().gamesWonBy(sam))
    }

    @Test
    fun `a long enough gap starts a new session`() {
        val sessions = grouper.group(
            listOf(
                MatchResult.singleGame("g1", winner = sam, loser = alex, playedAtEpochMillis = minutes(0)),
                MatchResult.singleGame("g2", winner = sam, loser = alex, playedAtEpochMillis = minutes(61)),
            ),
        )
        assertEquals(listOf(listOf("g1"), listOf("g2")), sessions.map { it.resultIds })
    }

    @Test
    fun `playing someone else ends the session`() {
        val sessions = grouper.group(
            listOf(
                MatchResult.singleGame("a1", winner = sam, loser = alex, playedAtEpochMillis = minutes(0)),
                MatchResult.singleGame("j1", winner = jo, loser = sam, playedAtEpochMillis = minutes(10)),
                MatchResult.singleGame("a2", winner = alex, loser = sam, playedAtEpochMillis = minutes(20)),
            ),
        )
        assertEquals(listOf(listOf("a1"), listOf("j1"), listOf("a2")), sessions.map { it.resultIds })
    }

    @Test
    fun `the opponent playing someone else ends it too`() {
        val sessions = grouper.group(
            listOf(
                MatchResult.singleGame("a1", winner = sam, loser = alex, playedAtEpochMillis = minutes(0)),
                // Alex plays Jo while Sam waits.
                MatchResult.singleGame("x1", winner = alex, loser = jo, playedAtEpochMillis = minutes(10)),
                MatchResult.singleGame("a2", winner = sam, loser = alex, playedAtEpochMillis = minutes(20)),
            ),
        )
        assertEquals(listOf(listOf("a1"), listOf("x1"), listOf("a2")), sessions.map { it.resultIds })
    }

    @Test
    fun `ten games across three hours stay one session`() {
        val sessions = grouper.group(
            (0 until 10).map { MatchResult.singleGame("g$it", winner = sam, loser = alex, playedAtEpochMillis = minutes(it * 20)) },
        )
        assertEquals(10, sessions.single().resultIds.size)
    }

    @Test
    fun `sides stay consistent whoever reported each game`() {
        val sessions = grouper.group(
            listOf(
                MatchResult("r1", sam, alex, gamesWonA = 1, gamesWonB = 0, playedAtEpochMillis = minutes(0)),
                // Reported from Alex's side.
                MatchResult("r2", alex, sam, gamesWonA = 0, gamesWonB = 1, playedAtEpochMillis = minutes(5)),
                MatchResult("r3", alex, sam, gamesWonA = 1, gamesWonB = 0, playedAtEpochMillis = minutes(10)),
            ),
        )
        val session = sessions.single()
        assertEquals(sam, session.playerA)
        assertEquals(2, session.gamesWonBy(sam))
        assertEquals(1, session.gamesWonBy(alex))
    }

    @Test
    fun `multi-game league results join a session like single games`() {
        val sessions = grouper.group(
            listOf(MatchResult("m1", sam, alex, gamesWonA = 7, gamesWonB = 5, playedAtEpochMillis = 0)),
        )
        assertEquals(7, sessions.single().gamesWonBy(sam))
    }
}
