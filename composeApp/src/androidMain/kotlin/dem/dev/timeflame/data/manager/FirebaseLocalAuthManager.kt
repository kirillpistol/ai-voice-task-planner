package dem.dev.timeflame.data.manager

import com.google.firebase.auth.FirebaseAuth
import dem.dev.timeflame.data.preferences.KmpPreference
import dem.dev.timeflame.data.repository.OFFLINE_USER_ID
import dem.dev.timeflame.domain.manager.LocalAuthManager
import dem.dev.timeflame.domain.model.LocalUser

/** Prevent legacy v1 credentials from bypassing Firebase sign-in. */
class FirebaseLocalAuthManager(
    preferences: KmpPreference,
    private val offlineSession: OfflineSession,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) : LocalAuthManager {

    private val local = LocalAuthManagerImpl(preferences)

    override fun getCurrentUser(): LocalUser? {
        if (offlineSession.active) return LocalUser(token = "", id = OFFLINE_USER_ID)
        val current = auth.currentUser ?: return null
        return local.getCurrentUser()?.takeIf { it.id == current.uid }
    }

    override fun authorize(user: LocalUser) {
        offlineSession.exit()
        local.authorize(user)
    }

    override fun signOut() {
        if (offlineSession.active) {
            offlineSession.exit()
            return
        }
        auth.signOut()
        local.signOut()
    }
}
