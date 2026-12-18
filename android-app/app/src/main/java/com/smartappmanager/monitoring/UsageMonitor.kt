package com.smartappmanager.monitoring

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import com.smartappmanager.data.database.dao.AppActivityDao
import com.smartappmanager.data.database.dao.ApplicationDao
import com.smartappmanager.data.preferences.AppPreferencesRepository
import com.smartappmanager.permissions.PermissionManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UsageMonitor @Inject constructor(
    @ApplicationContext private val context: Context,
    private val permissionManager: PermissionManager,
    private val usageEventProcessor: UsageEventProcessor,
    private val appActivityDao: AppActivityDao,
    private val applicationDao: ApplicationDao,
    private val preferencesRepository: AppPreferencesRepository
) {
    private val usageStatsManager: UsageStatsManager? =
        context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager

    /**
     * Collects UsageEvents from Android UsageStatsManager and reconciles them into Room.
     * Android limitation: UsageStatsManager retains detailed UsageEvents for a system-bounded
     * window (typically 7-10 days) and OEM power managers (MIUI/HyperOS, HiOS, One UI) may
     * coalesce background transitions.
     */
    suspend fun collectAndReconcile(lookbackMs: Long = 7L * 24 * 60 * 60 * 1000L): Int =
        withContext(Dispatchers.IO) {
            if (!permissionManager.hasUsageAccess()) return@withContext 0
            val manager = usageStatsManager ?: return@withContext 0

            val now = System.currentTimeMillis()
            val latestStored = appActivityDao.getLatestTimestamp()
            val startTime = maxOf(
                now - lookbackMs,
                (latestStored ?: (now - lookbackMs)) - 5 * 60 * 1000L
            )

            val rawEvents = mutableListOf<RawUsageEvent>()
            val usageEvents = manager.queryEvents(startTime, now)
            val event = UsageEvents.Event()
            while (usageEvents.hasNextEvent()) {
                usageEvents.getNextEvent(event)
                rawEvents.add(
                    RawUsageEvent(
                        packageName = event.packageName,
                        eventType = event.eventType,
                        timeStamp = event.timeStamp
                    )
                )
            }

            val knownApps = applicationDao.observeAll().first().associateBy { it.packageName }
            val processed = usageEventProcessor.processEvents(
                rawEvents = rawEvents,
                knownApps = knownApps,
                selfPackageName = context.packageName,
                nowMs = now
            )
            if (processed.isNotEmpty()) {
                appActivityDao.insertAll(processed)
            }
            preferencesRepository.updateLastReconciliation(now)
            processed.size
        }
}
