package com.smartappmanager.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smartappmanager.data.database.dao.AppSafetyDao
import com.smartappmanager.data.database.dao.AppUsageAggregate
import com.smartappmanager.data.database.dao.ApplicationDao
import com.smartappmanager.data.database.entities.AppActionEntity
import com.smartappmanager.data.database.entities.AppActivityEntity
import com.smartappmanager.data.database.entities.AppSafetyEntity
import com.smartappmanager.data.database.entities.ApplicationEntity
import com.smartappmanager.data.preferences.AppPreferencesRepository
import com.smartappmanager.data.preferences.ThemePreference
import com.smartappmanager.domain.models.PrivilegeStatus
import com.smartappmanager.management.AdbManager
import com.smartappmanager.management.DisableManager
import com.smartappmanager.management.FallbackOrchestrator
import com.smartappmanager.management.HideManager
import com.smartappmanager.management.ManagementOperationResult
import com.smartappmanager.management.RootManager
import com.smartappmanager.management.UninstallManager
import com.smartappmanager.monitoring.ActivityRepository
import com.smartappmanager.permissions.PermissionManager
import com.smartappmanager.recovery.RecoveryManager
import com.smartappmanager.scanner.ApplicationScanner
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class ActivityDateFilter {
    TODAY,
    YESTERDAY,
    LAST_7_DAYS,
    LAST_30_DAYS,
    CUSTOM
}

data class PendingUninstallPrompt(
    val packageName: String,
    val appName: String,
    val previousState: String
)

