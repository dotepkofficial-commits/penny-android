package com.penny.app.service

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.penny.app.data.repository.PennyRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/**
 * Periodically locks completed days' snapshots so historical daily targets
 * remain immutable across month and day transitions.
 */
@HiltWorker
class DailySnapshotWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val repository: PennyRepository
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        const val WORK_NAME = "penny_daily_snapshot_lock"
    }

    override suspend fun doWork(): Result {
        return runCatching {
            repository.lockPastSnapshotsAndRefreshToday()
            Result.success()
        }.getOrElse {
            Result.retry()
        }
    }
}
