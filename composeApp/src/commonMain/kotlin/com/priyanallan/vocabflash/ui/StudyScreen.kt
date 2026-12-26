package com.priyanallan.vocabflash.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.priyanallan.vocabflash.db.ProgressRepository
import com.priyanallan.vocabflash.debugLog
import com.priyanallan.vocabflash.domain.DEFAULT_NEW_PER_DAY
import com.priyanallan.vocabflash.domain.DEFAULT_REVIEWS_PER_DAY
import com.priyanallan.vocabflash.domain.Entry
import com.priyanallan.vocabflash.domain.Fsrs
import com.priyanallan.vocabflash.domain.QueueInfo
import com.priyanallan.vocabflash.domain.Rating
import com.priyanallan.vocabflash.domain.ScheduleState
import com.priyanallan.vocabflash.domain.StudyCard
import com.priyanallan.vocabflash.domain.StudyMode
import com.priyanallan.vocabflash.domain.buildStudyQueue
import com.priyanallan.vocabflash.domain.localDayKey
import com.priyanallan.vocabflash.domain.readablePronunciation
import com.priyanallan.vocabflash.domain.spaceOut
import com.priyanallan.vocabflash.flags.DEFAULT_FLAG_COMMENT
import com.priyanallan.vocabflash.flags.FlaggedCard
import com.priyanallan.vocabflash.flags.rememberFlagStore
import com.priyanallan.vocabflash.platform.KeepScreenOn
import com.priyanallan.vocabflash.theme.ratingColor
import com.priyanallan.vocabflash.tts.SpeechLanguage
import com.priyanallan.vocabflash.tts.rememberSpeech
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

private const val DAY_MS = 86_400_000L
private const val SWIPE_PX = 140f
private val ARTICLES = listOf("der", "die", "das")

/** Card orientation (D68): German front (read → translate) or English front (recall → German). */
enum class Direction(val label: String) {
    DeToEn("DE \u21C4 EN"),
    EnToDe("EN \u21C4 DE"),
}

/**
 * Distraction-free study flow, restyled to the video design (D68).
 *
 * - Tap the card to flip; the DE⇄EN pill flips the direction for the whole session.
 * - Gender drill: a 3-button der/die/das quiz, then rate (D67 — Quizzes deck only).
 * - Swipe **left = next**, **right = previous** (clamped) — D53. Previous / Next-card buttons
 *   mirror the swipes.
 * - **Handsfree** (D69): question spoken twice, auto-flip, answer spoken twice, auto-advance.
 *   Any touch takes back control.
 * - Ratings are editable: navigate back and the chosen rating is shown selected (D52).
 */
