package com.smartappmanager.management

import com.smartappmanager.data.database.dao.AppActionDao
import com.smartappmanager.data.database.dao.ApplicationDao
import com.smartappmanager.data.database.entities.AppActionEntity
import com.smartappmanager.domain.models.ActionType
import com.smartappmanager.permissions.PermissionManager
import com.smartappmanager.safety.SafetyAnalyzer
import com.smartappmanager.scanner.ApplicationScanner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku
import java.io.BufferedReader
import java.io.InputStreamReader
import javax.inject.Inject
import javax.inject.Singleton

data class ShellExecutionResult(
    val exitCode: Int,
    val output: String
)

@Singleton
class AdbManager @Inject constructor(
    private val permissionManager: PermissionManager,
    private val scanner: ApplicationScanner,
    private val safetyAnalyzer: SafetyAnalyzer,
    private val applicationDao: ApplicationDao,
    private val appActionDao: AppActionDao
) {
    /**
     * Executes an authorized shell command through Shizuku's ADB-privileged binder.
     * Never bypasses Android protections when Shizuku is absent or unauthorized.
     */
    suspend fun executeAuthorizedCommand(command: String): ShellExecutionResult = withContext(Dispatchers.IO) {
        if (!permissionManager.isShizukuAvailableAndAuthorized()) {
            return@withContext ShellExecutionResult(-1, "ADB / Shizuku authorization is not granted.")
        }

        runCatching {
            val method = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            ).apply { isAccessible = true }

            val process = method.invoke(null, arrayOf("sh", "-c", command), null, null) as Process
            val stdout = BufferedReader(InputStreamReader(process.inputStream)).readText()
            val stderr = BufferedReader(InputStreamReader(process.errorStream)).readText()
            val code = process.waitFor()
            ShellExecutionResult(code, (stdout + "\n" + stderr).trim())
        }.getOrElse { err ->
            ShellExecutionResult(-1, err.message ?: "ADB execution error")
        }
    }

    /**
     * Removes a package for user 0 (`pm uninstall --user 0 <pkg>`).
     * Note: For pre-installed system apps, this removes the package for the current user profile
     * while the APK remains intact on the read-only system/product partition.
     */
    suspend fun uninstallForCurrentUserViaAdb(packageName: String): ManagementOperationResult {
        val scanned = scanner.verifySinglePackageState(packageName)
            ?: return ManagementOperationResult(false, "NOT_FOUND", "Package $packageName not found.")

        val safety = safetyAnalyzer.analyze(
            scanned,
            hasAdb = true,
            hasRoot = false,
            isDeviceOwner = permissionManager.isDeviceOwner()
        )
        if (safety.isEssentialProtected) {
            return ManagementOperationResult(
                success = false,
                verifiedState = "PROTECTED",
                message = "Blocked: ${scanned.appName} is a protected essential system app."
            )
        }

        val previousState = if (scanned.isDisabled) "DISABLED" else "ACTIVE"
        val res = executeAuthorizedCommand("pm uninstall -k --user 0 $packageName")
        delay(400)
        val after = scanner.verifySinglePackageState(packageName)
        val removed = after == null

        if (removed) {
            if (scanned.isSystemApp) {
                applicationDao.setRemovedForUser(packageName, true)
            } else {
                applicationDao.deleteUninstalled(packageName)
            }
        }

        val resultingState = if (removed) "REMOVED_USER_0" else previousState
        appActionDao.insert(
            AppActionEntity(
                packageName = packageName,
                appName = scanned.appName,
                actionType = ActionType.UNINSTALL_ADB_USER.name,
                previousState = previousState,
                resultingState = resultingState,
                actionTimestamp = System.currentTimeMillis(),
                operationSuccess = removed,
                errorMessage = if (removed) null else res.output,
                restorationMethod = if (removed && scanned.isSystemApp) "ADB_INSTALL_EXISTING" else "REINSTALL_FROM_STORE"
            )
        )

        return ManagementOperationResult(
            success = removed,
            verifiedState = resultingState,
            message = if (removed) {
                if (scanned.isSystemApp) {
                    "Verified: ${scanned.appName} removed for your profile. You can restore it later from Recovery Manager."
                } else {
                    "Verified: ${scanned.appName} uninstalled via ADB."
                }
            } else {
                "Removal unsuccessful (${res.output}). Your device manufacturer may restrict changes to this app."
            }
        )
    }

    suspend fun restoreSystemPackageForUser(packageName: String, appName: String): ManagementOperationResult {
        val res = executeAuthorizedCommand("cmd package install-existing $packageName")
        delay(400)
        val after = scanner.verifySinglePackageState(packageName)
        val restored = after != null

        if (restored) {
            applicationDao.setRemovedForUser(packageName, false)
        }

        appActionDao.insert(
            AppActionEntity(
                packageName = packageName,
                appName = appName,
                actionType = ActionType.REINSTALL_ADB_EXISTING.name,
                previousState = "REMOVED_USER_0",
                resultingState = if (restored) "ACTIVE" else "REMOVED_USER_0",
                actionTimestamp = System.currentTimeMillis(),
                operationSuccess = restored,
                errorMessage = if (restored) null else res.output,
                restorationMethod = null
            )
        )

        return ManagementOperationResult(
            success = restored,
            verifiedState = if (restored) "ACTIVE" else "REMOVED_USER_0",
            message = if (restored) {
                "Verified: $appName restored to your device."
            } else {
                "Restoration failed (${res.output}). If this was a downloaded app, reinstall it from Google Play or its original installer."
            }
        )
    }
}
