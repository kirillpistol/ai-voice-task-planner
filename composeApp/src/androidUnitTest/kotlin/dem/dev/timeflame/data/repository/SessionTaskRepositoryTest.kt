package dem.dev.timeflame.data.repository

import dem.dev.timeflame.data.dto.CreateTaskRequestDto
import dem.dev.timeflame.domain.model.ResponseCode
import dem.dev.timeflame.domain.model.Result
import dem.dev.timeflame.domain.model.Task
import dem.dev.timeflame.domain.repository.TaskRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class SessionTaskRepositoryTest {
    @Test
    fun guestAndCloudOperationsStayInTheirOwnRepositories() = runBlocking {
        val offline = RecordingTasks()
        val cloud = RecordingTasks()
        val repository = SessionTaskRepository(offline, cloud)

        suspend fun exercise(userId: String, taskId: String) {
            repository.getTasksByUserIdInDiapason(userId, 0, 1000)
            repository.createTask(CreateTaskRequestDto(userId, "A task", "01.01.2026 10:00", 0))
            repository.updateTask(Task(taskId, "Edited", userId, 500, true, false))
            repository.deleteTask(taskId)
        }

        exercise(OFFLINE_USER_ID, "local-example")
        exercise("cloud-user", "cloud-task")

        assertEquals(listOf("read:$OFFLINE_USER_ID", "create:$OFFLINE_USER_ID",
            "update:$OFFLINE_USER_ID", "delete:local-example"), offline.calls)
        assertEquals(listOf("read:cloud-user", "create:cloud-user", "update:cloud-user",
            "delete:cloud-task"), cloud.calls)
    }

    private class RecordingTasks : TaskRepository {
        val calls = mutableListOf<String>()

        override suspend fun getTasksByUserIdInDiapason(userId: String, start: Long, end: Long): Result<List<Task>> {
            calls.add("read:$userId")
            return Result(ResponseCode.ok, emptyList())
        }

        override suspend fun createTask(createTaskRequestDto: CreateTaskRequestDto): Result<Task> {
            calls.add("create:${createTaskRequestDto.userId}")
            return Result(ResponseCode.created)
        }

        override suspend fun deleteTask(taskId: String): Result<Unit> {
            calls.add("delete:$taskId")
            return Result(ResponseCode.updated, Unit)
        }

        override suspend fun updateTask(task: Task): Result<Unit> {
            calls.add("update:${task.userId}")
            return Result(ResponseCode.ok, Unit)
        }
    }
}
