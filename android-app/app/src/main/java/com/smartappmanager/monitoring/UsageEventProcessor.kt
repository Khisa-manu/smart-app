package com.smartappmanager.monitoring

import android.app.usage.UsageEvents
import com.smartappmanager.data.database.entities.AppActivityEntity
import com.smartappmanager.data.database.entities.ApplicationEntity
import java.util.Calendar
import javax.inject.Inject
import javax.inject.Singleton

data class RawUsageEvent(
    val packageName: String,
    val eventType: Int,
    val timeStamp: Long
)

@Singleton
class UsageEventProcessor @Inject constructor() {

    companion object {
        const val UNEXPECTED_HIGH_FREQUENCY_THRESHOLD = 35
        const val RECENT_INSTALL_WINDOW_MS = 48L * 60L * 60L * 1000L
        private val TRUSTED_INSTALLERS = setOf(
            "com.android.vending",
            "com.sec.android.app.samsungapps",
            "com.xiaomi.market",
            "com.heytap.market",
            "com.bbk.appstore",
            "com.transsion.palmstore"
        )
    }

    fun processEvents(
        rawEvents: List<RawUsageEvent>,
        knownApps: Map<String, ApplicationEntity>,
        selfPackageName: String,
        nowMs: Long = System.currentTimeMillis()
    ): List<AppActivityEntity> {
        val sorted = rawEvents
            .filter { it.packageName != selfPackageName }
            .sortedBy { it.timeStamp }

        val activeForegroundStart = mutableMapOf<String, Long>()
        val launchCounts24h = mutableMapOf<String, Int>()
        val cutoff24h = nowMs - 24L * 60L * 60L * 1000L

        for (evt in sorted) {
            if (isForegroundResumeEvent(evt.eventType) && evt.timeStamp >= cutoff24h) {
                launchCounts24h[evt.packageName] = (launchCounts24h[evt.packageName] ?: 0) + 1
            }
        }

        val entities = mutableListOf<AppActivityEntity>()
        for (evt in sorted) {
            val appMeta = knownApps[evt.packageName]
            val appName = appMeta?.appName ?: evt.packageName

            if (isForegroundResumeEvent(evt.eventType)) {
                activeForegroundStart[evt.packageName] = evt.timeStamp
                val flagReason = evaluateUnexpectedLaunchReason(
                    packageName = evt.packageName,
                    timestamp = evt.timeStamp,
                    appMeta = appMeta,
                    launchCount24h = launchCounts24h[evt.packageName] ?: 1,
                    nowMs = nowMs
                )
                entities.add(
                    AppActivityEntity(
                        packageName = evt.packageName,
                        appName = appName,
                        eventType = "ACTIVITY_RESUMED",
                        eventTimestamp = evt.timeStamp,
                        foregroundDuration = 0L,
                        isUnexpected = flagReason != null,
                        unexpectedReason = flagReason
                    )
                )
            } else if (isForegroundPauseEvent(evt.eventType)) {
                val startTs = activeForegroundStart.remove(evt.packageName)
                val duration = if (startTs != null && evt.timeStamp >= startTs) {
                    evt.timeStamp - startTs
                } else {
                    0L
                }
                entities.add(
                    AppActivityEntity(
                        packageName = evt.packageName,
                        appName = appName,
                        eventType = "ACTIVITY_PAUSED",
                        eventTimestamp = evt.timeStamp,
                        foregroundDuration = duration,
                        isUnexpected = false,
                        unexpectedReason = null
                    )
                )
            }
        }
        return entities
    }

    private fun isForegroundResumeEvent(eventType: Int): Boolean {
        @Suppress("DEPRECATION")
        return eventType == UsageEvents.Event.ACTIVITY_RESUMED ||
            eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
    }

    private fun isForegroundPauseEvent(eventType: Int): Boolean {
        @Suppress("DEPRECATION")
        return eventType == UsageEvents.Event.ACTIVITY_PAUSED ||
            eventType == UsageEvents.Event.MOVE_TO_BACKGROUND
    }

    /**
     * Transparent, deterministic rule evaluation for unexpected activity.
     * Never accuses an app of being malware solely due to high launch counts.
     */
    fun evaluateUnexpectedLaunchReason(
        packageName: String,
        timestamp: Long,
        appMeta: ApplicationEntity?,
        launchCount24h: Int,
        nowMs: Long
    ): String? {
        val reasons = mutableListOf<String>()

        if (appMeta == null) {
            reasons.add("Unfamiliar package not found in standard launcher inventory ($packageName)")
        } else {
            val isRecentInstall = (nowMs - appMeta.firstInstallTime) <= RECENT_INSTALL_WINDOW_MS
            val isSideloaded = appMeta.installationSource != null &&
                !TRUSTED_INSTALLERS.contains(appMeta.installationSource) &&
                !appMeta.isSystemApp

            if (isRecentInstall && launchCount24h >= 10) {
                reasons.add("Recently installed (<48h) with $launchCount24h foreground launches in 24h")
            }
            if (isSideloaded) {
                reasons.add("Installed outside primary store (${appMeta.installationSource}); verify launch intent")
            }
            if (!appMeta.isSystemApp && appMeta.launchActivityName == null) {
                reasons.add("Foreground activity observed on app without standard launcher entry")
            }
        }

        val cal = Calendar.getInstance().apply { timeInMillis = timestamp }
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        if (hour in 1..4 && launchCount24h >= 5 && appMeta?.isSystemApp == false) {
            reasons.add("Repeated late-night foreground activation (${hour}:00 local time)")
        }

        if (launchCount24h >= UNEXPECTED_HIGH_FREQUENCY_THRESHOLD && appMeta?.isSystemApp == false) {
            reasons.add("High launch frequency ($launchCount24h opens in 24h); review if unexpected")
        }

        return if (reasons.isEmpty()) null else reasons.joinToString("; ")
    }
}
