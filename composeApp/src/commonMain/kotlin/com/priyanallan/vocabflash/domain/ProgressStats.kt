package com.priyanallan.vocabflash.domain

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/** One CEFR level's vocabulary coverage. */
data class LevelCoverage(val level: Level, val seen: Int, val total: Int) {
    val fraction: Float
        get() = if (total == 0) 0f else (seen.toFloat() / total).coerceIn(0f, 1f)
}

/** One day in the "coming up" workload chart. */
data class DayLoad(val label: String, val count: Int, val isToday: Boolean)

/** Seen/due summary for one study mode (deck). */
data class ModeBreakdown(val mode: StudyMode, val seen: Int, val due: Int)

/** Correct/wrong answers for one quiz deck, from the review log (D80). */
data class QuizScore(val mode: StudyMode, val correct: Int, val wrong: Int) {
    val total: Int get() = correct + wrong
    val accuracyFraction: Float
        get() = if (total == 0) 0f else (correct.toFloat() / total).coerceIn(0f, 1f)
}

/** Progress dashboard data, computed from the bundled entries, persisted cards and review log. */
data class ProgressStats(
    val totalWords: Int = 0,
    val wordsSeen: Int = 0,
    val cardsSeen: Int = 0,
    val dueToday: Int = 0,
    val flagged: Int = 0,
    val mastered: Int = 0,
    val learning: Int = 0,
    val review: Int = 0,
    val relearning: Int = 0,
    val levelCoverage: List<LevelCoverage> = emptyList(),
    val upcoming: List<DayLoad> = emptyList(),
    val modes: List<ModeBreakdown> = emptyList(),
    // Phase 2 (D79): from the review log.
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val reviewsTotal: Int = 0,
    val reviewsToday: Int = 0,
    val correctReviews: Int = 0,
    val activity: List<DayLoad> = emptyList(),
    val quizScores: List<QuizScore> = emptyList(),
) {
    val coverageFraction: Float
        get() = if (totalWords == 0) 0f else (wordsSeen.toFloat() / totalWords).coerceIn(0f, 1f)

    val stateTotal: Int get() = learning + review + relearning

    /** Share of reviews not rated Again (quiz misses count as Again too). */
    val accuracyFraction: Float
        get() = if (reviewsTotal == 0) 0f else (correctReviews.toFloat() / reviewsTotal).coerceIn(0f, 1f)
}

/**
 * Aggregates progress for the dashboard. Pure + deterministic so it can be unit-tested:
 * [cards] are the persisted rows (only rows with at least one review count as "seen"),
 * [now] is epoch millis and [timeZone] decides local day buckets.
 */
