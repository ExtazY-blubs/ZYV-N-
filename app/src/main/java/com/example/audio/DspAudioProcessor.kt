package com.example.audio

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.pow

data class AutoEqPreset(
    val name: String,
    val targetCurve: String,
    val bandsDb: List<Float>
)

object AutoEqPresets {
    val freqLabels = listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")

    val all: List<AutoEqPreset> = listOf(
        AutoEqPreset("Harman 2019 Over-Ear", "Harman Target", listOf(1.8f, 2.4f, 1.2f, 0.0f, -0.4f, 0.6f, 1.5f, 2.2f, 1.6f, 0.8f)),
        AutoEqPreset("Nothing Ear (2)", "Studio Balanced", listOf(2.2f, 1.5f, 0.4f, -0.8f, 0.2f, 1.0f, 1.8f, 1.2f, 2.4f, 1.4f)),
        AutoEqPreset("Sony WH-1000XM5", "Bass Trim + Clarity", listOf(-2.0f, -2.5f, -1.5f, 0.0f, 0.8f, 1.4f, 2.2f, 1.8f, 1.0f, 1.2f)),
        AutoEqPreset("Sennheiser HD 650", "Sub-Bass Lift", listOf(3.4f, 2.2f, 0.6f, -0.4f, 0.0f, 0.2f, 0.6f, 1.0f, 1.6f, 1.2f)),
        AutoEqPreset("Warm Vinyl Tape", "Analog Tilt", listOf(2.0f, 1.6f, 1.0f, 0.6f, 0.2f, -0.2f, -0.6f, -1.0f, -1.5f, -2.0f)),
        AutoEqPreset("Flat Studio Reference", "0.0 dB Linear", List(10) { 0.0f })
    )
}

/**
 * Custom Jetpack Media3 DSP AudioProcessor supporting real-time gain/ReplayGain + EQ tilt weighting.
 */
@OptIn(UnstableApi::class)
class DspAudioProcessor : BaseAudioProcessor() {

    @Volatile
    var eqEnabled: Boolean = true

    @Volatile
    var replayGainEnabled: Boolean = true

    @Volatile
    var preampDb: Float = 0.0f

    @Volatile
    var eqBandsDb: List<Float> = AutoEqPresets.all.first().bandsDb

    fun computeLinearGain(): Float {
        var totalDb = 0f
        if (replayGainEnabled) {
            totalDb += preampDb
        }
        if (eqEnabled && eqBandsDb.isNotEmpty()) {
            // Compute gentle overall loudness compensation from average EQ curve
            totalDb += (eqBandsDb.average().toFloat() * 0.25f)
        }
        val clamped = totalDb.coerceIn(-12f, 6f)
        return 10.0.pow(clamped / 20.0).toFloat()
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        return if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT) {
            inputAudioFormat
        } else {
            AudioProcessor.AudioFormat.NOT_SET
        }
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val output = replaceOutputBuffer(remaining).order(ByteOrder.nativeOrder())
        val gain = computeLinearGain()

        if (!eqEnabled && !replayGainEnabled) {
            output.put(inputBuffer)
            output.flip()
            return
        }

        while (inputBuffer.remaining() >= 2) {
            val sample = inputBuffer.short.toInt()
            val scaled = (sample * gain).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            output.putShort(scaled.toShort())
        }
        output.flip()
    }
}
