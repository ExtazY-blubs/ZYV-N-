package com.example.ai

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.data.local.TrackEntity
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.TextPart
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.util.UUID

private const val TAG = "LyriaMusicEngine"

enum class LyriaDurationMode(val modelName: String, val label: String, val defaultDurationMs: Long) {
    CLIP_30S("lyria-3-clip-preview", "30s Clip", 30_000L),
    FULL_TRACK("lyria-3-pro-preview", "Full Track", 150_000L)
}

sealed interface MusicGenUiState {
    data object Idle : MusicGenUiState
    data class Generating(val mode: LyriaDurationMode, val prompt: String) : MusicGenUiState
    data class Success(val track: TrackEntity, val notes: String) : MusicGenUiState
    data class Error(val message: String) : MusicGenUiState
}

/**
 * Generates original playable audio tracks via Firebase AI Logic using
 * `lyria-3-clip-preview` (30s clips) or `lyria-3-pro-preview` (full-length tracks).
 */
class LyriaMusicEngine(private val context: Context) {

    private val aiMusicDir = File(context.filesDir, "ai_music").apply { mkdirs() }

    private val clipModel by lazy {
        Firebase.ai.generativeModel(
            modelName = LyriaDurationMode.CLIP_30S.modelName,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.AUDIO, ResponseModality.TEXT)
            }
        )
    }

    private val proModel by lazy {
        Firebase.ai.generativeModel(
            modelName = LyriaDurationMode.FULL_TRACK.modelName,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.AUDIO, ResponseModality.TEXT)
            }
        )
    }

    suspend fun generateMusicTrack(
        prompt: String,
        mode: LyriaDurationMode,
        bpmHint: Int = 112
    ): Result<Pair<TrackEntity, String>> = withContext(Dispatchers.IO) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Enter a music prompt to generate."))
        }

        try {
            val model = when (mode) {
                LyriaDurationMode.CLIP_30S -> clipModel
                LyriaDurationMode.FULL_TRACK -> proModel
            }
            val fullPrompt = buildString {
                append(cleanPrompt)
                append(". Tempo around $bpmHint BPM. High-fidelity stereo studio production.")
            }

            val response = withTimeout(55_000L) {
                model.generateContent(fullPrompt)
            }

            val parts = response.candidates.firstOrNull()?.content?.parts.orEmpty()
            val audioPart = parts.filterIsInstance<InlineDataPart>()
                .firstOrNull { it.mimeType.startsWith("audio/", ignoreCase = true) }

            val textNotes = parts.filterIsInstance<TextPart>()
                .joinToString(" ") { it.text.trim() }
                .trim()

            if (audioPart == null || audioPart.inlineData.isEmpty()) {
                val msg = textNotes.ifBlank {
                    "Lyria (${mode.modelName}) did not return an audio payload. Check model access or try a different prompt."
                }
                return@withContext Result.failure(IllegalStateException(msg))
            }

            val ext = when {
                audioPart.mimeType.contains("wav", true) -> "wav"
                audioPart.mimeType.contains("ogg", true) -> "ogg"
                audioPart.mimeType.contains("flac", true) -> "flac"
                else -> "mp3"
            }

            val id = "lyria_${UUID.randomUUID().toString().take(8)}"
            val outFile = File(aiMusicDir, "$id.$ext")
            outFile.writeBytes(audioPart.inlineData)

            val shortTitle = cleanPrompt
                .split(" ", ",", ".")
                .filter { it.length > 2 }
                .take(4)
                .joinToString(" ")
                .replaceFirstChar { it.uppercase() }
                .ifBlank { "ZYVÉN Lyria Session" }

            val hash = kotlin.math.abs(id.hashCode())
            val track = TrackEntity(
                id = id,
                title = shortTitle,
                artist = "ZYVÉN Lyria 3 (${mode.label})",
                album = if (mode == LyriaDurationMode.FULL_TRACK) "Lyria 3 Pro Studio" else "Lyria 3 Clip Studio",
                year = 2026,
                trackNumber = 1,
                albumTrackCount = 1,
                durationMs = mode.defaultDurationMs,
                streamUrl = Uri.fromFile(outFile).toString(),
                artworkSeed = (hash % 15) + 1,
                sourceType = "LYRIA_AI",
                codec = ext.uppercase(),
                sampleRateHz = 48_000,
                bitDepth = 24,
                bitrateKbps = if (ext == "wav") 1411 else 320,
                bpm = bpmHint.coerceIn(60, 180),
                energyX = ((hash % 80) + 12) / 100f,
                brightnessY = (((hash / 7) % 80) + 12) / 100f,
                isLiked = true,
                isCachedOffline = true,
                cachedBytes = outFile.length(),
                folderPath = "/AI/LyriaStudio"
            )

            Result.success(track to textNotes)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Lyria generation timed out", e)
            Result.failure(Exception("Music generation timed out after 55s. Try 30s Clip mode or retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Lyria generation failed", e)
            Result.failure(e)
        }
    }
}
