package com.priyanallan.vocabflash.data

import com.priyanallan.vocabflash.domain.DeclCase
import com.priyanallan.vocabflash.domain.DeclensionExercise
import com.priyanallan.vocabflash.domain.DeclensionType
import com.priyanallan.vocabflash.domain.DeclCard
import com.priyanallan.vocabflash.domain.DeclGender
import com.priyanallan.vocabflash.domain.DeklinationSubDeck
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Wire format of the bundled `deklination.json` (D76/D81) — B1 curated declension exercises
 * generated at build time by `tools/extract/build_deklination.py`. Sentences are original
 * curated B1 content; inflected forms are validated against Kaikki declension tables
 * (CC BY-SA 4.0) in the bundled dataset.
 */
@Serializable
data class DeklinationFileDto(
    val schemaVersion: Int = 1,
    val contentVersion: String = "dev",
    val adjectiveEndings: List<DeclensionItemDto> = emptyList(),
    val nounCases: List<DeclensionItemDto> = emptyList(),
    val prepositions: List<DeclensionItemDto> = emptyList(),
)

@Serializable
data class DeclensionItemDto(
    val id: String,
    val sentence: String,
    val answer: String,
    val declension: String? = null,
    @SerialName("case") val declCase: String? = null,
    val gender: String? = null,
    val noun: String? = null,
    val preposition: String? = null,
    val gloss: String? = null,
    val source: String? = null,
    val choices: List<String> = emptyList(),
)

internal fun DeclensionItemDto.toDomain(subDeck: DeklinationSubDeck): DeclensionExercise? {
    if (sentence.isBlank() || answer.isBlank()) return null
    if (DeclensionExercise.GAP !in sentence) return null
    return DeclensionExercise(
        id = id,
        subDeck = subDeck,
        sentence = sentence.trim(),
        answer = answer.trim(),
        declension = declension?.let { DeclensionType.fromId(it) },
        declCase = declCase?.let { DeclCase.fromId(it) },
        gender = gender?.let { DeclGender.fromId(it) },
        noun = noun?.trim()?.ifBlank { null },
        preposition = preposition?.trim()?.ifBlank { null },
        gloss = gloss?.trim()?.ifBlank { null },
        source = source?.trim()?.ifBlank { null },
        choices = choices.map { it.trim() }.filter { it.isNotEmpty() },
    )
}

/** Sub-deck → items accessor used by the loader. */
fun DeklinationFileDto.itemsFor(subDeck: DeklinationSubDeck): List<DeclensionItemDto> = when (subDeck) {
    DeklinationSubDeck.AdjectiveEndings -> adjectiveEndings
    DeklinationSubDeck.NounCases -> nounCases
    DeklinationSubDeck.Prepositions -> prepositions
}

/** Session-ready cards for one sub-deck. */
fun DeklinationFileDto.cardsFor(subDeck: DeklinationSubDeck): List<DeclCard> =
    itemsFor(subDeck).mapNotNull { dto ->
        dto.toDomain(subDeck)?.let { DeclCard(it) }
    }
