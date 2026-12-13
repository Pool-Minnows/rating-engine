package com.poolminnows.rating

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class RatingReplayerTest {

    private val calculator = RatingCalculator()
    private val replayer = RatingReplayer(calculator)

    private val sam = PlayerId("sam")
    private val alex = PlayerId("alex")
    private val jo = PlayerId("jo")

    @Test
    fun `no matches gives empty standings and fresh players`() {
        val standings = replayer.replay(emptyList())

        assertEquals(emptyList(), standings.leaderboard())
        assertEquals(PlayerRating(), standings[sam].rating)
        assertEquals(Record(), standings[sam].record)
    }

    @Test
    fun `replay matches the calculator step by step`() {
        val m1 = MatchResult.singleGame("m1", winner = sam, loser = alex, playedAtEpochMillis = 1)
        val m2 = MatchResult("m2", alex, sam, gamesWonA = 5, gamesWonB = 3, playedAtEpochMillis = 2)

        val standings = replayer.replay(listOf(m1, m2))

        val after1 = calculator.calculate(PlayerRating(), PlayerRating(), Winner.PLAYER_A)
        val after2 = calculator.calculate(after1.playerB, after1.playerA, gamesWonA = 5, gamesWonB = 3)

        assertEquals(after2.playerB, standings[sam].rating)
        assertEquals(after2.playerA, standings[alex].rating)
    }

    @Test
    fun `matches are rated in played order, not list order`() {
        val early = MatchResult.singleGame("a", winner = sam, loser = alex, playedAtEpochMillis = 100)
        val late = MatchResult("b", alex, sam, gamesWonA = 7, gamesWonB = 2, playedAtEpochMillis = 200)

        assertEquals(
            replayer.replay(listOf(early, late)),
            replayer.replay(listOf(late, early)),
        )
        assertEquals(listOf("a", "a", "b", "b"), replayer.replay(listOf(late, early)).changes.map { it.matchId })
    }

    @Test
    fun `record counts sessions and games`() {
        val hour = 60 * 60 * 1000L
        val standings = replayer.replay(
            listOf(
                // One night vs Alex: Sam wins 2-1.
                MatchResult.singleGame("g1", winner = sam, loser = alex, playedAtEpochMillis = 0),
                MatchResult.singleGame("g2", winner = alex, loser = sam, playedAtEpochMillis = 10 * 60_000),
                MatchResult.singleGame("g3", winner = sam, loser = alex, playedAtEpochMillis = 20 * 60_000),
                // One game vs Jo: lost.
                MatchResult.singleGame("g4", winner = jo, loser = sam, playedAtEpochMillis = 30 * 60_000),
                // A week later vs Alex: 1-1 tie.
                MatchResult.singleGame("g5", winner = sam, loser = alex, playedAtEpochMillis = 168 * hour),
                MatchResult.singleGame("g6", winner = alex, loser = sam, playedAtEpochMillis = 168 * hour + 60_000),
            ),
        )

        assertEquals(
            Record(sessionsWon = 1, sessionsLost = 1, sessionsTied = 1, gamesWon = 3, gamesLost = 3),
            standings[sam].record,
        )
        assertEquals(Record(sessionsWon = 1, gamesWon = 1), standings[jo].record)
        assertEquals(3, standings.sessionsFor(sam).size)
        assertEquals(2, standings.sessionsFor(sam).count { it.involves(alex) })
    }

    @Test
    fun `rating history has one point per match with before and after`() {
        val standings = replayer.replay(
            listOf(
                MatchResult.singleGame("g1", winner = sam, loser = alex, playedAtEpochMillis = 1),
                MatchResult.singleGame("g2", winner = jo, loser = alex, playedAtEpochMillis = 2),
                MatchResult.singleGame("g3", winner = sam, loser = jo, playedAtEpochMillis = 3),
            ),
        )

        val history = standings.ratingHistory(sam)
        assertEquals(listOf("g1", "g3"), history.map { it.matchId })
        assertEquals(1200.0, history.first().before)
        assertEquals(history[0].after, history[1].before)
        assertEquals(standings[sam].rating.value, history.last().after)
    }

    @Test
    fun `leaderboard orders by rating`() {
        val standings = replayer.replay(
            listOf(
                MatchResult("m1", sam, alex, gamesWonA = 7, gamesWonB = 0, playedAtEpochMillis = 1),
                MatchResult("m2", alex, jo, gamesWonA = 7, gamesWonB = 0, playedAtEpochMillis = 2),
            ),
        )

        assertEquals(listOf(sam, alex, jo), standings.leaderboard().map { it.playerId })
    }

    @Test
    fun `rejects duplicate match ids`() {
        val match = MatchResult.singleGame("same", winner = sam, loser = alex, playedAtEpochMillis = 1)

        assertFailsWith<IllegalArgumentException> { replayer.replay(listOf(match, match.copy(playedAtEpochMillis = 2))) }
    }

    @Test
    fun `match results reject self play and ties`() {
        assertFailsWith<IllegalArgumentException> { MatchResult.singleGame("x", winner = sam, loser = sam, playedAtEpochMillis = 1) }
        assertFailsWith<IllegalArgumentException> { MatchResult("x", sam, alex, 3, 3, playedAtEpochMillis = 1) }
        assertFailsWith<IllegalArgumentException> { MatchResult("x", sam, alex, -1, 2, playedAtEpochMillis = 1) }
    }
}