@OptIn(ExperimentalTime::class)
@Composable
fun StudyScreen(
    cards: List<StudyCard>,
    repository: ProgressRepository?,
    applyDailyLimit: Boolean = true,
    lookupEntry: (String) -> Entry? = { null },
    onDone: () -> Unit,
) {
    val speech = rememberSpeech()

    val now = remember { Clock.System.now().toEpochMilliseconds() }
    val day = remember(now) { localDayKey(now) }
    val newPerDay = remember(repository) { repository?.newPerDay() ?: DEFAULT_NEW_PER_DAY }
    val maxReviewsPerDay = remember(repository) { repository?.maxReviewsPerDay() ?: DEFAULT_REVIEWS_PER_DAY }
    val introducedToday = remember(repository, day) { repository?.newIntroduced(day) ?: 0 }
    val reviewsDoneToday = remember(repository, day) { repository?.reviewsDone(day) ?: 0 }

    val scheduleByCard = remember(cards) {
        cards.associateWith { repository?.load(it.entry.id, it.mode.name) ?: ScheduleState() }
    }

    // D14/D80 daily queue, then D49 spacing so an Entry's modes are never adjacent.
    // Keys include the limits: changing the daily allowance must rebuild the queue.
    data class BuiltSession(val cards: List<StudyCard>, val dueCount: Int, val newCount: Int)
    val built = remember(cards, applyDailyLimit, now, newPerDay, introducedToday, maxReviewsPerDay, reviewsDoneToday) {
        // Randomise the presentation order so a session does not always start with "aber".
        val shuffled = cards.shuffled()
        val queue = buildStudyQueue(
            cards = shuffled,
            infoOf = { card ->
                scheduleByCard[card]?.let { QueueInfo(it.reps, it.due) } ?: QueueInfo.New
            },
            now = now,
            newPerDay = newPerDay,
            newIntroducedToday = introducedToday,
            maxReviewsPerDay = maxReviewsPerDay,
            reviewsDoneToday = reviewsDoneToday,
        )
        BuiltSession(
            cards = if (applyDailyLimit) spaceOut(queue.all) else spaceOut(shuffled),
            dueCount = queue.due.size,
            newCount = queue.new.size,
        )
    }
    // Handsfree mode ignores the daily new/review quotas and plays through all vocabulary
    // cards in the deck (D80). Once Play is pressed the wide session stays for this screen.
    val fullSession = remember(cards) { spaceOut(cards.shuffled()) }
    var handsfreeFull by remember { mutableStateOf(false) }
    val session = if (handsfreeFull) fullSession else built.cards
    // Due/new split, shown under the bar so the session size is never a mystery.
    val sessionSplit = if (applyDailyLimit && !handsfreeFull) built.dueCount to built.newCount else null

    if (session.isEmpty()) {
        Column(Modifier.fillMaxSize().padding(20.dp)) {
            Text(
                if (applyDailyLimit) "You're done for today — come back tomorrow."
                else "Nothing to review.",
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        return
    }

    var index by remember(session) { mutableIntStateOf(0) }
    var revealed by remember(session) { mutableStateOf(false) }
    var newToday by remember(session) { mutableIntStateOf(introducedToday) }
    var reviewsToday by remember(session) { mutableIntStateOf(reviewsDoneToday) }
    var direction by remember(session) { mutableStateOf(Direction.DeToEn) }

    // Pre-rating state per Card, so a changed rating is always derived from the original (D52).
    // Loaded fresh per session so a session switch (handsfree) uses the latest persisted state.
    val baseStates = remember(session) {
        session.map { card -> repository?.load(card.entry.id, card.mode.name) ?: ScheduleState() }
    }
    val ratings = remember(session) { mutableStateListOf<Rating?>().apply { repeat(session.size) { add(null) } } }
    val currentStates = remember(session) { mutableStateListOf<ScheduleState>().apply { addAll(baseStates) } }
    val countedNew = remember(session) { mutableStateListOf<Boolean>().apply { repeat(session.size) { add(false) } } }
    val countedReview = remember(session) { mutableStateListOf<Boolean>().apply { repeat(session.size) { add(false) } } }
    // Review-log row per Card encounter (D79): re-rating a Card updates the row instead of
    // adding a second review, so activity and accuracy reflect the final choice.
    val reviewLogIds = remember(session) { MutableList<Long?>(session.size) { null } }

    var revealedReset by remember(session) { mutableIntStateOf(0) }

    val card = session[index]
    val entry = card.entry
    val current = currentStates[index]
    val elapsedDays = remember(current) {
        current.lastReview?.let { ((Clock.System.now().toEpochMilliseconds() - it) / DAY_MS).toInt() } ?: 0
    }
    val previews = remember(current) { Fsrs.previewIntervals(current, elapsedDays) }

    val isQuiz = card.mode == StudyMode.GenderDrill
    var chosen by remember(index) { mutableStateOf<String?>(null) }
    val flagStore = rememberFlagStore()
    var flagTarget by remember { mutableStateOf<Entry?>(null) }

    // Word Details (D51): a stack of visited sheets. Opening a related word's sheet pushes;
    // × pops back to the previous sheet, and only the last × returns to the cards.
    val detailsStack = remember { mutableStateListOf<Entry>() }
    // Related-word peek modal, shown above the top details sheet.
    var peekEntry by remember { mutableStateOf<Entry?>(null) }

    // D53: progress reflects position; the counter shows the position like the video (1/5).
    val unrated = ratings.count { it == null }

    // ── Handsfree (D69/D80): started from the Play/Pause chip on the card ────────
    var handsfreeRunning by remember { mutableStateOf(false) }
    KeepScreenOn(handsfreeRunning)
    fun cancelHandsfree() {
        if (handsfreeRunning) {
            handsfreeRunning = false
            speech.stop()
        }
    }
    fun startHandsfree() {
        if (isQuiz) return
        if (applyDailyLimit) handsfreeFull = true
        handsfreeRunning = true
    }

    val justRated = remember { mutableStateOf(false) }
    val rotation = remember { Animatable(0f) }
    LaunchedEffect(index, revealed, revealedReset) {
        when {
            isQuiz -> rotation.snapTo(0f)
            revealed -> rotation.animateTo(180f, tween(durationMillis = 420))
            justRated.value -> {
                rotation.snapTo(0f)
                justRated.value = false
            }
            else -> rotation.animateTo(0f, tween(durationMillis = 420))
        }
    }

    // On the quiz a picked answer is rated immediately (right → Good, wrong → Again) but the
    // card stays put until "Next card" is pressed so the feedback can be read at leisure (D77).
    var finished by remember(session) { mutableStateOf(false) }
    val quizHoldingFeedback = isQuiz && chosen != null && ratings[index] != null && !finished
    if (unrated == 0 && !quizHoldingFeedback) {
        if (isQuiz) {
            QuizSummaryScreen(
                title = "Der Die Das",
                correct = ratings.count { it != null && it != Rating.Again },
                wrong = ratings.count { it == Rating.Again },
                onDone = onDone,
            )
        } else {
            SessionDone(sessionSize = session.size, onDone = onDone)
        }
        return
    }

    fun applyRating(rating: Rating, advance: Boolean) {
        cancelHandsfree()
        val base = baseStates[index]
        val baseElapsed = base.lastReview
            ?.let { ((Clock.System.now().toEpochMilliseconds() - it) / DAY_MS).toInt() } ?: 0
        val next = Fsrs.nextState(base, baseElapsed, rating)
        val nowMs = Clock.System.now().toEpochMilliseconds()
        val stored = next.copy(lastReview = nowMs, due = nowMs + next.scheduledDays * DAY_MS)

        currentStates[index] = stored
        ratings[index] = rating
        // Daily quotas (D14/D80) are for the vocabulary Study session only: quizzes,
        // Review Deck and handsfree must not eat into the new/review allowance.
        if (applyDailyLimit && base.reps == 0 && !countedNew[index] && repository != null) {
            countedNew[index] = true
            newToday = repository.newIntroduced(day) + 1
            repository.setNewIntroduced(day, newToday)
        }
        if (applyDailyLimit && base.reps > 0 && !countedReview[index] && repository != null) {
            countedReview[index] = true
            reviewsToday = repository.reviewsDone(day) + 1
            repository.setReviewsDone(day, reviewsToday)
        }
        repository?.let { repo ->
            repo.save(entry.id, card.mode.name, stored)
            val logId = reviewLogIds[index]
            if (logId == null) {
                reviewLogIds[index] = repo.recordReview(entry.id, card.mode.name, rating, nowMs)
            } else {
                repo.updateReviewRating(logId, rating)
            }
            when (rating) {
                Rating.Again -> repo.setFlagged(entry.id, card.mode.name, true)
                Rating.Good, Rating.Easy -> repo.setFlagged(entry.id, card.mode.name, false)
                Rating.Hard -> Unit
            }
        }
        justRated.value = true
        revealed = false
        revealedReset += 1
        if (advance) {
            // Advance to the next Card that is still unrated (if any).
            val nextUnrated = session.indices.firstOrNull { it > index && ratings[it] == null }
                ?: session.indices.firstOrNull { ratings[it] == null }
            if (nextUnrated != null) index = nextUnrated
        }
    }
    val submit: (Rating) -> Unit = { rating -> applyRating(rating, advance = true) }

    var dragX by remember { mutableFloatStateOf(0f) }
    val settle = remember { Animatable(0f) }
    var animating by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val slideDistance = with(LocalDensity.current) { 460.dp.toPx() }
    // Live offset: during a drag it is dragX, during the settle animation the animated value.
    val shownOffset = if (animating) settle.value else dragX
    // The answer side of the card: after the flip lands, or after the quiz is answered.
    val answerVisible = if (isQuiz) chosen != null else rotation.value > 90f

    /** Animate the current card out, move to [target], then slide the new card in.
     *  The incoming card always starts face-down: [revealed] is shared across the session,
     *  so without the reset a card swiped away while revealed would leave the next card
     *  revealed too. */
    fun slideTo(target: Int, directionSlide: Float) {
        cancelHandsfree()
        scope.launch {
            animating = true
            settle.snapTo(dragX)
            settle.animateTo(directionSlide * slideDistance, tween(durationMillis = 150))
            revealed = false
            rotation.snapTo(0f)
            index = target
            settle.snapTo(-directionSlide * slideDistance)
            settle.animateTo(0f, tween(durationMillis = 220))
            dragX = 0f
            animating = false
        }
    }

    // Quizzes (der/die/das) skip the rating pills (D77): the pick is rated at once — right →
    // Good, wrong → Again — but the card does NOT advance on its own; the user reads the
    // feedback and presses "Next card".
    LaunchedEffect(chosen, index) {
        if (isQuiz && chosen != null && ratings[index] == null) {
            applyRating(if (chosen == entry.article) Rating.Good else Rating.Again, advance = false)
        }
    }

    // Handsfree loop (D69): question ×2 → flip → answer ×2 → pause → next card.
    // Each repetition is its own utterance with a 1-second gap between the two
    // (a single "Haus. Haus." utterance leaves the pause to the TTS voice).
    LaunchedEffect(handsfreeRunning, index, direction, session) {
        if (!handsfreeRunning || isQuiz) return@LaunchedEffect
        suspend fun speakTwice(text: String, language: SpeechLanguage) {
            if (text.isBlank()) return
            repeat(2) { attempt ->
                suspendCancellableCoroutine { cont ->
                    speech.speak(text, language) { cont.resume(Unit) }
                    cont.invokeOnCancellation { speech.stop() }
                }
                if (attempt == 0) delay(1000) // voice-repetition gap
            }
        }
        delay(400)
        val front = frontText(entry, direction)
        val back = backText(entry, direction)
        debugLog("HF start card $index front='$front' back='$back'")
        speakTwice(front, if (direction == Direction.DeToEn) SpeechLanguage.German else SpeechLanguage.English)
        debugLog("HF front spoken")
        delay(500)
        revealed = true
        delay(700)
        speakTwice(back, if (direction == Direction.DeToEn) SpeechLanguage.English else SpeechLanguage.German)
        debugLog("HF back spoken")
        delay(1800)
        if (index < session.size - 1) {
            revealed = false
            revealedReset += 1
            index += 1
            debugLog("HF advanced to $index")
        } else {
            handsfreeRunning = false
            debugLog("HF session end")
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Session chrome (D68): "Today's session" + position bar + n/size counter, DE⇄EN toggle.
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Today's session",
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.alpha(0.75f),
            )
            Spacer(Modifier.weight(1f))
            if (!isQuiz) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.clickable {
                        cancelHandsfree()
                        direction = if (direction == Direction.DeToEn) Direction.EnToDe else Direction.DeToEn
                    },
                ) {
                    Text(
                        direction.label,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Text(
                "${index + 1}/${session.size}",
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.alpha(0.75f),
            )
        }
        LinearProgressIndicator(
            progress = { (index + 1).toFloat() / session.size },
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        )
        sessionSplit?.let { (due, new) ->
            Text(
                "$due due · $new new — daily limits: $newPerDay new · $maxReviewsPerDay reviews",
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.alpha(0.55f).padding(top = 2.dp),
                textAlign = TextAlign.Center,
            )
        }
        if (handsfreeFull) {
            Text(
                "Handsfree — all vocabulary, daily limits ignored",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 2.dp),
                textAlign = TextAlign.Center,
            )
        }

        Spacer(Modifier.weight(1f))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    // Translation lives in the OUTER layer on purpose: a card rotated 180° mirrors
                    // its X axis, which would otherwise reverse the drag direction after flipping.
                    translationX = shownOffset
                    alpha = 1f - (abs(shownOffset) / slideDistance).coerceIn(0f, 1f) * 0.35f
                }
                // Gestures live here too — NOT on the rotated card: a rotated node receives
                // mirrored X deltas, so a left-swipe read as a right-swipe once flipped.
                .pointerInput(session, isQuiz) {
                    detectHorizontalDragGestures(
                        onDragStart = { cancelHandsfree() },
                        onDragEnd = {
                            val travelled = dragX
                            animating = false
                            when {
                                travelled <= -SWIPE_PX && index < session.size - 1 ->
                                    slideTo(index + 1, directionSlide = -1f)
                                // Quizzes never navigate backwards (D80): no going back to re-answer.
                                !isQuiz && travelled >= SWIPE_PX && index > 0 ->
                                    slideTo(index - 1, directionSlide = 1f)
                                else -> scope.launch {
                                    animating = true
                                    settle.snapTo(travelled)
                                    settle.animateTo(0f, spring(stiffness = Spring.StiffnessMedium))
                                    dragX = 0f
                                    animating = false
                                }
                            }
                        },
                        onDragCancel = {
                            scope.launch {
                                animating = true
                                settle.snapTo(dragX)
                                settle.animateTo(0f, spring(stiffness = Spring.StiffnessMedium))
                                dragX = 0f
                                animating = false
                            }
                        },
                        onHorizontalDrag = { _, dragAmount -> dragX += dragAmount },
                    )
                }
                .pointerInput(isQuiz, revealed, handsfreeRunning) {
                    if (!isQuiz) {
                        detectTapGestures {
                            if (handsfreeRunning) {
                                cancelHandsfree()
                            } else {
                                revealed = !revealed
                            }
                        }
                    }
                },
        ) {
            Card(
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        // Rotation only — translation and gestures live on the outer layer.
                        rotationY = if (isQuiz) 0f else rotation.value
                        cameraDistance = 12f * density
                    },
            ) {
                Box(
                    Modifier.background(
                        Brush.linearGradient(
                            listOf(
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                MaterialTheme.colorScheme.surface,
                            ),
                        ),
                    ),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        when {
                            isQuiz -> GenderPrompt(entry)
                            rotation.value <= 90f -> {
                                val isGerman = direction == Direction.DeToEn
                                SideChip(isGerman)
                                Text(
                                    frontText(entry, direction),
                                    style = displayStyle(frontText(entry, direction)),
                                    textAlign = TextAlign.Center,
                                )
                                // Pronunciation belongs to the German word only (D77): English
                                // words/translations never get a German respelling underneath.
                                if (isGerman) entry.readablePronunciation()?.let {
                                    Text(
                                        "/$it/",
                                        style = MaterialTheme.typography.bodyMedium,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.alpha(0.65f),
                                    )
                                }
                            }
                            else -> {
                                Column(
                                    modifier = Modifier.graphicsLayer { rotationY = 180f },
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    val isGerman = direction == Direction.EnToDe
                                    SideChip(isGerman)
                                    Text(
                                        backText(entry, direction),
                                        style = MaterialTheme.typography.titleLarge,
                                        textAlign = TextAlign.Center,
                                    )
                                    // Only the German side gets the pronunciation (D77); in DE → EN
                                    // the back is the English translation and must stay uncluttered.
                                    if (isGerman) entry.readablePronunciation()?.let {
                                        Text(
                                            "/$it/",
                                            style = MaterialTheme.typography.bodyMedium,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.alpha(0.65f),
                                        )
                                    }
                                    Text(
                                        "${entry.partOfSpeech.label} · ${entry.partOfSpeech.labelDe}",
                                        style = MaterialTheme.typography.labelMedium,
                                        textAlign = TextAlign.Center,
                                        softWrap = true,
                                        modifier = Modifier.fillMaxWidth().alpha(0.6f),
                                    )
                                    // More lives on the card back (D77): details must not be
                                    // reachable before the learner has tried to recall the word.
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
                                        contentColor = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.clickable {
                                            cancelHandsfree()
                                            detailsStack.add(entry)
                                        },
                                    ) {
                                        Text(
                                            "··· More",
                                            style = MaterialTheme.typography.labelMedium,
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                        )
                                    }
                                }
                            }
                        }
                        // The hint lives inside the rotated layer: hide it once the card is
                        // flipped, otherwise it shows up as a mirrored ghost (D77).
                        if (rotation.value <= 90f) Text(
                            if (isQuiz) "Pick the article" else "Tap or press the card to reveal",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.alpha(0.45f),
                        )
                    }
                }
            }

            // 🔊 sits on the card's right edge, OUTSIDE the rotated layer so it never mirrors.
            // Front: reads what you see in its own language; back: reads the German word.
            // On the Der-Die-Das quiz it appears only AFTER answering: the front's display
            // form includes the article ("das Haus"), so speaking it would reveal the answer.
            val speakable = if (answerVisible) backText(entry, direction) else frontText(entry, direction)
            val speakLang = when {
                isQuiz -> SpeechLanguage.German
                answerVisible -> if (direction == Direction.DeToEn) SpeechLanguage.English else SpeechLanguage.German
                else -> if (direction == Direction.DeToEn) SpeechLanguage.German else SpeechLanguage.English
            }
            // 44dp tap target, 34dp visible circle (matching the flag button).
            if (!isQuiz || answerVisible) Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 4.dp, bottom = 4.dp)
                    .size(44.dp)
                    .clickable {
                        cancelHandsfree()
                        speech.speak(speakable, speakLang)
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

            // Top-right overlay: handsfree Play/Pause pill chip (vocab only) + flag button.
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 4.dp, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (!isQuiz) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.92f),
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.clickable {
                            if (handsfreeRunning) cancelHandsfree() else startHandsfree()
                        },
                    ) {
                        Text(
                            if (handsfreeRunning) "\u23F8 Pause" else "\u25B6 Play",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        )
                    }
                }
                // Flag a wrong meaning/grammar (D77): top-right of the card, outside the rotated
                // layer so it stays readable and tappable on both sides. 44dp tap target, 34dp
                // visible circle. Opens the report sheet.
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clickable {
                            cancelHandsfree()
                            flagTarget = entry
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
                                "\u2691",
                                style = MaterialTheme.typography.titleSmall,
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.weight(1f))

        when {
            isQuiz && chosen == null -> ArticleChoices(
                onChoose = {
                    cancelHandsfree()
                    chosen = it
                },
            )
            isQuiz -> {
                GenderFeedback(
                    entry = entry,
                    chosen = chosen!!,
                    onMore = {
                        cancelHandsfree()
                        detailsStack.add(entry)
                    },
                )
            }
            revealed -> RatingRow(previews = previews, selected = ratings[index], onRate = submit)
        }

        Spacer(Modifier.height(12.dp))
        // Action row (D68): Previous · Next card. More sits on the card back instead (D77).
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!isQuiz) {
                TextButton(
                    onClick = { if (index > 0) slideTo(index - 1, directionSlide = 1f) },
                ) { Text("Previous") }
            }
            Spacer(Modifier.weight(1f))
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.onSurface,
                contentColor = MaterialTheme.colorScheme.surface,
                modifier = Modifier.clickable {
                    if (index < session.size - 1) {
                        slideTo(index + 1, directionSlide = -1f)
                    } else if (unrated == 0) {
                        // Last card already rated (quiz holds here for feedback): finish.
                        finished = true
                    }
                },
            ) {
                Text(
                    "Next card \u2192",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                )
            }
        }
    }

    detailsStack.lastOrNull()?.let { shown ->
        WordDetailsSheet(
            entry = shown,
            // While a related-word peek is open, the sheet must not close underneath it.
            onClose = {
                if (peekEntry == null) {
                    if (detailsStack.size > 1) detailsStack.removeAt(detailsStack.lastIndex)
                    else detailsStack.clear()
                }
            },
            onOpenRelated = { word -> lookupEntry(word)?.let { peekEntry = it } },
        )
    }

    peekEntry?.let { related ->
        RelatedWordPeek(
            entry = related,
            onClose = { peekEntry = null },
            onMore = {
                peekEntry = null
                detailsStack.add(related)
            },
        )
    }

    // Report a card issue (D77): bottom sheet with a pre-filled, editable comment; on save it
    // appends to Documents/VocabFlash/vocabflash_flagged_cards.json for later sharing.
    flagTarget?.let { target ->
        val deckLabel = "${target.level.code} · ${card.mode.label}"
        ReportCardIssueSheet(
            word = target.displayForm,
            onDismiss = { flagTarget = null },
            onSave = { comment ->
                val report = FlaggedCard(
                    id = target.id,
                    deck = deckLabel,
                    word = target.displayForm,
                    meaning = target.translations.joinToString(", "),
                    grammarNotes = grammarSummary(target),
                    comment = comment,
                    flaggedAt = Clock.System.now().toString(),
                )
                scope.launch { flagStore.append(report) }
                flagTarget = null
            },
        )
    }
}

