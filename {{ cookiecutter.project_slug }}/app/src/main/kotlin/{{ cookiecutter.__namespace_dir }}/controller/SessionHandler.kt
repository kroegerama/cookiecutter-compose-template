package {{ cookiecutter.namespace }}.controller

import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import {{ cookiecutter.namespace }}.ProcessLifecycleOwner
import {{ cookiecutter.namespace }}.api.SessionStore
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SessionHandler @Inject constructor(
    private val dataStore: DataStore,
    private val sessionStore: SessionStore,
    private val loginRestoreController: LoginRestoreController,
    @ProcessLifecycleOwner
    private val lifecycleOwner: LifecycleOwner
) {
    private var job: Job? = null

    fun start() {
        job?.cancel()
        job = lifecycleOwner.lifecycleScope.launch {
            // a key without a session is left over from a logout that was interrupted
            var cleanupNeeded = loginRestoreController.hasKey()
            sessionStore.loggedInFlow.collectLatest { loggedIn ->
                if (loggedIn) {
                    cleanupNeeded = true
                    loginRestoreController.createKey()
                } else if (cleanupNeeded) {
                    withContext(NonCancellable) {
                        dataStore.clear()
                        loginRestoreController.clearKey()
                    }
                    cleanupNeeded = false
                }
            }
        }
    }
}
