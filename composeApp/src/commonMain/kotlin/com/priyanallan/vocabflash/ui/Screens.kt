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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import com.priyanallan.vocabflash.domain.Level
import com.priyanallan.vocabflash.domain.QueueInfo
import com.priyanallan.vocabflash.domain.StudyCard
import com.priyanallan.vocabflash.domain.SupportedLevels
import com.priyanallan.vocabflash.domain.buildStudyQueue
import com.priyanallan.vocabflash.domain.computeDeckProgress
import com.priyanallan.vocabflash.domain.deckProgress
import com.priyanallan.vocabflash.domain.difficulty
import com.priyanallan.vocabflash.domain.genderDrillCount
import com.priyanallan.vocabflash.domain.localDayKey
import com.priyanallan.vocabflash.domain.studyCards
import com.priyanallan.vocabflash.theme.Ink
import com.priyanallan.vocabflash.theme.SageDeep
import com.priyanallan.vocabflash.theme.SageSurface
import com.priyanallan.vocabflash.theme.SkillHoeren
import com.priyanallan.vocabflash.theme.SkillLesen
import com.priyanallan.vocabflash.theme.SkillSchreiben
import com.priyanallan.vocabflash.theme.SkillSprechen
import com.priyanallan.vocabflash.theme.difficultyColor
import kotlin.math.roundToInt

/** An editorial two-tone headline: bold grotesk line + serif italic accent (D68). */
@Composable
private fun EditorialHeadline(first: String, accent: String) {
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
 *  Each deck carries its own pastel from the skill palette (D73): vocab sage, grammar
 *  yellow, quizzes blue — the same colours the video assigns across the app. */
@Composable
private fun LibraryCard(
    number: String,
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String,
    count: String,
    badge: (@Composable () -> Unit)? = null,
    color: Color = SageSurface,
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

/** Home screen: the video's library — Vocab, Grammar and Quizzes (D68). */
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
    val introducedToday = remember(repository, day) { repository?.newIntroduced(day) ?: 0 }

    val deckCards = remember(entries) { studyCards(entries) }
    val queue = remember(deckCards, cards, now, newPerDay, introducedToday) {
        buildStudyQueue(
            cards = deckCards,
            infoOf = { card ->
                cards.firstOrNull { it.entryId == card.entry.id && it.mode == card.mode }
                    ?.let { QueueInfo(it.reps, it.due) } ?: QueueInfo.New
            },
            now = now,
            newPerDay = newPerDay,
            newIntroducedToday = introducedToday,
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
            number = "01",
            icon = { Text(maxLevel.code, style = MaterialTheme.typography.titleSmall, color = Ink) },
            title = maxLevel.code,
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
            number = "02",
            icon = { Text("\u00A7", style = MaterialTheme.typography.titleMedium, color = Ink) },
            title = "Grammar",
            subtitle = "Clear rules, patterns, and examples",
            count = "$grammarCount cheat sheets",
            color = SkillLesen,
            onClick = onOpenGrammar,
        )
        LibraryCard(
            number = "03",
            icon = { Text("?", style = MaterialTheme.typography.titleMedium, color = Ink) },
            title = "Quizzes",
            subtitle = "Train all four language skills",
            count = "Der Die Das + Mock Tests (4 skills)",
            color = SkillHoeren,
            onClick = onOpenQuizzes,
        )

        Text(
            "Deutsche. Blick für Blick. — study streaks live in My Progress.",
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.alpha(0.55f).padding(top = 4.dp),
        )
    }
}
/** My Progress (D17): words seen · correct · needing repetition. */
@Composable
fun ProgressScreen(repository: ProgressRepository?, entries: List<Entry>) {
    val total = entries.size
    val seen = repository?.seenCount() ?: 0L
    val needing = repository?.flaggedCount() ?: 0L
    Column(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("My Progress", style = MaterialTheme.typography.headlineMedium)
        StatRow("Words in dataset", "$total")
        StatRow("Cards seen", "$seen")
        StatRow("Needing repetition", "$needing")    }
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.headlineSmall)
    }
}