/** Compact one-line grammar summary stored with a flag report. */
private fun grammarSummary(entry: Entry): String = buildList {
    add("${entry.partOfSpeech.label} (${entry.partOfSpeech.labelDe})")
    entry.article?.let { add("article: $it") }
    entry.plural?.let { add("plural: $it") }
    entry.ipa?.let { add("IPA: /$it/") }
    if (entry.principalParts.isNotEmpty()) {
        add("forms: " + entry.principalParts.joinToString(" – "))
    }
    if (entry.translations.isNotEmpty()) {
        add("shown meaning: " + entry.translations.joinToString(", "))
    }
}.joinToString(" · ")

/**
 * "Report Card Issue" bottom sheet (D77): pre-filled comment the user can edit, Save Report
 * writes the entry to user-accessible storage, Cancel dismisses without saving.
 */
@Composable
private fun ReportCardIssueSheet(
    word: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var comment by remember { mutableStateOf(DEFAULT_FLAG_COMMENT) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(onClick = onDismiss),
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .clickable(enabled = false) {},
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Report Card Issue",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onDismiss) { Text("\u2715") }
                }
                Text(
                    word,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.alpha(0.65f),
                )
                Text("What is the issue?", style = MaterialTheme.typography.labelLarge)
                OutlinedTextField(
                    value = comment,
                    onValueChange = { comment = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                )
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    contentColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth().clickable {
                        onSave(comment.trim().ifEmpty { DEFAULT_FLAG_COMMENT })
                    },
                ) {
                    Text(
                        "Save Report",
                        style = MaterialTheme.typography.labelLarge,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
                    )
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) { Text("Cancel") }
            }
        }
    }
}

