package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ManagedAppEntity::class,
        ReleaseRecordEntity::class,
        DownloadRecordEntity::class,
        ActivityLogEntity::class,
        HttpCacheEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class GlowUpdaterDatabase : RoomDatabase() {
    abstract fun managedAppDao(): ManagedAppDao
    abstract fun releaseRecordDao(): ReleaseRecordDao
    abstract fun downloadRecordDao(): DownloadRecordDao
    abstract fun activityLogDao(): ActivityLogDao
    abstract fun httpCacheDao(): HttpCacheDao

    companion object {
        @Volatile
        private var instance: GlowUpdaterDatabase? = null

        fun getInstance(context: Context): GlowUpdaterDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    GlowUpdaterDatabase::class.java,
                    "glow_updater.db"
                )
                    .fallbackToDestructiveMigration(true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
