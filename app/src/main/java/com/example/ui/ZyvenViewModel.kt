package com.example.ui

import android.app.Application
import android.content.ComponentName
import android.graphics.Bitmap
import androidx.annotation.OptIn
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.ZyvenApplication
import com.example.ai.GeminiLiveVoiceEngine
import com.example.ai.LyriaDurationMode
import com.example.ai.LyriaMusicEngine
import com.example.ai.MusicGenUiState
import com.example.ai.SmartMatchEngine
import com.example.ai.SmartMatchUiState
import com.example.ai.VoiceLiveUiState
import com.example.audio.AudioForensicsEngine
import com.example.audio.AutoEqPreset
import com.example.audio.FftForensicsReport
import com.example.audio.LrcLine
import com.example.audio.LrcParser
import com.example.audio.SonicGravityEngine
import com.example.audio.ZyvenPlaybackService
import com.example.data.local.AudioOutputProfile
import com.example.data.local.PlaylistEntity
import com.example.data.local.QueueEntity
import com.example.data.local.SonicCapsuleEntity
import com.example.data.local.ThemeMode
import com.example.data.local.TrackEmbeddingEntity
import com.example.data.local.TrackEntity
import com.example.data.local.UserPreferences
import com.example.data.remote.DownloadTaskState
import com.example.data.remote.NetworkMetrics
import com.example.hardware.ContextSensorController
import com.example.hardware.SensorTelemetryState
import com.example.hardware.TactileHapticsEngine
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID

enum class PrimaryScreen { HOME, DECK, VAULT }

enum class VaultTab { ALBUMS, PLAYLISTS }

enum class VaultGridMode { THREE_COL, TWO_COL, FOLDERS }

enum class SortOrder(val label: String) {
    RECENT("Recently Added"),
    TITLE("Title A–Z"),
    ARTIST("Artist"),
    BPM("Tempo (BPM)"),
    PLAYS("Most Played")
}

sealed interface ActiveSheet {
    data object None : ActiveSheet
    data object ProfileSettings : ActiveSheet
    data object DownloadsCache : ActiveSheet
    data object SmartAudio : ActiveSheet
    data object SourceHub : ActiveSheet
    data object QuickAdd : ActiveSheet
    data object AudiophileDsp : ActiveSheet
    data object FullPlayer : ActiveSheet
    data object MultiQueue : ActiveSheet
    data class TrackContext(val track: TrackEntity) : ActiveSheet
    data object LikedSongs : ActiveSheet
    data object SmartMatch : ActiveSheet
    data object VoiceLive : ActiveSheet
}

data class PlaybackState(
    val currentTrack: TrackEntity? = null,
    val queue: List<TrackEntity> = emptyList(),
    val currentIndex: Int = 0,
    val isPlaying: Boolean = false,
    val positionMs: Long = 44_000L,
    val durationMs: Long = 190_000L,
    val isBuffering: Boolean = false,
    val isMemoryReelPlaying: Boolean = false,
    val activeCapsuleId: String? = null,
    val flywheelScrubbing: Boolean = false,
    val flywheelPreviewMs: Long = 0L
) {
    val progress: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
}

class ZyvenViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as ZyvenApplication
    private val repository = app.repository
    private val prefsRepo = app.preferences

    val haptics = TactileHapticsEngine(application)
    val sensors = ContextSensorController(application)

    private val lyriaEngine = LyriaMusicEngine(application)
    private val smartMatchEngine = SmartMatchEngine()
    private val voiceLiveEngine = GeminiLiveVoiceEngine(viewModelScope)

    private var mediaController: MediaController? = null
    private var directPlayer: ExoPlayer? = null
    private var playbackTickerJob: Job? = null
    private var playbackLoadJob: Job? = null
    private var searchNetworkJob: Job? = null
    private var memoryReelJob: Job? = null
    private var fallbackAttemptedTrackId: String? = null

    private val _currentScreen = MutableStateFlow(PrimaryScreen.HOME)
    val currentScreen: StateFlow<PrimaryScreen> = _currentScreen.asStateFlow()

    private val _activeSheet = MutableStateFlow<ActiveSheet>(ActiveSheet.None)
    val activeSheet: StateFlow<ActiveSheet> = _activeSheet.asStateFlow()

    private val _vaultTab = MutableStateFlow(VaultTab.ALBUMS)
    val vaultTab: StateFlow<VaultTab> = _vaultTab.asStateFlow()

    private val _vaultGridMode = MutableStateFlow(VaultGridMode.THREE_COL)
    val vaultGridMode: StateFlow<VaultGridMode> = _vaultGridMode.asStateFlow()

    private val _sortOrder = MutableStateFlow(SortOrder.RECENT)
    val sortOrder: StateFlow<SortOrder> = _sortOrder.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchFocusTrigger = MutableStateFlow(0)
    val searchFocusTrigger: StateFlow<Int> = _searchFocusTrigger.asStateFlow()

    private val _scrollTopTrigger = MutableStateFlow(0)
    val scrollTopTrigger: StateFlow<Int> = _scrollTopTrigger.asStateFlow()

    private val _playback = MutableStateFlow(PlaybackState())
    val playback: StateFlow<PlaybackState> = _playback.asStateFlow()

    private val _deckIndex = MutableStateFlow(0)
    val deckIndex: StateFlow<Int> = _deckIndex.asStateFlow()

    private val _isBsideFlipped = MutableStateFlow(false)
    val isBsideFlipped: StateFlow<Boolean> = _isBsideFlipped.asStateFlow()

    private val _forensicsReport = MutableStateFlow<FftForensicsReport?>(null)
    val forensicsReport: StateFlow<FftForensicsReport?> = _forensicsReport.asStateFlow()

    private val _lyricsLines = MutableStateFlow<List<LrcLine>>(emptyList())
    val lyricsLines: StateFlow<List<LrcLine>> = _lyricsLines.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _isSyncingOnline = MutableStateFlow(false)
    val isSyncingOnline: StateFlow<Boolean> = _isSyncingOnline.asStateFlow()

    private val _hasRequestedNotif = MutableStateFlow(false)
    val needsNotificationPermission: StateFlow<Boolean> = _hasRequestedNotif.asStateFlow()

    private val _musicGenState = MutableStateFlow<MusicGenUiState>(MusicGenUiState.Idle)
    val musicGenState: StateFlow<MusicGenUiState> = _musicGenState.asStateFlow()

    private val _smartMatchState = MutableStateFlow<SmartMatchUiState>(SmartMatchUiState.Idle)
    val smartMatchState: StateFlow<SmartMatchUiState> = _smartMatchState.asStateFlow()

    val voiceLiveState: StateFlow<VoiceLiveUiState> = voiceLiveEngine.state

    val preferences: StateFlow<UserPreferences> = prefsRepo.preferencesFlow.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        UserPreferences()
    )

    val gravityCoords: StateFlow<Pair<Float, Float>> = prefsRepo.gravityCoordsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        0.5f to 0.5f
    )

    val allTracks: StateFlow<List<TrackEntity>> = repository.allTracks.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val likedTracks: StateFlow<List<TrackEntity>> = repository.likedTracks.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val cachedTracks: StateFlow<List<TrackEntity>> = repository.cachedTracks.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val tracksWithCacheStatus: StateFlow<List<com.example.data.local.TrackWithCacheStatus>> =
        repository.tracksWithCacheStatus.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            emptyList()
        )

    val cacheStatuses: StateFlow<List<com.example.data.local.TrackCacheStatusEntity>> =
        repository.cacheStatuses.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            emptyList()
        )

    val totalCachedBytes: StateFlow<Long> = repository.totalCachedBytes.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        0L
    )

    val allPlaylists: StateFlow<List<PlaylistEntity>> = repository.allPlaylists.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val queues: StateFlow<List<QueueEntity>> = repository.queues.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val capsules: StateFlow<List<SonicCapsuleEntity>> = repository.capsules.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val downloads: StateFlow<Map<String, DownloadTaskState>> = repository.downloads
    val downloadsPaused: StateFlow<Boolean> = repository.downloadsPaused
    val syncMetrics: StateFlow<NetworkMetrics> = repository.syncMetrics
    val sensorTelemetry: StateFlow<SensorTelemetryState> = sensors.telemetry

    @kotlinx.coroutines.ExperimentalCoroutinesApi
    @kotlinx.coroutines.FlowPreview
    val filteredVaultTracks: StateFlow<List<TrackEntity>> = combine(
        _searchQuery.debounce(150).flatMapLatest { q -> repository.searchLocalTracks(q) },
        _sortOrder
    ) { tracks, order ->
        when (order) {
            SortOrder.RECENT -> tracks
            SortOrder.TITLE -> tracks.sortedBy { it.title.lowercase() }
            SortOrder.ARTIST -> tracks.sortedBy { it.artist.lowercase() }
            SortOrder.BPM -> tracks.sortedByDescending { it.bpm }
            SortOrder.PLAYS -> tracks.sortedByDescending { it.playCount }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        initializeAsyncPipeline()
        connectMediaSessionAsync()
        observeDspPreferences()
    }

    private fun initializeAsyncPipeline() {
        viewModelScope.launch {
            // Step 1: Immediate offline-first Room seed on Dispatchers.IO
            repository.ensureSeededAsync()

            // Step 2: Observe tracks to populate initial playback deck state
            launch {
                allTracks.collect { list ->
                    if (list.isNotEmpty() && _playback.value.currentTrack == null) {
                        val first = list.first()
                        _playback.update {
                            it.copy(
                                currentTrack = first,
                                queue = list,
                                currentIndex = 0,
                                durationMs = first.durationMs.coerceAtLeast(180_000L),
                                positionMs = 42_000L
                            )
                        }
                        loadTrackIntelligenceAsync(first)
                    } else if (list.isNotEmpty()) {
                        val curId = _playback.value.currentTrack?.id
                        val updatedCurrent = list.find { it.id == curId }
                        if (updatedCurrent != null) {
                            _playback.update { it.copy(currentTrack = updatedCurrent) }
                        }
                    }
                }
            }

            // Step 3: Non-blocking Stale-While-Revalidate background online refresh + top-track pre-resolve
            launch(Dispatchers.IO) {
                if (!preferences.value.offlineFirstMode) {
                    _isSyncingOnline.value = true
                    repository.refreshOnlineFeedsAsync(force = false, offlineOnly = false)
                    _isSyncingOnline.value = false
                    // Pre-resolve the initial deck track so the very first Play tap streams immediately
                    val cur = _playback.value.currentTrack
                    if (cur != null && cur.streamUrl.isBlank()) {
                        val resolved = repository.ensurePlayableStreamAsync(cur, forceFallback = false, offlineOnly = false)
                        if (resolved.streamUrl.isNotBlank()) {
                            _playback.update { st ->
                                if (st.currentTrack?.id == resolved.id) st.copy(currentTrack = resolved) else st
                            }
                        }
                    }
                }
            }
        }
    }

    private fun buildPlayerListener(): Player.Listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (_playback.value.currentTrack?.streamUrl?.isNotBlank() == true) {
                _playback.update { it.copy(isPlaying = isPlaying) }
                updateSensorBindings()
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            _playback.update { it.copy(isBuffering = playbackState == Player.STATE_BUFFERING) }
            if (playbackState == Player.STATE_ENDED) {
                handleTrackCompleted()
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            val current = _playback.value.currentTrack ?: return
            if (fallbackAttemptedTrackId != current.id && !preferences.value.offlineFirstMode) {
                fallbackAttemptedTrackId = current.id
                showBanner("Re-routing live stream via auto-fallback...")
                startUnderlyingPlayer(current, forceFallback = true)
            } else {
                _playback.update { it.copy(isPlaying = false, isBuffering = false) }
                showBanner("Stream failed: ${error.localizedMessage ?: "check connection"}")
            }
        }
    }

    @OptIn(UnstableApi::class)
    private fun getOrCreateDirectPlayer(): ExoPlayer {
        directPlayer?.let { return it }
        val simpleCache = ZyvenPlaybackService.getOrCreateSimpleCache(app)
        val okHttpFactory = OkHttpDataSource.Factory(app.networkClient.okHttpClient)
        val upstreamFactory = DefaultDataSource.Factory(app, okHttpFactory)
        val cacheDataSourceFactory = CacheDataSource.Factory()
            .setCache(simpleCache)
            .setUpstreamDataSourceFactory(upstreamFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)

        val renderersFactory = object : DefaultRenderersFactory(app) {
            override fun buildAudioSink(
                context: android.content.Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setAudioProcessors(arrayOf(ZyvenPlaybackService.sharedDspProcessor))
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .build()
            }
        }

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        return ExoPlayer.Builder(app, renderersFactory)
            .setMediaSourceFactory(DefaultMediaSourceFactory(cacheDataSourceFactory))
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
            .also { player ->
                val prefs = preferences.value
                player.playbackParameters = PlaybackParameters(prefs.playbackSpeed, prefs.playbackPitch)
                player.addListener(buildPlayerListener())
                directPlayer = player
            }
    }

    private fun activePlayer(): Player = mediaController ?: getOrCreateDirectPlayer()

    @OptIn(UnstableApi::class)
    private fun connectMediaSessionAsync() {
        runCatching {
            val token = SessionToken(app, ComponentName(app, ZyvenPlaybackService::class.java))
            val future = MediaController.Builder(app, token).buildAsync()
            future.addListener(
                {
                    runCatching {
                        val ctrl = future.get()
                        mediaController = ctrl
                        ctrl.addListener(buildPlayerListener())
                        val prefs = preferences.value
                        ctrl.playbackParameters = PlaybackParameters(prefs.playbackSpeed, prefs.playbackPitch)
                    }
                },
                MoreExecutors.directExecutor()
            )
        }
    }

    @OptIn(UnstableApi::class)
    private fun observeDspPreferences() {
        viewModelScope.launch {
            preferences.collect { prefs ->
                ZyvenPlaybackService.sharedDspProcessor.apply {
                    eqEnabled = prefs.eqEnabled
                    replayGainEnabled = prefs.replayGainEnabled
                    preampDb = prefs.replayGainPreampDb
                    eqBandsDb = prefs.eqBandsDb
                }
                val params = PlaybackParameters(prefs.playbackSpeed, prefs.playbackPitch)
                mediaController?.playbackParameters = params
                directPlayer?.playbackParameters = params
                updateSensorBindings()
            }
        }
    }

    private fun updateSensorBindings() {
        val prefs = preferences.value
        sensors.updateBindings(
            isPlaying = _playback.value.isPlaying,
            strideSyncEnabled = prefs.strideSyncEnabled,
            faceDownSleepEnabled = prefs.faceDownSleepEnabled,
            pocketChordEnabled = prefs.pocketChordEnabled
        )
    }

    // --- Navigation & Sheet Routing ---
    fun navigateTo(screen: PrimaryScreen) {
        if (_currentScreen.value != screen) {
            haptics.tickWatchCrown()
            _currentScreen.value = screen
        }
    }

    fun toggleDeckAndVault() {
        haptics.tickWatchCrown()
        _currentScreen.value = when (_currentScreen.value) {
            PrimaryScreen.DECK -> PrimaryScreen.VAULT
            else -> PrimaryScreen.DECK
        }
    }

    fun openSearchVault() {
        haptics.tickWatchCrown()
        _currentScreen.value = PrimaryScreen.VAULT
        _searchFocusTrigger.update { it + 1 }
    }

    fun openSheet(sheet: ActiveSheet) {
        haptics.machinedClick()
        _activeSheet.value = sheet
        if (sheet == ActiveSheet.FullPlayer) {
            _playback.value.currentTrack?.let { loadTrackIntelligenceAsync(it) }
        }
    }

    fun closeSheet() {
        if (_activeSheet.value == ActiveSheet.VoiceLive) {
            stopVoiceConversation()
        }
        _activeSheet.value = ActiveSheet.None
    }

    fun scrollCurrentToTop() {
        haptics.tickWatchCrown()
        _scrollTopTrigger.update { it + 1 }
    }

    fun toggleDayNightInstant(currentlyDark: Boolean) {
        haptics.machinedClick()
        viewModelScope.launch {
            prefsRepo.toggleDayNight(currentlyDark)
            showBanner(if (currentlyDark) "Day Mode enabled" else "Night OLED enabled")
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        haptics.machinedClick()
        viewModelScope.launch { prefsRepo.setThemeMode(mode) }
    }

    // --- Vault Controls ---
    fun setVaultTab(tab: VaultTab) {
        haptics.tickWatchCrown()
        _vaultTab.value = tab
    }

    fun cycleSortOrder() {
        haptics.tickWatchCrown()
        val entries = SortOrder.entries
        val next = entries[(entries.indexOf(_sortOrder.value) + 1) % entries.size]
        _sortOrder.value = next
        showBanner("Sorted by ${next.label}")
    }

    fun cycleGridMode() {
        haptics.tickWatchCrown()
        val entries = VaultGridMode.entries
        val next = entries[(entries.indexOf(_vaultGridMode.value) + 1) % entries.size]
        _vaultGridMode.value = next
        val label = when (next) {
            VaultGridMode.THREE_COL -> "3-Column Mosaic"
            VaultGridMode.TWO_COL -> "2-Column Gallery"
            VaultGridMode.FOLDERS -> "Direct Folder Browser"
        }
        showBanner(label)
    }

    fun jumpToFoldersMode() {
        haptics.machinedClick()
        _vaultGridMode.value = VaultGridMode.FOLDERS
        showBanner("Direct Folder Browser")
    }

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
        searchNetworkJob?.cancel()
        if (query.trim().length >= 2) {
            searchNetworkJob = viewModelScope.launch(Dispatchers.IO) {
                delay(420)
                repository.searchOnlineUnifiedAsync(query, preferences.value.offlineFirstMode)
            }
        }
    }

    // --- 3D Deck & Vinyl B-Side Flip ---
    fun onDeckSnappedTo(index: Int, tracks: List<TrackEntity>) {
        if (tracks.isEmpty()) return
        val clamped = index.coerceIn(0, tracks.lastIndex)
        if (_deckIndex.value != clamped) {
            haptics.tickWatchCrown()
            _deckIndex.value = clamped
            _isBsideFlipped.value = false
            val selected = tracks[clamped]
            _playback.update {
                it.copy(
                    currentTrack = selected,
                    queue = tracks,
                    currentIndex = clamped,
                    durationMs = selected.durationMs.coerceAtLeast(180_000L),
                    positionMs = 0L
                )
            }
            loadTrackIntelligenceAsync(selected)
        }
    }

    fun toggleBsideFlip() {
        haptics.machinedClick()
        val next = !_isBsideFlipped.value
        _isBsideFlipped.value = next
        if (next) {
            _playback.value.currentTrack?.let { loadTrackIntelligenceAsync(it) }
        }
    }

    private fun loadTrackIntelligenceAsync(track: TrackEntity) {
        viewModelScope.launch {
            // Parallel async processing: FFT Forensics on Dispatchers.Default + LRCLIB cached lyrics on Dispatchers.IO
            launch {
                val report = AudioForensicsEngine.analyzeTrackAsync(track)
                _forensicsReport.value = report
            }
            launch {
                val lrc = repository.getOrFetchLyricsAsync(track, preferences.value.offlineFirstMode)
                _lyricsLines.value = LrcParser.parse(lrc.syncedLrc)
            }
        }
    }

    // --- Playback & Haptic Flywheel ---
    fun playTrack(track: TrackEntity, customQueue: List<TrackEntity>? = null) {
        haptics.machinedClick()
        memoryReelJob?.cancel()
        fallbackAttemptedTrackId = null
        val activeQueue = customQueue ?: allTracks.value.ifEmpty { listOf(track) }
        val idx = activeQueue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        _deckIndex.value = idx
        _playback.update {
            it.copy(
                currentTrack = track,
                queue = activeQueue,
                currentIndex = idx,
                isPlaying = true,
                isBuffering = track.streamUrl.isBlank(),
                positionMs = 0L,
                durationMs = track.durationMs.coerceAtLeast(180_000L),
                isMemoryReelPlaying = false,
                activeCapsuleId = null
            )
        }
        _hasRequestedNotif.value = true
        viewModelScope.launch { repository.recordPlayAsync(track.id) }
        loadTrackIntelligenceAsync(track)
        startUnderlyingPlayer(track, forceFallback = false)
        updateSensorBindings()
    }

    fun playPlaylist(playlist: PlaylistEntity) {
        val pool = allTracks.value
        if (pool.isEmpty()) return
        val ordered = when {
            playlist.isSmart && playlist.smartRule.contains("FLAC", true) ->
                pool.filter { it.codec == "FLAC" }.ifEmpty { pool }
            playlist.isSmart && playlist.smartRule.contains("BPM", true) ->
                pool.sortedByDescending { it.bpm }
            else -> {
                val offset = kotlin.math.abs(playlist.id.hashCode()) % pool.size
                pool.drop(offset) + pool.take(offset)
            }
        }
        playTrack(ordered.first(), ordered)
        showBanner("Playing ${playlist.title}")
    }

    fun togglePlayPause() {
        haptics.machinedClick()
        val current = _playback.value
        val track = current.currentTrack ?: allTracks.value.firstOrNull() ?: return
        val nextPlaying = !current.isPlaying
        _playback.update { it.copy(currentTrack = track, isPlaying = nextPlaying) }
        if (nextPlaying) {
            _hasRequestedNotif.value = true
            val player = activePlayer()
            if (track.streamUrl.isBlank() || player.mediaItemCount == 0) {
                startUnderlyingPlayer(track, forceFallback = false)
            } else {
                player.play()
                startPlaybackTicker()
            }
        } else {
            playbackLoadJob?.cancel()
            mediaController?.pause()
            directPlayer?.pause()
            playbackTickerJob?.cancel()
        }
        updateSensorBindings()
    }

    fun skipNext() {
        haptics.lowTickDetent()
        val st = _playback.value
        val q = st.queue.ifEmpty { allTracks.value }
        if (q.isEmpty()) return
        val nextIdx = (st.currentIndex + 1) % q.size
        playTrack(q[nextIdx], q)
    }

    fun skipPrevious() {
        haptics.lowTickDetent()
        val st = _playback.value
        val q = st.queue.ifEmpty { allTracks.value }
        if (q.isEmpty()) return
        if (st.positionMs > 4_000L) {
            seekTo(0L)
            return
        }
        val prevIdx = if (st.currentIndex - 1 < 0) q.lastIndex else st.currentIndex - 1
        playTrack(q[prevIdx], q)
    }

    fun seekTo(positionMs: Long) {
        val dur = _playback.value.durationMs.coerceAtLeast(1000L)
        val clamped = positionMs.coerceIn(0L, dur)
        _playback.update { it.copy(positionMs = clamped) }
        if (_playback.value.currentTrack?.streamUrl?.isNotBlank() == true) {
            activePlayer().seekTo(clamped)
        }
    }

    /**
     * Weighted Haptic Flywheel Scrubber:
     * Angular velocity > 2.5 rad/s -> 10s steps with PRIMITIVE_LOW_TICK
     * Slower rotation -> 0.25s micro-scrubs with PRIMITIVE_TICK
     */
    fun onFlywheelRotate(deltaAngleRad: Float, angularVelocityRadPerSec: Float) {
        val fast = kotlin.math.abs(angularVelocityRadPerSec) > 2.5f
        val sign = if (deltaAngleRad >= 0f) 1L else -1L
        val stepMs = if (fast) 10_000L else 250L
        if (fast) haptics.lowTickDetent() else haptics.tickWatchCrown()

        val st = _playback.value
        val base = if (st.flywheelScrubbing) st.flywheelPreviewMs else st.positionMs
        val nextMs = (base + sign * stepMs).coerceIn(0L, st.durationMs.coerceAtLeast(1000L))
        _playback.update {
            it.copy(
                flywheelScrubbing = true,
                flywheelPreviewMs = nextMs,
                positionMs = nextMs
            )
        }
    }

    fun onFlywheelRelease() {
        val target = _playback.value.flywheelPreviewMs
        _playback.update { it.copy(flywheelScrubbing = false) }
        seekTo(target)
    }

    private fun startUnderlyingPlayer(track: TrackEntity, forceFallback: Boolean = false) {
        playbackLoadJob?.cancel()
        playbackLoadJob = viewModelScope.launch {
            _playback.update { it.copy(isBuffering = true) }
            val resolved = repository.ensurePlayableStreamAsync(
                track = track,
                forceFallback = forceFallback,
                offlineOnly = preferences.value.offlineFirstMode
            )

            // Guard against stale async resolution if user skipped tracks while resolving
            if (_playback.value.currentTrack?.id != track.id) return@launch

            if (resolved.streamUrl.isNotBlank()) {
                _playback.update { it.copy(currentTrack = resolved) }
                val player = activePlayer()
                // Avoid double audio if directPlayer was created earlier and mediaController is now connected
                if (player === mediaController) {
                    directPlayer?.pause()
                }
                val item = MediaItem.Builder()
                    .setMediaId(resolved.id)
                    .setUri(resolved.streamUrl)
                    .setMediaMetadata(
                        MediaMetadata.Builder()
                            .setTitle(resolved.title)
                            .setArtist(resolved.artist)
                            .setAlbumTitle(resolved.album)
                            .build()
                    )
                    .build()
                player.setMediaItem(item)
                player.prepare()
                player.play()
                _playback.update { it.copy(isPlaying = true, isBuffering = false) }
            } else {
                mediaController?.pause()
                directPlayer?.pause()
                _playback.update { it.copy(isBuffering = false) }
                if (preferences.value.offlineFirstMode) {
                    showBanner("Offline-Only mode: pin track or disable offline lock to stream")
                } else {
                    showBanner("Live stream unreachable — check internet connection")
                }
            }
            startPlaybackTicker()
        }
    }

    private fun startPlaybackTicker() {
        playbackTickerJob?.cancel()
        playbackTickerJob = viewModelScope.launch {
            while (isActive && _playback.value.isPlaying) {
                delay(250L)
                val st = _playback.value
                val track = st.currentTrack ?: continue
                val player = mediaController ?: directPlayer
                if (track.streamUrl.isNotBlank() && player?.isPlaying == true) {
                    val pos = player.currentPosition.coerceAtLeast(0L)
                    val playerDur = player.duration
                    val dur = if (playerDur > 1000L) playerDur else st.durationMs.coerceAtLeast(1000L)
                    _playback.update { it.copy(positionMs = pos, durationMs = dur, isBuffering = false) }
                } else if (!st.flywheelScrubbing && track.streamUrl.isBlank()) {
                    val speed = preferences.value.playbackSpeed
                    val nextPos = st.positionMs + (250f * speed).toLong()
                    if (nextPos >= st.durationMs && st.durationMs > 0L) {
                        handleTrackCompleted()
                    } else {
                        _playback.update { it.copy(positionMs = nextPos) }
                    }
                }
            }
        }
    }

    private fun handleTrackCompleted() {
        val prefs = preferences.value
        if (prefs.faceDownSleepEnabled && sensors.telemetry.value.isDeviceFaceDown) {
            // Face-Down Album-End Sleep: gracefully stop after fade
            _playback.update { it.copy(isPlaying = false, positionMs = 0L) }
            mediaController?.pause()
            directPlayer?.pause()
            showBanner("Face-Down Sleep: playback gently paused")
            updateSensorBindings()
            return
        }
        skipNext()
    }

    // --- Lyria 3 AI Music Studio (30s Clip / Full Track) ---
    fun generateMusicWithLyria(prompt: String, mode: LyriaDurationMode, bpm: Int) {
        haptics.machinedClick()
        val clean = prompt.trim()
        if (clean.isEmpty()) {
            _musicGenState.value = MusicGenUiState.Error("Describe a mood, genre, or instrumentation first.")
            return
        }
        _musicGenState.value = MusicGenUiState.Generating(mode = mode, prompt = clean)
        viewModelScope.launch {
            val result = lyriaEngine.generateMusicTrack(prompt = clean, mode = mode, bpmHint = bpm)
            result.onSuccess { (track, notes) ->
                repository.saveGeneratedMusicTrackAsync(track)
                _musicGenState.value = MusicGenUiState.Success(track = track, notes = notes)
                playTrack(track, listOf(track) + allTracks.value)
                showBanner("Lyria generated: ${track.title}")
            }.onFailure { err ->
                _musicGenState.value = MusicGenUiState.Error(
                    err.localizedMessage ?: "Lyria music generation failed. Please retry."
                )
            }
        }
    }

    fun resetMusicGenState() {
        _musicGenState.value = MusicGenUiState.Idle
    }

    // --- Multimodal Smart Search & Match (Vibe Text + Cover Art + Now Playing) ---
    fun runSmartMatchByVibeOrImage(vibeText: String, bitmap: Bitmap?) {
        haptics.machinedClick()
        val clean = vibeText.trim()
        if (clean.isEmpty() && bitmap == null) {
            _smartMatchState.value = SmartMatchUiState.Error("Enter a vibe prompt, pick cover art, or match the current track.")
            return
        }
        val queryLabel = when {
            bitmap != null && clean.isNotEmpty() -> "Art + \"$clean\""
            bitmap != null -> "Cover Art Visual Match"
            else -> "\"$clean\""
        }
        _smartMatchState.value = SmartMatchUiState.Matching("Analyzing $queryLabel via Gemini...")

        viewModelScope.launch {
            val result = smartMatchEngine.computeMultimodalQueryEmbedding(vibeText = clean, coverArtBitmap = bitmap)
            result.onSuccess { (targetVec, summary, keywords) ->
                // Enrich candidate catalog with fresh online tracks matching the semantic keywords
                val onlineMatches = if (!preferences.value.offlineFirstMode && keywords.isNotBlank()) {
                    repository.searchOnlineUnifiedAsync(keywords, offlineOnly = false)
                } else {
                    emptyList()
                }
                val pool = (allTracks.value + onlineMatches).distinctBy { it.id }
                val cachedMap = repository.getAllEmbeddingsAsync().associateBy { it.trackId }

                // Persist acoustic embeddings into Room for instant future cosine lookups
                val missing = pool.filter { it.id !in cachedMap }.map { t ->
                    TrackEmbeddingEntity(
                        trackId = t.id,
                        vectorCsv = SmartMatchEngine.vectorToCsv(SmartMatchEngine.deriveAcousticVectorForTrack(t)),
                        vibeSummary = "${t.codec} ${t.bpm} BPM"
                    )
                }
                if (missing.isNotEmpty()) {
                    repository.upsertEmbeddingsAsync(missing)
                }
                val fullMap = cachedMap + missing.associateBy { it.trackId }
                val ranked = smartMatchEngine.rankTracksByCosineSimilarity(
                    targetVector = targetVec,
                    tracks = pool,
                    cachedEmbeddings = fullMap
                ).take(12)

                _smartMatchState.value = SmartMatchUiState.Results(
                    queryLabel = queryLabel,
                    vibeSummary = summary,
                    matches = ranked
                )
            }.onFailure { err ->
                _smartMatchState.value = SmartMatchUiState.Error(
                    err.localizedMessage ?: "Smart Match failed. Verify connection and try again."
                )
            }
        }
    }

    fun runSmartMatchForCurrentTrack() {
        haptics.machinedClick()
        val current = _playback.value.currentTrack ?: allTracks.value.firstOrNull()
        if (current == null) {
            _smartMatchState.value = SmartMatchUiState.Error("Play a track first to match similar music.")
            return
        }
        _smartMatchState.value = SmartMatchUiState.Matching("Matching sonic signature of ${current.title}...")
        viewModelScope.launch {
            val onlineRelated = if (!preferences.value.offlineFirstMode) {
                repository.searchOnlineUnifiedAsync(current.artist, offlineOnly = false)
            } else {
                emptyList()
            }
            val pool = (allTracks.value + onlineRelated).distinctBy { it.id }
            val cachedMap = repository.getAllEmbeddingsAsync().associateBy { it.trackId }
            val targetVec = cachedMap[current.id]?.let { SmartMatchEngine.parseVectorCsv(it.vectorCsv) }
                ?: SmartMatchEngine.deriveAcousticVectorForTrack(current)

            val missing = pool.filter { it.id !in cachedMap }.map { t ->
                TrackEmbeddingEntity(
                    trackId = t.id,
                    vectorCsv = SmartMatchEngine.vectorToCsv(SmartMatchEngine.deriveAcousticVectorForTrack(t)),
                    vibeSummary = "${t.codec} ${t.bpm} BPM"
                )
            }
            if (missing.isNotEmpty()) {
                repository.upsertEmbeddingsAsync(missing)
            }
            val fullMap = cachedMap + missing.associateBy { it.trackId }
            val ranked = smartMatchEngine.rankTracksByCosineSimilarity(
                targetVector = targetVec,
                tracks = pool,
                cachedEmbeddings = fullMap,
                excludeTrackId = current.id
            ).take(12)

            _smartMatchState.value = SmartMatchUiState.Results(
                queryLabel = "Similar to ${current.title}",
                vibeSummary = "${current.artist} • ${current.bpm} BPM • Cosine Acoustic Match",
                matches = ranked
            )
        }
    }

    fun resetSmartMatchState() {
        _smartMatchState.value = SmartMatchUiState.Idle
    }

    // --- Gemini 4 Live Real-Time Voice DJ ---
    @android.annotation.SuppressLint("MissingPermission")
    fun startVoiceConversation() {
        haptics.machinedClick()
        // Pause active playback so duplex microphone input stays crystal clear
        if (_playback.value.isPlaying) {
            togglePlayPause()
        }
        val cur = _playback.value.currentTrack
        val ctx = if (cur != null) "${cur.title} by ${cur.artist} (${cur.bpm} BPM, ${cur.codec})" else "ZYVÉN Music"
        voiceLiveEngine.startLiveConversation(ctx)
    }

    fun sendVoiceQuickPrompt(prompt: String) {
        haptics.tickWatchCrown()
        voiceLiveEngine.sendQuickTextPrompt(prompt)
    }

    fun stopVoiceConversation() {
        voiceLiveEngine.stopLiveConversation(resetState = true)
    }

    // --- 2D Sonic Gravity Field ---
    fun updateGravityReticle(x: Float, y: Float) {
        haptics.tickWatchCrown()
        viewModelScope.launch {
            prefsRepo.setGravityCoords(x, y)
            val cadence = sensors.telemetry.value.liveCadenceBpm.takeIf { it > 0 && preferences.value.strideSyncEnabled }
            val reRanked = SonicGravityEngine.rankTracksByGravity(allTracks.value, x, y, cadence)
            if (reRanked.isNotEmpty()) {
                val cur = _playback.value.currentTrack
                val finalQueue = if (cur != null) {
                    listOf(cur) + reRanked.filterNot { it.id == cur.id }
                } else reRanked
                _playback.update { it.copy(queue = finalQueue, currentIndex = 0) }
            }
        }
    }

    // --- Sonic Polaroids & Memory Reel ---
    fun captureSonicCapsule(note: String = "") {
        val st = _playback.value
        val track = st.currentTrack ?: return
        haptics.machinedClick()
        val start = st.positionMs.coerceAtLeast(0L)
        val end = (start + 15_000L).coerceAtMost(st.durationMs.coerceAtLeast(15_000L))
        val activeIdx = LrcParser.activeLineIndex(_lyricsLines.value, start)
        val snippet = _lyricsLines.value.getOrNull(activeIdx)?.text
            ?: "Captured 15s lossless moment from ${track.title}"
        val capsule = SonicCapsuleEntity(
            id = "cap_${UUID.randomUUID().toString().take(8)}",
            trackId = track.id,
            trackTitle = track.title,
            artistName = track.artist,
            artworkSeed = track.artworkSeed,
            startMs = start,
            endMs = end,
            lyricSnippet = snippet,
            note = note.ifBlank { "Saved at ${com.example.audio.FormatUtils.formatTimestamp(start)}" },
            bpm = track.bpm,
            codecLabel = "${track.codec} ${track.bitDepth}-BIT / ${track.sampleRateHz / 1000}KHZ"
        )
        viewModelScope.launch {
            repository.saveSonicCapsuleAsync(capsule)
            showBanner("Sonic Polaroid locked (${com.example.audio.FormatUtils.formatTimestamp(start)})")
        }
    }

    fun playMemoryReel() {
        val list = capsules.value
        if (list.isEmpty()) {
            showBanner("Capture a Sound Capsule first")
            return
        }
        haptics.machinedClick()
        memoryReelJob?.cancel()
        memoryReelJob = viewModelScope.launch {
            showBanner("Playing Memory Reel (${list.size} capsules • 2.5s crossfade)")
            for (cap in list) {
                val track = allTracks.value.find { it.id == cap.trackId } ?: allTracks.value.firstOrNull() ?: continue
                _playback.update {
                    it.copy(
                        currentTrack = track,
                        isPlaying = true,
                        positionMs = cap.startMs,
                        durationMs = track.durationMs.coerceAtLeast(cap.endMs),
                        isMemoryReelPlaying = true,
                        activeCapsuleId = cap.id
                    )
                }
                startPlaybackTicker()
                val segMs = (cap.endMs - cap.startMs).coerceIn(4_000L, 15_000L)
                delay(segMs)
            }
            _playback.update { it.copy(isMemoryReelPlaying = false, activeCapsuleId = null) }
            showBanner("Memory Reel complete")
        }
    }

    fun deleteCapsule(id: String) {
        viewModelScope.launch { repository.deleteSonicCapsuleAsync(id) }
    }

    // --- Offline Cache, Downloads, Sync, Local Scan, Plugins, Backup ---
    fun syncOnlineNow() {
        haptics.machinedClick()
        viewModelScope.launch {
            _isSyncingOnline.value = true
            val count = repository.refreshOnlineFeedsAsync(force = true, offlineOnly = false)
            _isSyncingOnline.value = false
            showBanner(if (count > 0) "Synced $count tracks into offline Room cache" else "Serving cached offline library")
        }
    }

    fun pinTrackOffline(track: TrackEntity) {
        haptics.machinedClick()
        viewModelScope.launch {
            showBanner("Caching ${track.title} offline...")
            repository.pinTrackOfflineAsync(track)
            showBanner("Pinned ${track.title} offline")
        }
    }

    fun removeOfflineTrack(trackId: String) {
        viewModelScope.launch {
            repository.removeOfflineCacheAsync(trackId)
            showBanner("Evicted track from offline cache")
        }
    }

    fun togglePauseDownloads() {
        haptics.machinedClick()
        val paused = repository.togglePauseAllDownloads()
        showBanner(if (paused) "All downloads paused" else "Downloads resumed")
    }

    fun setCacheCapMb(capMb: Long) {
        haptics.tickWatchCrown()
        viewModelScope.launch {
            prefsRepo.setCacheCapMb(capMb)
            repository.clearExpiredAndEnforceCapAsync(capMb)
            val label = if (capMb >= 1024L) "${capMb / 1024L}GB" else "${capMb}MB"
            showBanner("SimpleCache cap set to $label")
        }
    }

    fun scanLocalStorage(folderFilter: String = "") {
        haptics.machinedClick()
        viewModelScope.launch {
            val count = repository.scanLocalAudioFilesAsync(folderFilter)
            showBanner(if (count > 0) "Indexed $count local audio tracks" else "No local audio files found in MediaStore")
        }
    }

    // --- DSP & Signal Chain Actions ---
    fun toggleEqBypass() {
        haptics.machinedClick()
        viewModelScope.launch {
            val next = !preferences.value.eqEnabled
            prefsRepo.setEqEnabled(next)
            showBanner(if (next) "DSP EQ Engaged" else "DSP EQ Bypassed (Bit-Perfect)")
        }
    }

    fun updateEqBand(index: Int, gainDb: Float) {
        val list = preferences.value.eqBandsDb.toMutableList()
        if (index in list.indices) {
            list[index] = gainDb.coerceIn(-12f, 12f)
            viewModelScope.launch { prefsRepo.setEqBands(list) }
        }
    }

    fun applyAutoEqPreset(preset: AutoEqPreset) {
        haptics.machinedClick()
        viewModelScope.launch {
            prefsRepo.setAutoEqPreset(preset.name, preset.bandsDb)
            showBanner("AutoEQ: ${preset.name}")
        }
    }

    fun setOutputProfile(profile: AudioOutputProfile) {
        haptics.tickWatchCrown()
        viewModelScope.launch { prefsRepo.setOutputProfile(profile) }
    }

    fun setReplayGain(enabled: Boolean, preampDb: Float) {
        viewModelScope.launch { prefsRepo.setReplayGain(enabled, preampDb) }
    }

    fun setSmartCrossfade(enabled: Boolean, sec: Float, silenceTrim: Boolean) {
        viewModelScope.launch { prefsRepo.setSmartCrossfade(enabled, sec, silenceTrim) }
    }

    fun toggleSmartCrossfadeQuick() {
        haptics.machinedClick()
        val p = preferences.value
        viewModelScope.launch {
            val next = !p.smartCrossfadeEnabled
            prefsRepo.setSmartCrossfade(next, p.smartCrossfadeSec, p.silenceTrimEnabled)
            showBanner(if (next) "Smart Bridge Crossfade ON" else "Smart Bridge Crossfade OFF")
        }
    }

    fun setSpeedPitch(speed: Float, pitch: Float) {
        viewModelScope.launch { prefsRepo.setSpeedPitch(speed, pitch) }
    }

    fun setSensorOption(stride: Boolean? = null, faceDown: Boolean? = null, pocket: Boolean? = null) {
        haptics.tickWatchCrown()
        viewModelScope.launch {
            prefsRepo.setSensorFlags(stride, faceDown, pocket)
        }
    }

    fun setOfflineFirstMode(enabled: Boolean) {
        haptics.tickWatchCrown()
        viewModelScope.launch {
            prefsRepo.setOfflineFirstMode(enabled)
            showBanner(if (enabled) "Offline-Only Mode ON" else "Hybrid Cache + Online Mode ON")
        }
    }

    fun setScrobbleListenBrainz(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setScrobbleListenBrainz(enabled) }
    }

    fun connectSource(label: String) {
        haptics.machinedClick()
        viewModelScope.launch {
            prefsRepo.setConnectedSourceLabel(label)
            showBanner("Active source: $label")
            if (label.contains("Audius", true) || label.contains("Radio", true)) {
                syncOnlineNow()
            }
        }
    }

    fun savePluginJson(json: String) {
        viewModelScope.launch {
            prefsRepo.setPluginJson(json)
            showBanner("MusicSourcePlugin JSON saved")
        }
    }

    // --- Library & Queue Mutations ---
    fun toggleLikeTrack(track: TrackEntity) {
        haptics.tickWatchCrown()
        viewModelScope.launch {
            repository.toggleLikeAsync(track.id, track.isLiked)
        }
    }

    fun quickAddCurrentToPlaylist() {
        val track = _playback.value.currentTrack ?: return
        val target = allPlaylists.value.firstOrNull { it.section == "USER" } ?: allPlaylists.value.firstOrNull() ?: return
        haptics.machinedClick()
        viewModelScope.launch {
            repository.addTrackToPlaylistAsync(target.id, track.id)
            showBanner("Added ${track.title} to ${target.title}")
        }
    }

    fun createPlaylist(title: String, subtitle: String, isSmart: Boolean, rule: String) {
        haptics.machinedClick()
        viewModelScope.launch {
            val created = repository.createPlaylistAsync(title, subtitle, isSmart, rule)
            showBanner("Created ${created.title}")
        }
    }

    fun importStreamUrl(url: String, title: String, artist: String) {
        haptics.machinedClick()
        viewModelScope.launch {
            val added = repository.importStreamUrlAsync(url, title, artist)
            playTrack(added)
            showBanner("Imported ${added.title}")
        }
    }

    fun updateTrackTags(trackId: String, title: String, artist: String, album: String, year: Int) {
        haptics.machinedClick()
        viewModelScope.launch {
            repository.updateTrackTagsAsync(trackId, title, artist, album, year)
            showBanner("Updated embedded tags")
        }
    }

    fun addTrackToQueue(track: TrackEntity) {
        haptics.tickWatchCrown()
        _playback.update { st ->
            val updated = st.queue.toMutableList().apply { add(track) }
            st.copy(queue = updated)
        }
        showBanner("Queued ${track.title}")
    }

    fun saveCurrentQueueSnapshot(name: String) {
        haptics.machinedClick()
        val st = _playback.value
        viewModelScope.launch {
            repository.saveQueueAsync(name, st.queue.map { it.id }, st.currentIndex)
            showBanner("Saved queue \"$name\"")
        }
    }

    fun loadSavedQueue(queueEntity: QueueEntity) {
        haptics.machinedClick()
        val ids = queueEntity.trackIdsCsv.split(",").filter { it.isNotBlank() }
        val map = allTracks.value.associateBy { it.id }
        val resolved = ids.mapNotNull { map[it] }
        if (resolved.isNotEmpty()) {
            val idx = queueEntity.currentIndex.coerceIn(0, resolved.lastIndex)
            playTrack(resolved[idx], resolved)
            showBanner("Switched to ${queueEntity.name}")
        }
    }

    fun deleteSavedQueue(queueId: String) {
        viewModelScope.launch { repository.deleteQueueAsync(queueId) }
    }

    suspend fun exportBackupJson(): String = repository.exportLibraryBackupJsonAsync()

    fun importBackupOrM3u(raw: String) {
        viewModelScope.launch {
            val count = repository.importLibraryBackupOrM3uAsync(raw)
            showBanner("Imported $count tracks from backup/M3U8")
        }
    }

    fun showBanner(msg: String) {
        _statusBanner.value = msg
        viewModelScope.launch {
            delay(2600)
            if (_statusBanner.value == msg) _statusBanner.value = null
        }
    }

    fun consumeNotificationPromptFlag() {
        _hasRequestedNotif.value = false
    }

    override fun onCleared() {
        sensors.unregisterAll()
        voiceLiveEngine.stopLiveConversation(resetState = false)
        playbackTickerJob?.cancel()
        playbackLoadJob?.cancel()
        mediaController?.release()
        directPlayer?.release()
        super.onCleared()
    }
}
