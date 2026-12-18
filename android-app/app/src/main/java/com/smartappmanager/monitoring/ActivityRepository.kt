package com.smartappmanager.monitoring

import com.smartappmanager.data.database.dao.AppActivityDao
import com.smartappmanager.data.database.dao.AppUsageAggregate
import com.smartappmanager.data.database.entities.AppActivityEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ActivityRepository @Inject constructor(
    private val appActivityDao: AppActivityDao,
    private val usageMonitor: UsageMonitor
) {
    fun observeTimeline(startMs: Long, endMs: Long): Flow<List<AppActivityEntity>> =
        appActivityDao.observeTimeline(startMs, endMs)

    fun observeUsageStats(startMs: Long, endMs: Long): Flow<List<AppUsageAggregate>> =
        appActivityDao.observeUsageStats(startMs, endMs)

    fun observeUnexpectedActivities(sinceMs: Long): Flow<List<AppActivityEntity>> =
        appActivityDao.observeUnexpectedActivities(sinceMs)

    suspend fun syncLatestEvents(): Int = usageMonitor.collectAndReconcile()

    suspend fun clearHistory() {
        appActivityDao.clearAllHistory()
    }
}
