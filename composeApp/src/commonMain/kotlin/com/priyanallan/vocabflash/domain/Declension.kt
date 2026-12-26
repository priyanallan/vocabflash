package com.priyanallan.vocabflash.domain

/**
 * Deklination drills (D76) — adjective endings, noun cases and prepositions.
 *
 * The rule tables below are a Kotlin transcription of the declension grid used by
 * github.com/arturians/german-exercises (weak/mixed/strong × Kasus × Genus). Rule tables of
 * German grammar are facts, not copyrightable expression — the FORMAT was adopted from that
 * project; no code was copied. Every cell is locked by [DeclensionTest].
 *
 * An exercise sentence marks the gap with `__` (e.g. `Ich sehe den alt__ Mann.`).
 */

/** The three adjective-declension families. */
enum class DeclensionType(val id: String, val label: String, val hint: String) {
    Weak("weak", "Definite article", "der-word"),
    Mixed("mixed", "Indefinite / kein / possessive", "ein-word"),
    Strong("strong", "No article", "bare noun");

    companion object {
        fun fromId(id: String): DeclensionType? =
            entries.firstOrNull { it.id == id }
    }
}

/** Grammatical gender + the plural column of the declension table. */
enum class DeclGender(val id: String, val label: String) {
    Maskulin("masculine", "Maskulin"),
    Feminin("feminine", "Feminin"),
    Neutrum("neuter", "Neutrum"),
    Plural("plural", "Plural");

    companion object {
        fun fromId(id: String): DeclGender? = entries.firstOrNull { it.id == id }
    }
}

/** The four cases, matching the der/die/das panels' [GrammaticalCase] values. */
enum class DeclCase(val id: String, val label: String) {
    Nominativ("nominative", "Nominativ"),
    Akkusativ("accusative", "Akkusativ"),
    Dativ("dative", "Dativ"),
    Genitiv("genitive", "Genitiv");

    companion object {
        fun fromId(id: String): DeclCase? = entries.firstOrNull { it.id == id }
    }
}

/**
 * The adjective-ending rule table — 3 declensions × 4 cases × 4 genders = 48 cells,
 * all covered exhaustively by [ending] and unit-tested cell by cell.
 */
object AdjectiveEndings {
    fun ending(type: DeclensionType, case: DeclCase, gender: DeclGender): String = when (type) {
        DeclensionType.Weak -> when (case) {
            DeclCase.Nominativ -> when (gender) {
                DeclGender.Maskulin -> "-e"
                DeclGender.Feminin -> "-e"
                DeclGender.Neutrum -> "-e"
                DeclGender.Plural -> "-en"
            }
            DeclCase.Akkusativ -> when (gender) {
                DeclGender.Maskulin -> "-en"
                DeclGender.Feminin -> "-e"
                DeclGender.Neutrum -> "-e"
                DeclGender.Plural -> "-en"
            }
            DeclCase.Dativ -> when (gender) {
                DeclGender.Maskulin -> "-en"
                DeclGender.Feminin -> "-en"
                DeclGender.Neutrum -> "-en"
                DeclGender.Plural -> "-en"
            }
            DeclCase.Genitiv -> when (gender) {
                DeclGender.Maskulin -> "-en"
                DeclGender.Feminin -> "-en"
                DeclGender.Neutrum -> "-en"
                DeclGender.Plural -> "-en"
            }
        }
        DeclensionType.Mixed -> when (case) {
            DeclCase.Nominativ -> when (gender) {
                DeclGender.Maskulin -> "-er"
                DeclGender.Feminin -> "-e"
                DeclGender.Neutrum -> "-es"
                DeclGender.Plural -> "-en"
            }
            DeclCase.Akkusativ -> when (gender) {
                DeclGender.Maskulin -> "-en"
                DeclGender.Feminin -> "-e"
                DeclGender.Neutrum -> "-es"
                DeclGender.Plural -> "-en"
            }
            DeclCase.Dativ -> when (gender) {
                DeclGender.Maskulin -> "-en"
                DeclGender.Feminin -> "-en"
                DeclGender.Neutrum -> "-en"
                DeclGender.Plural -> "-en"
            }
            DeclCase.Genitiv -> when (gender) {
                DeclGender.Maskulin -> "-en"
                DeclGender.Feminin -> "-en"
                DeclGender.Neutrum -> "-en"
                DeclGender.Plural -> "-en"
            }
        }
        DeclensionType.Strong -> when (case) {
            DeclCase.Nominativ -> when (gender) {
                DeclGender.Maskulin -> "-er"
                DeclGender.Feminin -> "-e"
                DeclGender.Neutrum -> "-es"
                DeclGender.Plural -> "-e"
            }
            DeclCase.Akkusativ -> when (gender) {
                DeclGender.Maskulin -> "-en"
                DeclGender.Feminin -> "-e"
                DeclGender.Neutrum -> "-es"
                DeclGender.Plural -> "-e"
            }
            DeclCase.Dativ -> when (gender) {
                DeclGender.Maskulin -> "-em"
                DeclGender.Feminin -> "-er"
                DeclGender.Neutrum -> "-em"
                DeclGender.Plural -> "-en"
            }
            DeclCase.Genitiv -> when (gender) {
                DeclGender.Maskulin -> "-en"
                DeclGender.Feminin -> "-er"
                DeclGender.Neutrum -> "-en"
                DeclGender.Plural -> "-er"
            }
        }
    }
}

