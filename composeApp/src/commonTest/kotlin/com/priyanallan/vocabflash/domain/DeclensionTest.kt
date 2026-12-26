package com.priyanallan.vocabflash.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Locks the Deklination rule tables (D76) cell by cell — every one of the
 * 3 declensions × 4 cases × 4 genders = 48 adjective endings, transcribed from the
 * arturians/german-exercises data.ts table (format/rule tables, non-copyrightable).
 */
class DeclensionTest {

    private fun assertCell(type: DeclensionType, case: DeclCase, gender: DeclGender, expected: String) {
        assertEquals(
            expected,
            AdjectiveEndings.ending(type, case, gender),
            "$type · $case · $gender",
        )
    }

    // ── Weak (der-word) ─────────────────────────────────────────────────────────

    @Test
    fun weakNominativ() {
        assertCell(DeclensionType.Weak, DeclCase.Nominativ, DeclGender.Maskulin, "-e")
        assertCell(DeclensionType.Weak, DeclCase.Nominativ, DeclGender.Feminin, "-e")
        assertCell(DeclensionType.Weak, DeclCase.Nominativ, DeclGender.Neutrum, "-e")
        assertCell(DeclensionType.Weak, DeclCase.Nominativ, DeclGender.Plural, "-en")
    }

    @Test
    fun weakAkkusativ() {
        assertCell(DeclensionType.Weak, DeclCase.Akkusativ, DeclGender.Maskulin, "-en")
        assertCell(DeclensionType.Weak, DeclCase.Akkusativ, DeclGender.Feminin, "-e")
        assertCell(DeclensionType.Weak, DeclCase.Akkusativ, DeclGender.Neutrum, "-e")
        assertCell(DeclensionType.Weak, DeclCase.Akkusativ, DeclGender.Plural, "-en")
    }

    @Test
    fun weakDativ() {
        assertCell(DeclensionType.Weak, DeclCase.Dativ, DeclGender.Maskulin, "-en")
        assertCell(DeclensionType.Weak, DeclCase.Dativ, DeclGender.Feminin, "-en")
        assertCell(DeclensionType.Weak, DeclCase.Dativ, DeclGender.Neutrum, "-en")
        assertCell(DeclensionType.Weak, DeclCase.Dativ, DeclGender.Plural, "-en")
    }

    @Test
    fun weakGenitiv() {
        assertCell(DeclensionType.Weak, DeclCase.Genitiv, DeclGender.Maskulin, "-en")
        assertCell(DeclensionType.Weak, DeclCase.Genitiv, DeclGender.Feminin, "-en")
        assertCell(DeclensionType.Weak, DeclCase.Genitiv, DeclGender.Neutrum, "-en")
        assertCell(DeclensionType.Weak, DeclCase.Genitiv, DeclGender.Plural, "-en")
    }

    // ── Mixed (ein-word) ────────────────────────────────────────────────────────

    @Test
    fun mixedNominativ() {
        assertCell(DeclensionType.Mixed, DeclCase.Nominativ, DeclGender.Maskulin, "-er")
        assertCell(DeclensionType.Mixed, DeclCase.Nominativ, DeclGender.Feminin, "-e")
        assertCell(DeclensionType.Mixed, DeclCase.Nominativ, DeclGender.Neutrum, "-es")
        assertCell(DeclensionType.Mixed, DeclCase.Nominativ, DeclGender.Plural, "-en")
    }

    @Test
    fun mixedAkkusativ() {
        assertCell(DeclensionType.Mixed, DeclCase.Akkusativ, DeclGender.Maskulin, "-en")
        assertCell(DeclensionType.Mixed, DeclCase.Akkusativ, DeclGender.Feminin, "-e")
        assertCell(DeclensionType.Mixed, DeclCase.Akkusativ, DeclGender.Neutrum, "-es")
        assertCell(DeclensionType.Mixed, DeclCase.Akkusativ, DeclGender.Plural, "-en")
    }

    @Test
    fun mixedDativ() {
        assertCell(DeclensionType.Mixed, DeclCase.Dativ, DeclGender.Maskulin, "-en")
        assertCell(DeclensionType.Mixed, DeclCase.Dativ, DeclGender.Feminin, "-en")
        assertCell(DeclensionType.Mixed, DeclCase.Dativ, DeclGender.Neutrum, "-en")
        assertCell(DeclensionType.Mixed, DeclCase.Dativ, DeclGender.Plural, "-en")
    }

    @Test
    fun mixedGenitiv() {
        assertCell(DeclensionType.Mixed, DeclCase.Genitiv, DeclGender.Maskulin, "-en")
        assertCell(DeclensionType.Mixed, DeclCase.Genitiv, DeclGender.Feminin, "-en")
        assertCell(DeclensionType.Mixed, DeclCase.Genitiv, DeclGender.Neutrum, "-en")
        assertCell(DeclensionType.Mixed, DeclCase.Genitiv, DeclGender.Plural, "-en")
    }

    // ── Strong (no article) ─────────────────────────────────────────────────────

