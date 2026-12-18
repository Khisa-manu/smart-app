package com.smartappmanager.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.smartappmanager.data.database.entities.AppActivityEntity
import kotlinx.coroutines.flow.Flow

data class AppUsageAggregate(
    val packageName: String,
    val appName: String,
    val launchCount: Int,
    val totalForegroundDuration: Long,
    val lastEventTimestamp: Long
)

@Dao
interface AppActivityDao {
    @Query("SELECT * FROM app_activities WHERE eventTimestamp BETWEEN :startMs AND :endMs ORDER BY eventTimestamp DESC")
    fun observeTimeline(startMs: Long, endMs: Long): Flow<List<AppActivityEntity>>

    @Query(
        """
        SELECT packageName, appName,
               SUM(CASE WHEN eventType = 'ACTIVITY_RESUMED' THEN 1 ELSE 0 END) AS launchCount,
               SUM(foregroundDuration) AS totalForegroundDuration,
               MAX(eventTimestamp) AS lastEventTimestamp
        FROM app_activities
        WHERE eventTimestamp BETWEEN :startMs AND :endMs
        GROUP BY packageName
        ORDER BY launchCount DESC
        """
    )
    fun observeUsageStats(startMs: Long, endMs: Long): Flow<List<AppUsageAggregate>>

    @Query("SELECT * FROM app_activities WHERE isUnexpected = 1 AND eventTimestamp >= :sinceMs ORDER BY eventTimestamp DESC")
    fun observeUnexpectedActivities(sinceMs: Long): Flow<List<AppActivityEntity>>

    @Query("SELECT MAX(eventTimestamp) FROM app_activities")
    suspend fun getLatestTimestamp(): Long?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(events: List<AppActivityEntity>)

    @Query("DELETE FROM app_activities")
    suspend fun clearAllHistory()
}
