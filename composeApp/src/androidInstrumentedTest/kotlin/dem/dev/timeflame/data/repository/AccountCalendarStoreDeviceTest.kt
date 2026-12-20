package dem.dev.timeflame.data.repository

import android.content.Context
import android.content.ContextWrapper
import androidx.test.platform.app.InstrumentationRegistry
import dem.dev.timeflame.domain.model.Task
import java.io.File
import java.nio.file.Files
import org.junit.Assert.*
import org.junit.Test

class AccountCalendarStoreDeviceTest {
    private val due = 1800000000000L

    @Test fun pendingDraftSurvivesReopenAndIsIsolatedByAccount() = withFreshStoreContext { context ->
        val alice = Task("sync-fixture", "Alice offline", "fixture-alice", due, false, false)
        val bob = alice.copy(text = "Bob offline", userId = "fixture-bob")
        AccountCalendarStore(context).use { store ->
            store.insertDraft(alice)
            store.insertDraft(bob)
        }
        AccountCalendarStore(context).use { reopened ->
            assertEquals(listOf(alice), reopened.pending(alice.userId, 20))
            assertEquals(listOf(alice), reopened.month(alice.userId, due, due))
            assertEquals(listOf(bob), reopened.month(bob.userId, due, due))
            assertTrue(reopened.pending("guest", 20).isEmpty())
            assertTrue(reopened.month("guest", due, due).isEmpty())
        }
    }

    @Test fun refreshAndAcknowledgementPreserveSingleEntry() = withFreshStoreContext { context ->
        val draft = Task("sync-fixture", "Local draft", "fixture-alice", due, false, false)
        val remote = draft.copy(text = "Server title")
        AccountCalendarStore(context).use { store ->
            store.insertDraft(draft)
            store.refresh(draft.userId, due, due, listOf(remote))
            assertEquals(listOf(draft), store.month(draft.userId, due, due))
            store.acknowledge(draft)
        }
        AccountCalendarStore(context).use { reopened ->
            assertTrue(reopened.pending(draft.userId, 20).isEmpty())
            reopened.refresh(draft.userId, due, due, emptyList())
            assertEquals(listOf(draft), reopened.month(draft.userId, due, due))
            repeat(2) { reopened.refresh(draft.userId, due, due, listOf(remote)) }
            assertEquals(listOf(remote), reopened.month(draft.userId, due, due))
        }
    }

    private fun withFreshStoreContext(block: (Context) -> Unit) {
        val target = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = Files.createTempDirectory(target.cacheDir.toPath(), "genesis-account-store-test-").toFile()
        val isolated = object : ContextWrapper(target) {
            override fun getApplicationContext(): Context = this
            override fun getNoBackupFilesDir(): File = directory
        }
        try {
            block(isolated)
        } finally {
            directory.deleteRecursively()
        }
    }
}
