package com.amiya.localify.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.amiya.localify.data.local.converters.DateConverter

/**
 * Localify Room database.
 * v2 adds mimeType to songs, v3 adds durationMs to import_tracks, v4 adds acquisition selection
 * columns to import_tracks, v5 adds acquisition result columns, v6 adds importJobId to playlists
 * for Phase 5 import reconciliation.
 * v7 removes the obsolete online-import tables (import_jobs, import_tracks) — Localify is
 * local-only; those tables are dropped and their data is no longer needed.
 * v8 removes the now-orphaned playlists.importJobId column and its index. The ImportJob it
 * referenced was deleted in v7, so the link is dead and its DAO query could never match. Playlists
 * and their memberships are fully preserved: playlist_songs is backed up and restored around the
 * table rebuild, because dropping the parent table would otherwise cascade-delete every membership
 * row (playlist_songs has ON DELETE CASCADE on playlistId).
 * v9 adds playlists.sourceFolderUri, which ties an auto-generated playlist to the imported folder
 * it came from so a rescan reuses it instead of piling up duplicates.
 * v10 adds songs.isMissing: a scan no longer leaves dead rows in the library, but it does not
 * delete them either (that would cascade away favorites, history and playlist memberships).
 * Rows whose file disappeared are hidden from every listing and un-hidden if the file returns.
 */
@Database(
    entities = [
        SongEntity::class,
        PlaylistEntity::class,
        PlaylistSongEntity::class,
        PlaybackHistoryEntity::class
    ],
    version = 10,
    // Export the schema so migrations can be diffed, reviewed, and covered by tests.
    exportSchema = true
)
@TypeConverters(DateConverter::class)
abstract class LocalifyDatabase : RoomDatabase() {

    abstract fun songDao(): SongDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun playlistSongDao(): PlaylistSongDao
    abstract fun playbackHistoryDao(): PlaybackHistoryDao

    companion object {
        @Volatile
        private var INSTANCE: LocalifyDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE songs ADD COLUMN mimeType TEXT")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_songs_localUri ON songs(localUri)")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE import_tracks ADD COLUMN durationMs INTEGER")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE import_tracks ADD COLUMN acquisitionProviderId TEXT")
                db.execSQL("ALTER TABLE import_tracks ADD COLUMN acquisitionSourceId TEXT")
                db.execSQL("ALTER TABLE import_tracks ADD COLUMN acquisitionSourceUrl TEXT")
                db.execSQL("ALTER TABLE import_tracks ADD COLUMN acquisitionTitle TEXT")
                db.execSQL("ALTER TABLE import_tracks ADD COLUMN acquisitionArtist TEXT")
                db.execSQL("ALTER TABLE import_tracks ADD COLUMN acquisitionAlbum TEXT")
                db.execSQL("ALTER TABLE import_tracks ADD COLUMN acquisitionDurationMs INTEGER")
                db.execSQL("ALTER TABLE import_tracks ADD COLUMN acquisitionThumbnailUrl TEXT")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE import_tracks ADD COLUMN acquiredLocalUri TEXT")
                db.execSQL("ALTER TABLE import_tracks ADD COLUMN acquiredSongId INTEGER")
                db.execSQL("ALTER TABLE import_tracks ADD COLUMN acquisitionError TEXT")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE playlists ADD COLUMN importJobId INTEGER")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_playlists_importJobId ON playlists(importJobId)")
            }
        }

        /** v7: drop the obsolete online-import tables; all other data is preserved. */
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS import_tracks")
                db.execSQL("DROP TABLE IF EXISTS import_jobs")
            }
        }

        /**
         * v8: drop the orphaned playlists.importJobId column + index.
         *
         * The parent table cannot simply be dropped and recreated: playlist_songs declares
         * ON DELETE CASCADE on playlistId, so DROP TABLE playlists would delete every membership
         * row. Memberships are copied to a temp table first and restored afterwards, which keeps
         * the migration correct whether or not SQLite's foreign-key enforcement is active.
         */
        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TEMP TABLE _playlist_songs_backup AS SELECT * FROM playlist_songs")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS playlists_new (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "name TEXT NOT NULL, " +
                        "description TEXT, " +
                        "artworkUri TEXT, " +
                        "dateCreated INTEGER NOT NULL, " +
                        "dateModified INTEGER NOT NULL)"
                )
                db.execSQL(
                    "INSERT INTO playlists_new (id, name, description, artworkUri, dateCreated, dateModified) " +
                        "SELECT id, name, description, artworkUri, dateCreated, dateModified FROM playlists"
                )
                db.execSQL("DROP TABLE playlists")
                db.execSQL("ALTER TABLE playlists_new RENAME TO playlists")
                db.execSQL("DELETE FROM playlist_songs")
                db.execSQL("INSERT INTO playlist_songs SELECT * FROM _playlist_songs_backup")
                db.execSQL("DROP TABLE _playlist_songs_backup")
            }
        }

        /**
         * v9: add playlists.sourceFolderUri so a folder import can own exactly one playlist.
         *
         * Plain ADD COLUMN — the column is nullable, so existing rows stay valid and no table
         * rebuild is needed (contrast v8, which had to rebuild because it DROPPED a column and
         * dropping the parent table cascades playlist_songs). The index is created explicitly
         * because Room compares the live schema against the exported 9.json, and a missing index
         * would fail the identity hash check at runtime.
         */
        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE playlists ADD COLUMN sourceFolderUri TEXT")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_playlists_sourceFolderUri " +
                        "ON playlists(sourceFolderUri)"
                )
            }
        }

        /**
         * v10: add songs.isMissing.
         *
         * A nullable-free column with a default, so existing rows stay valid and no table
         * rebuild is needed. SQLite applies the DEFAULT to every existing row, which is
         * exactly right: nothing is missing until a scan says so.
         */
        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE songs ADD COLUMN isMissing INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getInstance(context: Context): LocalifyDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    LocalifyDatabase::class.java,
                    "localify_database"
                )
                    .addMigrations(
                        MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4,
                        MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8,
                        MIGRATION_8_9, MIGRATION_9_10
                    )
                    .build()
                INSTANCE = instance
                instance
            }
        }

        /** For tests — in-memory instance */
        fun createInMemory(context: Context): LocalifyDatabase =
            Room.inMemoryDatabaseBuilder(context, LocalifyDatabase::class.java)
                .addMigrations(
                    MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4,
                    MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8,
                    MIGRATION_8_9, MIGRATION_9_10
                )
                .allowMainThreadQueries()
                .build()
    }
}
