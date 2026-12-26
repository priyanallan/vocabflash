package com.priyanallan.vocabflash.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.priyanallan.vocabflash.db.ProgressRepository
import com.priyanallan.vocabflash.domain.DayLoad
import com.priyanallan.vocabflash.domain.Entry
import com.priyanallan.vocabflash.domain.LevelCoverage
import com.priyanallan.vocabflash.domain.ModeBreakdown
import com.priyanallan.vocabflash.domain.ProgressStats
import com.priyanallan.vocabflash.domain.buildProgressStats
import com.priyanallan.vocabflash.domain.shortLabel
import com.priyanallan.vocabflash.theme.Coral
import com.priyanallan.vocabflash.theme.Lavender
import com.priyanallan.vocabflash.theme.SageSurface
import com.priyanallan.vocabflash.theme.SkillHoeren
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.datetime.TimeZone
import kotlin.math.roundToInt
import kotlin.time.Clock

private val LearningBlue = Color(0xFF6FA8C7)
private val RelearningCoral = Color(0xFFE9856B)

/**
 * My Progress dashboard (D17 + Phase 1 of the stats redesign): coverage ring, level bars,
 * key metric tiles, FSRS state donut, next-7-days workload chart and per-deck breakdown.
 */
@Composable
fun ProgressScreen(repository: ProgressRepository?, entries: List<Entry>) {
    val stats by produceState<ProgressStats?>(initialValue = null, repository, entries) {
        value = withContext(Dispatchers.Default) {
            buildProgressStats(
                entries = entries,
                cards = repository?.allCards().orEmpty(),
                now = Clock.System.now().toEpochMilliseconds(),
                timeZone = TimeZone.currentSystemDefault(),
                reviews = repository?.reviews().orEmpty(),
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("My Progress", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Your German, at a glance",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.alpha(0.65f),
        )

        val current = stats
        if (current == null) {
            Box(
                modifier = Modifier.fillMaxWidth().height(160.dp),
                contentAlignment = Alignment.Center,
            ) { CircularProgressIndicator() }
        } else {
            Dashboard(current)
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun Dashboard(stats: ProgressStats) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.luminance() < 0.5f

    // Hero: coverage ring + word count.
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = if (dark) scheme.surfaceVariant else SageSurface,
        contentColor = scheme.onSurface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CoverageRing(
                fraction = stats.coverageFraction,
                accent = scheme.primary,
                track = scheme.onSurface.copy(alpha = 0.14f),
            )
            Spacer(Modifier.width(18.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "VOCABULARY COVERAGE",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.6.sp),
                    color = scheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "${stats.wordsSeen.grouped()} of ${stats.totalWords.grouped()}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    if (stats.wordsSeen == 0) "Finish a session to start tracking"
                    else "words seen across your levels",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.alpha(0.7f),
                )
            }
        }
    }

    // Streak + accuracy, from the review log (D79).
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        val dayWord = if (stats.currentStreak == 1) "day" else "days"
        MetricTile(
            label = "STREAK",
            value = stats.currentStreak.toString(),
            caption = when {
                stats.currentStreak == 0 -> "review today to start"
                stats.reviewsToday > 0 -> "$dayWord in a row · ${stats.reviewsToday} today"
                else -> "$dayWord in a row"
            },
            background = if (dark) scheme.surfaceVariant else SageSurface,
            modifier = Modifier.weight(1f),
        )
        MetricTile(
            label = "ACCURACY",
            value = if (stats.reviewsTotal == 0) "—" else percentLabel(stats.accuracyFraction),
            caption = if (stats.reviewsTotal == 0) "no reviews yet"
            else "${stats.reviewsTotal.grouped()} reviews",
            background = if (dark) scheme.surfaceVariant else Lavender,
            modifier = Modifier.weight(1f),
        )
    }

    // Level coverage bars.
    DashboardCard {
        SectionHeader("BY LEVEL", "How much of each level you've met")
        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            stats.levelCoverage.forEach { coverage ->
                LevelCoverageRow(
                    coverage = coverage,
                    barColor = when (coverage.level.ordinal) {
                        0 -> MaterialTheme.colorScheme.primary
                        1 -> LearningBlue
                        else -> Lavender
                    },
                    track = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.16f),
                )
            }
        }
    }

    // 2x2 metric tiles.
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        MetricTile(
            label = "CARDS SEEN",
            value = stats.cardsSeen.grouped(),
            caption = "across all decks",
            background = if (dark) scheme.surfaceVariant else Lavender,
            modifier = Modifier.weight(1f),
        )
        MetricTile(
            label = "DUE TODAY",
            value = stats.dueToday.grouped(),
            caption = "ready to review",
            background = if (dark) scheme.surfaceVariant else Coral,
            modifier = Modifier.weight(1f),
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        MetricTile(
            label = "REVIEW DECK",
            value = stats.flagged.grouped(),
            caption = "flagged cards",
            background = if (dark) scheme.surfaceVariant else SkillHoeren,
            modifier = Modifier.weight(1f),
        )
        MetricTile(
            label = "MASTERED",
            value = stats.mastered.grouped(),
            caption = "21+ day memory",
            background = if (dark) scheme.surfaceVariant else SageSurface,
            modifier = Modifier.weight(1f),
        )
    }

    // 14-day review activity.
    DashboardCard {
        SectionHeader("LAST 14 DAYS", "Reviews per day — keep the streak alive")
        Spacer(Modifier.height(14.dp))
        if (stats.reviewsTotal == 0) {
            EmptyHint("Finish a session and your reviews will appear here.")
        } else {
            ActivityChart(stats.activity, accent = scheme.primary)
            Spacer(Modifier.height(10.dp))
            Text(
                "Longest streak: ${stats.longestStreak} ${if (stats.longestStreak == 1) "day" else "days"}" +
                    " · ${stats.reviewsTotal.grouped()} reviews logged",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.alpha(0.65f),
            )
        }
    }

    // Quiz scores, from the review log (D80).
    DashboardCard {
        SectionHeader("QUIZ SCORES", "Correct and wrong answers per quiz deck")
        Spacer(Modifier.height(12.dp))
        if (stats.quizScores.isEmpty()) {
            EmptyHint("Finish a quiz to see your correct and wrong answers here.")
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                stats.quizScores.forEach { score -> QuizScoreRow(score) }
            }
        }
    }

    // FSRS memory states.
    DashboardCard {
        SectionHeader("STUDY STATE", "Your FSRS memory mix")
        Spacer(Modifier.height(14.dp))
        if (stats.stateTotal == 0) {
            EmptyHint("Study a few cards to see your memory states.")
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StateDonut(
                    learning = stats.learning,
                    review = stats.review,
                    relearning = stats.relearning,
                    reviewColor = scheme.primary,
                    track = scheme.onSurfaceVariant.copy(alpha = 0.16f),
                )
                Spacer(Modifier.width(20.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    LegendRow(scheme.primary, "Review", stats.review)
                    LegendRow(LearningBlue, "Learning", stats.learning)
                    LegendRow(RelearningCoral, "Relearning", stats.relearning)
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "Mastered: ${stats.mastered.grouped()} cards with a stable 21+ day memory",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.alpha(0.65f),
            )
        }
    }

    // Upcoming workload.
    DashboardCard {
        SectionHeader("COMING UP", "Cards due over the next 7 days")
        Spacer(Modifier.height(14.dp))
        UpcomingChart(stats.upcoming, accent = scheme.primary)
    }

    // Per-deck breakdown.
    if (stats.modes.isNotEmpty()) {
        DashboardCard {
            SectionHeader("BY DECK", "Where your reviews live")
            Spacer(Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                stats.modes.forEach { mode -> ModeRow(mode) }
            }
        }
    }
}

