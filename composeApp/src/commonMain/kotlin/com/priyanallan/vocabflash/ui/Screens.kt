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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import com.priyanallan.vocabflash.db.ProgressRepository
import com.priyanallan.vocabflash.domain.Entry
import com.priyanallan.vocabflash.domain.DEFAULT_NEW_PER_DAY
import com.priyanallan.vocabflash.domain.DEFAULT_QUIZ_QUESTIONS
import com.priyanallan.vocabflash.domain.DEFAULT_REVIEWS_PER_DAY
import com.priyanallan.vocabflash.domain.Level
import com.priyanallan.vocabflash.domain.SETTING_QUIZ_LIMIT_GENDER
import com.priyanallan.vocabflash.domain.SETTING_QUIZ_LIMIT_ADJECTIVE
import com.priyanallan.vocabflash.domain.SETTING_QUIZ_LIMIT_NOUN_CASE
import com.priyanallan.vocabflash.domain.SETTING_QUIZ_LIMIT_PREPOSITION
import com.priyanallan.vocabflash.domain.QueueInfo
import com.priyanallan.vocabflash.domain.StudyCard
import com.priyanallan.vocabflash.domain.SupportedLevels
import com.priyanallan.vocabflash.domain.buildStudyQueue
import com.priyanallan.vocabflash.domain.deckProgress
import com.priyanallan.vocabflash.domain.difficulty
import com.priyanallan.vocabflash.domain.genderDrillCount
import com.priyanallan.vocabflash.domain.localDayKey
import com.priyanallan.vocabflash.domain.studyCards
import com.priyanallan.vocabflash.theme.Ink
import com.priyanallan.vocabflash.theme.SageDeep
import com.priyanallan.vocabflash.theme.SageSurface
import com.priyanallan.vocabflash.theme.Lavender
import com.priyanallan.vocabflash.theme.Coral
import com.priyanallan.vocabflash.theme.SkillLesen
import com.priyanallan.vocabflash.theme.difficultyColor
import kotlin.math.roundToInt

/** An editorial two-tone headline: bold grotesk line + serif italic accent (D68). */
@Composable
internal fun EditorialHeadline(first: String, accent: String) {
    Text(
        buildString { append(first).append('\n') },
        style = MaterialTheme.typography.headlineLarge.copy(
            fontWeight = FontWeight.Black,
            letterSpacing = 0.sp,
            lineHeight = 40.sp,
        ),
    )
    Text(
        accent,
        style = MaterialTheme.typography.headlineLarge.copy(
            fontFamily = FontFamily.Serif,
            fontStyle = FontStyle.Italic,
            fontWeight = FontWeight.SemiBold,
            color = SageDeep,
            letterSpacing = 0.sp,
            lineHeight = 40.sp,
        ),
    )
}

/** One numbered library card: icon chip, title, subtitle, count + arrow (D68).
 *  Each deck carries its own pastel surface so the cards read apart at a glance. */
