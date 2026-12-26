package com.turbodm.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [DownloadEntity::class, ChunkEntity::class, BookmarkEntity::class],
    version = 1,
    exportSchema = false
)
abstract class TurboDMDatabase : RoomDatabase() {
    abstract fun downloadDao(): DownloadDao

    companion object {
        @Volatile
        private var instance: TurboDMDatabase? = null

        fun getInstance(context: Context): TurboDMDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    TurboDMDatabase::class.java,
                    "turbodm.db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { instance = it }
            }
        }
    }
}
