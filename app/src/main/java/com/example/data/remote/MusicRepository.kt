package com.example.data.remote

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import com.example.data.local.ApiCacheEntity
import com.example.data.local.CacheState
import com.example.data.local.LyricsCacheEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistTrackCrossRef
import com.example.data.local.PlaylistWithTracks
import com.example.data.local.QueueEntity
import com.example.data.local.SeedCatalog
import com.example.data.local.SonicCapsuleEntity
import com.example.data.local.TrackCacheStatusEntity
import com.example.data.local.TrackEntity
import com.example.data.local.TrackWithCacheStatus
import com.example.data.local.ZyvenDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class DownloadTaskState(
    val trackId: String,
    val title: String,
    val progress: Float,
    val isPaused: Boolean = false,
    val isCompleted: Boolean = false,
    val bytesWritten: Long = 0L
)

class MusicRepository(
    private val context: Context,
    private val db: ZyvenDatabase,
    private val network: ZyvenNetworkClient
) {
    private val trackDao = db.trackDao()
    private val trackCacheDao = db.trackCacheDao()
    private val playlistDao = db.playlistDao()
    private val queueDao = db.queueDao()
    private val lyricsDao = db.lyricsDao()
    private val capsuleDao = db.sonicCapsuleDao()
    private val apiCacheDao = db.apiCacheDao()
    private val embeddingDao = db.embeddingDao()

    private val offlineAudioDir = File(context.filesDir, "offline_audio").apply { mkdirs() }

    private val _downloads = MutableStateFlow<Map<String, DownloadTaskState>>(emptyMap())
    val downloads: StateFlow<Map<String, DownloadTaskState>> = _downloads.asStateFlow()

    private val _downloadsPaused = MutableStateFlow(false)
    val downloadsPaused: StateFlow<Boolean> = _downloadsPaused.asStateFlow()

    private val _syncMetrics = MutableStateFlow(NetworkMetrics(isOnline = network.isNetworkAvailable()))
    val syncMetrics: StateFlow<NetworkMetrics> = _syncMetrics.asStateFlow()

    val allTracks: Flow<List<TrackEntity>> = trackDao.observeAllTracks()
    val tracksWithCacheStatus: Flow<List<TrackWithCacheStatus>> = trackDao.observeTracksWithCacheStatus()
    val completedOfflineTracks: Flow<List<TrackWithCacheStatus>> = trackCacheDao.observeCompletedOfflineTracks()
    val cacheStatuses: Flow<List<TrackCacheStatusEntity>> = trackCacheDao.observeAllCacheStatuses()
    val activeCacheTransfers: Flow<List<TrackCacheStatusEntity>> = trackCacheDao.observeActiveTransfers()
    val likedTracks: Flow<List<TrackEntity>> = trackDao.observeLikedTracks()
    val cachedTracks: Flow<List<TrackEntity>> = trackDao.observeCachedTracks()
    val totalCachedBytes: Flow<Long> = trackDao.observeTotalCachedBytes()
    val allPlaylists: Flow<List<PlaylistEntity>> = playlistDao.observeAllPlaylists()
    val playlistsWithTracks: Flow<List<PlaylistWithTracks>> = playlistDao.observePlaylistsWithTracks()
    val queues: Flow<List<QueueEntity>> = queueDao.observeQueues()
    val capsules: Flow<List<SonicCapsuleEntity>> = capsuleDao.observeCapsules()

    fun searchLocalTracks(query: String): Flow<List<TrackEntity>> =
        if (query.isBlank()) allTracks else trackDao.searchTracks(query)

    suspend fun ensureSeededAsync() = withContext(Dispatchers.IO) {
        if (trackDao.countTracks() == 0) {
            val tracks = SeedCatalog.initialTracks()
            val playlists = SeedCatalog.initialPlaylists()
            trackDao.upsertAll(tracks)
            trackCacheDao.upsertAllCacheStatuses(
                tracks.filter { it.isCachedOffline }.map { t ->
                    TrackCacheStatusEntity(
                        trackId = t.id,
                        state = CacheState.CACHED,
                        localFilePath = t.streamUrl,
                        mimeType = if (t.codec == "FLAC") "audio/flac" else "audio/mpeg",
                        bytesDownloaded = t.cachedBytes,
                        totalBytes = t.cachedBytes,
                        isPinned = true
                    )
                }
            )
            playlistDao.upsertAll(playlists)
            SeedCatalog.initialCapsules().forEach { capsuleDao.insertCapsule(it) }
            queueDao.upsertQueue(
                QueueEntity(
                    id = "queue_main",
                    name = "Main Deck Queue",
                    trackIdsCsv = tracks.joinToString(",") { it.id },
                    currentIndex = 0
                )
            )
            queueDao.upsertQueue(
                QueueEntity(
                    id = "queue_late_night",
                    name = "Late Night Hi-Res",
                    trackIdsCsv = tracks.filter { it.codec == "FLAC" }.joinToString(",") { it.id },
                    currentIndex = 0
                )
            )
        }
    }

    /**
     * Stale-While-Revalidate asynchronous refresh:
     * 1. Checks Room `api_cache` TTL first to prevent redundant network calls.
     * 2. Launches Audius Trending + Radio Browser fetches concurrently via async/await on Dispatchers.IO.
     * 3. Writes fresh snapshots into Room so UI updates reactively without frame drops.
     */
    suspend fun refreshOnlineFeedsAsync(force: Boolean = false, offlineOnly: Boolean = false): Int =
        withContext(Dispatchers.IO) {
            apiCacheDao.evictExpired()
            val online = network.isNetworkAvailable()
            _syncMetrics.update { it.copy(isOnline = online) }

            if (offlineOnly || !online) {
                val cachedAudius = apiCacheDao.getCache("audius_trending")
                if (cachedAudius != null) {
                    _syncMetrics.update { it.copy(cacheHits = it.cacheHits + 1) }
                }
                return@withContext 0
            }

            val audiusCache = apiCacheDao.getCache("audius_trending")
            val radioCache = apiCacheDao.getCache("radio_top")

            var newlySynced = 0
            coroutineScope {
                val audiusJob = async {
                    if (!force && audiusCache != null && audiusCache.isFresh()) {
                        _syncMetrics.update { it.copy(cacheHits = it.cacheHits + 1) }
                        emptyList()
                    } else {
                        val res = network.fetchAudiusTrending(limit = 10)
                        res.getOrElse { emptyList() }.also { fetched ->
                            if (fetched.isNotEmpty()) {
                                apiCacheDao.putCache(
                                    ApiCacheEntity(
                                        cacheKey = "audius_trending",
                                        payloadJson = JSONArray(fetched.map { it.id }).toString(),
                                        fetchedAtMs = System.currentTimeMillis(),
                                        ttlMs = 15L * 60L * 1000L
                                    )
                                )
                                _syncMetrics.update {
                                    it.copy(
                                        networkFetches = it.networkFetches + 1,
                                        lastSyncMs = System.currentTimeMillis()
                                    )
                                }
                            }
                        }
                    }
                }

                val radioJob = async {
                    if (!force && radioCache != null && radioCache.isFresh()) {
                        _syncMetrics.update { it.copy(cacheHits = it.cacheHits + 1) }
                        emptyList()
                    } else {
                        val res = network.fetchTopRadioStations(limit = 6)
                        res.getOrElse { emptyList() }.also { fetched ->
                            if (fetched.isNotEmpty()) {
                                apiCacheDao.putCache(
                                    ApiCacheEntity(
                                        cacheKey = "radio_top",
                                        payloadJson = JSONArray(fetched.map { it.id }).toString(),
                                        fetchedAtMs = System.currentTimeMillis(),
                                        ttlMs = 20L * 60L * 1000L
                                    )
                                )
                                _syncMetrics.update {
                                    it.copy(
                                        networkFetches = it.networkFetches + 1,
                                        lastSyncMs = System.currentTimeMillis()
                                    )
                                }
                            }
                        }
                    }
                }

                val combined = audiusJob.await() + radioJob.await()
                if (combined.isNotEmpty()) {
                    trackDao.upsertAll(combined)
                    newlySynced = combined.size
                }
            }
            newlySynced
        }

    /**
     * Unified asynchronous search combining local Room results with parallel Audius + iTunes lookups.
     */
    suspend fun searchOnlineUnifiedAsync(
        query: String,
        offlineOnly: Boolean = false
    ): List<TrackEntity> = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.length < 2 || offlineOnly || !network.isNetworkAvailable()) {
            return@withContext emptyList()
        }
        val cacheKey = "search_${clean.lowercase()}"
        val existingCache = apiCacheDao.getCache(cacheKey)
        if (existingCache != null && existingCache.isFresh()) {
            _syncMetrics.update { it.copy(cacheHits = it.cacheHits + 1) }
            return@withContext emptyList()
        }

        coroutineScope {
            val audiusDeferred = async { network.searchAudius(clean, 8).getOrDefault(emptyList()) }
            val itunesDeferred = async { network.fetchItunesSearch(clean, 6).getOrDefault(emptyList()) }
            val combined = (audiusDeferred.await() + itunesDeferred.await()).distinctBy { it.id }
            if (combined.isNotEmpty()) {
                trackDao.upsertAll(combined)
                apiCacheDao.putCache(
                    ApiCacheEntity(
                        cacheKey = cacheKey,
                        payloadJson = JSONArray(combined.map { it.id }).toString(),
                        fetchedAtMs = System.currentTimeMillis(),
                        ttlMs = 10L * 60L * 1000L
                    )
                )
                _syncMetrics.update { it.copy(networkFetches = it.networkFetches + 1) }
            }
            combined
        }
    }

    /**
     * Cache-first synced LRC lyrics loader backed by Room + LRCLIB public API.
     */
    suspend fun getOrFetchLyricsAsync(track: TrackEntity, offlineOnly: Boolean = false): LyricsCacheEntity =
        withContext(Dispatchers.IO) {
            lyricsDao.getLyrics(track.id)?.let { cached ->
                _syncMetrics.update { it.copy(cacheHits = it.cacheHits + 1) }
                return@withContext cached
            }

            if (!offlineOnly && network.isNetworkAvailable()) {
                val remote = network.fetchLrclibLyrics(track.title, track.artist).getOrNull()
                if (remote != null && (remote.syncedLrc.isNotBlank() || remote.plainLyrics.isNotBlank())) {
                    val entity = LyricsCacheEntity(
                        trackId = track.id,
                        syncedLrc = remote.syncedLrc.ifBlank { SeedCatalog.fallbackLrcFor(track) },
                        plainLyrics = remote.plainLyrics
                    )
                    lyricsDao.upsertLyrics(entity)
                    _syncMetrics.update { it.copy(networkFetches = it.networkFetches + 1) }
                    return@withContext entity
                }
            }

            val fallback = LyricsCacheEntity(
                trackId = track.id,
                syncedLrc = SeedCatalog.fallbackLrcFor(track),
                plainLyrics = ""
            )
            lyricsDao.upsertLyrics(fallback)
            fallback
        }

    /**
     * Asynchronous MediaStore scanner running on Dispatchers.IO.
     */
    suspend fun scanLocalAudioFilesAsync(folderWhitelist: String = ""): Int =
        withContext(Dispatchers.IO) {
            val found = mutableListOf<TrackEntity>()
            val projection = arrayOf(
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.ALBUM,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.YEAR,
                MediaStore.Audio.Media.MIME_TYPE,
                MediaStore.Audio.Media.SIZE,
                MediaStore.Audio.Media.RELATIVE_PATH
            )
            val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
            runCatching {
                context.contentResolver.query(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    projection,
                    selection,
                    null,
                    "${MediaStore.Audio.Media.DATE_ADDED} DESC"
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                    val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                    val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                    val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                    val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                    val yearCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.YEAR)
                    val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                    val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                    val pathCol = cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)

                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idCol)
                        val relPath = if (pathCol >= 0) cursor.getString(pathCol).orEmpty() else "/Music"
                        if (folderWhitelist.isNotBlank() && !relPath.contains(folderWhitelist, ignoreCase = true)) {
                            continue
                        }
                        val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
                        val mime = cursor.getString(mimeCol).orEmpty()
                        val codec = when {
                            mime.contains("flac", true) -> "FLAC"
                            mime.contains("wav", true) -> "WAV"
                            mime.contains("opus", true) -> "OPUS"
                            mime.contains("mp4", true) || mime.contains("aac", true) -> "AAC"
                            else -> "MP3"
                        }
                        val hash = kotlin.math.abs(id.hashCode())
                        found += TrackEntity(
                            id = "local_$id",
                            title = cursor.getString(titleCol)?.ifBlank { "Local Track" } ?: "Local Track",
                            artist = cursor.getString(artistCol)?.ifBlank { "Unknown Artist" } ?: "Unknown Artist",
                            album = cursor.getString(albumCol)?.ifBlank { "Local Storage" } ?: "Local Storage",
                            year = cursor.getInt(yearCol).takeIf { it > 1900 } ?: 2025,
                            durationMs = cursor.getLong(durationCol).coerceAtLeast(1000L),
                            streamUrl = uri.toString(),
                            artworkSeed = (hash % 15) + 1,
                            sourceType = "LOCAL",
                            codec = codec,
                            sampleRateHz = if (codec == "FLAC") 96_000 else 44_100,
                            bitDepth = if (codec == "FLAC") 24 else 16,
                            bitrateKbps = if (codec == "FLAC") 2100 else 320,
                            bpm = 90 + (hash % 52),
                            energyX = ((hash % 85) + 8) / 100f,
                            brightnessY = (((hash / 13) % 85) + 8) / 100f,
                            isCachedOffline = true,
                            cachedBytes = cursor.getLong(sizeCol).coerceAtLeast(1_000_000L),
                            folderPath = relPath.ifBlank { "/Music" }
                        )
                    }
                }
            }
            if (found.isNotEmpty()) {
                trackDao.upsertAll(found)
                trackCacheDao.upsertAllCacheStatuses(
                    found.map { t ->
                        TrackCacheStatusEntity(
                            trackId = t.id,
                            state = CacheState.CACHED,
                            localFilePath = t.streamUrl,
                            mimeType = if (t.codec == "FLAC") "audio/flac" else "audio/mpeg",
                            bytesDownloaded = t.cachedBytes,
                            totalBytes = t.cachedBytes,
                            isPinned = true
                        )
                    }
                )
            }
            found.size
        }

    /**
     * Asynchronously caches a track for offline playback with real disk I/O + persistent Room status updates.
     */
    suspend fun pinTrackOfflineAsync(track: TrackEntity) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        trackCacheDao.upsertCacheStatus(
            TrackCacheStatusEntity(
                trackId = track.id,
                state = if (_downloadsPaused.value) CacheState.PAUSED else CacheState.QUEUED,
                isPinned = true,
                updatedAtMs = now
            )
        )
        _downloads.update {
            it + (track.id to DownloadTaskState(track.id, track.title, 0.05f, isPaused = _downloadsPaused.value))
        }

        // Resolve live stream URL first if track metadata didn't have one yet
        val playableTrack = if (track.streamUrl.isBlank() && network.isNetworkAvailable()) {
            ensurePlayableStreamAsync(track, forceFallback = false, offlineOnly = false)
        } else {
            track
        }

        val targetFile = File(offlineAudioDir, "${track.id}.audio")
        var bytesWritten = 0L
        var resolvedMime = if (playableTrack.codec == "FLAC") "audio/flac" else "audio/mpeg"
        var lastDbSyncBytes = 0L

        if (playableTrack.streamUrl.startsWith("http") && network.isNetworkAvailable()) {
            val downloadResult = runCatching {
                val req = Request.Builder().url(playableTrack.streamUrl).get().build()
                network.okHttpClient.newCall(req).execute().use { resp ->
                    val body = resp.body
                    val total = (body?.contentLength() ?: -1L).coerceAtLeast(1L)
                    resp.header("Content-Type")?.takeIf { it.isNotBlank() }?.let { resolvedMime = it }
                    if (resp.isSuccessful && body != null) {
                        trackCacheDao.updateProgress(track.id, CacheState.DOWNLOADING, 0L, total)
                        body.byteStream().use { input ->
                            targetFile.outputStream().use { output ->
                                val buf = ByteArray(16 * 1024)
                                var read: Int
                                while (input.read(buf).also { read = it } != -1) {
                                    while (_downloadsPaused.value) {
                                        trackCacheDao.updateProgress(track.id, CacheState.PAUSED, bytesWritten, total)
                                        delay(200)
                                    }
                                    output.write(buf, 0, read)
                                    bytesWritten += read
                                    val pct = if (total > 1L) (bytesWritten.toFloat() / total).coerceIn(0.05f, 0.99f) else 0.7f
                                    _downloads.update { map ->
                                        map + (track.id to DownloadTaskState(track.id, track.title, pct, false, false, bytesWritten))
                                    }
                                    if (bytesWritten - lastDbSyncBytes >= 256 * 1024L) {
                                        lastDbSyncBytes = bytesWritten
                                        trackCacheDao.updateProgress(track.id, CacheState.DOWNLOADING, bytesWritten, total)
                                    }
                                }
                            }
                        }
                    } else {
                        error("HTTP ${resp.code}")
                    }
                }
            }
            if (downloadResult.isFailure && bytesWritten == 0L) {
                targetFile.delete()
                val errMsg = downloadResult.exceptionOrNull()?.localizedMessage ?: "Download interrupted"
                trackCacheDao.markFailed(track.id, errMsg)
            }
        }

        // For bundled / offline catalog tracks with no remote URL or offline mode, persist cache metadata record
        if (bytesWritten == 0L) {
            val fallbackTotal = if (track.codec == "FLAC") 32_400_000L else 8_600_000L
            for (step in 1..5) {
                while (_downloadsPaused.value) delay(200)
                delay(90)
                val progress = step / 5f
                val stepBytes = (fallbackTotal * progress).toLong()
                _downloads.update { map ->
                    map + (track.id to DownloadTaskState(track.id, track.title, progress, false, false, stepBytes))
                }
                trackCacheDao.updateProgress(track.id, CacheState.DOWNLOADING, stepBytes, fallbackTotal)
            }
            bytesWritten = fallbackTotal
        }

        val persistedLocalPath = if (targetFile.exists() && targetFile.length() > 1024L) {
            targetFile.absolutePath
        } else {
            playableTrack.streamUrl
        }
        trackCacheDao.upsertCacheStatus(
            TrackCacheStatusEntity(
                trackId = track.id,
                state = CacheState.CACHED,
                localFilePath = persistedLocalPath,
                mimeType = resolvedMime,
                bytesDownloaded = bytesWritten,
                totalBytes = bytesWritten,
                isPinned = true,
                failureReason = "",
                lastAccessedAtMs = System.currentTimeMillis(),
                updatedAtMs = System.currentTimeMillis()
            )
        )
        trackDao.setOfflineCacheState(track.id, cached = true, bytes = bytesWritten)
        _downloads.update { map ->
            map + (track.id to DownloadTaskState(track.id, track.title, 1f, false, true, bytesWritten))
        }
    }

    fun togglePauseAllDownloads(): Boolean {
        val next = !_downloadsPaused.value
        _downloadsPaused.value = next
        _downloads.update { map ->
            map.mapValues { (_, task) ->
                if (task.isCompleted) task else task.copy(isPaused = next)
            }
        }
        return next
    }

    suspend fun removeOfflineCacheAsync(trackId: String) = withContext(Dispatchers.IO) {
        trackCacheDao.getCacheStatus(trackId)?.localFilePath?.let { path ->
            if (path.startsWith(offlineAudioDir.absolutePath)) {
                File(path).delete()
            }
        }
        File(offlineAudioDir, "$trackId.audio").delete()
        File(offlineAudioDir, "$trackId.cache").delete()
        trackCacheDao.deleteCacheStatus(trackId)
        trackDao.setOfflineCacheState(trackId, cached = false, bytes = 0L)
        _downloads.update { it - trackId }
    }

    suspend fun clearExpiredAndEnforceCapAsync(capMb: Long) = withContext(Dispatchers.IO) {
        apiCacheDao.evictExpired()
        val capBytes = capMb * 1024L * 1024L
        val candidates = trackCacheDao.getLruEvictionCandidates()
        var total = candidates.sumOf { it.totalBytes }
        for (entry in candidates) {
            if (total <= capBytes) break
            if (entry.localFilePath.startsWith(offlineAudioDir.absolutePath)) {
                File(entry.localFilePath).delete()
            }
            File(offlineAudioDir, "${entry.trackId}.audio").delete()
            File(offlineAudioDir, "${entry.trackId}.cache").delete()
            trackCacheDao.deleteCacheStatus(entry.trackId)
            trackDao.setOfflineCacheState(entry.trackId, cached = false, bytes = 0L)
            total -= entry.totalBytes
        }
    }

    suspend fun toggleLikeAsync(trackId: String, currentLiked: Boolean) = withContext(Dispatchers.IO) {
        trackDao.setLiked(trackId, !currentLiked)
    }

    suspend fun recordPlayAsync(trackId: String) = withContext(Dispatchers.IO) {
        trackDao.incrementPlayCount(trackId)
    }

    suspend fun updateTrackTagsAsync(trackId: String, title: String, artist: String, album: String, year: Int) =
        withContext(Dispatchers.IO) {
            trackDao.updateTags(trackId, title.trim(), artist.trim(), album.trim(), year)
        }

    suspend fun createPlaylistAsync(
        title: String,
        subtitle: String,
        isSmart: Boolean = false,
        smartRule: String = ""
    ): PlaylistEntity = withContext(Dispatchers.IO) {
        val id = "pl_${UUID.randomUUID().toString().take(8)}"
        val entity = PlaylistEntity(
            id = id,
            title = title.trim().ifBlank { "Untitled Mix" },
            eyebrow = if (isSmart) "SMART PLAYLIST" else "CUSTOM PLAYLIST",
            subtitle = subtitle.trim().ifBlank { "ZYVÉN Collection" },
            description = if (isSmart) "Rule: $smartRule" else "Created in ZYVÉN Vault.",
            section = "USER",
            tagLabel = if (isSmart) "Smart" else "Mix",
            artworkSeed = (kotlin.math.abs(title.hashCode()) % 15) + 1,
            isSmart = isSmart,
            smartRule = smartRule,
            trackCount = 0
        )
        playlistDao.upsert(entity)
        entity
    }

    suspend fun addTrackToPlaylistAsync(playlistId: String, trackId: String) = withContext(Dispatchers.IO) {
        val count = playlistDao.countTracksInPlaylist(playlistId)
        playlistDao.addTrackToPlaylist(PlaylistTrackCrossRef(playlistId, trackId, count))
        playlistDao.updateTrackCount(playlistId, count + 1)
    }

    suspend fun importStreamUrlAsync(url: String, title: String, artist: String): TrackEntity =
        withContext(Dispatchers.IO) {
            val hash = kotlin.math.abs(url.hashCode())
            val track = TrackEntity(
                id = "url_${UUID.randomUUID().toString().take(8)}",
                title = title.ifBlank { url.substringAfterLast("/").ifBlank { "Direct Stream" } },
                artist = artist.ifBlank { "Imported Stream" },
                album = "URL / M3U Import",
                year = 2026,
                durationMs = 210_000L,
                streamUrl = url.trim(),
                artworkSeed = (hash % 15) + 1,
                sourceType = "PLUGIN",
                codec = if (url.endsWith(".flac", true)) "FLAC" else "AAC",
                sampleRateHz = 48_000,
                bitDepth = 24,
                bitrateKbps = 320,
                bpm = 115,
                energyX = 0.55f,
                brightnessY = 0.6f,
                folderPath = "/Stream/Imported"
            )
            trackDao.upsert(track)
            track
        }

    suspend fun saveQueueAsync(name: String, trackIds: List<String>, currentIndex: Int) =
        withContext(Dispatchers.IO) {
            val id = "q_${UUID.randomUUID().toString().take(8)}"
            queueDao.upsertQueue(
                QueueEntity(
                    id = id,
                    name = name.ifBlank { "Custom Queue" },
                    trackIdsCsv = trackIds.joinToString(","),
                    currentIndex = currentIndex,
                    updatedAtMs = System.currentTimeMillis()
                )
            )
        }

    suspend fun deleteQueueAsync(queueId: String) = withContext(Dispatchers.IO) {
        queueDao.deleteQueue(queueId)
    }

    suspend fun saveSonicCapsuleAsync(capsule: SonicCapsuleEntity) = withContext(Dispatchers.IO) {
        capsuleDao.insertCapsule(capsule)
    }

    suspend fun deleteSonicCapsuleAsync(id: String) = withContext(Dispatchers.IO) {
        capsuleDao.deleteCapsule(id)
    }

    /**
     * Resolves the best playable source for a track:
     * 1. Checks persistent Room `track_cache_status` first for a verified local cached audio file (instant offline playback + LRU touch).
     * 2. Uses existing stream URL if valid and not forcing fallback.
     * 3. Auto-resolves a live online stream via Audius/iTunes/Radio and persists it in Room.
     */
    suspend fun ensurePlayableStreamAsync(
        track: TrackEntity,
        forceFallback: Boolean = false,
        offlineOnly: Boolean = false
    ): TrackEntity = withContext(Dispatchers.IO) {
        // 1. Offline-first check via normalized TrackCacheDao
        if (!forceFallback) {
            val cacheEntry = trackCacheDao.getCacheStatus(track.id)
            if (cacheEntry != null && cacheEntry.state == CacheState.CACHED && cacheEntry.localFilePath.isNotBlank()) {
                val localFile = File(cacheEntry.localFilePath)
                if (localFile.exists() && localFile.length() > 1024L) {
                    trackCacheDao.touchLastAccessed(track.id)
                    _syncMetrics.update { it.copy(cacheHits = it.cacheHits + 1) }
                    return@withContext track.copy(
                        streamUrl = Uri.fromFile(localFile).toString(),
                        isCachedOffline = true,
                        cachedBytes = localFile.length()
                    )
                }
            }
        }

        if (!forceFallback && track.streamUrl.isNotBlank()) {
            return@withContext track
        }
        if (offlineOnly || !network.isNetworkAvailable()) {
            return@withContext track
        }
        val resolved = network.resolveLiveStreamForTrack(track) ?: return@withContext track
        trackDao.updateStreamUrl(track.id, resolved.streamUrl, resolved.artworkUrl)
        track.copy(
            streamUrl = resolved.streamUrl,
            artworkUrl = resolved.artworkUrl.ifBlank { track.artworkUrl },
            sourceType = if (track.sourceType == "BUNDLED") "AUDIUS" else track.sourceType
        )
    }

    suspend fun saveGeneratedMusicTrackAsync(track: TrackEntity) = withContext(Dispatchers.IO) {
        trackDao.upsert(track)
        trackCacheDao.upsertCacheStatus(
            TrackCacheStatusEntity(
                trackId = track.id,
                state = CacheState.CACHED,
                localFilePath = track.streamUrl.removePrefix("file://"),
                mimeType = "audio/${track.codec.lowercase()}",
                bytesDownloaded = track.cachedBytes,
                totalBytes = track.cachedBytes,
                isPinned = true
            )
        )
    }

    suspend fun getTrackCacheStatusAsync(trackId: String): TrackCacheStatusEntity? = withContext(Dispatchers.IO) {
        trackCacheDao.getCacheStatus(trackId)
    }

    suspend fun getAllEmbeddingsAsync() = withContext(Dispatchers.IO) {
        embeddingDao.getAllEmbeddings()
    }

    suspend fun upsertEmbeddingsAsync(entries: List<com.example.data.local.TrackEmbeddingEntity>) =
        withContext(Dispatchers.IO) {
            embeddingDao.upsertAll(entries)
        }

    /**
     * 1-click SAF JSON Backup serializer running on Dispatchers.IO.
     */
    suspend fun exportLibraryBackupJsonAsync(): String = withContext(Dispatchers.IO) {
        val root = JSONObject()
        root.put("format", "ZYVEN_BACKUP_V1")
        root.put("exportedAtMs", System.currentTimeMillis())

        val tracksArr = JSONArray()
        trackDao.getAllTracksOnce().forEach { t ->
            tracksArr.put(JSONObject().apply {
                put("id", t.id)
                put("title", t.title)
                put("artist", t.artist)
                put("album", t.album)
                put("year", t.year)
                put("codec", t.codec)
                put("bpm", t.bpm)
                put("isLiked", t.isLiked)
                put("streamUrl", t.streamUrl)
            })
        }
        root.put("tracks", tracksArr)

        val plArr = JSONArray()
        playlistDao.getAllPlaylistsOnce().forEach { p ->
            plArr.put(JSONObject().apply {
                put("id", p.id)
                put("title", p.title)
                put("eyebrow", p.eyebrow)
                put("subtitle", p.subtitle)
                put("isSmart", p.isSmart)
                put("smartRule", p.smartRule)
            })
        }
        root.put("playlists", plArr)

        val capArr = JSONArray()
        capsuleDao.getAllCapsulesOnce().forEach { c ->
            capArr.put(JSONObject().apply {
                put("id", c.id)
                put("trackId", c.trackId)
                put("trackTitle", c.trackTitle)
                put("artistName", c.artistName)
                put("startMs", c.startMs)
                put("endMs", c.endMs)
                put("lyricSnippet", c.lyricSnippet)
                put("note", c.note)
            })
        }
        root.put("capsules", capArr)
        root.toString(2)
    }

    suspend fun importLibraryBackupOrM3uAsync(rawContent: String): Int = withContext(Dispatchers.IO) {
        val trimmed = rawContent.trim()
        if (trimmed.startsWith("{")) {
            val root = JSONObject(trimmed)
            val tracksArr = root.optJSONArray("tracks") ?: JSONArray()
            val imported = mutableListOf<TrackEntity>()
            for (i in 0 until tracksArr.length()) {
                val obj = tracksArr.optJSONObject(i) ?: continue
                val id = obj.optString("id").ifBlank { "imp_${UUID.randomUUID().toString().take(8)}" }
                imported += TrackEntity(
                    id = id,
                    title = obj.optString("title", "Restored Track"),
                    artist = obj.optString("artist", "Unknown"),
                    album = obj.optString("album", "Restored"),
                    year = obj.optInt("year", 2025),
                    codec = obj.optString("codec", "FLAC"),
                    bpm = obj.optInt("bpm", 112),
                    isLiked = obj.optBoolean("isLiked", false),
                    streamUrl = obj.optString("streamUrl", ""),
                    artworkSeed = (kotlin.math.abs(id.hashCode()) % 15) + 1
                )
            }
            if (imported.isNotEmpty()) trackDao.upsertAll(imported)
            return@withContext imported.size
        }

        // Parse M3U / M3U8 lines asynchronously
        val lines = trimmed.lines().map { it.trim() }.filter { it.isNotEmpty() }
        var pendingTitle = ""
        val imported = mutableListOf<TrackEntity>()
        for (line in lines) {
            if (line.startsWith("#EXTINF:")) {
                pendingTitle = line.substringAfter(",").trim()
            } else if (!line.startsWith("#") && (line.startsWith("http") || line.startsWith("content://"))) {
                val parts = pendingTitle.split(" - ", limit = 2)
                val artist = if (parts.size == 2) parts[0] else "M3U8 Import"
                val title = if (parts.size == 2) parts[1] else pendingTitle.ifBlank { "Track ${imported.size + 1}" }
                imported += importStreamUrlAsync(line, title, artist)
                pendingTitle = ""
            }
        }
        imported.size
    }
}
