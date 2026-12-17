package com.example.ui.voice

import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import com.example.data.model.DriverHazardAdvisory
import java.util.Locale
import kotlin.math.abs

/**
 * Pure spoken-cue formatter for unit testing without Android TTS runtime dependencies.
 */
object VoiceCoachCueFormatter {
    fun formatAdvisorySpeech(advisory: DriverHazardAdvisory): String =
        if (advisory.isCritical) {
            "Critical road alert ahead: ${advisory.title}. Slow down smoothly."
        } else {
            "Heads up: ${advisory.title} ahead."
        }

    fun formatLiveSpikeSpeech(brakingYMs2: Double, shockZMs2: Double): String? = when {
        brakingYMs2 <= -4.5 -> "Hard braking spike detected. Coast earlier next stop to reduce pad wear and PM two point five."
        abs(shockZMs2) >= 5.5 -> "Heavy pothole jolt detected. Caution for suspension and tire tread."
        else -> null
    }
}

/**
 * Safe wrapper around Android [TextToSpeech] and [RecognizerIntent] voice prompting.
 */
class VoiceCoachManager(context: Context) {

    private var tts: TextToSpeech? = null
    @Volatile
    private var isReady = false

    init {
        runCatching {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val result = tts?.setLanguage(Locale.getDefault())
                    isReady = result != TextToSpeech.LANG_MISSING_DATA &&
                        result != TextToSpeech.LANG_NOT_SUPPORTED
                }
            }
        }
    }

    fun speak(text: String, flushQueue: Boolean = false) {
        val engine = tts ?: return
        if (!isReady || text.isBlank()) return
        val mode = if (flushQueue) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
        runCatching {
            engine.speak(text.take(360), mode, null, "ecotread_${System.currentTimeMillis()}")
        }
    }

    fun stopSpeaking() {
        runCatching { tts?.stop() }
    }

    fun shutdown() {
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
        isReady = false
    }

    companion object {
        fun buildSpeechInputIntent(): Intent =
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Ask EcoTread AI Guide...")
            }
    }
}
