package com.turbodm.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        DownloadEntity::class,
        ChunkEntity::class,
        BookmarkEntity::class,
        HistoryEntity::class,
        SavedTabEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class TurboDMDatabase : RoomDatabase() {
    abstract fun downloadDao(): DownloadDao

    companion object {
        @Volatile
        private var instance: TurboDMDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `browsing_history` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `url` TEXT NOT NULL,
                        `host` TEXT NOT NULL,
                        `visitedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_browsing_history_visitedAt` ON `browsing_history` (`visitedAt`)"
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_browsing_history_url` ON `browsing_history` (`url`)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `saved_tabs` (
                        `id` INTEGER NOT NULL PRIMARY KEY,
                        `title` TEXT NOT NULL,
                        `url` TEXT NOT NULL,
                        `isDesktopMode` INTEGER NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `position` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): TurboDMDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    TurboDMDatabase::class.java,
                    "turbodm.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
