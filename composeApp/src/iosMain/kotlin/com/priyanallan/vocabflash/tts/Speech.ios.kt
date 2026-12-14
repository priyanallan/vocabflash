package com.priyanallan.vocabflash.tts

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.priyanallan.vocabflash.debugLog
import kotlinx.cinterop.ExperimentalForeignApi
import platform.AVFAudio.AVSpeechBoundary
import platform.AVFAudio.AVSpeechSynthesisVoice
import platform.AVFAudio.AVSpeechSynthesizer
import platform.AVFAudio.AVSpeechSynthesizerDelegateProtocol
import platform.AVFAudio.AVSpeechUtterance
import platform.darwin.NSObject

/**
 * iOS speech via AVSpeechSynthesizer (D42/D69).
 * The delegate fires the pending callback when the utterance finishes so Handsfree can pace
 * itself. Only one utterance is ever in flight (the caller awaits each `speak`), so a single
 * callback slot is enough; `stop()` drops it — the awaiting coroutine is cancelled anyway.
 */
@OptIn(ExperimentalForeignApi::class)
private class IosSpeech : Speech {
    private val synth = AVSpeechSynthesizer()
    private val delegate = CompletionDelegate(this)  // strong ref — synth.delegate is weak!
    private var pendingDone: (() -> Unit)? = null

    init {
        synth.delegate = delegate
    }

    override fun speak(text: String, language: SpeechLanguage, onDone: () -> Unit) {
        debugLog("TTS speak '$text' ($language)")
        pendingDone = onDone
        val utterance = AVSpeechUtterance.speechUtteranceWithString(text)
        AVSpeechSynthesisVoice.voiceWithLanguage(language.code)?.let { utterance.voice = it }
        synth.speakUtterance(utterance)
        debugLog(
            "TTS queued isSpeaking=${synth.isSpeaking()} paused=${synth.isPaused()} " +
                "voices=${AVSpeechSynthesisVoice.speechVoices()?.size}",
        )
    }

    override fun stop() {
        pendingDone = null
        synth.stopSpeakingAtBoundary(AVSpeechBoundary.AVSpeechBoundaryImmediate)
    }

    internal fun didFinish() {
        debugLog("TTS didFinish")
        pendingDone?.invoke()
        pendingDone = null
    }
}

private class CompletionDelegate(private val speech: IosSpeech) :
    NSObject(), AVSpeechSynthesizerDelegateProtocol {

    override fun speechSynthesizer(synthesizer: AVSpeechSynthesizer, didFinishSpeechUtterance: AVSpeechUtterance) {
        speech.didFinish()
    }
}

@Composable
actual fun rememberSpeech(): Speech = remember { IosSpeech() }
