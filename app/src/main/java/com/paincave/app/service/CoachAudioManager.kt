package com.paincave.app.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale
import java.util.UUID

/**
 * Native Spanish Voice Coach + countdown tones with transient audio ducking
 * so background music (Spotify / YouTube Music) ducks cleanly and resumes.
 */
class CoachAudioManager(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var toneGenerator: ToneGenerator? = null

    private val focusRequest: AudioFocusRequest = AudioFocusRequest.Builder(
        AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
    )
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
        )
        .build()

    init {
        toneGenerator = runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 72) }.getOrNull()
        tts = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val es = Locale("es", "ES")
                val res = tts?.setLanguage(es)
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts?.setLanguage(Locale("es"))
                }
                tts?.setSpeechRate(1.04f)
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) {
                        abandonFocus()
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        abandonFocus()
                    }
                })
                ttsReady = true
            }
        }
    }

    fun speak(message: String, enabled: Boolean) {
        if (!enabled || !ttsReady || message.isBlank()) return
        audioManager.requestAudioFocus(focusRequest)
        val params = Bundle().apply {
            putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, AudioManager.STREAM_MUSIC)
        }
        tts?.speak(message, TextToSpeech.QUEUE_FLUSH, params, UUID.randomUUID().toString())
    }

    fun playCountdownTick(finalStep: Boolean = false) {
        runCatching {
            if (finalStep) {
                toneGenerator?.startTone(ToneGenerator.TONE_PROP_ACK, 180)
            } else {
                toneGenerator?.startTone(ToneGenerator.TONE_PROP_BEEP, 90)
            }
        }
        vibrate(if (finalStep) 90L else 35L)
    }

    fun playHydrationChime() {
        runCatching {
            toneGenerator?.startTone(ToneGenerator.TONE_PROP_PROMPT, 160)
        }
        vibrate(60L)
    }

    private fun vibrate(durationMs: Long) {
        runCatching {
            vibrator?.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    private fun abandonFocus() {
        runCatching { audioManager.abandonAudioFocusRequest(focusRequest) }
    }

    fun release() {
        abandonFocus()
        runCatching { tts?.stop(); tts?.shutdown() }
        runCatching { toneGenerator?.release() }
        tts = null
        toneGenerator = null
        ttsReady = false
    }
}
