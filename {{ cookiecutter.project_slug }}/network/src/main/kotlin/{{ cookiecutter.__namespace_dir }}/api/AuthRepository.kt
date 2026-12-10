package {{ cookiecutter.namespace }}.api

import arrow.core.Either
import arrow.core.right
import com.kroegerama.openapi.kmp.gen.companion.CallException
import {{ cookiecutter.namespace }}.api.model.LocalSessionData
import io.ktor.client.request.HttpRequestBuilder
import java.security.SecureRandom
import kotlin.io.encoding.Base64

object AuthRepository {

    suspend fun refreshSession(
        refreshToken: String,
        decorator: HttpRequestBuilder.() -> Unit = {}
    ): Either<CallException, LocalSessionData> {
        // TODO replace with a real API call that applies the decorator to its request
        return LocalSessionData(
            sessionToken = "demo-session-token",
            refreshToken = "demo-refresh-token"
        ).right()
    }

    suspend fun logout(): Either<CallException, Unit> {
        // TODO replace with a real API call that ends the session and deactivates the restore keys of the user
        return Unit.right()
    }

    suspend fun getRestoreKeyCreationOptions(): Either<CallException, String> {
        // TODO replace with a real API call
        return """
            {
              "challenge": "${randomBase64Url()}",
              "rp": { "name": "Demo", "id": "example.com" },
              "user": { "id": "ZGVtby11c2Vy", "name": "demo-user", "displayName": "Demo User" },
              "pubKeyCredParams": [{ "type": "public-key", "alg": -7 }],
              "attestation": "none",
              "excludeCredentials": [],
              "authenticatorSelection": {
                "requireResidentKey": true,
                "residentKey": "required",
                "userVerification": "required"
              }
            }
        """.trimIndent().right()
    }

    suspend fun registerRestoreKey(registrationResponseJson: String): Either<CallException, Unit> {
        // TODO replace with a real API call that verifies the response and stores the public key
        return Unit.right()
    }

    suspend fun getRestoreKeyRequestOptions(): Either<CallException, String> {
        // TODO replace with a real API call, the endpoint must work without a session
        return """
            {
              "challenge": "${randomBase64Url()}",
              "allowCredentials": [],
              "rpId": "example.com",
              "userVerification": "discouraged"
            }
        """.trimIndent().right()
    }

    suspend fun restoreSession(authenticationResponseJson: String): Either<CallException, LocalSessionData> {
        // TODO replace with a real API call that verifies the response, the endpoint must work without a session
        return LocalSessionData(
            sessionToken = "demo-session-token",
            refreshToken = "demo-refresh-token"
        ).right()
    }

    private fun randomBase64Url(): String {
        val bytes = ByteArray(32).also(SecureRandom()::nextBytes)
        return Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT).encode(bytes)
    }
}
