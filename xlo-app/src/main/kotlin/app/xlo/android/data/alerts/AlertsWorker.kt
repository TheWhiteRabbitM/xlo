package app.xlo.android.data.alerts

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.xlo.android.domain.CheckAlertsUseCase
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import io.paritytech.polkadotapp.common.data.app.AppLifecycleState
import io.paritytech.polkadotapp.common.presentation.AppLifecycleObserver
import io.paritytech.polkadotapp.common.utils.logFailure
import java.util.concurrent.TimeUnit

private const val MAX_ATTEMPTS = 2

// Asking for the feeds of everybody sends about 270 KB each time: too much to do it often with mobile data.
private enum class Check(val workName: String, val network: NetworkType, val everyMinutes: Long) {
    Unmetered("XloAlertsUnmetered", NetworkType.UNMETERED, 15),
    Metered("XloAlertsMetered", NetworkType.METERED, 60),
}

/** There is no server that can wake the phone: the phone looks for news by itself every now and then. */
class AlertsWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val app = EntryPointAccessors.fromApplication(applicationContext, Dependencies::class.java)
        // While the app is on screen its own badge says what is new.
        if (app.appLifecycleObserver().getCurrentState() == AppLifecycleState.FOREGROUND) return Result.success()

        val isDone = app.checkAlerts()().logFailure("Failed to look for news").isSuccess

        return if (isDone || runAttemptCount + 1 >= MAX_ATTEMPTS) Result.success() else Result.retry()
    }

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Dependencies {
        fun checkAlerts(): CheckAlertsUseCase

        fun appLifecycleObserver(): AppLifecycleObserver
    }

    companion object {
        fun schedule(context: Context) = Check.entries.forEach { check ->
            val request = PeriodicWorkRequestBuilder<AlertsWorker>(check.everyMinutes, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(check.network).build())
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(check.workName, ExistingPeriodicWorkPolicy.UPDATE, request)
        }

        fun cancel(context: Context) = Check.entries.forEach { WorkManager.getInstance(context).cancelUniqueWork(it.workName) }
    }
}