data class OperationOutcomeDialogState(
    val title: String,
    val message: String,
    val success: Boolean
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SmartAppViewModel @Inject constructor(
    private val applicationDao: ApplicationDao,
    private val appSafetyDao: AppSafetyDao,
    private val scanner: ApplicationScanner,
    private val activityRepository: ActivityRepository,
    private val permissionManager: PermissionManager,
    private val uninstallManager: UninstallManager,
    private val disableManager: DisableManager,
    private val hideManager: HideManager,
    private val adbManager: AdbManager,
    private val rootManager: RootManager,
    private val fallbackOrchestrator: FallbackOrchestrator,
    private val recoveryManager: RecoveryManager,
    private val preferencesRepository: AppPreferencesRepository
) : ViewModel() {

    private val _dateFilter = MutableStateFlow(ActivityDateFilter.TODAY)
    val dateFilter: StateFlow<ActivityDateFilter> = _dateFilter.asStateFlow()

    private val _customDateRange = MutableStateFlow(
        (System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000L) to System.currentTimeMillis()
    )
    val customDateRange: StateFlow<Pair<Long, Long>> = _customDateRange.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _lastSyncedTimestamp = MutableStateFlow<Long?>(null)
    val lastSyncedTimestamp: StateFlow<Long?> = _lastSyncedTimestamp.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _operationDialog = MutableStateFlow<OperationOutcomeDialogState?>(null)
    val operationDialog: StateFlow<OperationOutcomeDialogState?> = _operationDialog.asStateFlow()

    private val _pendingUninstall = MutableStateFlow<PendingUninstallPrompt?>(null)
    val pendingUninstall: StateFlow<PendingUninstallPrompt?> = _pendingUninstall.asStateFlow()

    private val _privileges = MutableStateFlow<PrivilegeStatus?>(null)
    val privileges: StateFlow<PrivilegeStatus?> = _privileges.asStateFlow()

    val themePreference: StateFlow<ThemePreference> = preferencesRepository.themePreference
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ThemePreference.SYSTEM)

    val isMonitoringEnabled: StateFlow<Boolean> = preferencesRepository.isMonitoringEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    val isOnboardingCompleted: StateFlow<Boolean> = preferencesRepository.isOnboardingCompleted
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val allApps: StateFlow<List<ApplicationEntity>> = applicationDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val safetyMap: StateFlow<Map<String, AppSafetyEntity>> = appSafetyDao.observeAll()
        .map { list -> list.associateBy { it.packageName } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val recoverableApps: StateFlow<List<ApplicationEntity>> = recoveryManager.observeRecoverableApps()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val actionLogs: StateFlow<List<AppActionEntity>> = recoveryManager.observeActionLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val timelineEvents: StateFlow<List<AppActivityEntity>> = _dateFilter.flatMapLatest { filter ->
        val (start, end) = rangeForFilter(filter)
        activityRepository.observeTimeline(start, end)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val usageAggregates: StateFlow<List<AppUsageAggregate>> = _dateFilter.flatMapLatest { filter ->
        val (start, end) = rangeForFilter(filter)
        activityRepository.observeUsageStats(start, end)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val unexpectedActivities: StateFlow<List<AppActivityEntity>> =
        activityRepository.observeUnexpectedActivities(System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000L)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        refreshPrivileges()
        runFullScanAndSync()
    }

    fun refreshPrivileges() {
        viewModelScope.launch {
            _privileges.value = permissionManager.getPrivilegeStatus(rootManager)
        }
    }

    fun runFullScanAndSync() {
        viewModelScope.launch {
            _isScanning.value = true
            runCatching {
                scanner.scanAndPersistAll()
                activityRepository.syncLatestEvents()
            }.onSuccess { count ->
                _lastSyncedTimestamp.value = System.currentTimeMillis()
                _statusBanner.value = "Scan complete. Updated $count activity records."
            }.onFailure { err ->
                _statusBanner.value = "Scan warning: ${err.message}"
            }
            _isScanning.value = false
            refreshPrivileges()
        }
    }

    fun setDateFilter(filter: ActivityDateFilter) {
        _dateFilter.value = filter
    }

    fun setCustomDateRange(startMs: Long, endMs: Long) {
        _customDateRange.value = startMs to endMs
        _dateFilter.value = ActivityDateFilter.CUSTOM
    }

    fun requestNormalUninstall(app: ApplicationEntity) {
        _pendingUninstall.value = PendingUninstallPrompt(
            packageName = app.packageName,
            appName = app.appName,
            previousState = if (app.isDisabled) "DISABLED" else "ACTIVE"
        )
    }

    fun buildUninstallIntent(packageName: String) = uninstallManager.createNormalUninstallIntent(packageName)

    fun onUninstallActivityResult() {
        val pending = _pendingUninstall.value ?: return
        _pendingUninstall.value = null
        viewModelScope.launch {
            val res = uninstallManager.verifyNormalUninstallResult(
                pending.packageName,
                pending.appName,
                pending.previousState
            )
            _operationDialog.value = OperationOutcomeDialogState(
                title = if (res.success) "Uninstall Verified" else "Uninstall Incomplete",
                message = res.message,
                success = res.success
            )
            scanner.scanAndPersistAll()
        }
    }

    fun executeFallback(packageName: String, allowAdbRemoval: Boolean) {
        viewModelScope.launch {
            val res: ManagementOperationResult = fallbackOrchestrator.executeNonRootFallbackAfterConfirmation(
                packageName = packageName,
                allowAdbUserRemoval = allowAdbRemoval
            )
            _operationDialog.value = OperationOutcomeDialogState(
                title = if (res.success) "Operation Verified" else "Fallback Result",
                message = res.message,
                success = res.success
            )
            scanner.scanAndPersistAll()
        }
    }

    fun executeDisableViaAdb(app: ApplicationEntity) {
        viewModelScope.launch {
            val res = disableManager.disablePackage(
                app.packageName,
                app.appName,
                if (app.isDisabled) "DISABLED" else "ACTIVE"
            )
            _operationDialog.value = OperationOutcomeDialogState(
                title = if (res.success) "Package Disabled" else "Disable Unavailable",
                message = res.message,
                success = res.success
            )
            scanner.scanAndPersistAll()
        }
    }

    fun executeHideInLauncher(app: ApplicationEntity) {
        viewModelScope.launch {
            val res = hideManager.hideInLauncher(app.packageName, app.appName, "ACTIVE")
            _operationDialog.value = OperationOutcomeDialogState(
                title = "Launcher Visibility Updated",
                message = res.message,
                success = res.success
            )
        }
    }

    fun executeSuspendDeviceOwner(app: ApplicationEntity, suspend: Boolean) {
        viewModelScope.launch {
            val res = hideManager.suspendAsDeviceOwner(app.packageName, app.appName, suspend, "ACTIVE")
            _operationDialog.value = OperationOutcomeDialogState(
                title = if (res.success) "Suspension Updated" else "Suspension Unavailable",
                message = res.message,
                success = res.success
            )
            scanner.scanAndPersistAll()
        }
    }

    fun executeAdbUninstall(packageName: String) {
        viewModelScope.launch {
            val res = adbManager.uninstallForCurrentUserViaAdb(packageName)
            _operationDialog.value = OperationOutcomeDialogState(
                title = if (res.success) "App Removed" else "ADB Operation Failed",
                message = res.message,
                success = res.success
            )
            scanner.scanAndPersistAll()
        }
    }

    fun executeRootAction(packageName: String, disableOnly: Boolean) {
        viewModelScope.launch {
            val res = rootManager.executeRootDisableOrUserRemove(packageName, disableOnly)
            _operationDialog.value = OperationOutcomeDialogState(
                title = if (res.success) "Root Operation Verified" else "Root Operation Failed",
                message = res.message,
                success = res.success
            )
            scanner.scanAndPersistAll()
        }
    }

    fun restoreApp(app: ApplicationEntity) {
        viewModelScope.launch {
            val res = recoveryManager.restoreApplication(app)
            _operationDialog.value = OperationOutcomeDialogState(
                title = if (res.success) "Application Restored" else "Manual Step Required",
                message = res.message,
                success = res.success
            )
            scanner.scanAndPersistAll()
        }
    }

    fun clearActionLogs() {
        viewModelScope.launch {
            recoveryManager.clearActionLogs()
            _statusBanner.value = "Management action history cleared."
        }
    }

    fun openManualAppInfo(packageName: String) = disableManager.openSystemAppInfoForManualDisable(packageName)

    fun openStoreReinstall(packageName: String) = recoveryManager.openStoreListingForReinstall(packageName)

    fun openUsageAccessSettings() = permissionManager.buildUsageAccessSettingsIntent()

    fun requestShizuku() {
        permissionManager.requestShizukuPermission()
        refreshPrivileges()
    }

    fun setTheme(theme: ThemePreference) {
        viewModelScope.launch { preferencesRepository.setTheme(theme) }
    }

    fun setMonitoringEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setMonitoringEnabled(enabled) }
    }

    fun setRootAuthorized(authorized: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setRootAuthorized(authorized)
            refreshPrivileges()
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch { preferencesRepository.setOnboardingCompleted(true) }
    }

    fun clearMonitoringHistory() {
        viewModelScope.launch {
            activityRepository.clearHistory()
            _statusBanner.value = "Local usage history deleted."
        }
    }

    fun dismissBanner() {
        _statusBanner.value = null
    }

    fun dismissOperationDialog() {
        _operationDialog.value = null
    }

    private fun rangeForFilter(filter: ActivityDateFilter): Pair<Long, Long> {
        val now = System.currentTimeMillis()
        val dayMs = 24L * 60 * 60 * 1000L
        return when (filter) {
            ActivityDateFilter.TODAY -> (now - dayMs) to now
            ActivityDateFilter.YESTERDAY -> (now - 2 * dayMs) to (now - dayMs)
            ActivityDateFilter.LAST_7_DAYS -> (now - 7 * dayMs) to now
            ActivityDateFilter.LAST_30_DAYS -> (now - 30 * dayMs) to now
            ActivityDateFilter.CUSTOM -> _customDateRange.value
        }
    }
}
