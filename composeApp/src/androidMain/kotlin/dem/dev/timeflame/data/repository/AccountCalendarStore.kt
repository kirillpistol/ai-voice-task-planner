package dem.dev.timeflame.data.repository

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import dem.dev.timeflame.domain.model.Task
import java.io.File

/** The guest database is deliberately separate and never imported here. */
internal class AccountCalendarStore(context: Context) : SQLiteOpenHelper(
    context.applicationContext, File(context.noBackupFilesDir, "genesis-account-calendar.db").absolutePath, null, 1
) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE entries (
            owner TEXT NOT NULL, id TEXT NOT NULL, title TEXT NOT NULL,
            due INTEGER NOT NULL, completed INTEGER NOT NULL, phase INTEGER NOT NULL,
            PRIMARY KEY(owner, id)
        )""")
        db.execSQL("CREATE INDEX entries_by_due ON entries(owner, due)")
        db.execSQL("CREATE INDEX entries_by_phase ON entries(owner, phase)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        error("Missing account calendar migration from $oldVersion to $newVersion")
    }

    fun insertDraft(task: Task) {
        writableDatabase.insertOrThrow("entries", null, task.values(PENDING))
    }

    fun month(owner: String, start: Long, end: Long): List<Task> =
        read(owner, "due BETWEEN ? AND ?", arrayOf(start.toString(), end.toString()), null)

    fun pending(owner: String, limit: Int): List<Task> =
        read(owner, "phase = ?", arrayOf(PENDING.toString()), limit.toString())

    private fun read(owner: String, where: String, args: Array<String>, limit: String?): List<Task> =
        readableDatabase.query(
            "entries", arrayOf("id", "title", "due", "completed"),
            "owner = ? AND ($where)", arrayOf(owner, *args), null, null, "due, id", limit
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(Task(cursor.getString(0), cursor.getString(1), owner,
                        cursor.getLong(2), cursor.getInt(3) != 0, false))
                }
            }
        }

    fun acknowledge(task: Task) {
        writableDatabase.update("entries", ContentValues().apply { put("phase", ACKNOWLEDGED) },
            "owner = ? AND id = ? AND phase = ?", arrayOf(task.userId, task.id, PENDING.toString()))
    }

    fun isPending(owner: String, id: String): Boolean =
        readableDatabase.query("entries", arrayOf("id"), "owner = ? AND id = ? AND phase = ?",
            arrayOf(owner, id, PENDING.toString()), null, null, null, "1").use { it.moveToFirst() }

    fun remove(owner: String, id: String) {
        writableDatabase.delete("entries", "owner = ? AND id = ?", arrayOf(owner, id))
    }

    fun cache(task: Task) {
        check(writableDatabase.insertWithOnConflict(
            "entries", null, task.values(REMOTE), SQLiteDatabase.CONFLICT_REPLACE
        ) != -1L)
    }

    fun refresh(owner: String, start: Long, end: Long, tasks: List<Task>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("entries", "owner = ? AND due BETWEEN ? AND ? AND phase = ?",
                arrayOf(owner, start.toString(), end.toString(), REMOTE.toString()))
            for (task in tasks) {
                require(task.userId == owner)
                if (!isPending(owner, task.id)) cache(task)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun Task.values(phase: Int) = ContentValues().apply {
        put("owner", userId)
        put("id", id)
        put("title", text)
        put("due", timestamp)
        put("completed", if (completed) 1 else 0)
        put("phase", phase)
    }

    private companion object {
        const val REMOTE = 0
        const val PENDING = 1
        const val ACKNOWLEDGED = 2
    }
}
