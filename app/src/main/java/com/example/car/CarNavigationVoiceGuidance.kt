package com.example.car

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/**
 * Speaks only new manoeuvre instructions while car navigation is active.
 * Requests transient navigation-guidance focus so media can duck, then releases it.
 */
class CarNavigationVoiceGuidance(context: Context) : TextToSpeech.OnInitListener {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var tts: TextToSpeech? = null
    private var ready = false
    private var lastInstructionKey: String? = null
    private var lastDistanceBandMeters: Int? = null
    private var focusRequest: AudioFocusRequest? = null

    init {
        tts = TextToSpeech(appContext, this)
    }

    override fun onInit(status: Int) {
        ready = status == TextToSpeech.SUCCESS &&
            (tts?.setLanguage(Locale.getDefault()) ?: TextToSpeech.LANG_NOT_SUPPORTED) >= 0
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit
            override fun onDone(utteranceId: String?) = abandonFocus()
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) = abandonFocus()
            override fun onError(utteranceId: String?, errorCode: Int) = abandonFocus()
        })
    }

    @Synchronized
    fun onNavigationSnapshot(state: CarNavigationSnapshot) {
        if (!state.isNavigating) {
            lastInstructionKey = null
            lastDistanceBandMeters = null
            stop()
            return
        }
        val instruction = state.nextTurnInstruction.trim()
        if (instruction.isBlank() || instruction == "No active navigation" || !ready) return

        val key = "${instruction.lowercase(Locale.ROOT)}|${state.nextTurnRoad.lowercase(Locale.ROOT)}"
        val distance = state.nextTurnDistance.takeIf { it.isNotBlank() && it != "--" }
        val distanceMeters = distance?.let(::distanceLabelToMeters)
        val distanceBand = distanceMeters?.let {
            when {
                it >= 1_000 -> 1_000
                it >= 300 -> 300
                it >= 100 -> 100
                else -> 0
            }
        }

        val isNewInstruction = key != lastInstructionKey
        val shouldAnnounceDistanceMilestone = !isNewInstruction &&
            distanceBand != null &&
            lastDistanceBandMeters != null &&
            distanceBand < lastDistanceBandMeters!!

        if (!isNewInstruction && !shouldAnnounceDistanceMilestone) return
        val spoken = buildString {
            if (distance != null) {
                append("In ")
                append(distance)
                append(", ")
            }
            append(instruction)
            if (state.nextTurnRoad.isNotBlank()) {
                append(" onto ")
                append(state.nextTurnRoad)
            }
        }
        if (!requestFocus()) return
        lastInstructionKey = key
        if (isNewInstruction) lastDistanceBandMeters = distanceBand
        else if (distanceBand != null) lastDistanceBandMeters = distanceBand
        tts?.speak(spoken, TextToSpeech.QUEUE_FLUSH, null, "lumanav_turn_guidance")
    }

    private fun distanceLabelToMeters(label: String): Int? {
        val amount = Regex("""\\d+(?:[.,]\\d+)?""")
            .find(label)?.value?.replace(',', '.')?.toDoubleOrNull() ?: return null
        val meters = when {
            label.contains("km", ignoreCase = true) -> amount * 1_000.0
            label.contains("m", ignoreCase = true) -> amount
            else -> return null
        }
        return meters.takeIf { it.isFinite() && it >= 0.0 }?.toInt()
    }

    private fun requestFocus(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setOnAudioFocusChangeListener { change ->
                    if (change == AudioManager.AUDIOFOCUS_LOSS ||
                        change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT
                    ) {
                        tts?.stop()
                        abandonFocus()
                    }
                }
                .build()
            focusRequest = request
            return audioManager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
        @Suppress("DEPRECATION")
        return audioManager.requestAudioFocus(
            null,
            AudioManager.STREAM_MUSIC,
            AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
        ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    private fun abandonFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
            focusRequest = null
        } else {
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(null)
        }
    }

    @Synchronized
    fun stop() {
        tts?.stop()
        abandonFocus()
    }

    @Synchronized
    fun release() {
        stop()
        tts?.shutdown()
        tts = null
        ready = false
    }
}
