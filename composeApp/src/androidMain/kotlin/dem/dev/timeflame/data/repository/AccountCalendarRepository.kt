package dem.dev.timeflame.data.repository

import android.content.Context
import android.database.sqlite.SQLiteException
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import dem.dev.timeflame.data.dto.CreateTaskRequestDto
import dem.dev.timeflame.domain.model.ResponseCode
import dem.dev.timeflame.domain.model.Result
import dem.dev.timeflame.domain.model.Task
import dem.dev.timeflame.domain.repository.TaskRepository
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

internal fun hasValidatedInternet(context: Context): Boolean {
    val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
    val network = cm.activeNetwork ?: return false
    return cm.getNetworkCapabilities(network)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
}

internal fun offlineTaskId(operation: UUID): String = "sync-" + operation.toString().replace("-", "")

internal class AccountCalendarRepository(
    private val context: Context,
    private val remote: GenesisTaskRepository,
    private val store: AccountCalendarStore,
    private val activeUid: () -> String?
) : TaskRepository {

    override suspend fun getTasksByUserIdInDiapason(userId: String, start: Long, end: Long): Result<List<Task>> =
        database {
            if (activeUid() != userId) return@database Result(ResponseCode.wrongCredentials)
            if (store.pending(userId, 1).isNotEmpty()) kick(userId, false)
            val response = if (hasValidatedInternet(context)) withTimeoutOrNull(5_000) {
                remote.getTasksByUserIdInDiapason(userId, start, end)
            } else null
            if (activeUid() != userId) return@database Result(ResponseCode.wrongCredentials)
            if (response?.isSuccess() == true && response.data != null) {
                store.refresh(userId, start, end, response.data.orEmpty())
                Result(ResponseCode.ok, store.month(userId, start, end))
            } else {
                // Return readable data but keep the failed cloud status for the connection indicator.
                Result(ResponseCode.networkUnavailable, store.month(userId, start, end))
            }
        }

    override suspend fun createTask(createTaskRequestDto: CreateTaskRequestDto): Result<Task> = database {
        val input = createTaskRequestDto
        if (activeUid() != input.userId) return@database Result(ResponseCode.wrongCredentials)
        val title = input.taskText.trim()
        if (title.isBlank() || title.length > 200) return@database Result(ResponseCode.badRequest)
        val due = LocalDateTime.parse(input.currentDateTimeStr, dateFormat)
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val draft = Task(offlineTaskId(UUID.randomUUID()), title, input.userId, due, false, false)
        store.insertDraft(draft)
        kick(input.userId, true)
        Result(ResponseCode.accepted, draft)
    }

    override suspend fun updateTask(task: Task): Result<Unit> = database {
        if (activeUid() != task.userId) return@database Result(ResponseCode.wrongCredentials)
        if (store.isPending(task.userId, task.id)) return@database Result(ResponseCode.networkUnavailable)
        val result = remote.updateTask(task)
        if (result.isSuccess()) store.cache(task)
        result
    }

    override suspend fun deleteTask(taskId: String): Result<Unit> = database {
        val owner = activeUid() ?: return@database Result(ResponseCode.wrongCredentials)
        if (store.isPending(owner, taskId)) return@database Result(ResponseCode.networkUnavailable)
        val result = remote.deleteTaskForAccount(taskId, owner)
        if (result.isSuccess()) store.remove(owner, taskId)
        result
    }

    private fun kick(owner: String, append: Boolean) {
        try {
            AccountTaskSyncWorker.schedule(context, owner, append)
        } catch (_: IllegalStateException) {
            // The draft is already committed and will be enqueued next time the calendar opens.
            Log.w("GenesisTasks", "Could not schedule task sync")
        }
    }

    suspend fun flush(owner: String): Boolean = withContext(Dispatchers.IO) {
        if (activeUid() != owner) return@withContext true
        val batch = store.pending(owner, 20)
        var retry = false
        for (task in batch) {
            if (activeUid() != owner) return@withContext true
            val accepted = withTimeoutOrNull(8_000) { remote.uploadOfflineTask(task) } == true
            if (accepted) store.acknowledge(task) else retry = true
        }
        !retry && store.pending(owner, 1).isEmpty()
    }

    private suspend fun <T> database(block: suspend () -> Result<T>): Result<T> = withContext(Dispatchers.IO) {
        try {
            block()
        } catch (_: SQLiteException) {
            Result(ResponseCode.badRequest)
        } catch (_: DateTimeParseException) {
            Result(ResponseCode.badRequest)
        }
    }

    private companion object {
        val dateFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.uuuu HH:mm", Locale.ROOT)
            .withResolverStyle(ResolverStyle.STRICT)
    }
}
