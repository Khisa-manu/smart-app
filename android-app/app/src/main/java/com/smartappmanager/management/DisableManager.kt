package com.smartappmanager.management

import android.content.Context
import android.content.pm.PackageManager
import com.smartappmanager.data.database.dao.AppActionDao
import com.smartappmanager.data.database.dao.ApplicationDao
import com.smartappmanager.data.database.entities.AppActionEntity
import com.smartappmanager.domain.models.ActionType
import com.smartappmanager.permissions.PermissionManager
import com.smartappmanager.scanner.ApplicationScanner
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.delay
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DisableManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val adbManager: AdbManager,
    private val permissionManager: PermissionManager,
    private val scanner: ApplicationScanner,
    private val applicationDao: ApplicationDao,
    private val appActionDao: AppActionDao
) {
    /**
     * Attempts to disable an eligible package via authorized ADB (Shizuku) when available.
     * Standard third-party apps without ADB/DeviceOwner cannot call setApplicationEnabledSetting
     * on other packages; in that case, guide the user to Android App Info where OEM allows Disable.
     */
    suspend fun disablePackage(
        packageName: String,
        appName: String,
        previousState: String
    ): ManagementOperationResult {
        if (!permissionManager.isShizukuAvailableAndAuthorized()) {
            return ManagementOperationResult(
                success = false,
                verifiedState = previousState,
                message = "Disabling another package programmatically requires authorized ADB (Shizuku). Opening Android App Info lets you tap Disable manually if your OEM allows it."
            )
        }

        val shellResult = adbManager.executeAuthorizedCommand("pm disable-user --user 0 $packageName")
        delay(350)
        val verified = scanner.verifySinglePackageState(packageName)
        val isNowDisabled = verified?.isDisabled == true

        if (isNowDisabled) {
            applicationDao.setDisabled(packageName, true)
        }

        val resultingState = if (isNowDisabled) "DISABLED" else previousState
        appActionDao.insert(
            AppActionEntity(
                packageName = packageName,
                appName = appName,
                actionType = ActionType.DISABLE.name,
                previousState = previousState,
                resultingState = resultingState,
                actionTimestamp = System.currentTimeMillis(),
                operationSuccess = isNowDisabled,
                errorMessage = if (isNowDisabled) null else shellResult.output,
                restorationMethod = if (isNowDisabled) "ENABLE_VIA_ADB_OR_SETTINGS" else null
            )
        )

        return ManagementOperationResult(
            success = isNowDisabled,
            verifiedState = resultingState,
            message = if (isNowDisabled) {
                "Verified: $appName is now disabled."
            } else {
                "Disable failed or restricted by device policy: ${shellResult.output}"
            }
        )
    }

    suspend fun enablePackage(packageName: String, appName: String): ManagementOperationResult {
        if (!permissionManager.isShizukuAvailableAndAuthorized()) {
            return ManagementOperationResult(
                success = false,
                verifiedState = "DISABLED",
                message = "Authorized ADB (Shizuku) is needed for one-tap enable, or enable manually in Android Settings -> Apps."
            )
        }

        val shellResult = adbManager.executeAuthorizedCommand("pm enable $packageName")
        delay(350)
        val verified = scanner.verifySinglePackageState(packageName)
        val isEnabled = verified != null && !verified.isDisabled

        if (isEnabled) {
            applicationDao.setDisabled(packageName, false)
        }

        appActionDao.insert(
            AppActionEntity(
                packageName = packageName,
                appName = appName,
                actionType = ActionType.ENABLE.name,
                previousState = "DISABLED",
                resultingState = if (isEnabled) "ENABLED" else "DISABLED",
                actionTimestamp = System.currentTimeMillis(),
                operationSuccess = isEnabled,
                errorMessage = if (isEnabled) null else shellResult.output,
                restorationMethod = null
            )
        )

        return ManagementOperationResult(
            success = isEnabled,
            verifiedState = if (isEnabled) "ENABLED" else "DISABLED",
            message = if (isEnabled) "Verified: $appName has been re-enabled." else "Could not verify re-enable: ${shellResult.output}"
        )
    }

    fun openSystemAppInfoForManualDisable(packageName: String) {
        val intent = permissionManager.buildAppDetailsSettingsIntent(packageName)
        if (intent.resolveActivity(context.packageManager) != null) {
            context.startActivity(intent)
        }
    }
}
