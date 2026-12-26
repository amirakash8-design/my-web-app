package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun safeFirebaseAuth(context: Context): FirebaseAuth? {
    return try {
        if (FirebaseApp.getApps(context.applicationContext).isEmpty()) {
            FirebaseApp.initializeApp(context.applicationContext) ?: return null
        }
        Firebase.auth
    } catch (e: Throwable) {
        Log.w("Auth", "FirebaseAuth unavailable: ${e.message}")
        null
    }
}

/**
 * Silent Google Sign-In attempt on app startup (uses GetGoogleIdOption only — one option per request).
 */
fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: (FirebaseUser) -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    val auth = safeFirebaseAuth(context) ?: run {
        onUnauthenticated()
        return
    }
    val existing = try { auth.currentUser } catch (_: Exception) { null }
    if (existing != null) {
        onAuthSuccess(existing)
        return
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                val result = auth
                    .signInWithCredential(GoogleAuthProvider.getCredential(token, null))
                    .await()
                val user = result.user
                if (user != null) onAuthSuccess(user) else onUnauthenticated()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: NoCredentialException) {
            onUnauthenticated()
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

/**
 * Interactive Google Sign-In via Credential Manager (GetSignInWithGoogleOption only — one option per request).
 */
fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onAuthSuccess: (FirebaseUser) -> Unit,
    onAuthError: (String) -> Unit,
    onAuthCancelled: () -> Unit = {}
) {
    val auth = safeFirebaseAuth(context) ?: run {
        onAuthError("Firebase configuration is unavailable")
        return
    }
    val activity = context.findActivity() ?: run {
        onAuthError("Activity context not found")
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("Google Sign-In configuration not found")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                val result = auth
                    .signInWithCredential(GoogleAuthProvider.getCredential(token, null))
                    .await()
                val user = result.user
                withContext(Dispatchers.Main) {
                    if (user != null) onAuthSuccess(user) else onAuthError("Sign-in could not be completed.")
                }
            } else {
                withContext(Dispatchers.Main) {
                    onAuthError("Unexpected credential type: ${cred.type}")
                }
            }
        } catch (e: GetCredentialCancellationException) {
            val msg = e.errorMessage?.toString() ?: e.message.orEmpty()
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: type=${e.type} msg=$msg", e)
            val looksLikeConfigOrReauthFailure = listOf(
                "reauth", "developer", "12500", "28444", "sha", "config", "failed",
                "not authorized", "caller", "whitelist", "[16]", "[10]", "10:", "16:", "8:"
            ).any { msg.contains(it, ignoreCase = true) }
            withContext(Dispatchers.Main) {
                if (looksLikeConfigOrReauthFailure) {
                    onAuthError("Google Sign-In failed ($msg). Check that Firebase SHA-1 matches this APK keystore.")
                } else {
                    onAuthCancelled()
                }
            }
        } catch (e: NoCredentialException) {
            Log.w("Auth", "No Google credentials available on device: ${e.message}", e)
            withContext(Dispatchers.Main) {
                onAuthError("No Google account found on this device. Please add a Google account or play Free Mode.")
            }
        } catch (e: GetCredentialUnsupportedException) {
            Log.w("Auth", "Credential Manager unsupported: ${e.message}", e)
            withContext(Dispatchers.Main) {
                onAuthError("Google Sign-In is not supported on this device.")
            }
        } catch (e: GetCredentialProviderConfigurationException) {
            Log.w("Auth", "Credential provider unavailable: ${e.message}", e)
            withContext(Dispatchers.Main) {
                onAuthError("Google Sign-In service is unavailable on this device.")
            }
        } catch (e: GetCredentialException) {
            val detail = e.errorMessage?.toString() ?: e.message.orEmpty()
            Log.e("Auth", "Credential Manager error: type=${e.type} detail=$detail", e)
            withContext(Dispatchers.Main) {
                onAuthError("Google Sign-In error (${e.type}${if (detail.isNotBlank()) ": $detail" else ""}). Check Firebase SHA-1 setup.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            withContext(Dispatchers.Main) {
                onAuthError(e.localizedMessage ?: "Google Sign-In failed. Check Firebase SHA-1 & OAuth setup.")
            }
        }
    }
}

/**
 * Clean sign-out clearing Credential Manager state inside NonCancellable.
 */
fun signOutGoogle(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                try {
                    Firebase.auth.signOut()
                } catch (e: Exception) {
                    Log.w("Auth", "Firebase signOut skipped: ${e.message}")
                }
                onComplete()
            }
        }
    }
}
