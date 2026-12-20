package dem.dev.timeflame.data.repository

import android.util.Log
import com.google.android.gms.tasks.Task as GoogleTask
import com.google.firebase.auth.FirebaseAuth
import dem.dev.timeflame.data.dto.CreateTaskRequestDto
import dem.dev.timeflame.domain.model.ResponseCode
import dem.dev.timeflame.domain.model.Result
import dem.dev.timeflame.domain.model.Task
import dem.dev.timeflame.domain.repository.TaskRepository
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Android API v2 integration; Firebase owns identity and refreshes ID tokens. */
class GenesisTaskRepository internal constructor(
    private val httpClient: HttpClient,
    private val baseUrl: String,
    private val scopedToken: (suspend (String) -> String)? = null,
    private val idToken: suspend () -> String
) : TaskRepository {

    constructor(httpClient: HttpClient, firebaseAuth: FirebaseAuth = FirebaseAuth.getInstance()) : this(
        httpClient,
        "https://api.pistolgenesis.ru/api/v2/tasks",
        scopedToken = { expected ->
            val user = firebaseAuth.currentUser?.takeIf { it.uid == expected } ?: error("Account changed")
            user.getIdToken(false).awaitFirebaseTask().token ?: error("Missing Firebase ID token")
        },
        idToken = {
            val user = firebaseAuth.currentUser ?: error("Not signed in")
            user.getIdToken(false).awaitFirebaseTask().token ?: error("Missing Firebase ID token")
        }
    )

    private suspend fun authHeader(owner: String? = null): String {
        val token = if (owner == null || scopedToken == null) idToken() else scopedToken.invoke(owner)
        return "Bearer $token"
    }

    internal suspend fun uploadOfflineTask(task: Task): Boolean {
        val match = offlineId.matchEntire(task.id) ?: return false
        val operation = match.groupValues.drop(1).joinToString("-")
        return try {
            val bearer = authHeader(task.userId)
            val response = httpClient.put("$baseUrl/offline/$operation") {
                header(HttpHeaders.Authorization, bearer)
                contentType(ContentType.Application.Json)
                setBody(ApiTaskInput(task.text, dueAt = Instant.ofEpochMilli(task.timestamp).toString(),
                    completed = task.completed))
            }
            response.status.value == 200 && response.body<ApiOfflineReceipt>().id == task.id
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Log.w("GenesisTasks", "Offline upload failed: ${error.javaClass.simpleName}")
            false
        }
    }

    private companion object {
        val offlineId = Regex("sync-([0-9a-f]{8})([0-9a-f]{4})([0-9a-f]{4})([0-9a-f]{4})([0-9a-f]{12})")
    }

    override suspend fun getTasksByUserIdInDiapason(
        userId: String,
        start: Long,
        end: Long
    ): Result<List<Task>> = try {
        val bearer = authHeader(userId)
        val response = httpClient.get(baseUrl) {
            header(HttpHeaders.Authorization, bearer)
            url { parameters.append("limit", "100") }
        }
        if (response.status.value != 200) {
            Result(response.status.value, null)
        } else {
            // v2 currently exposes at most 100 tasks; future versions need cursor pagination.
            val tasks = response.body<List<ApiTask>>()
                .map { it.toTask(userId) }
                .filter { it.timestamp in start..end }
            Result(ResponseCode.ok, tasks)
        }
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        Log.w("GenesisTasks", "Task loading failed: ${error.javaClass.simpleName}")
        Result(ResponseCode.badRequest, null)
    }

    override suspend fun createTask(createTaskRequestDto: CreateTaskRequestDto): Result<Task> = try {
        val dueAt = LocalDateTime.parse(
            createTaskRequestDto.currentDateTimeStr,
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")
        ).atZone(ZoneId.systemDefault()).toInstant().toString()
        val bearer = authHeader(createTaskRequestDto.userId)
        val response = httpClient.post(baseUrl) {
            header(HttpHeaders.Authorization, bearer)
            contentType(ContentType.Application.Json)
            setBody(ApiTaskInput(title = createTaskRequestDto.taskText, dueAt = dueAt))
        }
        if (response.status.value != 201) {
            Result(response.status.value, null)
        } else {
            Result(ResponseCode.created, response.body<ApiTask>().toTask(createTaskRequestDto.userId))
        }
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        Log.w("GenesisTasks", "Task creation failed: ${error.javaClass.simpleName}")
        Result(ResponseCode.badRequest, null)
    }

    override suspend fun updateTask(task: Task): Result<Unit> = try {
        val bearer = authHeader(task.userId)
        val response = httpClient.put("$baseUrl/${task.id}") {
            header(HttpHeaders.Authorization, bearer)
            contentType(ContentType.Application.Json)
            setBody(
                ApiTaskInput(
                    title = task.text,
                    dueAt = Instant.ofEpochMilli(task.timestamp).toString(),
                    completed = task.completed
                )
            )
        }
        Result(if (response.status.value == 200) ResponseCode.ok else response.status.value, null)
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        Log.w("GenesisTasks", "Task update failed: ${error.javaClass.simpleName}")
        Result(ResponseCode.badRequest, null)
    }

    override suspend fun deleteTask(taskId: String): Result<Unit> = deleteTaskForAccount(taskId, null)

    internal suspend fun deleteTaskForAccount(taskId: String, owner: String?): Result<Unit> = try {
        val bearer = authHeader(owner)
        val response = httpClient.delete("$baseUrl/$taskId") {
            header(HttpHeaders.Authorization, bearer)
        }
        Result(if (response.status.value == 204) ResponseCode.updated else response.status.value, null)
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        Log.w("GenesisTasks", "Task deletion failed: ${error.javaClass.simpleName}")
        Result(ResponseCode.badRequest, null)
    }
}

@Serializable
private data class ApiOfflineReceipt(val id: String)

@Serializable
private data class ApiTaskInput(
    val title: String,
    val description: String = "",
    @SerialName("due_at") val dueAt: String? = null,
    val completed: Boolean = false
)

@Serializable
private data class ApiTask(
    val id: String,
    val title: String,
    val description: String = "",
    @SerialName("due_at") val dueAt: String? = null,
    val completed: Boolean = false
) {
    fun toTask(userId: String) = Task(
        id = id,
        text = title,
        userId = userId,
        timestamp = dueAt?.let { OffsetDateTime.parse(it).toInstant().toEpochMilli() }
            ?: System.currentTimeMillis(),
        completed = completed,
        notificationSent = false
    )
}

private suspend fun <T> GoogleTask<T>.awaitFirebaseTask(): T =
    suspendCancellableCoroutine { continuation ->
        addOnCompleteListener { completed ->
            if (!continuation.isActive) return@addOnCompleteListener
            if (completed.isSuccessful) {
                continuation.resume(completed.result)
            } else {
                continuation.resumeWithException(
                    completed.exception ?: IllegalStateException("Firebase request failed")
                )
            }
        }
    }
