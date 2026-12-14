package com.priyanallan.vocabflash.tts

import androidx.compose.runtime.Composable

/** Which voice reads an utterance — German study content vs. English translations (D69). */
enum class SpeechLanguage(val code: String) {
    German("de-DE"),
    English("en-US"),
}

/**
 * Platform speech (D42). Android uses `TextToSpeech`, iOS uses `AVSpeechSynthesizer`.
 * Shared UI depends only on this interface.
 *
 * [onDone] fires once the utterance has finished playing (or was dropped/failed), which the
 * Handsfree loop (D69) relies on to pace itself without guessing the duration.
 */
interface Speech {
    /** Speak [text] aloud; nouns are spoken with their article. */
    fun speak(text: String, language: SpeechLanguage = SpeechLanguage.German, onDone: () -> Unit = {})
    fun stop()
}

/** The platform Speech implementation. */
@Composable
expect fun rememberSpeech(): Speech