/** The small GERMAN/ENGLISH chip at the top of a card side (D68). */
@Composable
private fun SideChip(isGerman: Boolean) {
    Surface(
        shape = CircleShape,
        color = if (isGerman) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f),
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Text(
            (if (isGerman) "GERMAN" else "ENGLISH"),
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

/** What the card shows on its front side, given the session direction. */
private fun frontText(entry: Entry, direction: Direction): String = when (direction) {
    Direction.DeToEn -> entry.displayForm
    Direction.EnToDe -> entry.translations.firstOrNull() ?: entry.displayForm
}

/** What the card shows on its back side, given the session direction. */
private fun backText(entry: Entry, direction: Direction): String = when (direction) {
    Direction.DeToEn -> entry.translations.joinToString(", ").ifBlank { entry.displayForm }
    Direction.EnToDe -> entry.displayForm
}

/** The whole daily queue is finished. */
@Composable
private fun SessionDone(sessionSize: Int, onDone: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("Done for today", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        Text(
            "You finished all $sessionSize cards in today's queue.",
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.alpha(0.7f),
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onDone) { Text("Back to decks") }
    }
}

/** Final score of a quiz run (D80): correct/wrong counts and a dismiss button. */
@Composable
internal fun QuizSummaryScreen(title: String, correct: Int, wrong: Int, onDone: () -> Unit) {
    val total = correct + wrong
    val percent = if (total > 0) correct * 100 / total else 0
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("Quiz complete", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.6.sp), modifier = Modifier.alpha(0.55f))
        Spacer(Modifier.height(8.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(16.dp))
        Text("$percent%", style = MaterialTheme.typography.headlineLarge)
        Text("$correct correct \u00b7 $wrong wrong \u00b7 $total answered", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.alpha(0.75f))
        Spacer(Modifier.height(24.dp))
        Button(onClick = onDone) { Text("Done") }
    }
}

/** D55: shrink the display word as it gets longer instead of truncating it. */
@Composable
private fun displayStyle(word: String): TextStyle = when {
    word.length > 16 -> MaterialTheme.typography.headlineMedium.copy(letterSpacing = 0.sp)
    word.length > 12 -> MaterialTheme.typography.headlineLarge.copy(letterSpacing = 0.sp)
    else -> MaterialTheme.typography.headlineLarge.copy(letterSpacing = 2.5.sp)
}

/** The quiz prompt: the noun, its meaning, and a nudge to pick the article. */
@Composable
private fun GenderPrompt(entry: Entry) {
    Text(
        buildString {
            append(entry.level.code)
            append(" · ARTICLE DRILL")
        },
        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.6.sp),
        modifier = Modifier.alpha(0.55f),
        textAlign = TextAlign.Center,
    )
    Text(
        entry.lemma,
        style = displayStyle(entry.lemma),
        textAlign = TextAlign.Center,
    )
    if (entry.translations.isNotEmpty()) {
        Text(
            entry.translations.joinToString(", "),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.alpha(0.7f),
        )
    }
    Text("Which article?", style = MaterialTheme.typography.bodySmall, modifier = Modifier.alpha(0.55f))
}

