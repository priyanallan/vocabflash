package com.priyanallan.vocabflash.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.priyanallan.vocabflash.db.ProgressRepository
import com.priyanallan.vocabflash.domain.DeclCard
import com.priyanallan.vocabflash.domain.DeclCase
import com.priyanallan.vocabflash.domain.DeclensionExercise
import com.priyanallan.vocabflash.domain.DeclensionType
import com.priyanallan.vocabflash.domain.DeclGender
import com.priyanallan.vocabflash.domain.DeklinationSubDeck
import com.priyanallan.vocabflash.domain.StudyMode
import com.priyanallan.vocabflash.domain.Fsrs
import com.priyanallan.vocabflash.domain.Rating
import com.priyanallan.vocabflash.domain.ScheduleState
import com.priyanallan.vocabflash.domain.DEFAULT_QUIZ_QUESTIONS
import com.priyanallan.vocabflash.domain.Entry
import com.priyanallan.vocabflash.domain.splitAtGap
import com.priyanallan.vocabflash.debugLog
import com.priyanallan.vocabflash.theme.Coral
import com.priyanallan.vocabflash.theme.Ink
import com.priyanallan.vocabflash.theme.Lavender
import com.priyanallan.vocabflash.theme.SageSurface
import com.priyanallan.vocabflash.theme.ratingColor
import com.priyanallan.vocabflash.tts.SpeechLanguage
import com.priyanallan.vocabflash.tts.rememberSpeech
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.time.Clock

/** Pastel colours for the three Deklination sub-decks (D76), echoing the skill palette (D74). */
fun DeklinationSubDeck.cardColor(): Color = when (this) {
    DeklinationSubDeck.AdjectiveEndings -> Coral
    DeklinationSubDeck.NounCases -> Lavender
    DeklinationSubDeck.Prepositions -> SageSurface
}

/** The StudyMode each sub-deck's FSRS state is stored under (D76). */
fun DeklinationSubDeck.studyMode(): StudyMode = when (this) {
    DeklinationSubDeck.AdjectiveEndings -> StudyMode.AdjectiveEnding
    DeklinationSubDeck.NounCases -> StudyMode.NounCase
    DeklinationSubDeck.Prepositions -> StudyMode.PrepositionDrill
}

/**
 * Deklination home (D76): the three grammar drill sub-decks. Empty content renders an honest
 * "not built yet" state, the same treatment the Mock Tests screens use before their papers exist.
 */
@Composable
fun DeklinationScreen(
    cards: Map<DeklinationSubDeck, List<DeclCard>>,
    repository: ProgressRepository?,
    onOpenSubDeck: (DeklinationSubDeck) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        DeklinationSubDeck.entries.forEachIndexed { index, subDeck ->
            val deckCards = cards[subDeck].orEmpty()
            val dueCount = repository?.let { repo ->
                deckCards.count { card ->
                    val state = repo.load(card.exercise.id, subDeck.studyMode().name)
                    state != null && state.due <= Clock.System.now().toEpochMilliseconds()
                }
            } ?: 0
            val limit = (repository?.quizLimit(subDeck.quizLimitKey()) ?: DEFAULT_QUIZ_QUESTIONS)
                .coerceAtMost(deckCards.size)
            val countLine = when {
                deckCards.isEmpty() -> "Coming soon — exercises are being built"
                dueCount > 0 -> "$dueCount due now · $limit per quiz · ${deckCards.size} total"
                else -> "$limit per quiz · ${deckCards.size} exercises"
            }
            LibraryCard(
                color = subDeck.cardColor(),
                number = "0${index + 1}",
                icon = { Text("§", style = MaterialTheme.typography.titleSmall, color = Ink) },
                title = subDeck.label,
                subtitle = when (subDeck) {
                    DeklinationSubDeck.AdjectiveEndings -> "Weak, mixed, strong — pick the ending."
                    DeklinationSubDeck.NounCases -> "der · den · dem · des across all four cases."
                    DeklinationSubDeck.Prepositions -> "für Akkusativ, mit Dativ — the article follows."
                },
                count = countLine,
                onClick = { onOpenSubDeck(subDeck) },
            )
        }
    }
}

/**
 * A Deklination study session (D76) — mirrors the Der-Die-Das quiz flow: sentence with the
 * gap, choices, right/wrong feedback with the full correct form, then the rating pills.
 * FSRS scheduling is keyed on the exercise id; 🔊 speaks only after answering (D75);
 * Handsfree (D69) reads the sentence twice with a 1s gap (D73), then the completed sentence.
 */
