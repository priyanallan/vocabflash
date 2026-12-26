package com.priyanallan.vocabflash.flags

import androidx.compose.runtime.Composable
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * One flagged flashcard (D81): the user reports a wrong meaning/grammar and the report is
 * appended to a single `vocabflash_flagged_cards.json` file in user-accessible storage, so it can
 * later be shared (e.g. with an AI) to fix the dataset.
 */
@Serializable
data class FlaggedCard(
    val id: String,        // dataset entry id, e.g. "b1-stipendium-noun"
    val deck: String,      // e.g. "B1 · German → English"
    val word: String,      // display form, e.g. "die Gewohnheit"
    val meaning: String,   // the meaning currently shown on the card
    val grammarNotes: String, // article / gender / plural / verb forms / IPA
    val comment: String,   // user's note, pre-filled with the default report text
    val flaggedAt: String, // ISO-8601 instant
)

/** Platform store for the shared flag file (Documents/VocabFlash/ on Android, app Documents on iOS). */
interface FlagStore {
    /** Appends [card] to `vocabflash_flagged_cards.json`; false on failure (silent by design). */
    suspend fun append(card: FlaggedCard): Boolean
}

private val flagJson = Json { ignoreUnknownKeys = true; prettyPrint = true }

/**
 * Read-modify-write merge: parse the existing array (tolerating corruption), append, re-encode.
 * Shared by the platform stores so the file is always one valid JSON array.
 */
fun mergeFlagReport(existingText: String?, card: FlaggedCard): String {
    val existing = existingText?.trim()?.takeIf { it.isNotEmpty() }
        ?.let { runCatching { flagJson.decodeFromString<List<FlaggedCard>>(it) }.getOrNull() }
        ?: emptyList()
    return flagJson.encodeToString(existing + card)
}

const val FLAG_FILE_NAME = "vocabflash_flagged_cards.json"
const val FLAG_SUBDIR = "VocabFlash"
const val DEFAULT_FLAG_COMMENT = "Word has wrong meaning or grammar"

/** Platform store accessor; the Android store targets Documents/VocabFlash/ via MediaStore. */
@Composable
expect fun rememberFlagStore(): FlagStore
