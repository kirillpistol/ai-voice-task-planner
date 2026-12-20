package dem.dev.timeflame.data.manager

import android.content.Context

class OfflineSession(context: Context) {
    private val prefs = context.getSharedPreferences("genesis-offline-session", Context.MODE_PRIVATE)

    val active: Boolean get() = prefs.getBoolean("active", false)

    fun enter() {
        prefs.edit().putBoolean("active", true).apply()
    }

    fun exit() {
        prefs.edit().remove("active").apply()
    }
}
