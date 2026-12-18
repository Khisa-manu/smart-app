package com.smartappmanager.management

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.smartappmanager.data.database.dao.AppActionDao
import com.smartappmanager.data.database.dao.ApplicationDao
import com.smartappmanager.data.database.entities.AppActionEntity
import com.smartappmanager.domain.models.ActionType
import com.smartappmanager.scanner.ApplicationScanner
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.delay
import javax.inject.Inject
import javax.inject.Singleton

data class ManagementOperationResult(
    val success: Boolean,
    val verifiedState: String,
    val message: String
)

@Singleton
class UninstallManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val scanner: ApplicationScanner,
    private val applicationDao: ApplicationDao,
    private val appActionDao: AppActionDao
) {
    /**
     * Launches the official Android uninstall confirmation dialog.
     * Ordinary apps cannot silently uninstall other packages without user approval.
     */
    fun createNormalUninstallIntent(packageName: String): Intent {
        return Intent(Intent.ACTION_DELETE).apply {
            data = Uri.parse("package:$packageName")
            putExtra(Intent.EXTRA_RETURN_RESULT, true)
        }
    }

    /**
     * Must be called after the system uninstall prompt returns to verify actual package absence.
     */
    suspend fun verifyNormalUninstallResult(
        packageName: String,
        appName: String,
        previousState: String
    ): ManagementOperationResult {
        delay(400)
        val remaining = scanner.verifySinglePackageState(packageName)
        val succeeded = remaining == null

        val resultingState = if (succeeded) "UNINSTALLED" else "INSTALLED"
        if (succeeded) {
            applicationDao.deleteUninstalled(packageName)
        }

        appActionDao.insert(
            AppActionEntity(
                packageName = packageName,
                appName = appName,
                actionType = ActionType.UNINSTALL_NORMAL.name,
                previousState = previousState,
                resultingState = resultingState,
                actionTimestamp = System.currentTimeMillis(),
                operationSuccess = succeeded,
                errorMessage = if (succeeded) null else "User cancelled uninstall or package remains installed",
                restorationMethod = if (succeeded) "REINSTALL_FROM_PLAY_STORE" else null
            )
        )

        return ManagementOperationResult(
            success = succeeded,
            verifiedState = resultingState,
            message = if (succeeded) {
                "Verified: $appName was uninstalled."
            } else {
                "Uninstall not completed; $appName is still present on the device."
            }
        )
    }
}
