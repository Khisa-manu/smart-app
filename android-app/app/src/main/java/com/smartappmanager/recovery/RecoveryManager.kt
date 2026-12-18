package com.smartappmanager.recovery

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.smartappmanager.data.database.dao.AppActionDao
import com.smartappmanager.data.database.dao.ApplicationDao
import com.smartappmanager.data.database.entities.AppActionEntity
import com.smartappmanager.data.database.entities.ApplicationEntity
import com.smartappmanager.management.AdbManager
import com.smartappmanager.management.DisableManager
import com.smartappmanager.management.HideManager
import com.smartappmanager.management.ManagementOperationResult
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RecoveryManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val applicationDao: ApplicationDao,
    private val appActionDao: AppActionDao,
    private val disableManager: DisableManager,
    private val hideManager: HideManager,
    private val adbManager: AdbManager
) {
    fun observeRecoverableApps(): Flow<List<ApplicationEntity>> =
        applicationDao.observeManagedOrHidden()

    fun observeActionLogs(): Flow<List<AppActionEntity>> =
        appActionDao.observeAll()

    suspend fun restoreApplication(app: ApplicationEntity): ManagementOperationResult {
        return when {
            app.isHidden -> hideManager.unhideInLauncher(app.packageName, app.appName)
            app.isSuspended -> hideManager.suspendAsDeviceOwner(app.packageName, app.appName, false, "SUSPENDED")
            app.isDisabled -> disableManager.enablePackage(app.packageName, app.appName)
            app.isRemovedForUser && app.isSystemApp -> adbManager.restoreSystemPackageForUser(app.packageName, app.appName)
            else -> ManagementOperationResult(
                success = false,
                verifiedState = "REQUIRES_INSTALLER",
                message = "User-installed apps removed completely must be reinstalled via Google Play or the original APK."
            )
        }
    }

    fun openStoreListingForReinstall(packageName: String) {
        val marketIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val fallbackWeb = Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$packageName")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (marketIntent.resolveActivity(context.packageManager) != null) {
            context.startActivity(marketIntent)
        } else {
            context.startActivity(fallbackWeb)
        }
    }

    suspend fun clearActionLogs() {
        appActionDao.clearAll()
    }
}