fun buildProgressStats(
    entries: List<Entry>,
    cards: List<CardProgress>,
    now: Long,
    timeZone: TimeZone = TimeZone.currentSystemDefault(),
    reviews: List<ReviewEvent> = emptyList(),
): ProgressStats {
    val studied = cards.filter { it.reps > 0 }
    val studiedModes = studied.associateBy { it.entryId to it.mode }
    val entryIds = entries.mapTo(HashSet()) { it.id }
    val seenEntryIds = studied.mapNotNullTo(HashSet()) { card -> card.entryId.takeIf { it in entryIds } }

    val coverage = SupportedLevels.map { level ->
        val levelEntries = entries.filter { it.level == level }
        LevelCoverage(
            level = level,
            seen = levelEntries.count { it.id in seenEntryIds },
            total = levelEntries.size,
        )
    }

    val today = Instant.fromEpochMilliseconds(now).toLocalDateTime(timeZone).date
    val todayEpochDay = today.toEpochDays()
    val buckets = IntArray(UPCOMING_DAYS)
    for (card in studied) {
        if (card.due <= 0L) continue
        val dueDate = Instant.fromEpochMilliseconds(card.due).toLocalDateTime(timeZone).date
        val offset = (dueDate.toEpochDays() - todayEpochDay).toInt()
        when {
            offset <= 0 -> buckets[0]++ // overdue cards are due today
            offset < UPCOMING_DAYS -> buckets[offset]++
        }
    }
    val upcoming = (0 until UPCOMING_DAYS).map { offset ->
        val date = today.plus(DatePeriod(days = offset))
        DayLoad(label = dayLabel(date, offset), count = buckets[offset], isToday = offset == 0)
    }

    val modes = StudyMode.entries.mapNotNull { mode ->
        val modeCards = studied.filter { it.mode == mode }
        if (modeCards.isEmpty()) null
        else ModeBreakdown(
            mode = mode,
            seen = modeCards.size,
            due = modeCards.count { it.due <= now },
        )
    }.sortedByDescending { it.seen }

    // ── Phase 2: streak, 14-day activity and accuracy from the review log ──────
    val reviewsPerDay = reviews.groupingBy { localDate(it.reviewedAt, timeZone) }.eachCount()
    val activeDays = reviewsPerDay.filterValues { it > 0 }.keys

    // A streak stays alive through today if today has reviews, otherwise through yesterday,
    // so an unfinished day does not reset the counter before the learner studies.
    var cursor = if (today in activeDays) today else today.plus(DatePeriod(days = -1))
    var currentStreak = 0
    while (cursor in activeDays) {
        currentStreak++
        cursor = cursor.plus(DatePeriod(days = -1))
    }

    var longestStreak = 0
    var run = 0
    var previous: LocalDate? = null
    for (date in activeDays.sorted()) {
        run = if (previous != null && date == previous.plus(DatePeriod(days = 1))) run + 1 else 1
        if (run > longestStreak) longestStreak = run
        previous = date
    }

    val activity = (ACTIVITY_DAYS - 1 downTo 0).map { offset ->
        val date = today.plus(DatePeriod(days = -offset))
        DayLoad(
            label = WEEKDAY_INITIALS[date.dayOfWeek.ordinal % WEEKDAY_INITIALS.size],
            count = reviewsPerDay[date] ?: 0,
            isToday = offset == 0,
        )
    }

    // Quiz scores: quiz decks auto-rate right → Good, wrong → Again (D77), so the review log
    // carries every answer. Only decks with at least one logged answer are listed.
    val quizScores = QuizStudyModes.mapNotNull { mode ->
        val answers = reviews.filter { it.mode == mode }
        if (answers.isEmpty()) null
        else QuizScore(
            mode = mode,
            correct = answers.count { it.rating != Rating.Again },
            wrong = answers.count { it.rating == Rating.Again },
        )
    }

    return ProgressStats(
        totalWords = entries.size,
        wordsSeen = seenEntryIds.size,
        cardsSeen = studied.size,
        dueToday = studied.count { it.due <= now },
        flagged = cards.count { it.flagged },
        mastered = studied.count { it.state == CardState.Review && it.stability >= MASTERED_STABILITY_DAYS },
        learning = studied.count { it.state == CardState.Learning },
        review = studied.count { it.state == CardState.Review },
        relearning = studied.count { it.state == CardState.Relearning },
        levelCoverage = coverage,
        upcoming = upcoming,
        modes = modes,
        currentStreak = currentStreak,
        longestStreak = longestStreak,
        reviewsTotal = reviews.size,
        reviewsToday = reviewsPerDay[today] ?: 0,
        correctReviews = reviews.count { it.rating != Rating.Again },
        activity = activity,
        quizScores = quizScores,
    )
}

private const val UPCOMING_DAYS = 7
private const val ACTIVITY_DAYS = 14
private val WEEKDAYS = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
private val WEEKDAY_INITIALS = listOf("M", "T", "W", "T", "F", "S", "S")

private fun localDate(epochMillis: Long, timeZone: TimeZone): LocalDate =
    Instant.fromEpochMilliseconds(epochMillis).toLocalDateTime(timeZone).date

private fun dayLabel(date: LocalDate, offset: Int): String =
    if (offset == 0) "Today" else WEEKDAYS[date.dayOfWeek.ordinal % WEEKDAYS.size]

/** Short display label for a study mode in the dashboard's deck breakdown. */
fun StudyMode.shortLabel(): String = when (this) {
    StudyMode.Recognition -> "Vocabulary · DE → EN"
    StudyMode.Production -> "Vocabulary · EN → DE"
    StudyMode.GenderDrill -> "Der Die Das"
    StudyMode.AdjectiveEnding -> "Adjective endings"
    StudyMode.NounCase -> "Nouns in cases"
    StudyMode.PrepositionDrill -> "Prepositions"
}
