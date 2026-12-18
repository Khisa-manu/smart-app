package com.smartappmanager.monitoring

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.smartappmanager.data.preferences.AppPreferencesRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first

@HiltWorker
class UsageReconciliationWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val usageMonitor: UsageMonitor,
    private val preferencesRepository: AppPreferencesRepository
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        const val WORK_NAME = "smart_app_manager_usage_reconciliation"
    }

    override suspend fun doWork(): Result {
        val enabled = preferencesRepository.isMonitoringEnabled.first()
        if (!enabled) return Result.success()

        return runCatching {
            usageMonitor.collectAndReconcile()
        }.fold(
            onSuccess = { Result.success() },
            onFailure = { Result.retry() }
        )
    }
}
