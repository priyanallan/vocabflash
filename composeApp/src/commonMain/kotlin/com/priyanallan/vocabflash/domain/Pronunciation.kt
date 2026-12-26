package com.priyanallan.vocabflash.domain

/**
 * Turns the raw IPA stored on entries (Kaikki/Wiktionary, e.g. `fɛɐ̯ˈʔuːɐ̯ˌzaxn̩`)
 * into a readable English-letter respelling (e.g. `fair-OOR-za-khen`) for the UI.
 *
 * The app shows this instead of IPA symbols so learners can read the pronunciation
 * on a flashcard. The conversion is deliberately lossy: syllables are hyphenated
 * and the primary-stressed syllable is upper-cased.
 */
object Pronunciation {

    /** Strips `/…/`, `[…]`, stray variant markers and surrounding whitespace. */
    fun normalizeIpa(raw: String): String? {
        var s = raw.trim()
        if (s.isEmpty()) return null
        // Some entries pack several variants into one string; keep the first.
        for (marker in listOf(" [", " /", " (")) {
            val idx = s.indexOf(marker)
            if (idx > 0) s = s.substring(0, idx)
        }
        s = s.trim().trim('/', '[', ']', ' ')
        return s.takeIf { it.isNotEmpty() }
    }

    /** Converts a raw/normalized IPA string to a readable respelling, or null if blank. */
    fun respell(raw: String): String? {
        val ipa = normalizeIpa(raw) ?: return null
        val words = ipa.split(' ').mapNotNull { respellWord(it) }.filter { it.isNotEmpty() }
        return words.joinToString(" ").takeIf { it.isNotBlank() }
    }

    private fun respellWord(word: String): String? {
        val phonemes = ArrayList<Phoneme>()
        val marks = ArrayList<Mark>()
        var i = 0
        while (i < word.length) {
            val ch = word[i]
            when (ch) {
                'ˈ' -> { marks.add(Mark(phonemes.size, 2)); i++ }
                'ˌ' -> { marks.add(Mark(phonemes.size, 1)); i++ }
                '.', '-', ',', ';', ':' -> { marks.add(Mark(phonemes.size, 0)); i++ }
                else -> {
                    val syllabic = SYLLABIC.firstOrNull { word.startsWith(it.first, i) }
                    if (syllabic != null) {
                        phonemes.add(Phoneme(syllabic.first, syllabic.second, nucleus = true))
                        i += syllabic.first.length
                        continue
                    }
                    val token = TOKENS.firstOrNull { word.startsWith(it.first, i) }
                    if (token != null) {
                        phonemes.add(Phoneme(token.first, token.second, isNucleus(token.first)))
                        i += token.first.length
                    } else {
                        // Ignore unknown marks/diacritics/parentheses rather than leaking them.
                        i++
                    }
                }
            }
        }
        if (phonemes.isEmpty()) return null

        val nuclei = phonemes.indices.filter { phonemes[it].nucleus }
        val boundaries = mutableSetOf(0)
        val stressAt = HashMap<Int, Int>()
        for (mark in marks) {
            if (mark.pos in 0..phonemes.size) boundaries.add(mark.pos)
            if (mark.stress > 0) stressAt[mark.pos] = maxOf(stressAt[mark.pos] ?: 0, mark.stress)
        }
        // Place syllable boundaries between adjacent vowels using German-ish onset rules.
        for (k in 0 until nuclei.size - 1) {
            val a = nuclei[k]
            val b = nuclei[k + 1]
            if (marks.any { it.pos in (a + 1)..b }) continue // explicit stress/dot boundary wins
            val consonants = (a + 1 until b).toList()
            when {
                consonants.isEmpty() -> boundaries.add(b)
                consonants.size == 1 -> boundaries.add(consonants[0])
                else -> {
                    val lastTwo = phonemes[consonants[consonants.size - 2]].raw +
                        phonemes[consonants.last()].raw
                    boundaries.add(
                        if (lastTwo in ONSETS) consonants[consonants.size - 2] else consonants.last(),
                    )
                }
            }
        }

        val starts = boundaries.filter { it in 0..phonemes.size }.sorted()
        val syllables = ArrayList<Pair<Int, String>>()
        for (idx in starts.indices) {
            val start = starts[idx]
            val end = if (idx + 1 < starts.size) starts[idx + 1] else phonemes.size
            if (start >= end) continue
            val text = buildString { for (j in start until end) append(phonemes[j].out) }
            if (text.isNotEmpty()) syllables.add((stressAt[start] ?: 0) to text)
        }
        if (syllables.isEmpty()) return null

        val hasPrimary = syllables.any { it.first == 2 }
        return syllables.mapIndexed { idx, (stress, text) ->
            if (stress == 2 || (!hasPrimary && idx == 0)) text.uppercase() else text
        }.joinToString("-")
    }