@Composable
fun DeklinationStudyScreen(
    subDeck: DeklinationSubDeck,
    cards: List<DeclCard>,
    repository: ProgressRepository?,
    lookupEntry: (String) -> Entry? = { null },
    onDone: () -> Unit,
) {
    if (cards.isEmpty()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text("No exercises yet", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(8.dp))
            Text(
                "This deck is still being built. Check back after the next content build.",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.alpha(0.7f),
            )
            Spacer(Modifier.height(24.dp))
            Button(onClick = onDone) { Text("Back") }
        }
        return
    }

    // Session = due cards first, then scheduled, then new cards — capped at the per-deck
    // quiz question limit configured in Settings (D80).
    val now = remember(cards) { Clock.System.now().toEpochMilliseconds() }
    val questionLimit = remember(cards, repository, subDeck) {
        val configured = repository?.quizLimit(subDeck.quizLimitKey()) ?: DEFAULT_QUIZ_QUESTIONS
        configured.coerceAtMost(cards.size)
    }
    val session = remember(cards, repository, questionLimit) {
        val (known, fresh) = cards.partition { card ->
            repository?.load(card.exercise.id, subDeck.studyMode().name) != null
        }
        val (due, scheduled) = known.partition { card ->
            (repository?.load(card.exercise.id, subDeck.studyMode().name)?.due ?: 0L) <= now
        }
        (due.shuffled() + scheduled + fresh.shuffled()).take(questionLimit)
    }

    val speech = rememberSpeech()
    val nowMs = remember { Clock.System.now().toEpochMilliseconds() }

    var index by remember { mutableIntStateOf(0) }
    val baseStates = remember(session) { session.map { repository?.load(it.exercise.id, subDeck.studyMode().name) ?: ScheduleState() } }
    val ratings = remember(session) { mutableStateListOf<Rating?>().apply { repeat(session.size) { add(null) } } }
    val currentStates = remember(session) { mutableStateListOf<ScheduleState>().apply { addAll(baseStates) } }
    // Review-log row per exercise encounter (D79), updated in place on a re-rate.
    val reviewLogIds = remember(session) { MutableList<Long?>(session.size) { null } }

    val card = session[index]
    val exercise = card.exercise

    var chosen by remember(index) { mutableStateOf<String?>(null) }
    var finished by remember(session) { mutableStateOf(false) }
    val answerVisible = chosen != null
    var detailsEntry by remember { mutableStateOf<Entry?>(null) }

    // ── Handsfree (D69, grammar drills enabled for Deklination) ─────────────────
    var handsfreeRunning by remember { mutableStateOf(false) }
    fun cancelHandsfree() {
        if (handsfreeRunning) {
            handsfreeRunning = false
            speech.stop()
        }
    }

    // Saves the FSRS state from the pre-review base (D52). Quizzes rate the pick at once —
    // right → Good, wrong → Again — without advancing; the card stays until "Next →" (D77).
    fun applyRating(rating: Rating, advance: Boolean) {
        cancelHandsfree()
        val base = baseStates[index]
        val next = Fsrs.nextState(base, 0, rating)
        val nowMs = Clock.System.now().toEpochMilliseconds()
        val stored = next.copy(lastReview = nowMs, due = nowMs + next.scheduledDays * DAY_MS)
        currentStates[index] = stored
        ratings[index] = rating
        // Quiz drills have their own per-deck question limit and never consume the
        // vocabulary daily new/review quotas (D80).
        repository?.let { repo ->
            repo.save(exercise.id, subDeck.studyMode().name, stored)
            val logId = reviewLogIds[index]
            if (logId == null) {
                reviewLogIds[index] = repo.recordReview(exercise.id, subDeck.studyMode().name, rating, nowMs)
            } else {
                repo.updateReviewRating(logId, rating)
            }
        }
        if (advance) {
            // Advance to the next unrated card.
            val nextUnrated = session.indices.firstOrNull { it > index && ratings[it] == null }
                ?: session.indices.firstOrNull { ratings[it] == null }
            if (nextUnrated != null) index = nextUnrated
        }
    }

    // Auto-rate a picked answer (no rating pills, no auto-advance — like Der Die Das).
    LaunchedEffect(chosen, index) {
        if (!handsfreeRunning && chosen != null && ratings[index] == null) {
            applyRating(if (chosen == exercise.answer) Rating.Good else Rating.Again, advance = false)
        }
    }

    val gapParts = exercise.splitAtGap()

    // Handsfree loop: sentence ×2 (1s gap) → reveal → completed sentence ×2 → pause → next.
    LaunchedEffect(handsfreeRunning, index) {
        if (!handsfreeRunning) return@LaunchedEffect
        suspend fun speakTwice(text: String, language: SpeechLanguage) {
            if (text.isBlank()) return
            repeat(2) { attempt ->
                suspendCancellableCoroutine<Unit> { cont ->
                    speech.speak(text, language) { cont.resume(Unit) }
                    cont.invokeOnCancellation { speech.stop() }
                }
                if (attempt == 0) delay(1000) // voice-repetition gap (D73)
            }
        }
        delay(400)
        val gapped = gapParts?.let { (before, after) -> before + " … " + after } ?: exercise.sentence
        debugLog("HF decl card $index gapped='$gapped'")
        speakTwice(gapped, SpeechLanguage.German)
        delay(500)
        chosen = exercise.answer // auto-reveal
        delay(700)
        speakTwice(exercise.completedSentence, SpeechLanguage.German)
        delay(1800)
        if (index < session.size - 1) {
            chosen = null
            index += 1
            debugLog("HF decl advanced to $index")
        } else {
            handsfreeRunning = false
            debugLog("HF decl session end")
        }
    }

    // Same hold as the vocab quiz: all cards rated, but the last card keeps its feedback
    // on screen until "Next →" is pressed (D77).
    val holdingFeedback = chosen != null && ratings[index] != null && !finished
    if (ratings.all { it != null } && !holdingFeedback) {
        QuizSummaryScreen(
            title = subDeck.label,
            correct = ratings.count { it != null && it != Rating.Again },
            wrong = ratings.count { it == Rating.Again },
            onDone = onDone,
        )
        return
    }

    Box(Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            "DEKLINATION · ${subDeck.label.uppercase()}",
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.6.sp),
            modifier = Modifier.alpha(0.55f),
        )
        Text(
            "Today's session ${session.size - ratings.count { it == null }}/${session.size}",
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.alpha(0.6f).padding(top = 2.dp),
        )
        Spacer(Modifier.weight(0.5f))

        // ── The exercise card ───────────────────────────────────────────────────
        Card(
            shape = MaterialTheme.shapes.extraLarge,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(Modifier.background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 30.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    when (subDeck) {
                        DeklinationSubDeck.AdjectiveEndings -> Text(
                            "Pick the adjective ending",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.alpha(0.55f),
                        )
                        DeklinationSubDeck.NounCases -> Text(
                            "Decline the noun",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.alpha(0.55f),
                        )
                        DeklinationSubDeck.Prepositions -> Text(
                            "Pick the article",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.alpha(0.55f),
                        )
                    }
                    // The sentence with its gap; after answering it reads complete
                    // (completedSentence strips the ending's leading dash, D76).
                    Text(
                        if (answerVisible) exercise.completedSentence
                        else gapParts?.let { (before, after) -> before + DeclensionExercise.GAP + after }
                            ?: exercise.sentence,
                        style = MaterialTheme.typography.titleLarge.copy(lineHeight = 34.sp),
                        textAlign = TextAlign.Center,
                    )
                    // Noun / preposition context chips.
                    if (subDeck == DeklinationSubDeck.NounCases && exercise.noun != null) {
                        Text(
                            exercise.noun,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.alpha(0.8f),
                        )
                    }
                    if (subDeck == DeklinationSubDeck.Prepositions && exercise.preposition != null) {
                        Text(
                            exercise.preposition,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.alpha(0.8f),
                        )
                    }
                    if (!answerVisible) {
                        Text(
                            "Tap a choice below",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.alpha(0.45f),
                        )
                    } else if (subDeck == DeklinationSubDeck.NounCases) {
                        // Nouns in Cases (D80): after answering, replace the old provenance
                        // caption with a More chip opening the same Word Details overlay.
                        val nounEntry = remember(exercise.id, exercise.noun) {
                            exercise.noun?.let { lookupEntry(it.lowercase()) }
                        }
                        if (nounEntry != null) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.clickable {
                                    cancelHandsfree()
                                    detailsEntry = nounEntry
                                },
                            ) {
                                Text(
                                    "\u00b7\u00b7\u00b7 More",
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }

                // 🔊 appears only AFTER answering (D75): the completed sentence is the
                // answer, so speaking it before would reveal it.
                if (answerVisible) {
                    // 44dp tap target, 34dp visible circle (matching the card's flag button).
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 4.dp)
                            .size(44.dp)
                            .clickable {
                                cancelHandsfree()
                                speech.speak(exercise.completedSentence, SpeechLanguage.German)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.92f),
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(34.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    "\uD83D\uDD0A",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                            }
                        }
                    }
                }
            }
        } // Box

        Spacer(Modifier.weight(1f))

        when {
            !answerVisible -> ChoiceGrid(
                subDeck = subDeck,
                exercise = exercise,
                onChoose = {
                    cancelHandsfree()
                    chosen = it
                },
            )
            else -> {
                DeklinationFeedback(exercise = exercise, chosen = chosen!!)
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Spacer(Modifier.weight(1f))
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.onSurface,
                contentColor = MaterialTheme.colorScheme.surface,
                modifier = Modifier.clickable {
                    cancelHandsfree()
                    when {
                        index < session.size - 1 -> {
                            chosen = null
                            index += 1
                        }
                        // Last card: jump back to any still-unrated card, else finish.
                        ratings.any { it == null } -> {
                            chosen = null
                            index = ratings.indexOfFirst { it == null }
                        }
                        else -> finished = true
                    }
                },
            ) {
                Text(
                    "Next \u2192",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                )
            }
        }
    }
    detailsEntry?.let { entry ->
        WordDetailsSheet(
            entry = entry,
            onClose = { detailsEntry = null },
            onOpenRelated = { word -> lookupEntry(word)?.let { detailsEntry = it } },
        )
    }
    }
}