@Composable
internal fun LibraryCard(
    color: Color = SageSurface,
    number: String,
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String,
    count: String,
    badge: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = color,
        contentColor = Ink,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.75f)),
                    contentAlignment = Alignment.Center,
                ) { icon() }
                Spacer(Modifier.weight(1f))
                Text(number, style = MaterialTheme.typography.labelMedium, modifier = Modifier.alpha(0.5f))
            }
            Spacer(Modifier.height(22.dp))
            Text(
                title,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.alpha(0.75f).padding(top = 2.dp),
            )
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(count, style = MaterialTheme.typography.labelMedium, modifier = Modifier.alpha(0.7f))
                badge?.let {
                    Spacer(Modifier.width(10.dp))
                    it()
                }
                Spacer(Modifier.weight(1f))
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.75f),
                    contentColor = Ink,
                ) {
                    Text(
                        "\u2192",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}

/** Home screen: the video's library — Vocabulary, Grammar and Quizzes (D68). */
@OptIn(ExperimentalTime::class)
@Composable
fun LibraryScreen(
    entries: List<Entry>,
    maxLevel: Level,
    repository: ProgressRepository?,
    grammarCount: Int,
    onStart: () -> Unit,
    onOpenGrammar: () -> Unit,
    onOpenQuizzes: () -> Unit,
) {
    val cards = remember(repository, entries) { repository?.allCards().orEmpty() }
    val now = remember { Clock.System.now().toEpochMilliseconds() }
    val day = remember(now) { localDayKey(now) }
    val newPerDay = remember(repository) { repository?.newPerDay() ?: DEFAULT_NEW_PER_DAY }
    val reviewsPerDay = remember(repository) { repository?.maxReviewsPerDay() ?: DEFAULT_REVIEWS_PER_DAY }
    val introducedToday = remember(repository, day) { repository?.newIntroduced(day) ?: 0 }
    val reviewsToday = remember(repository, day) { repository?.reviewsDone(day) ?: 0 }

    val deckCards = remember(entries) { studyCards(entries) }
    val queue = remember(deckCards, cards, now, newPerDay, introducedToday, reviewsPerDay, reviewsToday) {
        buildStudyQueue(
            cards = deckCards,
            infoOf = { card ->
                cards.firstOrNull { it.entryId == card.entry.id && it.mode == card.mode }
                    ?.let { QueueInfo(it.reps, it.due) } ?: QueueInfo.New
            },
            now = now,
            newPerDay = newPerDay,
            newIntroducedToday = introducedToday,
            maxReviewsPerDay = reviewsPerDay,
            reviewsDoneToday = reviewsToday,
        )
    }
    val progress = remember(entries, cards) { deckProgress(entries, cards) }
    val difficulty = progress.difficulty()

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            "KEEP YOUR GERMAN MOVING",
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 2.sp),
            modifier = Modifier.alpha(0.55f),
        )
        EditorialHeadline(first = "A little German.", accent = "Every day.")
        Text(
            "Choose your path and build lasting confidence, one focused session at a time.",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.alpha(0.75f),
        )

        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Your library", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.weight(1f))
            Text(
                "$maxLevel · Ready when you are",
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.alpha(0.55f),
            )
        }

        LibraryCard(
            color = SageSurface,
            number = "01",
            icon = { Text(maxLevel.code, style = MaterialTheme.typography.titleSmall, color = Ink) },
            title = "Vocabulary",
            subtitle = "Vocabulary for everyday confidence",
            count = "${queue.all.size} cards ready · ${queue.due.size} due · ${queue.new.size} new",
            badge = {
                Surface(
                    shape = CircleShape,
                    color = difficultyColor(difficulty).copy(alpha = 0.30f),
                    contentColor = Ink,
                ) {
                    Text(
                        difficulty.label,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                    )
                }
            },
            onClick = onStart,
        )
        LibraryCard(
            color = Lavender,
            number = "02",
            icon = { Text("\u00A7", style = MaterialTheme.typography.titleMedium, color = Ink) },
            title = "Grammar",
            subtitle = "Clear rules, patterns, and examples",
            count = "$grammarCount cheat sheets",
            onClick = onOpenGrammar,
        )
        LibraryCard(
            color = Coral,
            number = "03",
            icon = { Text("?", style = MaterialTheme.typography.titleMedium, color = Ink) },
            title = "Quizzes",
            subtitle = "Der Die Das and declension drills",
            count = "Article + declension quizzes",
            onClick = onOpenQuizzes,
        )

        Text(
            "Deutsche. Blick für Blick. — study streaks live in My Progress.",
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.alpha(0.55f).padding(top = 4.dp),
        )
    }
}

