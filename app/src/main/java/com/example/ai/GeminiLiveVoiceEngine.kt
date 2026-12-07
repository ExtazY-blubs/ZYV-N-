package com.example.ai

import android.Manifest
import android.annotation.SuppressLint
import android.util.Log
import androidx.annotation.RequiresPermission
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.LiveSession
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.liveGenerationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val TAG = "GeminiLiveVoice"

data class VoiceTranscriptLine(
    val speaker: String, // "YOU" or "ZYVÉN LIVE"
    val text: String
)

sealed interface VoiceLiveUiState {
    data object Disconnected : VoiceLiveUiState
    data object Connecting : VoiceLiveUiState
    data class Active(
        val statusLabel: String,
        val amplitude: Float,
        val transcript: List<VoiceTranscriptLine>
    ) : VoiceLiveUiState
    data class Error(val message: String) : VoiceLiveUiState
}

/**
 * Real-time bidirectional voice conversation engine powered by `gemini-4-live`
 * via Firebase AI Logic LiveSession (`startAudioConversation`).
 */
@OptIn(PublicPreviewAPI::class)
class GeminiLiveVoiceEngine(private val scope: CoroutineScope) {

    private var liveSession: LiveSession? = null
    private var pulseJob: Job? = null

    private val _state = MutableStateFlow<VoiceLiveUiState>(VoiceLiveUiState.Disconnected)
    val state: StateFlow<VoiceLiveUiState> = _state.asStateFlow()

    private val liveModel by lazy {
        Firebase.ai.liveModel(
            modelName = "gemini-4-live",
            generationConfig = liveGenerationConfig {
                responseModality = ResponseModality.AUDIO
                speechConfig = SpeechConfig(voice = Voice("CHARON"))
            },
            systemInstruction = content {
                text(
                    "You are ZYVÉN Live DJ, an audiophile music companion inside the ZYVÉN Android player. " +
                        "Respond concisely and warmly in real-time spoken conversation. " +
                        "Help users discover tracks, discuss albums, explain acoustic qualities, and suggest moods."
                )
            }
        )
    }

    @SuppressLint("MissingPermission")
    @RequiresPermission(Manifest.permission.RECORD_AUDIO)
    fun startLiveConversation(nowPlayingContext: String) {
        if (_state.value is VoiceLiveUiState.Connecting || _state.value is VoiceLiveUiState.Active) {
            return
        }
        _state.value = VoiceLiveUiState.Connecting

        scope.launch(Dispatchers.IO) {
            try {
                val session = liveModel.connect()
                liveSession = session

                // Start real-time full-duplex microphone & speaker conversation
                session.startAudioConversation()

                val initialHistory = listOf(
                    VoiceTranscriptLine("ZYVÉN LIVE", "Connected to gemini-4-live. Listening now...")
                )
                _state.value = VoiceLiveUiState.Active(
                    statusLabel = "LIVE DUPLEX AUDIO • SPEAK NOW",
                    amplitude = 0.35f,
                    transcript = initialHistory
                )

                // Send subtle context prompt about the current track
                if (nowPlayingContext.isNotBlank()) {
                    runCatching {
                        session.send(content("user") {
                            text("Context: I am currently listening to $nowPlayingContext. Greet me briefly in one short sentence.")
                        })
                    }
                }

                startWaveformPulse()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start gemini-4-live session", e)
                stopLiveConversation(resetState = false)
                _state.value = VoiceLiveUiState.Error(
                    e.localizedMessage ?: "Unable to connect to gemini-4-live. Verify network and App Check."
                )
            }
        }
    }

    fun sendQuickTextPrompt(prompt: String) {
        val session = liveSession ?: return
        val current = _state.value as? VoiceLiveUiState.Active ?: return
        val updated = current.transcript + VoiceTranscriptLine("YOU", prompt)
        _state.value = current.copy(statusLabel = "ZYVÉN LIVE RESPONDING...", transcript = updated)

        scope.launch(Dispatchers.IO) {
            try {
                session.send(content("user") { text(prompt) })
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to send prompt to live session", e)
                _state.value = VoiceLiveUiState.Error(e.localizedMessage ?: "Live session disconnected.")
            }
        }
    }

    private fun startWaveformPulse() {
        pulseJob?.cancel()
        pulseJob = scope.launch {
            var phase = 0f
            while (isActive && _state.value is VoiceLiveUiState.Active) {
                delay(110L)
                phase += 0.45f
                val amp = (0.35f + 0.45f * kotlin.math.abs(kotlin.math.sin(phase.toDouble())).toFloat())
                val cur = _state.value as? VoiceLiveUiState.Active ?: break
                _state.value = cur.copy(amplitude = amp)
            }
        }
    }

    fun stopLiveConversation(resetState: Boolean = true) {
        pulseJob?.cancel()
        pulseJob = null
        val session = liveSession
        liveSession = null
        if (session != null) {
            scope.launch(Dispatchers.IO) {
                runCatching { session.stopAudioConversation() }
                runCatching { session.close() }
            }
        }
        if (resetState) {
            _state.value = VoiceLiveUiState.Disconnected
        }
    }
}
