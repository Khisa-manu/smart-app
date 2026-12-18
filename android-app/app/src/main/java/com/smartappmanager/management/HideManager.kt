package com.smartappmanager.management

import android.app.admin.DevicePolicyManager
import android.content.Context
import com.smartappmanager.data.database.dao.AppActionDao
import com.smartappmanager.data.database.dao.ApplicationDao
import com.smartappmanager.data.database.entities.AppActionEntity
import com.smartappmanager.data.preferences.AppPreferencesRepository
import com.smartappmanager.domain.models.ActionType
import com.smartappmanager.permissions.PermissionManager
import com.smartappmanager.scanner.ApplicationScanner
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.delay
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HideManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferencesRepository: AppPreferencesRepository,
    private val permissionManager: PermissionManager,
    private val disableManager: DisableManager,
    private val scanner: ApplicationScanner,
    private val applicationDao: ApplicationDao,
    private val appActionDao: AppActionDao
) {
    /**
     * Mechanism A: Launcher Hiding.
     * Removes the application from Paperglow App Manager's launcher drawer & supported launcher integrations.
     * Explicitly does NOT hide the app from Android System Settings or stop background services.
     */
    suspend fun hideInLauncher(packageName: String, appName: String, previousState: String): ManagementOperationResult {
        preferencesRepository.addLauncherHiddenPackage(packageName)
        applicationDao.setLauncherHidden(packageName, true)
        val verified = scanner.verifySinglePackageState(packageName)
        val isHidden = verified?.isHiddenByLauncher == true

        appActionDao.insert(
            AppActionEntity(
                packageName = packageName,
                appName = appName,
                actionType = ActionType.LAUNCHER_HIDE.name,
                previousState = previousState,
                resultingState = if (isHidden) "LAUNCHER_HIDDEN" else previousState,
                actionTimestamp = System.currentTimeMillis(),
                operationSuccess = isHidden,
                errorMessage = null,
                restorationMethod = "UNHIDE_IN_LAUNCHER"
            )
        )

        return ManagementOperationResult(
            success = isHidden,
            verifiedState = if (isHidden) "LAUNCHER_HIDDEN" else previousState,
            message = "Hidden from Paperglow App Manager launcher view. Note: Android Settings still lists this package and background services are unchanged."
        )
    }

    suspend fun unhideInLauncher(packageName: String, appName: String): ManagementOperationResult {
        preferencesRepository.removeLauncherHiddenPackage(packageName)
        applicationDao.setLauncherHidden(packageName, false)

        appActionDao.insert(
            AppActionEntity(
                packageName = packageName,
                appName = appName,
                actionType = ActionType.LAUNCHER_UNHIDE.name,
                previousState = "LAUNCHER_HIDDEN",
                resultingState = "VISIBLE",
                actionTimestamp = System.currentTimeMillis(),
                operationSuccess = true,
                errorMessage = null,
                restorationMethod = null
            )
        )

        return ManagementOperationResult(
            success = true,
            verifiedState = "VISIBLE",
            message = "$appName restored to launcher visibility."
        )
    }

    /**
     * Mechanism B: Application Disabling (delegated to DisableManager with privilege checks).
     */
    suspend fun disableViaSupportedMechanism(
        packageName: String,
        appName: String,
        previousState: String
    ): ManagementOperationResult = disableManager.disablePackage(packageName, appName, previousState)

    /**
     * Mechanism C: Authorized Package Suspension via DevicePolicyManager (requires Device Owner).
     */
    suspend fun suspendAsDeviceOwner(
        packageName: String,
        appName: String,
        suspend: Boolean,
        previousState: String
    ): ManagementOperationResult {
        if (!permissionManager.isDeviceOwner()) {
            return ManagementOperationResult(
                success = false,
                verifiedState = previousState,
                message = "App suspension requires Device Owner permissions."
            )
        }

        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        val failed = dpm.setPackagesSuspended(
            permissionManager.getAdminComponent(),
            arrayOf(packageName),
            suspend
        )
        delay(250)
        val verified = scanner.verifySinglePackageState(packageName)
        val actualSuspended = verified?.isSuspended == true
        val succeeded = failed.isEmpty() && (actualSuspended == suspend)

        if (succeeded) {
            applicationDao.setSuspended(packageName, suspend)
        }

        val resultingState = if (succeeded) {
            if (suspend) "SUSPENDED" else "ACTIVE"
        } else {
            previousState
        }

        appActionDao.insert(
            AppActionEntity(
                packageName = packageName,
                appName = appName,
                actionType = if (suspend) ActionType.SUSPEND_PACKAGE.name else ActionType.UNSUSPEND_PACKAGE.name,
                previousState = previousState,
                resultingState = resultingState,
                actionTimestamp = System.currentTimeMillis(),
                operationSuccess = succeeded,
                errorMessage = if (succeeded) null else "Package could not be suspended: ${failed.joinToString()}",
                restorationMethod = if (suspend && succeeded) "UNSUSPEND_DEVICE_OWNER" else null
            )
        )

        return ManagementOperationResult(
            success = succeeded,
            verifiedState = resultingState,
            message = if (succeeded) {
                if (suspend) "Verified: $appName suspended." else "Verified: $appName unsuspended."
            } else {
                "App suspension was declined for $packageName."
            }
        )
    }
}
