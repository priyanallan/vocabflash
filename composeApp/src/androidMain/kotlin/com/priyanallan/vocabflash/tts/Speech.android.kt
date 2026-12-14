package com.priyanallan.vocabflash.tts

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

/** Android speech via the platform TextToSpeech engine (D42). */
private class AndroidSpeech(context: Context) : Speech {
    private var engine: TextToSpeech? = null
    private var ready = false
    private var pending: String? = null
    // Unique utterance ids; the listener routes each completion to its callback (D69).
    private val counter = AtomicInteger(0)
    private val callbacks = HashMap<String, () -> Unit>()

    init {
        engine = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engine?.language = Locale.GERMAN
                engine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) = Unit
                    override fun onError(utteranceId: String?) = fire(utteranceId)
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?, errorCode: Int) = fire(utteranceId)
                    override fun onDone(utteranceId: String?) = fire(utteranceId)
                })
                ready = true
                pending?.let { speak(it) }
                pending = null
            }
        }
    }

    private fun fire(utteranceId: String?) {
        if (utteranceId == null) return
        val callback = synchronized(callbacks) { callbacks.remove(utteranceId) }
        callback?.invoke()
    }

    override fun speak(text: String, language: SpeechLanguage, onDone: () -> Unit) {
        if (!ready) {
            // Engine still initialising: keep only the latest request, run it untracked.
            pending = text
            return
        }
        val id = "u${counter.incrementAndGet()}"
        if (onDone != {}) synchronized(callbacks) { callbacks[id] = onDone }
        val eng = engine ?: return onDone()
        val locale = when (language) {
            SpeechLanguage.German -> Locale.GERMAN
            SpeechLanguage.English -> Locale.US
        }
        eng.language = locale
        // QUEUE_FLUSH: a new utterance replaces whatever is still queued — stopping a Handsfree
        // run must cut the current sentence immediately, not play it out.
        eng.speak(text, TextToSpeech.QUEUE_FLUSH, null, id)
    }

    override fun stop() {
        synchronized(callbacks) { callbacks.clear() }
        engine?.stop()
    }
}

@Composable
actual fun rememberSpeech(): Speech {
    val context = LocalContext.current
    return remember { AndroidSpeech(context) }
}