/** Settings (D45/D39): cumulative level slider, daily new-Card allowance, theme. */
@Composable
fun SettingsScreen(
    repository: ProgressRepository?,
    maxLevel: Level,
    onMaxLevelChange: (Level) -> Unit,
    darkTheme: Boolean,
    onToggleTheme: () -> Unit,
    handsfree: Boolean,
    onHandsfreeChange: (Boolean) -> Unit,
) {
    var newPerDay by remember { mutableStateOf(repository?.newPerDay() ?: DEFAULT_NEW_PER_DAY) }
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
        Text("New cards per day", style = MaterialTheme.typography.titleMedium)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Introduced each day", style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.weight(1f))
            TextButton(
                onClick = {
                    newPerDay = (newPerDay - 5).coerceAtLeast(5)
                    repository?.setNewPerDay(newPerDay)
                },
            ) { Text("\u2212") }
            Text("$newPerDay", style = MaterialTheme.typography.titleMedium)
            TextButton(
                onClick = {
                    newPerDay = (newPerDay + 5).coerceAtMost(100)
                    repository?.setNewPerDay(newPerDay)
                },
            ) { Text("+") }
        }

        Spacer(Modifier.height(8.dp))
        Text("Handsfree", style = MaterialTheme.typography.titleMedium)
        Text(
            "Vocab sessions run unattended: the question is read twice, the card flips, " +
                "the answer is read twice, then the next card. Any tap takes back control. (D69)",
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.alpha(0.65f),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Read cards aloud and advance automatically", style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.weight(1f))
            Switch(checked = handsfree, onCheckedChange = onHandsfreeChange)
        }

        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Dark theme", style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.weight(1f))
            Switch(checked = darkTheme, onCheckedChange = { onToggleTheme() })
        }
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

/** Quizzes home (D67): Der Die Das and Mock Tests, as the video's library cards. */
@Composable
fun QuizzesScreen(
    entries: List<Entry>,
    onOpenDerDieDas: () -> Unit,
    onOpenMockTests: () -> Unit,
) {
    val nounCount = remember(entries) { genderDrillCount(entries) }
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            "KEEP SHARP",
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 2.sp),
            modifier = Modifier.alpha(0.55f),
        )
        EditorialHeadline(first = "Train the rules.", accent = "Beat the exam.")
        Text(
            "Two decks: the article drill, and the four exam skills.",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.alpha(0.75f),
        )
        Spacer(Modifier.height(4.dp))
        Text("Your quizzes", style = MaterialTheme.typography.titleMedium)
        LibraryCard(
            number = "01",
            icon = { Text("der", style = MaterialTheme.typography.titleSmall, color = Ink) },
            title = "Der Die Das",
            subtitle = "Every noun, one article. Pick the right one.",
            count = "$nounCount nouns to drill",
            onClick = onOpenDerDieDas,
        )
        LibraryCard(
            number = "02",
            icon = { Text("B1", style = MaterialTheme.typography.titleSmall, color = Ink) },
            title = "Mock Tests",
            subtitle = "Telc & Goethe practice papers",
            count = "4 skills · Sprechen, Schreiben, Hören, Lesen",
            color = SkillSchreiben,
            onClick = onOpenMockTests,
        )
    }
}

/** The four exam papers (D67), in the exam's own order: Sprechen, Schreiben, Hören, Lesen. */
private data class ExamSkill(
    val eyebrow: String,
    val title: String,
    val subtitle: String,
    val difficulty: String,
    val color: Color,
)

private val EXAM_SKILLS = listOf(
    ExamSkill("SPRECHEN", "Sprechen", "Build confident answers", "Hard", SkillSprechen),
    ExamSkill("SCHREIBEN", "Schreiben", "Connect clear sentences", "Hard", SkillSchreiben),
    ExamSkill("HÖREN", "Hören", "Recognise what you hear", "Medium", SkillHoeren),
    ExamSkill("LESEN", "Lesen", "Read for detail", "Medium", SkillLesen),
)

/**
 * Mock Tests (D67): one skill card per exam paper, styled like the video's "Choose a skill"
 * screen. Card content arrives with the owner's Goethe mock-test PDFs / open exam data (D70);
 * until then the cards show an honest empty state.
 */
@Composable
fun MockTestsScreen(
    entries: List<Entry>,
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            "B1 SKILLS",
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 2.sp),
            modifier = Modifier.alpha(0.55f),
        )
        EditorialHeadline(first = "Choose a skill.", accent = "Test yourself.")
        Text(
            "Practice listening, speaking, writing, and reading in focused rounds.",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.alpha(0.75f),
        )
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Your skills", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.weight(1f))
            Text(
                "No tests loaded yet",
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.alpha(0.55f),
            )
        }
        EXAM_SKILLS.forEach { skill ->
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = skill.color,
                contentColor = Ink,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.fillMaxWidth().padding(18.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            skill.eyebrow,
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.5.sp),
                            modifier = Modifier.alpha(0.7f),
                        )
                        Spacer(Modifier.weight(1f))
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.7f),
                            contentColor = Ink,
                        ) {
                            Text(
                                "• ${skill.difficulty}",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    Text(
                        skill.title,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    )
                    Text(
                        skill.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.alpha(0.8f),
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "No cards yet — arrives with the mock-test data",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.alpha(0.7f),
                        )
                        Spacer(Modifier.weight(1f))
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.7f),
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
        Text(
            "Exam papers follow the Goethe/telc pattern: Sprechen, Schreiben, Hören, Lesen (D67).",
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.alpha(0.55f),
        )
    }
}
