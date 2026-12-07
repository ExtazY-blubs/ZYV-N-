package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        TrackEntity::class,
        TrackCacheStatusEntity::class,
        PlaylistEntity::class,
        PlaylistTrackCrossRef::class,
        QueueEntity::class,
        LyricsCacheEntity::class,
        SonicCapsuleEntity::class,
        ApiCacheEntity::class,
        TrackEmbeddingEntity::class
    ],
    version = 3,
    exportSchema = false
)
@TypeConverters(ZyvenTypeConverters::class)
abstract class ZyvenDatabase : RoomDatabase() {
    abstract fun trackDao(): TrackDao
    abstract fun trackCacheDao(): TrackCacheDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun queueDao(): QueueDao
    abstract fun lyricsDao(): LyricsDao
    abstract fun sonicCapsuleDao(): SonicCapsuleDao
    abstract fun apiCacheDao(): ApiCacheDao
    abstract fun embeddingDao(): EmbeddingDao

    companion object {
        @Volatile
        private var INSTANCE: ZyvenDatabase? = null

        /**
         * Preserves existing user library, queues, lyrics, and capsules while introducing the
         * normalized `track_cache_status` table and metadata lookup indices.
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `track_cache_status` (
                        `trackId` TEXT NOT NULL,
                        `state` TEXT NOT NULL,
                        `localFilePath` TEXT NOT NULL,
                        `mimeType` TEXT NOT NULL,
                        `bytesDownloaded` INTEGER NOT NULL,
                        `totalBytes` INTEGER NOT NULL,
                        `isPinned` INTEGER NOT NULL,
                        `failureReason` TEXT NOT NULL,
                        `lastAccessedAtMs` INTEGER NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL,
                        PRIMARY KEY(`trackId`),
                        FOREIGN KEY(`trackId`) REFERENCES `tracks`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_track_cache_status_state` ON `track_cache_status` (`state`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_track_cache_status_lastAccessedAtMs` ON `track_cache_status` (`lastAccessedAtMs`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_track_cache_status_isPinned` ON `track_cache_status` (`isPinned`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tracks_artist` ON `tracks` (`artist`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tracks_album` ON `tracks` (`album`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tracks_isCachedOffline` ON `tracks` (`isCachedOffline`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tracks_sourceType` ON `tracks` (`sourceType`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tracks_addedAtMs` ON `tracks` (`addedAtMs`)")

                // Recreate playlist_tracks to attach v3 CASCADE foreign keys cleanly without data loss
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `playlist_tracks_new` (
                        `playlistId` TEXT NOT NULL,
                        `trackId` TEXT NOT NULL,
                        `position` INTEGER NOT NULL,
                        PRIMARY KEY(`playlistId`, `trackId`),
                        FOREIGN KEY(`playlistId`) REFERENCES `playlists`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`trackId`) REFERENCES `tracks`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `playlist_tracks_new` (`playlistId`, `trackId`, `position`)
                    SELECT pt.`playlistId`, pt.`trackId`, pt.`position`
                    FROM `playlist_tracks` pt
                    INNER JOIN `playlists` p ON p.`id` = pt.`playlistId`
                    INNER JOIN `tracks` t ON t.`id` = pt.`trackId`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `playlist_tracks`")
                db.execSQL("ALTER TABLE `playlist_tracks_new` RENAME TO `playlist_tracks`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_playlist_tracks_trackId` ON `playlist_tracks` (`trackId`)")

                // Backfill cache status rows for already-cached tracks so offline playback state stays intact
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `track_cache_status`
                    (`trackId`, `state`, `localFilePath`, `mimeType`, `bytesDownloaded`, `totalBytes`, `isPinned`, `failureReason`, `lastAccessedAtMs`, `updatedAtMs`)
                    SELECT `id`, 'CACHED', `streamUrl`, 'audio/mpeg', `cachedBytes`, `cachedBytes`, 1, '', `addedAtMs`, `addedAtMs`
                    FROM `tracks`
                    WHERE `isCachedOffline` = 1
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): ZyvenDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ZyvenDatabase::class.java,
                    "zyven_offline_vault.db"
                )
                    .addMigrations(MIGRATION_2_3)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
