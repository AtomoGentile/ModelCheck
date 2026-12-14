package com.modelcheck.app.notifications

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.modelcheck.app.data.LiveDataFetcher
import com.modelcheck.app.data.ModelDataset
import com.modelcheck.app.data.SettingsStore
import com.modelcheck.app.model.NotificationSettings
import com.modelcheck.app.model.ScoringConfig
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

class ProviderSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val store = SettingsStore(applicationContext)
        val settings = store.userSettings.first()
        val notifSettings = settings.notifications
        if (!notifSettings.enabled || notifSettings.watchedProviders.isEmpty()) {
            return Result.success()
        }

        val selectedBenchmarks = store.selectedBenchmarks.first()
        val alreadyNotifiedIds = store.notifiedAlertIds.first()
        val fetcher = LiveDataFetcher()

        return runCatching {
            val outcome = fetcher.syncAll(
                baseModels = ModelDataset.models,
                artificialAnalysisApiKey = settings.artificialAnalysisApiKey,
                customFeedUrl = settings.customFeedUrl
            )

            val alerts = AlertDetector.detectAlerts(
                previousModels = ModelDataset.models,
                updatedModels = outcome.updatedModels,
                discoveredRemoteModels = outcome.newlyDiscoveredModels,
                alreadyNotifiedIds = alreadyNotifiedIds,
                settings = notifSettings,
                benchmarks = ModelDataset.benchmarks,
                scoringConfig = ScoringConfig(selectedBenchmarkIds = selectedBenchmarks)
            )

            if (alerts.isNotEmpty()) {
                // Show up to 3 individual notifications per background run to avoid spamming
                alerts.take(3).forEach { alert ->
                    ModelCheckNotifier.showAlert(applicationContext, alert)
                }
                store.appendAlertHistory(alerts)
            }
            Result.success()
        }.getOrElse {
            Result.retry()
        }
    }
}

object SyncScheduler {
    private const val UNIQUE_WORK_NAME = "modelcheck_provider_sync"

    fun applySchedule(context: Context, settings: NotificationSettings) {
        val workManager = WorkManager.getInstance(context)
        if (!settings.enabled || settings.watchedProviders.isEmpty()) {
            workManager.cancelUniqueWork(UNIQUE_WORK_NAME)
            return
        }

        val intervalHours = settings.checkIntervalHours.coerceIn(6, 72).toLong()
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = PeriodicWorkRequestBuilder<ProviderSyncWorker>(
            repeatInterval = intervalHours,
            repeatIntervalTimeUnit = TimeUnit.HOURS
        )
            .setConstraints(constraints)
            .build()

        workManager.enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }
}