/** The answer options for one exercise, laid out as pills. */@Composable
private fun ChoiceGrid(
    subDeck: DeklinationSubDeck,
    exercise: DeclensionExercise,
    onChoose: (String) -> Unit,
) {
    val options = remember(exercise.id) { choicesFor(exercise).shuffled() }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        options.chunked(if (options.size <= 5) 3 else 3).forEach { rowOptions ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                rowOptions.forEach { option ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f).clickable { onChoose(option) },
                    ) {
                        Text(
                            option,
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
                        )
                    }
                }
                // Pad the last row so pills keep equal width.
                repeat(3 - rowOptions.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
    if (subDeck == DeklinationSubDeck.AdjectiveEndings) {
        Text(
            "weak · mixed · strong — the sentence's article decides",
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.alpha(0.45f).padding(top = 2.dp),
        )
    }
}

/** Answer choices: endings for adjectives, article forms for prepositions, phrases for nouns. */
internal fun choicesFor(exercise: DeclensionExercise): List<String> = if (exercise.choices.isNotEmpty()) {
    exercise.choices
} else when (exercise.subDeck) {
    DeklinationSubDeck.AdjectiveEndings -> listOf("-e", "-en", "-er", "-es", "-em")
    DeklinationSubDeck.Prepositions -> listOf("der", "die", "das", "den", "dem", "des")
    DeklinationSubDeck.NounCases -> {
        val noun = exercise.noun ?: return listOf(exercise.answer)
        // Distractors: the same noun declined with the other three cases' articles,
        // each carrying the noun form of THIS exercise's answer where it applies.
        val caseArticles = mapOf(
            DeclCase.Nominativ to listOf("der", "die", "das", "die"),
            DeclCase.Akkusativ to listOf("den", "die", "das", "die"),
            DeclCase.Dativ to listOf("dem", "der", "dem", "den"),
            DeclCase.Genitiv to listOf("des", "der", "des", "der"),
        )
        val genderIndex = when (exercise.gender) {
            DeclGender.Maskulin -> 0
            DeclGender.Feminin -> 1
            DeclGender.Neutrum -> 2
            DeclGender.Plural -> 3
            null -> 0
        }
        val form = exercise.answer.substringAfter(' ')
        DeclCase.entries.map { case ->
            caseArticles.getValue(case)[genderIndex] + " " + form
        }.ifEmpty { listOf(exercise.answer) }.distinct()
    }
}

/** Right/wrong feedback with the full correct form and the grammar labels. */
@Composable
private fun DeklinationFeedback(exercise: DeclensionExercise, chosen: String) {
    val isRight = chosen == exercise.answer
    val colour = ratingColor(if (isRight) Rating.Good else Rating.Again)

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = colour.copy(alpha = 0.30f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(if (isRight) "Correct!" else "Not quite", style = MaterialTheme.typography.titleMedium)
            Text(
                exercise.completedSentence,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
            val labels = listOfNotNull(
                exercise.declension?.label?.lowercase(),
                exercise.declCase?.label,
                exercise.gender?.label,
            )
            if (labels.isNotEmpty()) {
                Text(
                    labels.joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.alpha(0.7f),
                )
            }
        }
    }
}

private const val DAY_MS = 24L * 60 * 60 * 1000
