package app.tasko

import android.app.Activity
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import app.tasko.core.GoogleAuth
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import java.security.MessageDigest

/**
 * Google sign-in through Android's Credential Manager (the system account picker).
 * Google signs an ID token for Tasko's Web client ID; Supabase checks it and the nonce.
 */
class AndroidGoogleAuth(private val activity: Activity, private val webClientId: String) : GoogleAuth {
    override val available: Boolean get() = webClientId.isNotBlank()

    override suspend fun idToken(rawNonce: String): String? {
        val hashed = MessageDigest.getInstance("SHA-256").digest(rawNonce.toByteArray())
            .joinToString("") { "%02x".format(it) }
        val option = GetSignInWithGoogleOption.Builder(webClientId).setNonce(hashed).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        return try {
            val result = CredentialManager.create(activity).getCredential(activity, request)
            val cred = result.credential
            if (cred is CustomCredential && cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                GoogleIdTokenCredential.createFrom(cred.data).idToken
            } else null
        } catch (e: GetCredentialCancellationException) {
            null
        } catch (e: NoCredentialException) {
            throw IllegalStateException("No Google account on this phone. Add one in Settings, then try again.")
        }
    }
}