/** Which Deklination sub-deck an exercise belongs to. */
enum class DeklinationSubDeck(val id: String, val label: String) {
    AdjectiveEndings("adjective-endings", "Adjektivendungen"),
    NounCases("noun-cases", "Nouns in Cases"),
    Prepositions("prepositions", "Prepositions");

    /** Setting key holding this sub-deck's quiz session question limit (D80). */
    fun quizLimitKey(): String = when (this) {
        AdjectiveEndings -> SETTING_QUIZ_LIMIT_ADJECTIVE
        NounCases -> SETTING_QUIZ_LIMIT_NOUN_CASE
        Prepositions -> SETTING_QUIZ_LIMIT_PREPOSITION
    }

    companion object {
        fun fromId(id: String): DeklinationSubDeck? = entries.firstOrNull { it.id == id }
    }
}

/**
 * One deklination exercise. The three kinds share the shape: a sentence with a `__` gap,
 * the correct gap answer, and the grammar labels shown as feedback.
 *
 * - Adjektivendungen: gap is the adjective ending (`alt__`), [answer] is `-en`.
 * - Nouns in Cases: gap is the whole noun phrase (`___`), [answer] e.g. `den Mann`.
 * - Prepositions: gap is the article (`mit ___ Zug`), [answer] e.g. `dem`.
 */
data class DeclensionExercise(
    val id: String,
    val subDeck: DeklinationSubDeck,
    val sentence: String,
    val answer: String,
    val declension: DeclensionType? = null,
    val declCase: DeclCase? = null,
    val gender: DeclGender? = null,
    val noun: String? = null,
    val preposition: String? = null,
    val gloss: String? = null,
    val source: String? = null,
    /** Curated answer options (D81); empty means use the sub-deck's default options. */
    val choices: List<String> = emptyList(),
) {
    /**
     * The sentence with the gap filled in — what Handsfree speaks as the answer (D73).
     * Ending answers are written with a leading dash (`-en`); when the gap is attached to
     * an adjective stem (`alt__`) the dash is dropped (`alten`, never `alt-en`).
     */
    val completedSentence: String
        get() {
            val idx = sentence.indexOf(GAP)
            if (idx < 0) return sentence
            val attached = idx > 0 && !sentence[idx - 1].isWhitespace()
            val fill = if (attached) answer.removePrefix("-") else answer
            return sentence.substring(0, idx) + fill + sentence.substring(idx + GAP.length)
        }

    companion object {
        /** The gap marker used by every exercise sentence. */
        const val GAP = "__"
    }
}

/** Splits an adjective-ending sentence around its `__` gap, or null when malformed. */
fun DeclensionExercise.splitAtGap(): Pair<String, String>? {
    val idx = sentence.indexOf(DeclensionExercise.GAP)
    if (idx < 0) return null
    return sentence.substring(0, idx) to sentence.substring(idx + DeclensionExercise.GAP.length)
}

/**
 * Session Cards for one Deklination sub-deck — the FSRS/scheduling counterpart of [StudyCard].
 * Scheduling is keyed on [DeclensionExercise.id] + sub-deck, stored through the same
 * ProgressRepository the vocab Cards use.
 */
data class DeclCard(val exercise: DeclensionExercise)
