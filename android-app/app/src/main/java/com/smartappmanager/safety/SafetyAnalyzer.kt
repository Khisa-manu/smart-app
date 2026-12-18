package com.smartappmanager.safety

import android.os.Build
import com.smartappmanager.data.database.dao.AppSafetyDao
import com.smartappmanager.data.database.entities.AppSafetyEntity
import com.smartappmanager.domain.models.AppOriginCategory
import com.smartappmanager.domain.models.RiskLevel
import com.smartappmanager.domain.models.SafetyAssessment
import com.smartappmanager.domain.models.ScannedAppInfo
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SafetyAnalyzer @Inject constructor(
    private val appSafetyDao: AppSafetyDao
) {
    private val criticalCorePackages = setOf(
        "android",
        "com.android.systemui",
        "com.android.settings",
        "com.android.phone",
        "com.android.server.telecom",
        "com.android.providers.telephony",
        "com.android.providers.settings",
        "com.android.providers.contacts",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller",
        "com.android.webview",
        "com.google.android.webview",
        "com.android.keychain",
        "com.android.emergency",
        "com.android.inputmethod.latin",
        "com.google.android.gms",
        "com.google.android.gsf",
        "com.android.vending"
    )

    private val criticalKeywords = listOf(
        "systemui", "telephony", "emergency", "packageinstaller",
        "permissioncontroller", "keychain", "settings.intelligence",
        "networkstack", "tethering", "bluetooth", "wifi", "nfc",
        "biometric", "fingerprint", "faceunlock", "launcher"
    )

    private val knownSafeBloatPatterns = listOf(
        "facebook", "netflix", "booking", "linkedin", "spotify",
        "tiktok", "palmstore", "aha", "carlcare", "hiapp", "xclub",
        "miui.analytics", "msa", "daemon", "joyose", "gamecenter",
        "bixby", "samsung.android.app.tips", "arzone", "kids"
    )

    fun analyze(
        app: ScannedAppInfo,
        hasAdb: Boolean,
        hasRoot: Boolean,
        isDeviceOwner: Boolean,
        manufacturer: String = Build.MANUFACTURER
    ): SafetyAssessment {
        val pkgLower = app.packageName.lowercase()

        // Layer 1: Absolute critical OS & security protection
        val matchesCriticalExact = criticalCorePackages.contains(pkgLower)
        val matchesCriticalKeyword = app.isSystemApp && criticalKeywords.any { pkgLower.contains(it) }
        val holdsPrivilegedSecurityPerm = app.isSystemApp && app.requestedPermissions.any {
            it == "android.permission.MANAGE_USERS" ||
                it == "android.permission.INSTALL_PACKAGES" ||
                it == "android.permission.RECOVERY"
        }

        if (matchesCriticalExact || matchesCriticalKeyword || holdsPrivilegedSecurityPerm) {
            return SafetyAssessment(
                packageName = app.packageName,
                riskLevel = RiskLevel.RED_PROTECTED,
                safetyReason = "Essential Android OS, telephony, security, or launcher infrastructure. Modification can cause boot loops or loss of core device services.",
                dependencyInformation = buildDependencyInfo(app),
                isEssentialProtected = true,
                canUninstallNormal = false,
                canUninstallAdb = false,
                canDisable = false,
                canSuspendDeviceOwner = false,
                canHideInLauncher = false,
                manufacturerNotes = manufacturerNoteFor(manufacturer, app)
            )
        }

        // Layer 2: User-installed apps are normally safe uninstall candidates
        if (!app.isSystemApp) {
            return SafetyAssessment(
                packageName = app.packageName,
                riskLevel = RiskLevel.GREEN_SAFE_CANDIDATE,
                safetyReason = "User-installed package with no core OS dependencies.",
                dependencyInformation = "Independent user application (${app.requestedPermissions.size} declared permissions).",
                isEssentialProtected = false,
                canUninstallNormal = true,
                canUninstallAdb = hasAdb,
                canDisable = false,
                canSuspendDeviceOwner = isDeviceOwner,
                canHideInLauncher = app.launchActivityName != null,
                manufacturerNotes = manufacturerNoteFor(manufacturer, app)
            )
        }

        // Layer 3: Updated system apps or known OEM optional bloatware
        val matchesKnownOptionalBloat = knownSafeBloatPatterns.any { pkgLower.contains(it) }
        if (matchesKnownOptionalBloat || app.originCategory == AppOriginCategory.MANUFACTURER_INSTALLED) {
            val isSafeCandidate = matchesKnownOptionalBloat
            return SafetyAssessment(
                packageName = app.packageName,
                riskLevel = if (isSafeCandidate) RiskLevel.GREEN_SAFE_CANDIDATE else RiskLevel.YELLOW_CAUTION,
                safetyReason = if (isSafeCandidate) {
                    "Pre-installed partner or optional manufacturer app. Eligible for disabling, hiding, or authorized ADB removal."
                } else {
                    "Manufacturer-installed system app. Verify whether camera, cloud sync, themes, or system updates depend on it before modifying."
                },
                dependencyInformation = buildDependencyInfo(app),
                isEssentialProtected = false,
                canUninstallNormal = app.isUpdatedSystemApp, // uninstalls updates only
                canUninstallAdb = hasAdb,
                canDisable = true,
                canSuspendDeviceOwner = isDeviceOwner,
                canHideInLauncher = app.launchActivityName != null,
                manufacturerNotes = manufacturerNoteFor(manufacturer, app)
            )
        }

        // Layer 4: Remaining Android system apps default to YELLOW_CAUTION
        return SafetyAssessment(
            packageName = app.packageName,
            riskLevel = RiskLevel.YELLOW_CAUTION,
            safetyReason = "System application with potential shared dependencies. Extra confirmation required before disabling or ADB removal.",
            dependencyInformation = buildDependencyInfo(app),
            isEssentialProtected = false,
            canUninstallNormal = app.isUpdatedSystemApp,
            canUninstallAdb = hasAdb,
            canDisable = hasAdb || hasRoot,
            canSuspendDeviceOwner = isDeviceOwner,
            canHideInLauncher = app.launchActivityName != null,
            manufacturerNotes = manufacturerNoteFor(manufacturer, app)
        )
    }

    suspend fun persistSafetySnapshot(apps: List<ScannedAppInfo>) {
        val entities = apps.map { app ->
            val assessment = analyze(app, hasAdb = false, hasRoot = false, isDeviceOwner = false)
            AppSafetyEntity(
                packageName = app.packageName,
                riskLevel = assessment.riskLevel.name,
                safetyReason = assessment.safetyReason,
                dependencyInformation = assessment.dependencyInformation
            )
        }
        appSafetyDao.upsertAll(entities)
    }

    private fun buildDependencyInfo(app: ScannedAppInfo): String {
        val parts = mutableListOf<String>()
        if (app.isSystemApp) parts.add("Pre-installed system app")
        if (app.isUpdatedSystemApp) parts.add("Updated system app (updates can be reverted)")
        if (app.launchActivityName == null) parts.add("Background service (no launcher icon)")
        if (parts.isEmpty()) parts.add("Standard installed app")
        return parts.joinToString(" · ")
    }

    private fun manufacturerNoteFor(manufacturer: String, app: ScannedAppInfo): String {
        return when {
            manufacturer.equals("samsung", ignoreCase = true) ->
                "Samsung One UI restricts disabling some built-in packages; authorized ADB actions may apply."
            manufacturer.equals("xiaomi", ignoreCase = true) || manufacturer.equals("redmi", ignoreCase = true) ->
                "Xiaomi MIUI/HyperOS requires 'USB Debugging (Security Settings)' for ADB app changes."
            manufacturer.equals("tecno", ignoreCase = true) ||
                manufacturer.equals("infinix", ignoreCase = true) ||
                manufacturer.equals("itel", ignoreCase = true) ->
                "Transsion HiOS/XOS preloads regional partner apps; verify before removing system-linked stores."
            else ->
                "Standard Android ${Build.VERSION.RELEASE} package management rules apply."
        }
    }
}