@Composable
private fun DashboardCard(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.14f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp)) { content() }
    }
}

@Composable
private fun SectionHeader(title: String, subtitle: String) {
    Text(
        title,
        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.6.sp),
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
    )
    Spacer(Modifier.height(2.dp))
    Text(
        subtitle,
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.alpha(0.65f),
    )
}

@Composable
private fun CoverageRing(
    fraction: Float,
    accent: Color,
    track: Color,
    size: Dp = 112.dp,
) {
    Box(modifier = Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val strokeWidth = 11.dp.toPx()
            val inset = strokeWidth / 2f
            val arcSize = Size(this.size.width - strokeWidth, this.size.height - strokeWidth)
            val topLeft = Offset(inset, inset)
            drawArc(
                color = track,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
            )
            if (fraction > 0f) {
                drawArc(
                    color = accent,
                    startAngle = -90f,
                    sweepAngle = 360f * fraction.coerceIn(0f, 1f),
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                percentLabel(fraction),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(
                "seen",
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.alpha(0.6f),
            )
        }
    }
}

@Composable
private fun LevelCoverageRow(coverage: LevelCoverage, barColor: Color, track: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            coverage.level.code,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.width(32.dp),
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(track),
        ) {
            if (coverage.seen > 0) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(coverage.fraction.coerceAtLeast(0.03f))
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(barColor),
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Text(
            "${coverage.seen.grouped()} / ${coverage.total.grouped()}",
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.alpha(0.7f),
        )
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    caption: String,
    background: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = background,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = modifier,
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                label,
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.alpha(0.7f),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                value,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                caption,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.alpha(0.65f),
            )
        }
    }
}

