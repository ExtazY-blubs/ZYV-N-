package com.example

import com.example.audio.AudioForensicsEngine
import com.example.audio.DspAudioProcessor
import com.example.audio.LosslessVerdict
import com.example.audio.LrcParser
import com.example.audio.SonicGravityEngine
import com.example.data.local.ApiCacheEntity
import com.example.data.local.SeedCatalog
import com.example.data.local.TrackEntity
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class ZyvenCoreEngineTest {

    @Test
    fun `radix2 fft identifies pure sine frequency bin accurately`() {
        val n = 2048
        val sampleRate = 44_100.0
        val targetFreq = 1000.0
        val pcm = DoubleArray(n) { i -> sin(2.0 * PI * targetFreq * i / sampleRate) }

        val mag = AudioForensicsEngine.computeRadix2FftMagnitude(pcm)
        val peakBin = mag.indices.maxByOrNull { mag[it] } ?: 0
        val peakFreq = peakBin * (sampleRate / n)

        assertTrue("Expected peak near 1000Hz, got $peakFreq", kotlin.math.abs(peakFreq - targetFreq) < 35.0)
    }

    @Test
    fun `async fft forensics distinguishes true lossless vs upscaled warning`() = runTest {
        val trueFlac = SeedCatalog.initialTracks().first()
        val reportLossless = AudioForensicsEngine.analyzeTrackAsync(trueFlac)
        assertEquals(LosslessVerdict.TRUE_LOSSLESS_VERIFIED, reportLossless.verdict)
        assertEquals(32, reportLossless.spectrumBins.size)

        val suspiciousUpscaled = trueFlac.copy(id = "fake_flac", bitrateKbps = 320)
        val reportWarn = AudioForensicsEngine.analyzeTrackAsync(suspiciousUpscaled)
        assertEquals(LosslessVerdict.UPSCALED_WARNING, reportWarn.verdict)
    }

    @Test
    fun `lrc parser extracts timestamps and tracks active karaoke line`() {
        val sample = """
            [00:05.00] First line
            [00:12.50] Second line
            [00:25.00] Third line
        """.trimIndent()
        val parsed = LrcParser.parse(sample)
        assertEquals(3, parsed.size)
        assertEquals(12_500L, parsed[1].timestampMs)
        assertEquals(0, LrcParser.activeLineIndex(parsed, 7_000L))
        assertEquals(1, LrcParser.activeLineIndex(parsed, 15_000L))
        assertEquals(2, LrcParser.activeLineIndex(parsed, 40_000L))
    }

    @Test
    fun `2d sonic gravity field ranks tracks by euclidean distance and stride cadence`() {
        val calmDark = TrackEntity(id = "a", title = "A", artist = "X", album = "Al", energyX = 0.1f, brightnessY = 0.1f, bpm = 90)
        val intenseBright = TrackEntity(id = "b", title = "B", artist = "Y", album = "Al", energyX = 0.9f, brightnessY = 0.9f, bpm = 138)
        val mid = TrackEntity(id = "c", title = "C", artist = "Z", album = "Al", energyX = 0.5f, brightnessY = 0.5f, bpm = 115)

        val rankedIntense = SonicGravityEngine.rankTracksByGravity(listOf(calmDark, intenseBright, mid), 0.95f, 0.95f)
        assertEquals("b", rankedIntense.first().id)

        val rankedCalm = SonicGravityEngine.rankTracksByGravity(listOf(calmDark, intenseBright, mid), 0.05f, 0.05f)
        assertEquals("a", rankedCalm.first().id)
    }

    @Test
    fun `api cache ttl freshness and dsp linear gain behave deterministically`() {
        val now = 1_000_000L
        val freshEntry = ApiCacheEntity("k1", "[]", fetchedAtMs = now - 5_000L, ttlMs = 60_000L)
        val staleEntry = ApiCacheEntity("k2", "[]", fetchedAtMs = now - 120_000L, ttlMs = 60_000L)
        assertTrue(freshEntry.isFresh(now))
        assertFalse(staleEntry.isFresh(now))

        val dsp = DspAudioProcessor().apply {
            eqEnabled = false
            replayGainEnabled = false
        }
        assertEquals(1.0f, dsp.computeLinearGain(), 0.001f)

        dsp.replayGainEnabled = true
        dsp.preampDb = 6.0f
        assertTrue(dsp.computeLinearGain() > 1.9f)
    }

    @Test
    fun `smart match cosine similarity and l2 normalization rank identical vectors highest`() {
        val a = com.example.ai.SmartMatchEngine.l2Normalize(floatArrayOf(1f, 0f, 1f, 0f))
        val b = com.example.ai.SmartMatchEngine.l2Normalize(floatArrayOf(1f, 0f, 1f, 0f))
        val ortho = com.example.ai.SmartMatchEngine.l2Normalize(floatArrayOf(0f, 1f, 0f, 1f))

        assertEquals(1.0f, com.example.ai.SmartMatchEngine.cosineSimilarity(a, b), 0.001f)
        assertEquals(0.0f, com.example.ai.SmartMatchEngine.cosineSimilarity(a, ortho), 0.001f)

        val csv = com.example.ai.SmartMatchEngine.vectorToCsv(a)
        val parsed = com.example.ai.SmartMatchEngine.parseVectorCsv(csv)
        assertTrue(parsed != null && parsed.size == 4)
        assertEquals(1.0f, com.example.ai.SmartMatchEngine.cosineSimilarity(a, parsed!!), 0.01f)
    }

    @Test
    fun `lyria duration modes map to lyria-3-clip-preview and lyria-3-pro-preview`() {
        assertEquals("lyria-3-clip-preview", com.example.ai.LyriaDurationMode.CLIP_30S.modelName)
        assertEquals("lyria-3-pro-preview", com.example.ai.LyriaDurationMode.FULL_TRACK.modelName)
    }

    @Test
    fun `room cache status converters and offline playback projection behave deterministically`() {
        val conv = com.example.data.local.ZyvenTypeConverters()
        com.example.data.local.CacheState.entries.forEach { state ->
            assertEquals(state, conv.toCacheState(conv.fromCacheState(state)))
        }
        assertEquals(com.example.data.local.CacheState.NOT_CACHED, conv.toCacheState("UNKNOWN_STATE"))

        val track = TrackEntity(id = "t_offline", title = "Nocturne", artist = "Kael", album = "Night", sourceType = "AUDIUS")
        val downloading = com.example.data.local.TrackCacheStatusEntity(
            trackId = track.id,
            state = com.example.data.local.CacheState.DOWNLOADING,
            bytesDownloaded = 2_500_000L,
            totalBytes = 10_000_000L
        )
        assertEquals(0.25f, downloading.progressFraction, 0.001f)
        assertFalse(com.example.data.local.TrackWithCacheStatus(track, downloading).isPlayableOffline)

        val cached = downloading.copy(
            state = com.example.data.local.CacheState.CACHED,
            bytesDownloaded = 10_000_000L,
            localFilePath = "/data/offline_audio/t_offline.audio"
        )
        val joined = com.example.data.local.TrackWithCacheStatus(track, cached)
        assertEquals(1.0f, cached.progressFraction, 0.001f)
        assertEquals(com.example.data.local.CacheState.CACHED, joined.effectiveState)
        assertTrue(joined.isPlayableOffline)
    }
}