    @Test
    fun strongNominativ() {
        assertCell(DeclensionType.Strong, DeclCase.Nominativ, DeclGender.Maskulin, "-er")
        assertCell(DeclensionType.Strong, DeclCase.Nominativ, DeclGender.Feminin, "-e")
        assertCell(DeclensionType.Strong, DeclCase.Nominativ, DeclGender.Neutrum, "-es")
        assertCell(DeclensionType.Strong, DeclCase.Nominativ, DeclGender.Plural, "-e")
    }

    @Test
    fun strongAkkusativ() {
        assertCell(DeclensionType.Strong, DeclCase.Akkusativ, DeclGender.Maskulin, "-en")
        assertCell(DeclensionType.Strong, DeclCase.Akkusativ, DeclGender.Feminin, "-e")
        assertCell(DeclensionType.Strong, DeclCase.Akkusativ, DeclGender.Neutrum, "-es")
        assertCell(DeclensionType.Strong, DeclCase.Akkusativ, DeclGender.Plural, "-e")
    }

    @Test
    fun strongDativ() {
        assertCell(DeclensionType.Strong, DeclCase.Dativ, DeclGender.Maskulin, "-em")
        assertCell(DeclensionType.Strong, DeclCase.Dativ, DeclGender.Feminin, "-er")
        assertCell(DeclensionType.Strong, DeclCase.Dativ, DeclGender.Neutrum, "-em")
        assertCell(DeclensionType.Strong, DeclCase.Dativ, DeclGender.Plural, "-en")
    }

    @Test
    fun strongGenitiv() {
        assertCell(DeclensionType.Strong, DeclCase.Genitiv, DeclGender.Maskulin, "-en")
        assertCell(DeclensionType.Strong, DeclCase.Genitiv, DeclGender.Feminin, "-er")
        assertCell(DeclensionType.Strong, DeclCase.Genitiv, DeclGender.Neutrum, "-en")
        assertCell(DeclensionType.Strong, DeclCase.Genitiv, DeclGender.Plural, "-er")
    }

    // ── Grid sanity: the table is total and the classic samples hold ────────────

    @Test
    fun tableIsTotal() {
        for (type in DeclensionType.entries) {
            for (case in DeclCase.entries) {
                for (gender in DeclGender.entries) {
                    val ending = AdjectiveEndings.ending(type, case, gender)
                    assertTrue(ending.startsWith("-") && ending.length >= 2, "$type/$case/$gender -> $ending")
                }
            }
        }
    }

    /** The six sample sentences shipped by the reference repo must still be right. */
    @Test
    fun referenceSamples() {
        assertEquals("-e", AdjectiveEndings.ending(DeclensionType.Weak, DeclCase.Nominativ, DeclGender.Maskulin)) // Der klein__ Hund
        assertEquals("-en", AdjectiveEndings.ending(DeclensionType.Weak, DeclCase.Akkusativ, DeclGender.Maskulin)) // den alt__ Mann
        assertEquals("-er", AdjectiveEndings.ending(DeclensionType.Mixed, DeclCase.Nominativ, DeclGender.Maskulin)) // Ein freundlich__ Mann
        assertEquals("-es", AdjectiveEndings.ending(DeclensionType.Strong, DeclCase.Akkusativ, DeclGender.Neutrum)) // frisch__ Brot
        assertEquals("-en", AdjectiveEndings.ending(DeclensionType.Strong, DeclCase.Dativ, DeclGender.Plural)) // Mit gut__ Freunden
        assertEquals("-en", AdjectiveEndings.ending(DeclensionType.Mixed, DeclCase.Dativ, DeclGender.Feminin)) // einer freundlich__ Frau
    }

    // ── Exercise helpers ────────────────────────────────────────────────────────

    @Test
    fun completedSentenceFillsTheGap() {
        val ex = DeclensionExercise(
            id = "t1",
            subDeck = DeklinationSubDeck.AdjectiveEndings,
            sentence = "Ich sehe den alt__ Mann am Bahnhof.",
            answer = "-en",
            declension = DeclensionType.Weak,
            declCase = DeclCase.Akkusativ,
            gender = DeclGender.Maskulin,
        )
        assertEquals("Ich sehe den alten Mann am Bahnhof.", ex.completedSentence)
        val parts = assertNotNull(ex.splitAtGap())
        assertEquals("Ich sehe den alt", parts.first)
        assertEquals(" Mann am Bahnhof.", parts.second)
    }

    @Test
    fun enumIdsRoundTrip() {
        assertEquals(DeclensionType.Weak, DeclensionType.fromId("weak"))
        assertEquals(DeclensionType.Strong, DeclensionType.fromId("strong"))
        assertEquals(null, DeclensionType.fromId("other"))
        assertEquals(DeclGender.Feminin, DeclGender.fromId("feminine"))
        assertEquals(DeclCase.Genitiv, DeclCase.fromId("genitive"))
        assertEquals(DeklinationSubDeck.NounCases, DeklinationSubDeck.fromId("noun-cases"))
    }
}