/** der / die / das — the learner's answer. */
@Composable
private fun ArticleChoices(onChoose: (String) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ARTICLES.forEach { article ->
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f).clickable { onChoose(article) },
            ) {
                Text(
                    article,
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                )
            }
        }
    }
}

/** Right/wrong feedback; after answering, More opens Word Details for the revealed card. */
@Composable
private fun GenderFeedback(entry: Entry, chosen: String, onMore: () -> Unit) {
    val correct = entry.article
    val isRight = chosen == correct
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
            Text(
                if (isRight) "Correct!" else "Not quite",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                "$correct ${entry.lemma}",
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            entry.plural?.let { Text("plural: $it", style = MaterialTheme.typography.bodyMedium) }
            Spacer(Modifier.height(4.dp))
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.clickable(onClick = onMore),
            ) {
                Text(
                    "··· More",
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
    }
}

/**
 * Four colour-coded rating pills, each showing its predicted interval (D31).
 * [selected] marks the rating already chosen for this Card, so it can be changed (D52).
 */
@Composable
internal fun RatingRow(previews: Map<Rating, Int>, selected: Rating?, onRate: (Rating) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Rating.entries.forEach { rating ->
            val isSelected = rating == selected
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = ratingColor(rating).copy(alpha = if (isSelected) 0.75f else 0.30f),
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f).clickable { onRate(rating) },
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(rating.label, style = MaterialTheme.typography.labelLarge)
                    Text(
                        formatInterval(previews[rating] ?: 0),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.alpha(0.7f),
                    )
                }
            }
        }
    }
}

private fun formatInterval(days: Int): String = when {
    days <= 0 -> "now"
    days == 1 -> "1d"
    days < 30 -> "${days}d"
    days < 365 -> "${days / 30}mo"
    else -> "${days / 365}y"
}
