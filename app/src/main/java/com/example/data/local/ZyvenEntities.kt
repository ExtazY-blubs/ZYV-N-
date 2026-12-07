package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Junction
import androidx.room.PrimaryKey
import androidx.room.Relation
import androidx.room.TypeConverter

/**
 * Lifecycle state of an individual track's offline audio cache entry in Room.
 */
enum class CacheState {
    NOT_CACHED,
    QUEUED,
    DOWNLOADING,
    PAUSED,
    CACHED,
    FAILED
}

class ZyvenTypeConverters {
    @TypeConverter
    fun fromCacheState(state: CacheState): String = state.name

    @TypeConverter
    fun toCacheState(value: String): CacheState =
        runCatching { CacheState.valueOf(value) }.getOrDefault(CacheState.NOT_CACHED)
}

@Entity(
    tableName = "tracks",
    indices = [
        Index(value = ["artist"]),
        Index(value = ["album"]),
        Index(value = ["isCachedOffline"]),
        Index(value = ["sourceType"]),
        Index(value = ["addedAtMs"])
    ]
)
data class TrackEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val year: Int = 2026,
    val trackNumber: Int = 1,
    val albumTrackCount: Int = 10,
    val durationMs: Long = 214_000L,
    val streamUrl: String = "",
    val artworkUrl: String = "",
    val artworkSeed: Int = 0,
    val sourceType: String = "BUNDLED", // BUNDLED, LOCAL, AUDIUS, RADIO, DEEZER, SUBSONIC, PLUGIN, LYRIA_AI
    val codec: String = "FLAC",
    val sampleRateHz: Int = 96_000,
    val bitDepth: Int = 24,
    val bitrateKbps: Int = 2116,
    val bpm: Int = 112,
    val energyX: Float = 0.5f,      // 0f = CALM, 1f = INTENSE
    val brightnessY: Float = 0.5f,  // 0f = DARK, 1f = BRIGHT
    val isLiked: Boolean = false,
    val isCachedOffline: Boolean = false,
    val cachedBytes: Long = 0L,
    val folderPath: String = "/Music/ZYVEN",
    val playCount: Int = 0,
    val rankIndex: Int = 0,
    val addedAtMs: Long = System.currentTimeMillis()
)

/**
 * Persistent offline caching & download telemetry linked 1:1 with [TrackEntity].
 * Survives app restarts, tracks exact local file path, download progress, LRU access timestamps,
 * pin protection, and failure diagnostics for offline playback.
 */
@Entity(
    tableName = "track_cache_status",
    foreignKeys = [
        ForeignKey(
            entity = TrackEntity::class,
            parentColumns = ["id"],
            childColumns = ["trackId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["state"]),
        Index(value = ["lastAccessedAtMs"]),
        Index(value = ["isPinned"])
    ]
)
data class TrackCacheStatusEntity(
    @PrimaryKey val trackId: String,
    val state: CacheState = CacheState.NOT_CACHED,
    val localFilePath: String = "",
    val mimeType: String = "audio/mpeg",
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = 0L,
    val isPinned: Boolean = false,
    val failureReason: String = "",
    val lastAccessedAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
) {
    val progressFraction: Float
        get() = when {
            state == CacheState.CACHED -> 1f
            totalBytes > 0L -> (bytesDownloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 0.99f)
            state == CacheState.DOWNLOADING -> 0.1f
            else -> 0f
        }
}

/**
 * Relational Room projection joining music metadata ([TrackEntity]) with its
 * persistent offline cache record ([TrackCacheStatusEntity]).
 */
data class TrackWithCacheStatus(
    @Embedded val track: TrackEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "trackId"
    )
    val cacheStatus: TrackCacheStatusEntity?
) {
    val effectiveState: CacheState
        get() = cacheStatus?.state ?: if (track.isCachedOffline) CacheState.CACHED else CacheState.NOT_CACHED

    val isPlayableOffline: Boolean
        get() = effectiveState == CacheState.CACHED || track.sourceType == "LOCAL" || track.sourceType == "LYRIA_AI"
}

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey val id: String,
    val title: String,
    val eyebrow: String,
    val subtitle: String,
    val description: String,
    val section: String, // HERO, BLAST, DAY_PLAYLIST, USER
    val tagLabel: String = "Album",
    val artworkSeed: Int = 0,
    val artworkUrl: String = "",
    val ringColorHex: Long = 0xFFD98A16,
    val trackCount: Int = 12,
    val isSmart: Boolean = false,
    val smartRule: String = "",
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["playlistId", "trackId"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TrackEntity::class,
            parentColumns = ["id"],
            childColumns = ["trackId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["trackId"])]
)
data class PlaylistTrackCrossRef(
    val playlistId: String,
    val trackId: String,
    val position: Int = 0
)

/**
 * Relational Room projection loading a playlist together with all associated tracks.
 */
data class PlaylistWithTracks(
    @Embedded val playlist: PlaylistEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        associateBy = Junction(
            value = PlaylistTrackCrossRef::class,
            parentColumn = "playlistId",
            entityColumn = "trackId"
        )
    )
    val tracks: List<TrackEntity>
)

@Entity(tableName = "queues")
data class QueueEntity(
    @PrimaryKey val id: String,
    val name: String,
    val trackIdsCsv: String,
    val currentIndex: Int = 0,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "lyrics_cache")
data class LyricsCacheEntity(
    @PrimaryKey val trackId: String,
    val syncedLrc: String,
    val plainLyrics: String,
    val fetchedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "sonic_capsules")
data class SonicCapsuleEntity(
    @PrimaryKey val id: String,
    val trackId: String,
    val trackTitle: String,
    val artistName: String,
    val artworkSeed: Int,
    val startMs: Long,
    val endMs: Long,
    val lyricSnippet: String,
    val note: String,
    val bpm: Int,
    val codecLabel: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "api_cache")
data class ApiCacheEntity(
    @PrimaryKey val cacheKey: String,
    val payloadJson: String,
    val fetchedAtMs: Long,
    val ttlMs: Long
) {
    fun isFresh(nowMs: Long = System.currentTimeMillis()): Boolean =
        (nowMs - fetchedAtMs) < ttlMs
}

@Entity(tableName = "track_embeddings")
data class TrackEmbeddingEntity(
    @PrimaryKey val trackId: String,
    val vectorCsv: String,
    val vibeSummary: String = "",
    val updatedAtMs: Long = System.currentTimeMillis()
)
