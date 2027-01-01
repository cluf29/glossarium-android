package ch.cluf.glossarium.tts

import android.content.Context
import android.speech.tts.TextToSpeech
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

/**
 * Android TextToSpeech wrapper for English pronunciation (`en-GB`, en-US
 * fallback). Optional and never blocking: [available] only becomes true once
 * an English voice is confirmed, so the Listen buttons stay hidden otherwise.
 * Release with [release] when the screen leaves the composition.
 */
class Speaker(context: Context) {
    private var engine: TextToSpeech? = null

    var available by mutableStateOf(false)
        private set

    init {
        try {
            engine = TextToSpeech(context.applicationContext) { status ->
                val tts = engine
                if (status != TextToSpeech.SUCCESS || tts == null) {
                    available = false
                    return@TextToSpeech
                }
                val uk = tts.setLanguage(Locale.UK)
                available = if (uk == TextToSpeech.LANG_MISSING_DATA || uk == TextToSpeech.LANG_NOT_SUPPORTED) {
                    val fallback = tts.setLanguage(Locale.ENGLISH)
                    fallback != TextToSpeech.LANG_MISSING_DATA && fallback != TextToSpeech.LANG_NOT_SUPPORTED
                } else {
                    true
                }
            }
        } catch (_: Throwable) {
            // No TTS engine on this device: stay optional and hidden.
            engine = null
            available = false
        }
    }

    fun speak(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || !available) return
        engine?.speak(trimmed, TextToSpeech.QUEUE_FLUSH, null, UTTERANCE_ID)
    }

    fun release() {
        available = false
        engine?.stop()
        engine?.shutdown()
        engine = null
    }

    private companion object {
        const val UTTERANCE_ID = "glossarium"
    }
}
