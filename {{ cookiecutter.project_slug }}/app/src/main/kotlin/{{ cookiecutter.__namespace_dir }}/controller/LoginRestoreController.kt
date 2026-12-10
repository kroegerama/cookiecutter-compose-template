package {{ cookiecutter.namespace }}.controller

import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.ClearCredentialStateRequest.Companion.TYPE_CLEAR_RESTORE_CREDENTIAL
import androidx.credentials.CreateRestoreCredentialRequest
import androidx.credentials.CreateRestoreCredentialResponse
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetRestoreCredentialOption
import androidx.credentials.RestoreCredential
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import androidx.credentials.exceptions.restorecredential.E2eeUnavailableException
import arrow.core.Either
import arrow.core.raise.either
import arrow.core.recover
import {{ cookiecutter.namespace }}.api.AuthRepository
import {{ cookiecutter.namespace }}.api.SessionStore
import com.kroegerama.openapi.kmp.gen.companion.CallException
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import logcat.asLog
import logcat.logcat
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Carries the login over to a new device with a [restore key](https://developer.android.com/identity/sign-in/restore-credentials).
 */
@Singleton
class LoginRestoreController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val sessionStore: SessionStore
) {
    private val credentialManager = CredentialManager.create(context)
    private val mutex = Mutex()

    // both markers describe this installation and must not reach another device
    private val keyMarker by lazy { File(context.noBackupFilesDir, "restore_key_created") }
    private val restoreMarker by lazy { File(context.noBackupFilesDir, "login_restore_done") }

    suspend fun hasKey(): Boolean = withContext(Dispatchers.IO) { keyMarker.exists() }

    /**
     * Creates and registers the restore key of the current session, unless this installation already has one.
     */
    suspend fun createKey() = withContext(Dispatchers.IO) {
        mutex.withLock {
            restoreMarker.createNewFile()
            if (!keyMarker.exists()) {
                createAndRegisterKey()
                    .onLeft(::logError)
                    .onRight { keyMarker.createNewFile() }
            }
        }
    }

    /**
     * Signs the user in with a transferred restore key. Does nothing after the first definitive result or login.
     *
     * @param retryWithoutKey whether a missing key or credential provider is not definitive, because it can still arrive
     */
    suspend fun restoreLogin(retryWithoutKey: Boolean = false) = withContext(Dispatchers.IO) {
        // checked before locking, so a launch with a session never waits for the key creation
        if (!isRestorePending()) return@withContext
        mutex.withLock {
            if (!isRestorePending()) return@withLock
            val definitive = signInWithKey().fold(
                ifLeft = { error ->
                    logError(error)
                    when (error) {
                        is NoCredentialException,
                        is GetCredentialUnsupportedException,
                        is GetCredentialProviderConfigurationException -> !retryWithoutKey

                        else -> false
                    }
                },
                ifRight = { true }
            )
            if (definitive) restoreMarker.createNewFile()
        }
    }

    suspend fun clearKey() = withContext(Dispatchers.IO) {
        mutex.withLock {
            clearCredentialState(ClearCredentialStateRequest(TYPE_CLEAR_RESTORE_CREDENTIAL)).onLeft(::logError)
            clearCredentialState(ClearCredentialStateRequest()).onLeft(::logError)
            keyMarker.delete()
        }
    }

    private suspend fun isRestorePending(): Boolean = !restoreMarker.exists() && sessionStore.getBearer() == null

    private suspend fun createAndRegisterKey(): Either<Throwable, Unit> = either {
        val optionsJson = AuthRepository.getRestoreKeyCreationOptions().bind()
        val responseJson = requestKey(optionsJson, isCloudBackupEnabled = true).recover { error ->
            if (error !is E2eeUnavailableException) raise(error)
            requestKey(optionsJson, isCloudBackupEnabled = false).bind()
        }.bind()
        AuthRepository.registerRestoreKey(responseJson).bind()
    }

    private suspend fun requestKey(optionsJson: String, isCloudBackupEnabled: Boolean): Either<Throwable, String> = Either.catch {
        val response = credentialManager.createCredential(
            context = context,
            request = CreateRestoreCredentialRequest(optionsJson, isCloudBackupEnabled)
        )
        (response as CreateRestoreCredentialResponse).responseJson
    }

    private suspend fun signInWithKey(): Either<Throwable, Unit> = either {
        val optionsJson = AuthRepository.getRestoreKeyRequestOptions().bind()
        val responseJson = getKeyResponse(optionsJson).bind()
        val sessionData = AuthRepository.restoreSession(responseJson).bind()
        sessionStore.updateBearer(sessionData)
    }

    private suspend fun getKeyResponse(optionsJson: String): Either<Throwable, String> = Either.catch {
        val response = credentialManager.getCredential(
            context = context,
            request = GetCredentialRequest(listOf(GetRestoreCredentialOption(optionsJson)))
        )
        (response.credential as RestoreCredential).authenticationResponseJson
    }

    private suspend fun clearCredentialState(request: ClearCredentialStateRequest): Either<Throwable, Unit> = Either.catch {
        credentialManager.clearCredentialState(request)
    }

    private fun logError(error: Throwable) {
        // the message of a CallException can contain parts of the response
        logcat { if (error is CallException) "API error: ${error::class.simpleName}" else error.asLog() }
    }
}
