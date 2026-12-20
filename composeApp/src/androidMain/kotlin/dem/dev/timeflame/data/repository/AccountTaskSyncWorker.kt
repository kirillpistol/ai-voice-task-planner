package dem.dev.timeflame.data.repository

import android.content.Context
import android.database.sqlite.SQLiteException
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

class AccountTaskSyncWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params), KoinComponent {
    private val calendar: AccountCalendarRepository by inject()

    override suspend fun doWork(): Result {
        val owner = inputData.getString(OWNER) ?: return Result.failure()
        return try {
            if (calendar.flush(owner)) Result.success() else Result.retry()
        } catch (_: SQLiteException) {
            Result.retry()
        }
    }

    companion object {
        private const val OWNER = "account_owner"

        internal fun schedule(context: Context, owner: String, append: Boolean) {
            val request = OneTimeWorkRequestBuilder<AccountTaskSyncWorker>()
                .setInputData(workDataOf(OWNER to owner))
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                "genesis-account-calendar-$owner",
                if (append) ExistingWorkPolicy.APPEND_OR_REPLACE else ExistingWorkPolicy.KEEP, request
            )
        }
    }
}
