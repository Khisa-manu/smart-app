package com.smartappmanager.domain.models

enum class AppOriginCategory {
    USER_INSTALLED,
    MANUFACTURER_INSTALLED,
    ANDROID_SYSTEM,
    UPDATED_SYSTEM,
    DISABLED,
    LAUNCHER_HIDDEN,
    RESTRICTED_OR_UNKNOWN
}

enum class RiskLevel {
    GREEN_SAFE_CANDIDATE,
    YELLOW_CAUTION,
    RED_PROTECTED
}

enum class ManagementMode {
    NORMAL,
    ADB_SHIZUKU,
    ROOT
}

enum class ActionType {
    UNINSTALL_NORMAL,
    UNINSTALL_ADB_USER,
    UNINSTALL_ROOT,
    DISABLE,
    ENABLE,
    LAUNCHER_HIDE,
    LAUNCHER_UNHIDE,
    SUSPEND_PACKAGE,
    UNSUSPEND_PACKAGE,
    REINSTALL_ADB_EXISTING,
    MARKED_RESTRICTED
}

enum class FallbackOutcome {
    UNINSTALLED_VERIFIED,
    DISABLED_VERIFIED,
    HIDDEN_LAUNCHER_ONLY,
    SUSPENDED_VERIFIED,
    BLOCKED_PROTECTED,
    RESTRICTED_NO_METHOD,
    CANCELLED_OR_FAILED
}

data class ScannedAppInfo(
    val packageName: String,
    val appName: String,
    val versionName: String,
    val versionCode: Long,
    val firstInstallTime: Long,
    val lastUpdateTime: Long,
    val category: Int,
    val installationSource: String?,
    val isSystemApp: Boolean,
    val isUpdatedSystemApp: Boolean,
    val isDisabled: Boolean,
    val isHiddenByLauncher: Boolean,
    val isSuspended: Boolean,
    val isRemovedForUser: Boolean,
    val targetSdk: Int,
    val requestedPermissions: List<String>,
    val launchActivityName: String?,
    val originCategory: AppOriginCategory
)

data class SafetyAssessment(
    val packageName: String,
    val riskLevel: RiskLevel,
    val safetyReason: String,
    val dependencyInformation: String,
    val isEssentialProtected: Boolean,
    val canUninstallNormal: Boolean,
    val canUninstallAdb: Boolean,
    val canDisable: Boolean,
    val canSuspendDeviceOwner: Boolean,
    val canHideInLauncher: Boolean,
    val manufacturerNotes: String
)

data class PrivilegeStatus(
    val hasUsageAccess: Boolean,
    val hasNotificationPermission: Boolean,
    val isAdbAuthorized: Boolean,
    val isShizukuRunning: Boolean,
    val isDeviceOwner: Boolean,
    val isRootAvailable: Boolean,
    val isRootAuthorizedByUser: Boolean,
    val deviceManufacturer: String,
    val androidSdk: Int
)

data class UnexpectedActivityFlag(
    val packageName: String,
    val appName: String,
    val reason: String,
    val launchCount24h: Int,
    val latestTimestamp: Long
)
