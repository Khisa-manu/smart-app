package com.smartappmanager.management

import com.smartappmanager.data.database.dao.AppActionDao
import com.smartappmanager.data.database.entities.AppActionEntity
import com.smartappmanager.domain.models.ActionType
import com.smartappmanager.domain.models.FallbackOutcome
import com.smartappmanager.domain.models.SafetyAssessment
import com.smartappmanager.domain.models.ScannedAppInfo
import com.smartappmanager.permissions.PermissionManager
import com.smartappmanager.safety.SafetyAnalyzer
import com.smartappmanager.scanner.ApplicationScanner
import javax.inject.Inject
import javax.inject.Singleton

data class FallbackStepDecision(
    val app: ScannedAppInfo,
    val safety: SafetyAssessment,
    val recommendedOutcome: FallbackOutcome,
    val explanation: String,
    val requiresManualIntentPrompt: Boolean = false
)

@Singleton
class FallbackOrchestrator @Inject constructor(
    private val scanner: ApplicationScanner,
    private val safetyAnalyzer: SafetyAnalyzer,
    private val permissionManager: PermissionManager,
    private val disableManager: DisableManager,
    private val hideManager: HideManager,
    private val adbManager: AdbManager,
    private val appActionDao: AppActionDao
) {
    /**
     * Evaluates Steps 1 through 6 of the Automatic Fallback Logic without silently escalating privileges.
     */
    suspend fun evaluateCandidate(packageName: String): FallbackStepDecision? {
        val app = scanner.verifySinglePackageState(packageName) ?: return null
        val safety = safetyAnalyzer.analyze(
            app = app,
            hasAdb = permissionManager.isShizukuAvailableAndAuthorized(),
            hasRoot = false,
            isDeviceOwner = permissionManager.isDeviceOwner()
        )

        if (safety.isEssentialProtected) {
            return FallbackStepDecision(
                app = app,
                safety = safety,
                recommendedOutcome = FallbackOutcome.BLOCKED_PROTECTED,
                explanation = "Blocked because ${app.appName} is an essential protected system app."
            )
        }

        if (safety.canUninstallNormal) {
            return FallbackStepDecision(
                app = app,
                safety = safety,
                recommendedOutcome = FallbackOutcome.UNINSTALLED_VERIFIED,
                explanation = "Eligible for standard Android uninstall confirmation.",
                requiresManualIntentPrompt = true
            )
        }

        if (safety.canUninstallAdb) {
            return FallbackStepDecision(
                app = app,
                safety = safety,
                recommendedOutcome = FallbackOutcome.UNINSTALLED_VERIFIED,
                explanation = "Eligible for removal via authorized ADB."
            )
        }

        if (safety.canDisable && permissionManager.isShizukuAvailableAndAuthorized()) {
            return FallbackStepDecision(
                app = app,
                safety = safety,
                recommendedOutcome = FallbackOutcome.DISABLED_VERIFIED,
                explanation = "Uninstall is unavailable; disabling via authorized ADB is supported."
            )
        }

        if (safety.canSuspendDeviceOwner) {
            return FallbackStepDecision(
                app = app,
                safety = safety,
                recommendedOutcome = FallbackOutcome.SUSPENDED_VERIFIED,
                explanation = "Disabling is unavailable; app suspension is supported."
            )
        }

        if (safety.canHideInLauncher) {
            return FallbackStepDecision(
                app = app,
                safety = safety,
                recommendedOutcome = FallbackOutcome.HIDDEN_LAUNCHER_ONLY,
                explanation = "Uninstall and disable are unavailable; launcher hiding is supported."
            )
        }

        appActionDao.insert(
            AppActionEntity(
                packageName = app.packageName,
                appName = app.appName,
                actionType = ActionType.MARKED_RESTRICTED.name,
                previousState = "ACTIVE",
                resultingState = "RESTRICTED",
                actionTimestamp = System.currentTimeMillis(),
                operationSuccess = false,
                errorMessage = "No supported non-destructive management mechanism available under current device privileges.",
                restorationMethod = null
            )
        )

        return FallbackStepDecision(
            app = app,
            safety = safety,
            recommendedOutcome = FallbackOutcome.RESTRICTED_NO_METHOD,
            explanation = "Restricted — no uninstall, disable, suspension, or hiding method is available under current permissions."
        )
    }

    /**
     * Executes automatic fallback after user confirmation when normal uninstall fails or is unavailable.
     */
    suspend fun executeNonRootFallbackAfterConfirmation(
        packageName: String,
        allowAdbUserRemoval: Boolean
    ): ManagementOperationResult {
        val decision = evaluateCandidate(packageName)
            ?: return ManagementOperationResult(false, "NOT_FOUND", "Package no longer exists.")

        if (decision.safety.isEssentialProtected) {
            return ManagementOperationResult(false, "PROTECTED", decision.explanation)
        }

        if (allowAdbUserRemoval && decision.safety.canUninstallAdb) {
            val adbResult = adbManager.uninstallForCurrentUserViaAdb(packageName)
            if (adbResult.success) return adbResult
        }

        if (decision.safety.canDisable && permissionManager.isShizukuAvailableAndAuthorized()) {
            val disableResult = disableManager.disablePackage(packageName, decision.app.appName, "ACTIVE")
            if (disableResult.success) return disableResult
        }

        if (decision.safety.canSuspendDeviceOwner) {
            val suspendResult = hideManager.suspendAsDeviceOwner(packageName, decision.app.appName, true, "ACTIVE")
            if (suspendResult.success) return suspendResult
        }

        if (decision.safety.canHideInLauncher) {
            return hideManager.hideInLauncher(packageName, decision.app.appName, "ACTIVE")
        }

        return ManagementOperationResult(
            success = false,
            verifiedState = "RESTRICTED",
            message = "Marked RESTRICTED: No authorized management method succeeded."
        )
    }
}
