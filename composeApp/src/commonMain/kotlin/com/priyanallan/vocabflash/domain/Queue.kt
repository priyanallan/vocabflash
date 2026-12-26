@file:OptIn(ExperimentalTime::class)

package com.priyanallan.vocabflash.domain

import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/** Default number of new Cards introduced per day (D14). Learner-adjustable in Settings. */
const val DEFAULT_NEW_PER_DAY: Int = 20

/** Setting key for the daily new-Card allowance. */
const val SETTING_NEW_PER_DAY: String = "new_per_day"

/** Setting key for the enabled CEFR levels (comma-separated codes). */
const val SETTING_ENABLED_LEVELS: String = "enabled_levels"

/** Setting key for the highest CEFR level the learner studies (D45). */
const val SETTING_MAX_LEVEL: String = "max_level"

/** Default cap on reviews (non-new Cards) per day (D80). Learner-adjustable in Settings. */
const val DEFAULT_REVIEWS_PER_DAY: Int = 200

/** Default number of questions in a quiz session (D80). Learner-adjustable in Settings. */
const val DEFAULT_QUIZ_QUESTIONS: Int = 25

/** Setting key for the daily review-card allowance. */
const val SETTING_REVIEWS_PER_DAY: String = "reviews_per_day"

/** Per-quiz-deck question-limit setting keys (D80). */
const val SETTING_QUIZ_LIMIT_GENDER: String = "quiz_limit_gender"
const val SETTING_QUIZ_LIMIT_ADJECTIVE: String = "quiz_limit_adjective"
const val SETTING_QUIZ_LIMIT_NOUN_CASE: String = "quiz_limit_noun_case"
const val SETTING_QUIZ_LIMIT_PREPOSITION: String = "quiz_limit_preposition"

/** Setting key holding the question limit for a quiz [StudyMode], or null for vocab modes. */
fun StudyMode.quizLimitKey(): String? = when (this) {
    StudyMode.GenderDrill -> SETTING_QUIZ_LIMIT_GENDER
    StudyMode.AdjectiveEnding -> SETTING_QUIZ_LIMIT_ADJECTIVE
    StudyMode.NounCase -> SETTING_QUIZ_LIMIT_NOUN_CASE
    StudyMode.PrepositionDrill -> SETTING_QUIZ_LIMIT_PREPOSITION
    StudyMode.Recognition, StudyMode.Production -> null
}

/** The quiz-deck modes whose results feed the quiz scores card in My Progress (D80). */
val QuizStudyModes: List<StudyMode> = listOf(
    StudyMode.GenderDrill,
    StudyMode.AdjectiveEnding,
    StudyMode.NounCase,
    StudyMode.PrepositionDrill,
)

/**
 * A calendar day key (`YYYY-MM-DD`) in the given time zone.
 * The day boundary is **local midnight** — the daily new-Card allowance resets then (D14).
 */
fun localDayKey(epochMillis: Long, timeZone: TimeZone = TimeZone.currentSystemDefault()): String =
    Instant.fromEpochMilliseconds(epochMillis).toLocalDateTime(timeZone).date.toString()

/** The minimum needed to decide whether a Card is due or new. */
data class QueueInfo(val reps: Int, val due: Long) {
    companion object {
        val New: QueueInfo = QueueInfo(reps = 0, due = 0L)
    }
}

/** The Cards to study right now: everything due, plus up to the day's remaining new Cards. */
data class StudyQueue(
    val due: List<StudyCard>,
    val new: List<StudyCard>,
) {
    val all: List<StudyCard> get() = due + new
    val isEmpty: Boolean get() = all.isEmpty()
}

/**
 * Build the study queue (D14).
 *
 * A Card is *new* until it has been reviewed once ([QueueInfo.reps] == 0); a previously reviewed Card
 * is *due* when its `due` time has passed. New Cards are capped to whatever remains of
 * [newPerDay] after [newIntroducedToday].
 */
fun buildStudyQueue(
    cards: List<StudyCard>,
    infoOf: (StudyCard) -> QueueInfo,
    now: Long,
    newPerDay: Int = DEFAULT_NEW_PER_DAY,
    newIntroducedToday: Int = 0,
    maxReviewsPerDay: Int = DEFAULT_REVIEWS_PER_DAY,
    reviewsDoneToday: Int = 0,
): StudyQueue {
    val due = ArrayList<StudyCard>()
    val fresh = ArrayList<StudyCard>()
    for (card in cards) {
        val info = infoOf(card)
        if (info.reps == 0) fresh += card else if (info.due <= now) due += card
    }
    val remaining = (newPerDay - newIntroducedToday).coerceAtLeast(0)
    val reviewRemaining = (maxReviewsPerDay - reviewsDoneToday).coerceAtLeast(0)
    return StudyQueue(due = due.take(reviewRemaining), new = fresh.take(remaining))
}

/**
 * Reorder so that two Cards of the same Entry are never adjacent (D49): each Card's Entry must
 * differ from the previous [minGap] Cards' Entries. Deterministic; falls back to relaxing the rule
 * only when no other Entry remains.
 */
fun spaceOut(cards: List<StudyCard>, minGap: Int = 3): List<StudyCard> {
    if (minGap <= 0 || cards.size <= 1) return cards
    val remaining = cards.toMutableList()
    val out = ArrayList<StudyCard>(cards.size)
    while (remaining.isNotEmpty()) {
        val recent = out.takeLast(minGap).mapTo(mutableSetOf()) { it.entry.id }
        val pick = remaining.firstOrNull { it.entry.id !in recent } ?: remaining.first()
        remaining.remove(pick)
        out += pick
    }
    return out
}
