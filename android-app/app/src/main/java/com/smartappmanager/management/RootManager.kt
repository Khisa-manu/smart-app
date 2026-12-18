package com.smartappmanager.management

import com.smartappmanager.data.database.dao.AppActionDao
import com.smartappmanager.data.database.dao.ApplicationDao
import com.smartappmanager.data.database.entities.AppActionEntity
import com.smartappmanager.data.preferences.AppPreferencesRepository
import com.smartappmanager.domain.models.ActionType
import com.smartappmanager.safety.SafetyAnalyzer
import com.smartappmanager.scanner.ApplicationScanner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RootManager @Inject constructor(
    private val preferencesRepository: AppPreferencesRepository,
    private val scanner: ApplicationScanner,
    private val safetyAnalyzer: SafetyAnalyzer,
    private val applicationDao: ApplicationDao,
    private val appActionDao: AppActionDao
) {
    private val knownSuPaths = listOf(
        "/system/bin/su",
        "/system/xbin/su",
        "/sbin/su",
        "/su/bin/su",
        "/data/local/xbin/su",
        "/data/local/bin/su"
    )

    fun isRootBinaryAvailable(): Boolean = knownSuPaths.any { File(it).exists() }

    /**
     * Never silently runs root commands: requires both an existing rooted device
     * AND explicit user opt-in in Settings.
     */
    suspend fun executeRootDisableOrUserRemove(
        packageName: String,
        disableOnly: Boolean
    ): ManagementOperationResult = withContext(Dispatchers.IO) {
        if (!isRootBinaryAvailable()) {
            return@withContext ManagementOperationResult(false, "UNAVAILABLE", "Root access is not available on this device.")
        }
        if (!preferencesRepository.isRootAuthorized.first()) {
            return@withContext ManagementOperationResult(false, "UNAUTHORIZED", "Root mode has not been enabled in Settings.")
        }

        val scanned = scanner.verifySinglePackageState(packageName)
            ?: return@withContext ManagementOperationResult(false, "NOT_FOUND", "Package $packageName not found.")

        val safety = safetyAnalyzer.analyze(scanned, hasAdb = true, hasRoot = true, isDeviceOwner = false)
        if (safety.isEssentialProtected) {
            return@withContext ManagementOperationResult(
                false,
                "PROTECTED",
                "Blocked: Essential OS package ${scanned.appName} cannot be modified even in Root mode."
            )
        }

        val cmd = if (disableOnly) "pm disable $packageName" else "pm uninstall --user 0 $packageName"
        val execResult = runCatching {
            val process = ProcessBuilder("su", "-c", cmd).redirectErrorStream(true).start()
            val out = process.inputStream.bufferedReader().readText()
            val code = process.waitFor()
            ShellExecutionResult(code, out.trim())
        }.getOrElse { ShellExecutionResult(-1, it.message ?: "Root execution error") }

        delay(400)
        val after = scanner.verifySinglePackageState(packageName)
        val succeeded = if (disableOnly) after?.isDisabled == true else after == null

        if (succeeded) {
            if (disableOnly) applicationDao.setDisabled(packageName, true)
            else if (scanned.isSystemApp) applicationDao.setRemovedForUser(packageName, true)
            else applicationDao.deleteUninstalled(packageName)
        }

        val resultingState = when {
            !succeeded -> if (scanned.isDisabled) "DISABLED" else "ACTIVE"
            disableOnly -> "DISABLED"
            else -> "REMOVED_USER_0"
        }

        appActionDao.insert(
            AppActionEntity(
                packageName = packageName,
                appName = scanned.appName,
                actionType = if (disableOnly) ActionType.DISABLE.name else ActionType.UNINSTALL_ROOT.name,
                previousState = if (scanned.isDisabled) "DISABLED" else "ACTIVE",
                resultingState = resultingState,
                actionTimestamp = System.currentTimeMillis(),
                operationSuccess = succeeded,
                errorMessage = if (succeeded) null else execResult.output,
                restorationMethod = if (succeeded) "ROOT_REENABLE_OR_INSTALL_EXISTING" else null
            )
        )

        ManagementOperationResult(
            success = succeeded,
            verifiedState = resultingState,
            message = if (succeeded) "Verified root operation succeeded on ${scanned.appName}." else "Root operation failed: ${execResult.output}"
        )
    }
}
