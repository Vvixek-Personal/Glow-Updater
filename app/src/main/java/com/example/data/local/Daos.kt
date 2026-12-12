package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ManagedAppDao {
    @Query("SELECT * FROM managed_apps ORDER BY CASE WHEN updateState = 'UPDATE_AVAILABLE' THEN 0 WHEN isInstalled = 1 THEN 1 ELSE 2 END, displayName COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<ManagedAppEntity>>

    @Query("SELECT * FROM managed_apps")
    suspend fun getAll(): List<ManagedAppEntity>

    @Query("SELECT * FROM managed_apps WHERE packageName = :packageName")
    fun observeByPackage(packageName: String): Flow<ManagedAppEntity?>

    @Query("SELECT * FROM managed_apps WHERE packageName = :packageName")
    suspend fun getByPackage(packageName: String): ManagedAppEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(app: ManagedAppEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(apps: List<ManagedAppEntity>)

    @Update
    suspend fun update(app: ManagedAppEntity)

    @Query("DELETE FROM managed_apps WHERE packageName = :packageName")
    suspend fun deleteByPackage(packageName: String)

    @Query("UPDATE managed_apps SET lastNotifiedTag = :tag WHERE packageName = :packageName")
    suspend fun markNotified(packageName: String, tag: String)
}

@Dao
interface ReleaseRecordDao {
    @Query("SELECT * FROM release_records WHERE packageName = :packageName ORDER BY publishedAt DESC")
    fun observeForPackage(packageName: String): Flow<List<ReleaseRecordEntity>>

    @Query("SELECT * FROM release_records WHERE packageName = :packageName ORDER BY publishedAt DESC")
    suspend fun getForPackage(packageName: String): List<ReleaseRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(records: List<ReleaseRecordEntity>)

    @Query("DELETE FROM release_records WHERE packageName = :packageName")
    suspend fun deleteForPackage(packageName: String)
}

@Dao
interface DownloadRecordDao {
    @Query("SELECT * FROM download_records ORDER BY createdAt DESC LIMIT 100")
    fun observeAll(): Flow<List<DownloadRecordEntity>>

    @Query("SELECT * FROM download_records WHERE packageName = :packageName ORDER BY createdAt DESC LIMIT 1")
    suspend fun getLatestForPackage(packageName: String): DownloadRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: DownloadRecordEntity): Long

    @Query("DELETE FROM download_records")
    suspend fun clearAll()
}

@Dao
interface ActivityLogDao {
    @Query("SELECT * FROM activity_logs ORDER BY timestamp DESC LIMIT 200")
    fun observeAll(): Flow<List<ActivityLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: ActivityLogEntity)

    @Query("DELETE FROM activity_logs")
    suspend fun clearAll()
}

@Dao
interface HttpCacheDao {
    @Query("SELECT * FROM http_cache WHERE url = :url")
    suspend fun get(url: String): HttpCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: HttpCacheEntity)

    @Query("DELETE FROM http_cache")
    suspend fun clearAll()
}
