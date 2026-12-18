package com.smartappmanager.scanner

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import com.smartappmanager.data.database.dao.ApplicationDao
import com.smartappmanager.data.database.entities.ApplicationEntity
import com.smartappmanager.data.preferences.AppPreferencesRepository
import com.smartappmanager.domain.models.ScannedAppInfo
import com.smartappmanager.safety.SafetyAnalyzer
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ApplicationScanner @Inject constructor(
    @ApplicationContext private val context: Context,
    private val packageClassifier: PackageClassifier,
    private val safetyAnalyzer: SafetyAnalyzer,
    private val applicationDao: ApplicationDao,
    private val preferencesRepository: AppPreferencesRepository
) {
    private val pm: PackageManager = context.packageManager

    suspend fun scanAndPersistAll(): List<ScannedAppInfo> = withContext(Dispatchers.IO) {
        val hiddenPackages = preferencesRepository.launcherHiddenPackages.first()
        val now = System.currentTimeMillis()

        val flags = PackageManager.GET_PERMISSIONS or PackageManager.MATCH_DISABLED_COMPONENTS
        val installedPackages: List<PackageInfo> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(flags.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.getInstalledPackages(flags)
        }

        val knownExisting = applicationDao.observeAll().first().associateBy { it.packageName }
        val discovered = installedPackages.mapNotNull { pkgInfo ->
            val appInfo = pkgInfo.applicationInfo ?: return@mapNotNull null
            mapToScannedAppInfo(pkgInfo, appInfo, hiddenPackages.contains(pkgInfo.packageName))
        }

        val discoveredMap = discovered.associateBy { it.packageName }

        // Detect packages previously recorded as system/OEM that are now absent from current user (e.g. ADB user-0 uninstall)
        val retainedUserRemoved = knownExisting.values
            .filter { existing ->
                !discoveredMap.containsKey(existing.packageName) &&
                    (existing.isSystemApp || existing.isRemovedForUser)
            }
            .map { it.copy(isRemovedForUser = true, lastScanned = now) }

        val entities = discovered.map { info ->
            val safety = safetyAnalyzer.analyze(info, hasAdb = false, hasRoot = false, isDeviceOwner = false)
            ApplicationEntity(
                packageName = info.packageName,
                appName = info.appName,
                versionName = info.versionName,
                versionCode = info.versionCode,
                isSystemApp = info.isSystemApp,
                isUpdatedSystemApp = info.isUpdatedSystemApp,
                isDisabled = info.isDisabled,
                isHidden = info.isHiddenByLauncher,
                isProtected = safety.isEssentialProtected,
                isSuspended = info.isSuspended,
                isRemovedForUser = false,
                installationSource = info.installationSource,
                originCategory = info.originCategory.name,
                targetSdk = info.targetSdk,
                appCategory = info.category,
                firstInstallTime = info.firstInstallTime,
                lastUpdateTime = info.lastUpdateTime,
                launchActivityName = info.launchActivityName,
                requestedPermissionsSummary = info.requestedPermissions.take(25).joinToString(","),
                lastScanned = now
            )
        }

        applicationDao.upsertAll(entities + retainedUserRemoved)
        safetyAnalyzer.persistSafetySnapshot(discovered)
        discovered
    }

    suspend fun verifySinglePackageState(packageName: String): ScannedAppInfo? = withContext(Dispatchers.IO) {
        val hiddenPackages = preferencesRepository.launcherHiddenPackages.first()
        val flags = PackageManager.GET_PERMISSIONS or PackageManager.MATCH_DISABLED_COMPONENTS
        val pkgInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, flags)
            }
        }.getOrNull() ?: return@withContext null

        val appInfo = pkgInfo.applicationInfo ?: return@withContext null
        mapToScannedAppInfo(pkgInfo, appInfo, hiddenPackages.contains(packageName))
    }

    private fun mapToScannedAppInfo(
        pkgInfo: PackageInfo,
        appInfo: ApplicationInfo,
        isHiddenByLauncher: Boolean
    ): ScannedAppInfo {
        val appName = pm.getApplicationLabel(appInfo).toString().ifBlank { pkgInfo.packageName }
        val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pkgInfo.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            pkgInfo.versionCode.toLong()
        }
        val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
        val isUpdatedSystem = (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
        val isSuspended = (appInfo.flags and ApplicationInfo.FLAG_SUSPENDED) != 0
        val category = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) appInfo.category else ApplicationInfo.CATEGORY_UNDEFINED

        val installSource = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                pm.getInstallSourceInfo(pkgInfo.packageName).installingPackageName
            } else {
                @Suppress("DEPRECATION")
                pm.getInstallerPackageName(pkgInfo.packageName)
            }
        }.getOrNull()

        val launchIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            setPackage(pkgInfo.packageName)
        }
        val launchActivity = pm.resolveActivity(launchIntent, 0)?.activityInfo?.name

        return ScannedAppInfo(
            packageName = pkgInfo.packageName,
            appName = appName,
            versionName = pkgInfo.versionName ?: "N/A",
            versionCode = versionCode,
            firstInstallTime = pkgInfo.firstInstallTime,
            lastUpdateTime = pkgInfo.lastUpdateTime,
            category = category,
            installationSource = installSource,
            isSystemApp = isSystem,
            isUpdatedSystemApp = isUpdatedSystem,
            isDisabled = !appInfo.enabled,
            isHiddenByLauncher = isHiddenByLauncher,
            isSuspended = isSuspended,
            isRemovedForUser = false,
            targetSdk = appInfo.targetSdkVersion,
            requestedPermissions = pkgInfo.requestedPermissions?.toList().orEmpty(),
            launchActivityName = launchActivity,
            originCategory = packageClassifier.classify(pkgInfo.packageName, appInfo, isHiddenByLauncher)
        )
    }
}
