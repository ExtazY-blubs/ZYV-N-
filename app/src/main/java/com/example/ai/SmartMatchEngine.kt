package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.local.TrackEmbeddingEntity
import com.example.data.local.TrackEntity
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import kotlin.math.sqrt

private const val TAG = "SmartMatchEngine"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

data class ScoredTrackMatch(
    val track: TrackEntity,
    val similarityPercent: Int,
    val reason: String
)

sealed interface SmartMatchUiState {
    data object Idle : SmartMatchUiState
    data class Matching(val label: String) : SmartMatchUiState
    data class Results(
        val queryLabel: String,
        val vibeSummary: String,
        val matches: List<ScoredTrackMatch>
    ) : SmartMatchUiState
    data class Error(val message: String) : SmartMatchUiState
}

/**
 * Multimodal Smart Search & Match engine powered by Firebase AI Logic (`gemini-4-hydrogen` +
 * `gemini-3.5-flash-lite` failover) with Room-cached semantic vectors and cosine similarity ranking.
 * Supports: (1) vibe text prompts, (2) cover art Bitmap analysis, and (3) currently playing track matching.
 */
class SmartMatchEngine {

    private val vectorSchema = Schema.obj(
        properties = mapOf(
            "vibeSummary" to Schema.string(description = "Short 5-8 word sonic vibe summary"),
            "searchKeywords" to Schema.string(description = "2-3 keywords for online music search"),
            "energy" to Schema.double(description = "0.0 calm to 1.0 intense"),
            "brightness" to Schema.double(description = "0.0 dark nocturnal to 1.0 bright sunny"),
            "warmth" to Schema.double(description = "0.0 cold digital to 1.0 warm analog"),
            "nocturnal" to Schema.double(description = "0.0 daytime to 1.0 late night"),
            "rhythmicDrive" to Schema.double(description = "0.0 beatless ambient to 1.0 driving percussion"),
            "acoustic" to Schema.double(description = "0.0 pure electronic to 1.0 acoustic instruments"),
            "synth" to Schema.double(description = "0.0 no synth to 1.0 lush synthesizers"),
            "vocalFocus" to Schema.double(description = "0.0 instrumental to 1.0 vocal forward"),
            "melancholic" to Schema.double(description = "0.0 upbeat to 1.0 nostalgic melancholic"),
            "euphoric" to Schema.double(description = "0.0 subdued to 1.0 uplifting euphoric"),
            "ambientSpace" to Schema.double(description = "0.0 dry intimate to 1.0 spacious reverb"),
            "vintageTape" to Schema.double(description = "0.0 modern crisp to 1.0 retro lo-fi tape")
        )
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = vectorSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransient(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || Regex("\\b(?:400|401|403)\\b").containsMatchIn(msg)) return false
            return Regex("\\b(?:429|503|504)\\b").containsMatchIn(msg) ||
                listOf("unavailable", "overloaded", "quota", "rate limit", "high demand").any { it in msg }
        }
        return false
    }

    private suspend fun runStructured(prompt: Content): String {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) {
                val sb = StringBuilder()
                primaryModel.generateContentStream(prompt).collect { chunk ->
                    sb.append(chunk.text.orEmpty())
                }
                sb.toString()
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary SmartMatch timed out; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransient(e)) throw e
            Log.w(TAG, "Primary SmartMatch transient failure; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) {
            val sb = StringBuilder()
            fallbackModel.generateContentStream(prompt).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString()
        }
    }

    suspend fun computeMultimodalQueryEmbedding(
        vibeText: String,
        coverArtBitmap: Bitmap? = null
    ): Result<Triple<FloatArray, String, String>> = withContext(Dispatchers.IO) {
        try {
            val promptContent = content {
                if (coverArtBitmap != null) {
                    image(coverArtBitmap)
                }
                text(
                    buildString {
                        append("Analyze the musical mood, atmosphere, instrumentation, and aesthetic of ")
                        if (coverArtBitmap != null && vibeText.isNotBlank()) {
                            append("this album cover image combined with the vibe: \"$vibeText\". ")
                        } else if (coverArtBitmap != null) {
                            append("this album cover or scene image to match songs with the same sonic feel. ")
                        } else {
                            append("this music request: \"$vibeText\". ")
                        }
                        append("Return normalized 0.0-1.0 scores across all 12 acoustic-semantic dimensions.")
                    }
                )
            }

            val rawJson = runStructured(promptContent)
            if (rawJson.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Empty semantic response from Gemini."))
            }
            val obj = JSONObject(rawJson)
            val vec = extractNormalizedVector(obj)
            val summary = obj.optString("vibeSummary", "Semantic Sonic Match")
            val keywords = obj.optString("searchKeywords", vibeText)
            Result.success(Triple(vec, summary, keywords))
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "SmartMatch timed out", e)
            Result.failure(Exception("Smart Match timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "SmartMatch error", e)
            Result.failure(e)
        }
    }

    /**
     * Ranks a track catalog against a target semantic vector using pure Cosine Similarity on Dispatchers.Default.
     */
    suspend fun rankTracksByCosineSimilarity(
        targetVector: FloatArray,
        tracks: List<TrackEntity>,
        cachedEmbeddings: Map<String, TrackEmbeddingEntity>,
        excludeTrackId: String? = null
    ): List<ScoredTrackMatch> = withContext(Dispatchers.Default) {
        tracks
            .filterNot { it.id == excludeTrackId }
            .map { track ->
                val trackVec = cachedEmbeddings[track.id]?.let { parseVectorCsv(it.vectorCsv) }
                    ?: deriveAcousticVectorForTrack(track)
                val sim = cosineSimilarity(targetVector, trackVec)
                val pct = ((sim * 0.5f + 0.5f) * 100f).toInt().coerceIn(48, 99)
                val reason = buildString {
                    append(if (track.energyX > 0.65f) "High energy" else "Warm groove")
                    append(" • ")
                    append("${track.bpm} BPM • ${track.codec}")
                }
                ScoredTrackMatch(track = track, similarityPercent = pct, reason = reason)
            }
            .sortedByDescending { it.similarityPercent }
    }

    companion object {
        fun extractNormalizedVector(obj: JSONObject): FloatArray {
            val raw = floatArrayOf(
                obj.optDouble("energy", 0.5).toFloat(),
                obj.optDouble("brightness", 0.5).toFloat(),
                obj.optDouble("warmth", 0.5).toFloat(),
                obj.optDouble("nocturnal", 0.5).toFloat(),
                obj.optDouble("rhythmicDrive", 0.5).toFloat(),
                obj.optDouble("acoustic", 0.5).toFloat(),
                obj.optDouble("synth", 0.5).toFloat(),
                obj.optDouble("vocalFocus", 0.5).toFloat(),
                obj.optDouble("melancholic", 0.5).toFloat(),
                obj.optDouble("euphoric", 0.5).toFloat(),
                obj.optDouble("ambientSpace", 0.5).toFloat(),
                obj.optDouble("vintageTape", 0.5).toFloat()
            )
            return l2Normalize(raw)
        }

        fun deriveAcousticVectorForTrack(track: TrackEntity): FloatArray {
            val bpmNorm = ((track.bpm - 70f) / 90f).coerceIn(0f, 1f)
            val text = "${track.title} ${track.artist} ${track.album} ${track.folderPath}".lowercase()
            val isSynth = if (listOf("synth", "electronic", "neon", "chrome", "cyber", "pulse", "house").any { it in text }) 0.88f else 0.35f
            val isAcoustic = if (listOf("acoustic", "indie", "jazz", "soul", "vinyl", "folk", "piano").any { it in text }) 0.84f else 0.32f
            val isNocturnal = if (listOf("night", "midnight", "dark", "noir", "echo", "dusk", "shadow").any { it in text }) 0.92f else (1f - track.brightnessY)
            val isAmbient = if (listOf("ambient", "echo", "drift", "ocean", "rain", "sleep").any { it in text }) 0.85f else (1f - track.energyX)
            val isVintage = if (listOf("vinyl", "tape", "retro", "analog", "club", "2010").any { it in text }) 0.86f else 0.42f

            return l2Normalize(
                floatArrayOf(
                    track.energyX,
                    track.brightnessY,
                    (1f - track.energyX * 0.35f).coerceIn(0f, 1f),
                    isNocturnal,
                    bpmNorm,
                    isAcoustic,
                    isSynth,
                    0.58f,
                    (1f - track.brightnessY * 0.7f).coerceIn(0f, 1f),
                    ((track.energyX + track.brightnessY) * 0.5f).coerceIn(0f, 1f),
                    isAmbient,
                    isVintage
                )
            )
        }

        fun l2Normalize(vec: FloatArray): FloatArray {
            var sumSq = 0.0
            for (v in vec) sumSq += v * v
            val norm = sqrt(sumSq).toFloat().coerceAtLeast(1e-6f)
            return FloatArray(vec.size) { vec[it] / norm }
        }

        fun cosineSimilarity(a: FloatArray, b: FloatArray): Float {
            val len = minOf(a.size, b.size)
            if (len == 0) return 0f
            var dot = 0.0
            var na = 0.0
            var nb = 0.0
            for (i in 0 until len) {
                dot += a[i] * b[i]
                na += a[i] * a[i]
                nb += b[i] * b[i]
            }
            val denom = sqrt(na) * sqrt(nb)
            return if (denom < 1e-8) 0f else (dot / denom).toFloat().coerceIn(-1f, 1f)
        }

        fun vectorToCsv(vec: FloatArray): String = vec.joinToString(",") { "%.4f".format(it) }

        fun parseVectorCsv(csv: String): FloatArray? {
            val vals = csv.split(",").mapNotNull { it.toFloatOrNull() }
            return if (vals.size >= 4) vals.toFloatArray() else null
        }
    }
}
