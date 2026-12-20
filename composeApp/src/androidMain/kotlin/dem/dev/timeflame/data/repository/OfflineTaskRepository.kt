package dem.dev.timeflame.data.repository

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteOpenHelper
import dem.dev.timeflame.data.dto.CreateTaskRequestDto
import dem.dev.timeflame.domain.model.ResponseCode
import dem.dev.timeflame.domain.model.Result
import dem.dev.timeflame.domain.model.Task
import dem.dev.timeflame.domain.repository.TaskRepository
import java.io.File
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val OFFLINE_TASK_PREFIX = "local-"
const val OFFLINE_USER_ID = "genesis-local-guest"

class OfflineTaskRepository(context: Context) : TaskRepository {
    private val db = object : SQLiteOpenHelper(
        context.applicationContext,
        File(context.noBackupFilesDir, "genesis-offline.db").absolutePath,
        null,
        1
    ) {
        override fun onCreate(database: SQLiteDatabase) {
            database.execSQL(
                """CREATE TABLE tasks (
                    id TEXT PRIMARY KEY NOT NULL,
                    title TEXT NOT NULL,
                    due INTEGER NOT NULL,
                    completed INTEGER NOT NULL
                )"""
            )
            database.execSQL("CREATE INDEX tasks_due_idx ON tasks(due)")
        }

        override fun onUpgrade(database: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            error("Missing offline database migration from $oldVersion to $newVersion")
        }
    }

    override suspend fun getTasksByUserIdInDiapason(userId: String, start: Long, end: Long):
        Result<List<Task>> = operation {
        if (userId != OFFLINE_USER_ID) return@operation Result(ResponseCode.wrongCredentials)
        val rows = db.readableDatabase.query(
            "tasks", arrayOf("id", "title", "due", "completed"),
            "due >= ? AND due <= ?", arrayOf(start.toString(), end.toString()), null, null, "due, id"
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(Task(cursor.getString(0), cursor.getString(1), OFFLINE_USER_ID,
                        cursor.getLong(2), cursor.getInt(3) != 0, false))
                }
            }
        }
        Result(ResponseCode.ok, rows)
    }

    override suspend fun createTask(createTaskRequestDto: CreateTaskRequestDto): Result<Task> = operation {
        if (createTaskRequestDto.userId != OFFLINE_USER_ID) return@operation Result(ResponseCode.wrongCredentials)
        val title = createTaskRequestDto.taskText.trim()
        if (title.isBlank() || title.length > 200) return@operation Result(ResponseCode.badRequest)
        val due = LocalDateTime.parse(createTaskRequestDto.currentDateTimeStr, dateFormat)
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val task = Task(OFFLINE_TASK_PREFIX + UUID.randomUUID().toString(), title, OFFLINE_USER_ID, due, false, false)
        db.writableDatabase.insertOrThrow("tasks", null, task.values().apply { put("id", task.id) })
        Result(ResponseCode.created, task)
    }

    override suspend fun updateTask(task: Task): Result<Unit> = operation {
        if (task.userId != OFFLINE_USER_ID) return@operation Result(ResponseCode.wrongCredentials)
        if (task.text.isBlank() || task.text.length > 200) return@operation Result(ResponseCode.badRequest)
        val count = db.writableDatabase.update("tasks", task.values(), "id = ?", arrayOf(task.id))
        if (count == 1) Result(ResponseCode.ok, Unit) else Result(ResponseCode.notFound)
    }

    override suspend fun deleteTask(taskId: String): Result<Unit> = operation {
        val count = db.writableDatabase.delete("tasks", "id = ?", arrayOf(taskId))
        if (count == 1) Result(ResponseCode.updated, Unit) else Result(ResponseCode.notFound)
    }

    private fun Task.values() = ContentValues().apply {
        put("title", text)
        put("due", timestamp)
        put("completed", if (completed) 1 else 0)
    }

    private suspend fun <T> operation(block: () -> Result<T>): Result<T> = withContext(Dispatchers.IO) {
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
            .withResolverStyle(java.time.format.ResolverStyle.STRICT)
    }
}

class SessionTaskRepository(
    private val offline: TaskRepository,
    private val online: TaskRepository
) : TaskRepository {
    private fun forUser(userId: String) = if (userId == OFFLINE_USER_ID) offline else online
    override suspend fun getTasksByUserIdInDiapason(userId: String, start: Long, end: Long) =
        forUser(userId).getTasksByUserIdInDiapason(userId, start, end)

    override suspend fun createTask(createTaskRequestDto: CreateTaskRequestDto) =
        forUser(createTaskRequestDto.userId).createTask(createTaskRequestDto)

    override suspend fun updateTask(task: Task) = forUser(task.userId).updateTask(task)

    override suspend fun deleteTask(taskId: String) =
        (if (taskId.startsWith(OFFLINE_TASK_PREFIX)) offline else online).deleteTask(taskId)
}
