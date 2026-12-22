package com.example.game

import android.media.AudioManager
import android.media.ToneGenerator
import java.util.concurrent.Executors

/**
 * Plays lightweight UI sound effects strictly on a single daemon background thread
 * so ToneGenerator / AudioFlinger IPC can never block or freeze the main UI thread.
 */
class SoundManager {
    @Volatile
    private var toneGenerator: ToneGenerator? = null

    @Volatile
    private var released: Boolean = false

    @Volatile
    var enabled: Boolean = true

    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "hazari-audio").apply { isDaemon = true }
    }

    private fun playAsync(toneType: Int, durationMs: Int) {
        if (!enabled || released) return
        try {
            executor.execute {
                if (!enabled || released) return@execute
                try {
                    val tg = toneGenerator ?: ToneGenerator(AudioManager.STREAM_MUSIC, 55).also {
                        toneGenerator = it
                    }
                    tg.startTone(toneType, durationMs)
                } catch (_: Throwable) {
                    // Ignore audio HAL errors on headless or muted devices/emulators
                }
            }
        } catch (_: Throwable) {
        }
    }

    fun playCardTap() = playAsync(ToneGenerator.TONE_PROP_BEEP, 35)
    fun playSwap() = playAsync(ToneGenerator.TONE_PROP_ACK, 55)
    fun playReady() = playAsync(ToneGenerator.TONE_PROP_BEEP2, 120)
    fun playTimerTick() = playAsync(ToneGenerator.TONE_SUP_PIP, 35)
    fun playTrickWin() = playAsync(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 140)
    fun playChampion() = playAsync(ToneGenerator.TONE_CDMA_ANSWER, 260)

    fun release() {
        released = true
        try {
            executor.execute {
                try {
                    toneGenerator?.release()
                } catch (_: Throwable) {
                }
                toneGenerator = null
            }
            executor.shutdown()
        } catch (_: Throwable) {
        }
    }
}