@Composable
private fun StateDonut(
    learning: Int,
    review: Int,
    relearning: Int,
    reviewColor: Color,
    track: Color,
) {
    val total = learning + review + relearning
    Box(modifier = Modifier.size(124.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val strokeWidth = 14.dp.toPx()
            val inset = strokeWidth / 2f
            val arcSize = Size(this.size.width - strokeWidth, this.size.height - strokeWidth)
            val topLeft = Offset(inset, inset)
            drawArc(
                color = track,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth),
            )
            if (total > 0) {
                var start = -90f
                val gap = 2f
                val segments = listOf(
                    review to reviewColor,
                    learning to LearningBlue,
                    relearning to RelearningCoral,
                )
                for ((count, color) in segments) {
                    if (count <= 0) continue
                    val sweep = 360f * count / total
                    drawArc(
                        color = color,
                        startAngle = start + gap / 2f,
                        sweepAngle = (sweep - gap).coerceAtLeast(1f),
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
                    )
                    start += sweep
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                total.grouped(),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(
                "cards",
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.alpha(0.6f),
            )
        }
    }
}

@Composable
private fun LegendRow(color: Color, label: String, count: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        Text(
            count.grouped(),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/** 14 slim vertical bars, oldest on the left, today highlighted on the right (D79). */
@Composable
private fun ActivityChart(days: List<DayLoad>, accent: Color) {
    val max = days.maxOfOrNull { it.count } ?: 0
    val barMaxHeight = 78.dp
    Row(
        modifier = Modifier.fillMaxWidth().height(124.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        days.forEach { day ->
            Column(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom,
            ) {
                if (day.count > 0) {
                    Text(
                        day.count.toString(),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        modifier = Modifier.alpha(0.7f),
                    )
                    Spacer(Modifier.height(3.dp))
                }
                val barHeight = when {
                    max == 0 || day.count == 0 -> 3.dp
                    else -> (barMaxHeight * (day.count.toFloat() / max)).coerceAtLeast(7.dp)
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.72f)
                        .height(barHeight)
                        .clip(RoundedCornerShape(4.dp))
                        .background(
                            if (day.isToday) accent
                            else accent.copy(alpha = if (day.count > 0) 0.45f else 0.14f),
                        ),
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    day.label,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = if (day.isToday) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (day.isToday) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
        }
    }
}

@Composable
private fun UpcomingChart(days: List<DayLoad>, accent: Color) {
    val max = days.maxOfOrNull { it.count } ?: 0
    val barMaxHeight = 84.dp
    Row(
        modifier = Modifier.fillMaxWidth().height(132.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        days.forEach { day ->
            Column(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom,
            ) {
                if (day.count > 0) {
                    Text(
                        day.count.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.alpha(0.7f),
                    )
                    Spacer(Modifier.height(4.dp))
                }
                val barHeight = when {
                    max == 0 || day.count == 0 -> 4.dp
                    else -> (barMaxHeight * (day.count.toFloat() / max)).coerceAtLeast(8.dp)
                }
                Box(
                    modifier = Modifier
                        .width(22.dp)
                        .height(barHeight)
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            if (day.isToday) accent
                            else accent.copy(alpha = if (day.count > 0) 0.4f else 0.12f),
                        ),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    day.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (day.isToday) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = if (day.isToday) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
        }
    }
}

@Composable
private fun QuizScoreRow(score: com.priyanallan.vocabflash.domain.QuizScore) {
    val scheme = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                score.mode.shortLabel(),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            Text(
                percentLabel(score.accuracyFraction),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = scheme.primary,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${score.correct} correct · ${score.wrong} wrong · ${score.total} answered",
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.alpha(0.65f),
            )
        }
    }
}

@Composable
private fun ModeRow(mode: ModeBreakdown) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            mode.mode.shortLabel(),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        if (mode.due > 0) {
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
            ) {
                Text(
                    "${mode.due} due",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
            Spacer(Modifier.width(8.dp))
        }
        Text(
            mode.seen.grouped(),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            " seen",
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.alpha(0.6f),
        )
    }
}

@Composable
private fun EmptyHint(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.alpha(0.6f),
    )
}

private fun percentLabel(fraction: Float): String {
    val pct = fraction.coerceIn(0f, 1f) * 100f
    // Show one decimal below 10% so early progress (e.g. 0.3%) doesn't read as 0%.
    if (pct > 0f && pct < 10f) {
        val tenths = (pct * 10f).roundToInt()
        return "${tenths / 10}.${tenths % 10}%"
    }
    return "${pct.roundToInt()}%"
}

private fun Int.grouped(): String {
    val s = toString()
    if (s.length <= 3) return s
    return buildString {
        for ((index, ch) in s.withIndex()) {
            if (index > 0 && (s.length - index) % 3 == 0) append(',')
            append(ch)
        }
    }
}
