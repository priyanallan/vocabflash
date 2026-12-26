package com.priyanallan.vocabflash.domain

import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ProgressStatsTest {

    private fun entry(id: String, level: Level) = Entry(id = id, lemma = id, partOfSpeech = PartOfSpeech.Noun, level = level)

    private fun card(
        id: String,
        mode: StudyMode = StudyMode.Recognition,
        state: CardState = CardState.Review,
        reps: Int = 1,
        due: Long = 0L,
        flagged: Boolean = false,
        stability: Double = 5.0,
    ) = CardProgress(
        entryId = id,
        mode = mode,
        state = state,
        stability = stability,
        flagged = flagged,
        due = due,
        reps = reps,
    )

    private val now = 1_700_000_000_000L // 2023-11-14 22:13:20 UTC, a Tuesday
    private val day = 24L * 60 * 60 * 1000

    private fun review(
        daysAgo: Int,
        rating: Rating = Rating.Good,
        id: Long = daysAgo.toLong(),
        mode: StudyMode = StudyMode.Recognition,
    ) = ReviewEvent(
        id = id,
        entryId = "a1-x",
        mode = mode,
        rating = rating,
        reviewedAt = now - daysAgo * day,
    )

    @Test
    fun `aggregates coverage states due and flags`() {
        val entries = listOf(
            entry("a1-x", Level.A1),
            entry("a2-y", Level.A2),
            entry("b1-z", Level.B1),
        )
        val cards = listOf(
            card("a1-x", state = CardState.Review, stability = 30.0, due = now - 1000),
            card("a1-x", mode = StudyMode.Production, state = CardState.Review, stability = 30.0, due = now + day),
            card("a2-y", state = CardState.Learning, due = now + 2 * day),
            card("b1-z", state = CardState.Relearning, due = now + 10 * day, flagged = true),
            card("other-id", mode = StudyMode.Production, due = now + day),
            // A flag-only row with no reviews must not count as seen.
            card("a2-y", mode = StudyMode.Production, state = CardState.New, reps = 0, due = 0, flagged = true),
        )
        val stats = buildProgressStats(entries, cards, now, TimeZone.UTC)

        assertEquals(3, stats.totalWords)
        assertEquals(3, stats.wordsSeen)
        assertEquals(5, stats.cardsSeen)
        assertEquals(1, stats.dueToday) // only the overdue a1-x card is due right now
        assertEquals(2, stats.flagged)
        assertEquals(2, stats.mastered)
        assertEquals(1, stats.learning)
        assertEquals(3, stats.review)
        assertEquals(1, stats.relearning)
        assertEquals(listOf(1, 1, 1), stats.levelCoverage.map { it.seen })
        assertEquals(listOf(1, 1, 1), stats.levelCoverage.map { it.total })
    }

    @Test
    fun `upcoming buckets overdue into today and ignores far future`() {
        val entries = listOf(entry("a1-x", Level.A1))
        val cards = listOf(
            card("a1-x", due = now - 5 * day),
            card("a1-x", mode = StudyMode.Production, due = now + day),
            card("a1-x", mode = StudyMode.GenderDrill, due = now + 2 * day),
            card("a1-x", mode = StudyMode.Production, due = now + 30 * day),
        )
        val stats = buildProgressStats(entries, cards, now, TimeZone.UTC)
        assertEquals(7, stats.upcoming.size)
        assertTrue(stats.upcoming.first().isToday)
        assertEquals(listOf(1, 1, 1, 0, 0, 0, 0), stats.upcoming.map { it.count })
    }

    @Test
    fun `mode breakdown lists only studied modes`() {
        val entries = listOf(entry("a1-x", Level.A1))
        val cards = listOf(
            card("a1-x"),
            card("a1-x", mode = StudyMode.Production, due = now - 1),
        )
        val stats = buildProgressStats(entries, cards, now, TimeZone.UTC)
        assertEquals(listOf(StudyMode.Recognition, StudyMode.Production), stats.modes.map { it.mode })
        assertEquals(1, stats.modes.first { it.mode == StudyMode.Production }.due)
    }

    @Test
    fun `empty progress is safe`() {
        val stats = buildProgressStats(emptyList(), emptyList(), now, TimeZone.UTC)
        assertEquals(0f, stats.coverageFraction)
        assertEquals(0, stats.stateTotal)
        assertEquals(7, stats.upcoming.size)
        assertTrue(stats.modes.isEmpty())
        assertEquals(0, stats.currentStreak)
        assertEquals(0, stats.longestStreak)
        assertEquals(0, stats.reviewsTotal)
        assertEquals(0, stats.reviewsToday)
        assertEquals(0f, stats.accuracyFraction)
        assertEquals(14, stats.activity.size)
        assertTrue(stats.activity.last().isToday)
    }

    @Test
    fun `streak counts consecutive active days including today`() {
        val reviews = listOf(
            review(0), review(0), review(1), review(2),
            review(4), // gap breaks a longer run
        )
        val stats = buildProgressStats(emptyList(), emptyList(), now, TimeZone.UTC, reviews)
        assertEquals(3, stats.currentStreak)
        assertEquals(3, stats.longestStreak)
        assertEquals(listOf(1, 0, 1, 1, 2), stats.activity.takeLast(5).map { it.count })
    }

    @Test
    fun `streak survives an unstudied today through yesterday`() {
        val reviews = listOf(review(1), review(2))
        val stats = buildProgressStats(emptyList(), emptyList(), now, TimeZone.UTC, reviews)
        assertEquals(2, stats.currentStreak)
        assertEquals(2, stats.longestStreak)
    }

    @Test
    fun `activity accuracy and today counts come from the review log`() {
        val reviews = listOf(
            review(0, Rating.Good, id = 1),
            review(0, Rating.Again, id = 2),
            review(1, Rating.Easy, id = 3),
            review(13, Rating.Hard, id = 4),
            review(14, Rating.Good, id = 5), // outside the 14-day window
        )
        val stats = buildProgressStats(emptyList(), emptyList(), now, TimeZone.UTC, reviews)
        assertEquals(5, stats.reviewsTotal)
        assertEquals(2, stats.reviewsToday)
        assertEquals(4, stats.correctReviews) // Hard/Good/Easy count as correct, Again does not
        assertEquals(0.8f, stats.accuracyFraction)
        assertEquals(14, stats.activity.size)
        assertEquals(listOf(0, 0, 0, 1, 2), stats.activity.takeLast(5).map { it.count })
        assertEquals(1, stats.activity.first().count) // daysAgo 13 is the first day in the window
    }

    @Test
    fun `quiz scores aggregate correct and wrong answers per quiz deck`() {
        val reviews = listOf(
            review(0, Rating.Good, id = 1, mode = StudyMode.GenderDrill),
            review(0, Rating.Again, id = 2, mode = StudyMode.GenderDrill),
            review(0, Rating.Good, id = 3, mode = StudyMode.GenderDrill),
            review(0, Rating.Again, id = 4, mode = StudyMode.Production),
            review(0, Rating.Good, id = 5, mode = StudyMode.Recognition),
        )
        val stats = buildProgressStats(emptyList(), emptyList(), now, TimeZone.UTC, reviews)
        val scores = stats.quizScores.associateBy { it.mode }
        assertEquals(2, scores.getValue(StudyMode.GenderDrill).correct)
        assertEquals(1, scores.getValue(StudyMode.GenderDrill).wrong)
        assertEquals(3, scores.getValue(StudyMode.GenderDrill).total)
        assertEquals(2f / 3f, scores.getValue(StudyMode.GenderDrill).accuracyFraction)
    }
}