    private fun isNucleus(raw: String): Boolean {
        if (raw == "ɐ̯") return false
        return raw.any { it in VOWELS }
    }

    private data class Phoneme(val raw: String, val out: String, val nucleus: Boolean)

    private data class Mark(val pos: Int, val stress: Int)

    private const val VOWELS = "aeiouɛɪɔʊøœyʏəɐɑäãõ"

    /** Syllabic consonants: form their own syllable ("essen" → es-en). */
    private val SYLLABIC = listOf(
        "ŋ̩" to "eng",
        "n̩" to "en",
        "l̩" to "el",
        "m̩" to "em",
    )

    /** German onset clusters that stay together at the start of the next syllable. */
    private val ONSETS = setOf(
        "ʃt", "ʃp", "ʃv", "ʃm", "ʃn", "ʃl", "ʃʁ",
        "tʁ", "pʁ", "kʁ", "bʁ", "dʁ", "ɡʁ",
        "bl", "br", "dr", "fl", "fr", "gl", "gr", "kl", "kr", "pl", "pr", "tr",
        "ts", "tʃ", "kv", "kn", "sk", "sp", "st",
    )

    /** Longest-first IPA → readable respelling mappings. */
    private val TOKENS: List<Pair<String, String>> = listOf(
        // Affricates and diphthongs (check before their single-letter parts).
        "t͡s" to "ts", "t͜s" to "ts", "ʦ" to "ts",
        "t͡ʃ" to "ch", "t͜ʃ" to "ch", "ʧ" to "ch",
        "d͡ʒ" to "j", "d͜ʒ" to "j", "ʤ" to "j",
        "p͡f" to "pf", "p͜f" to "pf",
        "ɔʏ̯" to "oy", "ɔʏ" to "oy", "ɔɪ̯" to "oy", "ɔɪ" to "oy",
        "aɪ̯" to "y", "aɪ" to "y", "ei" to "y", "ai" to "y",
        "aʊ̯" to "ow", "aʊ" to "ow", "au" to "ow",
        "eu" to "oy", "äu" to "oy",
        // Vowel + vocalic-r combinations.
        "aːɐ̯" to "ar", "aːɐ" to "ar",
        "ɛːɐ̯" to "air", "ɛːɐ" to "air",
        "ɛɐ̯" to "air", "ɛɐ" to "air",
        "eːɐ̯" to "air", "eːɐ" to "air",
        "uːɐ̯" to "oor", "uːɐ" to "oor",
        "iːɐ̯" to "eer", "iːɐ" to "eer",
        "oːɐ̯" to "or", "oːɐ" to "or",
        "øːɐ̯" to "urer", "øːɐ" to "urer",
        "yːɐ̯" to "ewer", "yːɐ" to "ewer",
        // Long vowels.
        "aː" to "ah",
        "ɛː" to "air",
        "eː" to "ay",
        "iː" to "ee",
        "oː" to "oh",
        "uː" to "oo",
        "øː" to "ur",
        "yː" to "ew",
        // Short vowels, schwa and vocalic r.
        "ɪ" to "i",
        "ʏ" to "u",
        "ʊ" to "u",
        "ɔ" to "o",
        "œ" to "u",
        "ə" to "a",
        "ɐ̯" to "r",
        "ɐ" to "er",
        "ɛ" to "e",
        "ɑ" to "a",
        "ã" to "an",
        "õ" to "on",
        "ä" to "e",
        "e" to "e",
        "i" to "i",
        "o" to "oh",
        "u" to "oo",
        "y" to "ew",
        "ø" to "ur",
        "a" to "a",
        // Consonants.
        "ʃ" to "sh",
        "ʒ" to "zh",
        "ç" to "ch",
        "χ" to "ch",
        "x" to "ch",
        "ŋ" to "ng",
        "ɡ" to "g",
        "ʁ" to "r",
        "ʀ" to "r",
        "ɾ" to "r",
        "ɹ" to "r",
        "r" to "r",
        "θ" to "th",
        "ð" to "th",
        "j" to "y",
        "w" to "v",
        "v" to "v",
        "z" to "z",
        "s" to "s",
        "ts" to "ts",
        "pf" to "pf",
        "kv" to "kv",
        "ks" to "ks",
        "b" to "b",
        "d" to "d",
        "f" to "f",
        "h" to "h",
        "k" to "k",
        "l" to "l",
        "m" to "m",
        "n" to "n",
        "p" to "p",
        "t" to "t",
        "g" to "g",
        // Silent in the respelling (glottal stop).
        "ʔ" to "",
    ).sortedByDescending { it.first.length }
}

/** Readable pronunciation for a card's IPA, or null when the entry has none. */
fun Entry.readablePronunciation(): String? = ipa?.let { Pronunciation.respell(it) }
