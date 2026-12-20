package dem.dev.timeflame.data.repository

import dem.dev.timeflame.data.dto.CreateTaskRequestDto
import dem.dev.timeflame.domain.model.Task
import java.util.UUID
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.http.content.OutgoingContent
import io.ktor.serialization.kotlinx.json.json
import java.time.Instant
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GenesisTaskRepositoryTest {
    private val endpoint = "https://genesis.invalid/api/v2/tasks"
    private val jsonHeaders = headersOf(HttpHeaders.ContentType, "application/json")
    private val task = """{"id":"test-id","title":"Test task","due_at":"2026-12-20T15:00:00Z","completed":false}"""

    @Test
    fun cloudCrudUsesTheV2Contract() = runBlocking {
        val requests = mutableListOf<HttpMethod>()
        val engine = MockEngine { request ->
            requests += request.method
            assertEquals("genesis.invalid", request.url.host)
            assertEquals("Bearer test-token", request.headers[HttpHeaders.Authorization])
            when (request.method) {
                HttpMethod.Get -> {
                    assertEquals("/api/v2/tasks", request.url.encodedPath)
                    assertEquals("100", request.url.parameters["limit"])
                    respond("[$task]", HttpStatusCode.OK, jsonHeaders)
                }
                HttpMethod.Post -> {
                    assertEquals("/api/v2/tasks", request.url.encodedPath)
                    val body = parseBody(request.body)
                    assertEquals("Test task", body.getValue("title").jsonPrimitive.content)
                    Instant.parse(body.getValue("due_at").jsonPrimitive.content)
                    respond(task, HttpStatusCode.Created, jsonHeaders)
                }
                HttpMethod.Put -> {
                    assertEquals("/api/v2/tasks/test-id", request.url.encodedPath)
                    val body = parseBody(request.body)
                    assertEquals("Edited task", body.getValue("title").jsonPrimitive.content)
                    assertEquals("true", body.getValue("completed").jsonPrimitive.content)
                    respond(task, HttpStatusCode.OK, jsonHeaders)
                }
                HttpMethod.Delete -> {
                    assertEquals("/api/v2/tasks/test-id", request.url.encodedPath)
                    respond("", HttpStatusCode.NoContent)
                }
                else -> error("Unexpected request method")
            }
        }
        val http = newClient(engine)
        try {
            val repository = GenesisTaskRepository(http, endpoint) { "test-token" }
            val created = repository.createTask(
                CreateTaskRequestDto("test-user", "Test task", "20.12.2026 15:00", 0)
            )
            assertEquals(201, created.code)
            val timestamp = Instant.parse("2026-12-20T15:00:00Z").toEpochMilli()
            assertEquals("test-user", created.data?.userId)
            val loaded = repository.getTasksByUserIdInDiapason("test-user", timestamp - 1, timestamp + 1)
            assertEquals(listOf("test-id"), loaded.data.orEmpty().map { it.id })
            assertTrue(repository.updateTask(requireNotNull(created.data).copy(text = "Edited task", completed = true)).isSuccess())
            assertTrue(repository.deleteTask("test-id").isSuccess())
            assertEquals(listOf(HttpMethod.Post, HttpMethod.Get, HttpMethod.Put, HttpMethod.Delete), requests)
        } finally {
            http.close()
            engine.close()
        }
    }

    @Test
    fun serverFailureDoesNotLookLikeAnEmptyCalendar() = runBlocking {
        val engine = MockEngine { respond("", HttpStatusCode.ServiceUnavailable) }
        val http = newClient(engine)
        try {
            val repository = GenesisTaskRepository(http, endpoint) { "test-token" }
            val result = repository.getTasksByUserIdInDiapason("test-user", 0, 1000)
            assertEquals(503, result.code)
            assertFalse(result.isSuccess())
        } finally {
            http.close()
            engine.close()
        }
    }

    @Test
    fun offlineReplayKeepsTheSameIdAndRequiresMatchingAccountReceipt() = runBlocking {
        val uuid = UUID.fromString("11111111-2222-4333-8444-555555555555")
        val id = offlineTaskId(uuid)
        var requests = 0
        val engine = MockEngine { request ->
            requests++
            assertEquals(HttpMethod.Put, request.method)
            assertEquals("/api/v2/tasks/offline/$uuid", request.url.encodedPath)
            assertEquals("Bearer scoped-token", request.headers[HttpHeaders.Authorization])
            assertEquals("Offline draft", parseBody(request.body).getValue("title").jsonPrimitive.content)
            when (requests) {
                1 -> respond("", HttpStatusCode.ServiceUnavailable)
                2 -> respond("""{"id":"wrong-id"}""", HttpStatusCode.OK, jsonHeaders)
                else -> respond("""{"id":"$id"}""", HttpStatusCode.OK, jsonHeaders)
            }
        }
        val http = newClient(engine)
        try {
            val repository = GenesisTaskRepository(http, endpoint, scopedToken = { expected ->
                assertEquals("owner", expected)
                "scoped-token"
            }) { error("Do not use an unscoped token") }
            val draft = Task(id, "Offline draft", "owner", 0L, false, false)
            assertFalse(repository.uploadOfflineTask(draft))
            assertFalse(repository.uploadOfflineTask(draft))
            assertTrue(repository.uploadOfflineTask(draft))
            assertEquals(3, requests)
        } finally {
            http.close()
            engine.close()
        }
    }

    private fun newClient(engine: MockEngine) = HttpClient(engine) {
        install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
    }

    private fun parseBody(content: OutgoingContent) =
        Json.parseToJsonElement((content as OutgoingContent.ByteArrayContent).bytes().decodeToString()).jsonObject
}
