package com.smartappmanager

import android.app.usage.UsageEvents
import com.google.common.truth.Truth.assertThat
import com.smartappmanager.data.database.dao.AppSafetyDao
import com.smartappmanager.data.database.entities.ApplicationEntity
import com.smartappmanager.domain.models.AppOriginCategory
import com.smartappmanager.domain.models.RiskLevel
import com.smartappmanager.domain.models.ScannedAppInfo
import com.smartappmanager.monitoring.RawUsageEvent
import com.smartappmanager.monitoring.UsageEventProcessor
import com.smartappmanager.safety.SafetyAnalyzer
import com.smartappmanager.scanner.PackageClassifier
import io.mockk.mockk
import org.junit.Test

class SafetyAndUsageTests {

    private val safetyDao: AppSafetyDao = mockk(relaxed = true)
    private val safetyAnalyzer = SafetyAnalyzer(safetyDao)
    private val classifier = PackageClassifier()
    private val processor = UsageEventProcessor()

    @Test
    fun essentialSystemUiPackageIsAlwaysProtected() {
        val systemUi = ScannedAppInfo(
            packageName = "com.android.systemui",
            appName = "System UI",
            versionName = "15",
            versionCode = 35,
            firstInstallTime = 0L,
            lastUpdateTime = 0L,
            category = 0,
            installationSource = null,
            isSystemApp = true,
            isUpdatedSystemApp = false,
            isDisabled = false,
            isHiddenByLauncher = false,
            isSuspended = false,
            isRemovedForUser = false,
            targetSdk = 35,
            requestedPermissions = emptyList(),
            launchActivityName = null,
            originCategory = AppOriginCategory.ANDROID_SYSTEM
        )

        val assessment = safetyAnalyzer.analyze(systemUi, hasAdb = true, hasRoot = true, isDeviceOwner = true)
        assertThat(assessment.riskLevel).isEqualTo(RiskLevel.RED_PROTECTED)
        assertThat(assessment.isEssentialProtected).isTrue()
        assertThat(assessment.canUninstallAdb).isFalse()
        assertThat(assessment.canDisable).isFalse()
    }

    @Test
    fun preloadedOemPartnerBloatwareIsGreenCandidate() {
        val facebookStub = ScannedAppInfo(
            packageName = "com.facebook.appmanager",
            appName = "Meta App Manager",
            versionName = "1.0",
            versionCode = 1,
            firstInstallTime = 0L,
            lastUpdateTime = 0L,
            category = 0,
            installationSource = null,
            isSystemApp = true,
            isUpdatedSystemApp = false,
            isDisabled = false,
            isHiddenByLauncher = false,
            isSuspended = false,
            isRemovedForUser = false,
            targetSdk = 34,
            requestedPermissions = emptyList(),
            launchActivityName = null,
            originCategory = AppOriginCategory.MANUFACTURER_INSTALLED
        )

        val assessment = safetyAnalyzer.analyze(facebookStub, hasAdb = true, hasRoot = false, isDeviceOwner = false)
        assertThat(assessment.riskLevel).isEqualTo(RiskLevel.GREEN_SAFE_CANDIDATE)
        assertThat(assessment.canUninstallAdb).isTrue()
    }

    @Test
    fun usageProcessorPairsForegroundStartAndStopDurations() {
        val now = 1_700_000_000_000L
        val known = mapOf(
            "com.whatsapp" to ApplicationEntity(
                packageName = "com.whatsapp",
                appName = "WhatsApp",
                versionName = "2.24",
                versionCode = 100,
                isSystemApp = false,
                isUpdatedSystemApp = false,
                isDisabled = false,
                isHidden = false,
                isProtected = false,
                installationSource = "com.android.vending",
                originCategory = AppOriginCategory.USER_INSTALLED.name,
                targetSdk = 34,
                appCategory = 0,
                firstInstallTime = now - 86_400_000L * 30,
                lastUpdateTime = now,
                launchActivityName = "com.whatsapp.Main",
                requestedPermissionsSummary = "",
                lastScanned = now
            )
        )

        @Suppress("DEPRECATION")
        val raw = listOf(
            RawUsageEvent("com.whatsapp", UsageEvents.Event.ACTIVITY_RESUMED, now - 60_000L),
            RawUsageEvent("com.whatsapp", UsageEvents.Event.ACTIVITY_PAUSED, now - 15_000L)
        )

        val processed = processor.processEvents(raw, known, "com.smartappmanager", now)
        assertThat(processed).hasSize(2)
        assertThat(processed[1].foregroundDuration).isEqualTo(45_000L)
        assertThat(processed[0].isUnexpected).isFalse()
    }
}
