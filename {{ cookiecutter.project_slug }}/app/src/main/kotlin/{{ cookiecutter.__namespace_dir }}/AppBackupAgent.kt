package {{ cookiecutter.namespace }}

import android.app.backup.BackupAgent
import android.app.backup.BackupDataInput
import android.app.backup.BackupDataOutput
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

/**
 * Restores the login in the background, right after the app data was restored.
 */
class AppBackupAgent : BackupAgent() {

    override fun onBackup(oldState: ParcelFileDescriptor?, data: BackupDataOutput?, newState: ParcelFileDescriptor?) = Unit

    override fun onRestore(data: BackupDataInput?, appVersionCode: Int, newState: ParcelFileDescriptor?) = Unit

    override fun onRestoreFinished() {
        // Android 15 and lower run the agent without the App class, the login is restored at first launch instead
        val app = applicationContext as? App ?: return
        runBlocking {
            withTimeoutOrNull(RestoreTimeout) {
                app.loginRestoreController.restoreLogin(retryWithoutKey = true)
            }
        }
    }

    private companion object {
        // the system stops the agent after 30 seconds
        val RestoreTimeout = 20.seconds
    }
}