/** Settings (D45/D39/D80): level slider, daily quotas, quiz limits, theme. */
@Composable
fun SettingsScreen(
    repository: ProgressRepository?,
    maxLevel: Level,
    onMaxLevelChange: (Level) -> Unit,
    darkTheme: Boolean,
    onToggleTheme: () -> Unit,
    quizMax: Map<String, Int> = emptyMap(),
) {
    var newPerDay by remember { mutableStateOf(repository?.newPerDay() ?: DEFAULT_NEW_PER_DAY) }
    var reviewsPerDay by remember { mutableStateOf(repository?.maxReviewsPerDay() ?: DEFAULT_REVIEWS_PER_DAY) }
    val quizRows = listOf(
        SETTING_QUIZ_LIMIT_GENDER to "Der Die Das",
        SETTING_QUIZ_LIMIT_ADJECTIVE to "Adjective endings",
        SETTING_QUIZ_LIMIT_NOUN_CASE to "Nouns in cases",
        SETTING_QUIZ_LIMIT_PREPOSITION to "Prepositions",
    )
    var quizLimits by remember(repository) {
        mutableStateOf(quizRows.associate { (key, _) ->
            key to (repository?.quizLimit(key) ?: DEFAULT_QUIZ_QUESTIONS)
        })
    }
    val sliderIndex = SupportedLevels.indexOf(maxLevel).coerceAtLeast(0).toFloat()

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium)

        Text("Level", style = MaterialTheme.typography.titleMedium)
        Text(
            "Everything up to and including ${maxLevel.code} is included " +
                "(${SupportedLevels.take(sliderIndex.toInt() + 1).joinToString(" + ") { it.code }})",
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.alpha(0.7f),
        )
        Slider(
            value = sliderIndex,
            onValueChange = { value ->
                val index = value.roundToInt().coerceIn(0, SupportedLevels.lastIndex)
                onMaxLevelChange(SupportedLevels[index])
            },
            valueRange = 0f..SupportedLevels.lastIndex.toFloat(),
            steps = (SupportedLevels.size - 2).coerceAtLeast(0),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            SupportedLevels.forEach { level ->
                val reached = level.ordinal <= maxLevel.ordinal
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(14.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(
                                if (reached) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                            ),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        level.code,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.alpha(if (level == maxLevel) 1f else 0.6f),
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Text("Daily limits", style = MaterialTheme.typography.titleMedium)
        Text(
            "Like Anki: how many new cards to introduce and how many review cards to show each day.",
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.alpha(0.65f),
        )
        StepperRow(
            label = "New cards per day",
            value = newPerDay,
            min = 0,
            max = 500,
            step = 5,
            onValueChange = {
                newPerDay = it
                repository?.setNewPerDay(it)
            },
        )
        StepperRow(
            label = "Max reviews per day",
            value = reviewsPerDay,
            min = 0,
            max = 1000,
            step = 5,
            onValueChange = {
                reviewsPerDay = it
                repository?.setMaxReviewsPerDay(it)
            },
        )

        Spacer(Modifier.height(8.dp))
        Text("Quiz questions per session", style = MaterialTheme.typography.titleMedium)
        Text(
            "How many questions each quiz run asks (default ${DEFAULT_QUIZ_QUESTIONS}). " +
                "A value above the available questions is warned and capped per session.",
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.alpha(0.65f),
        )
        quizRows.forEach { (key, label) ->
            val value = quizLimits[key] ?: DEFAULT_QUIZ_QUESTIONS
            StepperRow(
                label = label,
                value = value,
                min = 1,
                max = 99999,
                step = 5,
                onValueChange = {
                    quizLimits = quizLimits + (key to it)
                    repository?.setQuizLimit(key, it)
                },
            )
            val available = quizMax[key] ?: 0
            if (available > 0 && value > available) {
                Text(
                    "Only $available questions available — the session will be capped at $available.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(bottom = 4.dp),
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        ToggleRow(
            label = "Dark theme",
            checked = darkTheme,
            onCheckedChange = { onToggleTheme() },
        )
    }
}

/** A labelled numeric setting with −/+ steppers, clamped to [min]..[max]. */
@Composable
private fun StepperRow(
    label: String,
    value: Int,
    min: Int,
    max: Int,
    step: Int,
    onValueChange: (Int) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        TextButton(
            onClick = { onValueChange((value - step).coerceAtLeast(min)) },
            enabled = value > min,
        ) { Text("\u2212") }
        Text("$value", style = MaterialTheme.typography.titleMedium)
        TextButton(
            onClick = { onValueChange((value + step).coerceAtMost(max)) },
            enabled = value < max,
        ) { Text("+") }
    }
}

/**
 * Setting row with a label and a trailing Switch. The label takes the remaining width (weight)
 * so a long, wrapped label can never squeeze the Switch off the right edge; both rows share the
 * same spacing and alignment.
 */
@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

/** Attribution (ADR-0002 / ADR-0005): the sources and licences this app is built on. */
@Composable
fun AttributionsScreen() {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Attribution", style = MaterialTheme.typography.headlineMedium)

        Attribution(
            title = "german-cefr-wordlist & FrequencyWords",
            detail = "The level-tagged headwords (A1–B1) come from ph98/german-cefr-wordlist, " +
                "which maps the FrequencyWords German list into approximate CEFR bands. " +
                "Levels are frequency-estimated, not official CEFR. MIT licence.",
            links = listOf("github.com/ph98/german-cefr-wordlist", "github.com/hermitdave/FrequencyWords"),
        )
        Attribution(
            title = "Kaikki.org / Wiktextract",
            detail = "Article/gender, plural, verb forms, IPA and example sentences come from the " +
                "open German dictionary extract. Licensed CC BY-SA 4.0 — attribution required, " +
                "share-alike.",
            links = listOf("kaikki.org/dictionary/German/"),
        )
        Attribution(
            title = "Wiktionary",
            detail = "Upstream source of the Kaikki extract. Text available under CC BY-SA 4.0 " +
                "(and GFDL).",
            links = listOf("de.wiktionary.org"),
        )
        Attribution(
            title = "Tatoeba",
            detail = "Example sentences (up to 5 per word) and the accusative/dative usage " +
                "examples come from Tatoeba sentence pairs. Licensed CC BY 2.0 FR — attribution required.",
            links = listOf("tatoeba.org"),
        )
        Attribution(
            title = "OdeNet — Open German WordNet",
            detail = "Related words come from OdeNet's synonym groups. " +
                "Licensed CC BY-SA 4.0 — attribution and share-alike.",
            links = listOf("github.com/hdaSprachtechnologie/odenet"),
        )
        Attribution(
            title = "Universal Dependencies — German GSD",
            detail = "Fallback accusative/dative usage examples. Licensed CC BY-SA 4.0 — " +
                "attribution and share-alike.",
            links = listOf("universaldependencies.org/treebanks/de_gsd"),
        )
        Attribution(
            title = "Deklination deck",
            detail = "Adjective-ending, noun-case and preposition drills. Card format and the " +
                "weak/mixed/strong ending rule tables follow the free card layout of the " +
                "german-exercises project (format and rule facts only — no code). All B1 " +
                "sentences are original curated content written in-house; inflected forms " +
                "were validated at build time against Kaikki/Wiktextract declension tables " +
                "(CC BY-SA 3.0).",
            links = listOf(
                "github.com/arturians/german-exercises",
                "kaikki.org/dictionary/German",
            ),
        )
        Attribution(
            title = "Grammar references",
            detail = "Grammar concepts are written originally; topic coverage and factual checks " +
                "used Wikibooks German and Wikipedia's German declension articles (CC BY-SA). " +
                "See grammar.json for per-concept source references.",
            links = listOf("en.wikibooks.org/wiki/German", "en.wikipedia.org/wiki/German_declension"),
        )
        Attribution(
            title = "Poppins",
            detail = "The app's typeface. Licensed under the SIL Open Font License 1.1.",
            links = listOf("fonts.google.com/specimen/Poppins"),
        )
        Attribution(
            title = "Open-source libraries",
            detail = "Kotlin, Compose Multiplatform (JetBrains), SQLDelight (Cash App), " +
                "kotlinx-datetime, kotlinx-serialization — Apache License 2.0.",
            links = emptyList(),
        )
    }
}

@Composable
private fun Attribution(title: String, detail: String, links: List<String>) {
    Card(
        shape = MaterialTheme.shapes.large,
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(detail, style = MaterialTheme.typography.bodySmall, modifier = Modifier.alpha(0.8f))
            links.forEach { link ->
                Text(
                    link,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

/** Review Deck (D36): Cards the learner rated "Again", kept for focused re-practice. */
@Composable
fun ReviewDeckScreen(
    repository: ProgressRepository?,
    entries: List<Entry>,
    onStudy: (List<StudyCard>) -> Unit,
) {
    val byId = remember(entries) { entries.associateBy { it.id } }
    val reviewCards = remember(repository, entries) {
        repository?.flaggedCards().orEmpty().mapNotNull { progress ->
            byId[progress.entryId]?.let { entry -> StudyCard(entry, progress.mode) }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Review", style = MaterialTheme.typography.headlineMedium)
        Text(
            if (reviewCards.isEmpty()) "Nothing to review"
            else "${reviewCards.size} card${if (reviewCards.size == 1) "" else "s"} to review",
            style = MaterialTheme.typography.bodyMedium,
        )
        if (reviewCards.isEmpty()) {
            Text(
                "Cards you rate \"Again\" during study will collect here.",
                style = MaterialTheme.typography.bodyLarge,
            )
        } else {
            Button(onClick = { onStudy(reviewCards) }, modifier = Modifier.fillMaxWidth()) {
                Text("Study Review Deck")
            }
            reviewCards.forEach { card ->
                Text(
                    "${card.entry.displayForm} — ${card.entry.translations.firstOrNull().orEmpty()} " +
                        "(${card.mode.label})",
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
    }
}

/** Quizzes home (D67/D80/D84): Der Die Das and Deklination, as the video's library cards. */
@Composable
fun QuizzesScreen(
    entries: List<Entry>,
    repository: ProgressRepository?,
    onOpenDerDieDas: () -> Unit,
    onOpenDeklination: () -> Unit,
) {
    val nounCount = remember(entries) { genderDrillCount(entries) }
    val genderLimit = remember(repository) {
        repository?.quizLimit(SETTING_QUIZ_LIMIT_GENDER) ?: DEFAULT_QUIZ_QUESTIONS
    }
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        LibraryCard(
            color = SkillLesen,
            number = "01",
            icon = { Text("der", style = MaterialTheme.typography.titleSmall, color = Ink) },
            title = "Der Die Das",
            subtitle = "Every noun, one article. Pick the right one.",
            count = "$nounCount nouns · ${genderLimit.coerceAtMost(nounCount)} per quiz",
            onClick = onOpenDerDieDas,
        )
        LibraryCard(
            color = Coral,
            number = "02",
            icon = { Text("§", style = MaterialTheme.typography.titleSmall, color = Ink) },
            title = "Deklination",
            subtitle = "Adjective endings, cases, prepositions",
            count = "3 drills · weak, mixed, strong",
            onClick = onOpenDeklination,
        )
    }
}
