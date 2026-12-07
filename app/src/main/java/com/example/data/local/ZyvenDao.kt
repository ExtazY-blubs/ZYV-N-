package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackDao {
    @Query("SELECT * FROM tracks ORDER BY addedAtMs DESC")
    fun observeAllTracks(): Flow<List<TrackEntity>>

    @Transaction
    @Query("SELECT * FROM tracks ORDER BY addedAtMs DESC")
    fun observeTracksWithCacheStatus(): Flow<List<TrackWithCacheStatus>>

    @Query("SELECT * FROM tracks WHERE isLiked = 1 ORDER BY addedAtMs DESC")
    fun observeLikedTracks(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE isCachedOffline = 1 ORDER BY addedAtMs DESC")
    fun observeCachedTracks(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE album = :album ORDER BY trackNumber ASC, title ASC")
    fun observeTracksByAlbum(album: String): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE artist = :artist ORDER BY year DESC, title ASC")
    fun observeTracksByArtist(artist: String): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE title LIKE '%' || :query || '%' OR artist LIKE '%' || :query || '%' OR album LIKE '%' || :query || '%' ORDER BY playCount DESC, title ASC")
    fun searchTracks(query: String): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE id = :id LIMIT 1")
    suspend fun getTrackById(id: String): TrackEntity?

    @Transaction
    @Query("SELECT * FROM tracks WHERE id = :id LIMIT 1")
    suspend fun getTrackWithCacheStatus(id: String): TrackWithCacheStatus?

    @Query("SELECT COUNT(*) FROM tracks")
    suspend fun countTracks(): Int

    @Query("SELECT * FROM tracks")
    suspend fun getAllTracksOnce(): List<TrackEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(tracks: List<TrackEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(track: TrackEntity)

    @Query("DELETE FROM tracks WHERE id = :trackId")
    suspend fun deleteTrackById(trackId: String)

    @Query("UPDATE tracks SET isLiked = :liked WHERE id = :trackId")
    suspend fun setLiked(trackId: String, liked: Boolean)

    @Query("UPDATE tracks SET isCachedOffline = :cached, cachedBytes = :bytes WHERE id = :trackId")
    suspend fun setOfflineCacheState(trackId: String, cached: Boolean, bytes: Long)

    @Query("UPDATE tracks SET playCount = playCount + 1 WHERE id = :trackId")
    suspend fun incrementPlayCount(trackId: String)

    @Query("UPDATE tracks SET title = :title, artist = :artist, album = :album, year = :year WHERE id = :trackId")
    suspend fun updateTags(trackId: String, title: String, artist: String, album: String, year: Int)

    @Query("UPDATE tracks SET streamUrl = :streamUrl, artworkUrl = CASE WHEN :artworkUrl != '' THEN :artworkUrl ELSE artworkUrl END WHERE id = :trackId")
    suspend fun updateStreamUrl(trackId: String, streamUrl: String, artworkUrl: String = "")

    @Query("SELECT COALESCE(SUM(cachedBytes), 0) FROM tracks WHERE isCachedOffline = 1")
    fun observeTotalCachedBytes(): Flow<Long>
}

/**
 * Dedicated Room DAO managing track offline caching lifecycle, local disk file paths,
 * download progress persistence, and LRU cache eviction ordering.
 */
@Dao
interface TrackCacheDao {
    @Query("SELECT * FROM track_cache_status ORDER BY updatedAtMs DESC")
    fun observeAllCacheStatuses(): Flow<List<TrackCacheStatusEntity>>

    @Query("SELECT * FROM track_cache_status WHERE state IN ('QUEUED', 'DOWNLOADING', 'PAUSED') ORDER BY updatedAtMs DESC")
    fun observeActiveTransfers(): Flow<List<TrackCacheStatusEntity>>

    @Transaction
    @Query(
        """
        SELECT tracks.* FROM tracks
        INNER JOIN track_cache_status ON tracks.id = track_cache_status.trackId
        WHERE track_cache_status.state = 'CACHED'
        ORDER BY track_cache_status.lastAccessedAtMs DESC
        """
    )
    fun observeCompletedOfflineTracks(): Flow<List<TrackWithCacheStatus>>

    @Query("SELECT COALESCE(SUM(totalBytes), 0) FROM track_cache_status WHERE state = 'CACHED'")
    fun observeTotalDiskCacheBytes(): Flow<Long>

    @Query("SELECT * FROM track_cache_status WHERE trackId = :trackId LIMIT 1")
    suspend fun getCacheStatus(trackId: String): TrackCacheStatusEntity?

    @Query("SELECT * FROM track_cache_status WHERE state = 'CACHED' ORDER BY isPinned ASC, lastAccessedAtMs ASC")
    suspend fun getLruEvictionCandidates(): List<TrackCacheStatusEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCacheStatus(status: TrackCacheStatusEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAllCacheStatuses(statuses: List<TrackCacheStatusEntity>)

    @Query(
        """
        UPDATE track_cache_status
        SET state = :state, bytesDownloaded = :bytesDownloaded, totalBytes = :totalBytes, updatedAtMs = :updatedAtMs
        WHERE trackId = :trackId
        """
    )
    suspend fun updateProgress(
        trackId: String,
        state: CacheState,
        bytesDownloaded: Long,
        totalBytes: Long,
        updatedAtMs: Long = System.currentTimeMillis()
    )

    @Query(
        """
        UPDATE track_cache_status
        SET state = 'CACHED', localFilePath = :localFilePath, bytesDownloaded = :totalBytes, totalBytes = :totalBytes,
            failureReason = '', lastAccessedAtMs = :updatedAtMs, updatedAtMs = :updatedAtMs
        WHERE trackId = :trackId
        """
    )
    suspend fun markCached(
        trackId: String,
        localFilePath: String,
        totalBytes: Long,
        updatedAtMs: Long = System.currentTimeMillis()
    )

    @Query(
        """
        UPDATE track_cache_status
        SET state = 'FAILED', failureReason = :reason, updatedAtMs = :updatedAtMs
        WHERE trackId = :trackId
        """
    )
    suspend fun markFailed(
        trackId: String,
        reason: String,
        updatedAtMs: Long = System.currentTimeMillis()
    )

    @Query("UPDATE track_cache_status SET lastAccessedAtMs = :accessedAtMs WHERE trackId = :trackId")
    suspend fun touchLastAccessed(trackId: String, accessedAtMs: Long = System.currentTimeMillis())

    @Query("UPDATE track_cache_status SET state = :state, updatedAtMs = :updatedAtMs WHERE state IN ('QUEUED', 'DOWNLOADING', 'PAUSED')")
    suspend fun setActiveTransfersState(state: CacheState, updatedAtMs: Long = System.currentTimeMillis())

    @Query("DELETE FROM track_cache_status WHERE trackId = :trackId")
    suspend fun deleteCacheStatus(trackId: String)
}

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM playlists ORDER BY createdAtMs ASC")
    fun observeAllPlaylists(): Flow<List<PlaylistEntity>>

    @Transaction
    @Query("SELECT * FROM playlists ORDER BY createdAtMs ASC")
    fun observePlaylistsWithTracks(): Flow<List<PlaylistWithTracks>>

    @Transaction
    @Query("SELECT * FROM playlists WHERE id = :playlistId LIMIT 1")
    suspend fun getPlaylistWithTracks(playlistId: String): PlaylistWithTracks?

    @Query("SELECT * FROM playlists WHERE section = :section ORDER BY createdAtMs ASC")
    fun observeBySection(section: String): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlists")
    suspend fun getAllPlaylistsOnce(): List<PlaylistEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(playlists: List<PlaylistEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(playlist: PlaylistEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addTrackToPlaylist(crossRef: PlaylistTrackCrossRef)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun removeTrackFromPlaylist(playlistId: String, trackId: String)

    @Query("SELECT COUNT(*) FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun countTracksInPlaylist(playlistId: String): Int

    @Query("UPDATE playlists SET trackCount = :count WHERE id = :playlistId")
    suspend fun updateTrackCount(playlistId: String, count: Int)
}

@Dao
interface QueueDao {
    @Query("SELECT * FROM queues ORDER BY updatedAtMs DESC")
    fun observeQueues(): Flow<List<QueueEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertQueue(queue: QueueEntity)

    @Query("DELETE FROM queues WHERE id = :queueId")
    suspend fun deleteQueue(queueId: String)
}

@Dao
interface LyricsDao {
    @Query("SELECT * FROM lyrics_cache WHERE trackId = :trackId LIMIT 1")
    suspend fun getLyrics(trackId: String): LyricsCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLyrics(lyrics: LyricsCacheEntity)
}

@Dao
interface SonicCapsuleDao {
    @Query("SELECT * FROM sonic_capsules ORDER BY createdAtMs DESC")
    fun observeCapsules(): Flow<List<SonicCapsuleEntity>>

    @Query("SELECT * FROM sonic_capsules ORDER BY createdAtMs DESC")
    suspend fun getAllCapsulesOnce(): List<SonicCapsuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCapsule(capsule: SonicCapsuleEntity)

    @Query("DELETE FROM sonic_capsules WHERE id = :id")
    suspend fun deleteCapsule(id: String)
}

@Dao
interface ApiCacheDao {
    @Query("SELECT * FROM api_cache WHERE cacheKey = :key LIMIT 1")
    suspend fun getCache(key: String): ApiCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putCache(entry: ApiCacheEntity)

    @Query("DELETE FROM api_cache WHERE (fetchedAtMs + ttlMs) < :nowMs")
    suspend fun evictExpired(nowMs: Long = System.currentTimeMillis())

    @Query("DELETE FROM api_cache")
    suspend fun clearAll()
}

@Dao
interface EmbeddingDao {
    @Query("SELECT * FROM track_embeddings")
    suspend fun getAllEmbeddings(): List<TrackEmbeddingEntity>

    @Query("SELECT * FROM track_embeddings WHERE trackId = :trackId LIMIT 1")
    suspend fun getEmbedding(trackId: String): TrackEmbeddingEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: TrackEmbeddingEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entries: List<TrackEmbeddingEntity>)
}
