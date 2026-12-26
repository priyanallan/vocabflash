package com.priyanallan.vocabflash.domain

import com.priyanallan.vocabflash.data.SampleEntries

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PronunciationTest {

    @Test
    fun `long german words become readable respellings`() {
        assertEquals("fair-OOR-za-chen", Pronunciation.respell("/fɛɐ̯ˈʔuːɐ̯ˌzaxn̩/"))
        assertEquals("ent-SHUL-di-gung", Pronunciation.respell("/ɛntˈʃʊldiɡʊŋ/"))
        assertEquals("ga-SHVIN-dich-kyt", Pronunciation.respell("/ɡəˈʃvɪndɪçkaɪ̯t/"))
    }

    @Test
    fun `common short words`() {
        assertEquals("HOWS", Pronunciation.respell("[haʊ̯s]"))
        assertEquals("SHURN", Pronunciation.respell("/ˈʃøːn/"))
        assertEquals("SHTRAH-sa", Pronunciation.respell("/ˈʃtʁaːsə/"))
        assertEquals("MAIRT-chan", Pronunciation.respell("/ˈmɛːtçən/"))
        assertEquals("BOOCH", Pronunciation.respell("/buːx/"))
        assertEquals("ICH", Pronunciation.respell("/ɪç/"))
    }

    @Test
    fun `syllabic consonants split into syllables`() {
        assertEquals("E-sen", Pronunciation.respell("/ˈɛsn̩/"))
        assertEquals("LOW-fen", Pronunciation.respell("/ˈlaʊ̯fn̩/"))
        assertEquals("A-pfel-zaft", Pronunciation.respell("[ˈapfl̩zaft]"))
    }

    @Test
    fun `ascii fallback ipa and wrappers are normalized`() {
        assertEquals("haʊ̯s", Pronunciation.normalizeIpa(" [haʊ̯s] "))
        assertEquals("be-ka-RY", Pronunciation.respell("/bɛkəˈʁai/"))
        assertEquals("FOR-fart", Pronunciation.respell("/ˈfoːɐ̯faɐ̯t/"))
        assertNull(Pronunciation.respell("  "))
    }

    @Test
    fun `entry extension uses ipa`() {
        val entry = SampleEntries.first()
        assertEquals(Pronunciation.respell(entry.ipa!!), entry.readablePronunciation())
    }
}
