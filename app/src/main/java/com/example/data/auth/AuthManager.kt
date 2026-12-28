package com.example.data.auth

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
import androidx.credentials.exceptions.GetCredentialInterruptedException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

sealed interface StartupAuthState {
    data object Checking : StartupAuthState
    data class Authenticated(val user: FirebaseUser) : StartupAuthState
    data object Unauthenticated : StartupAuthState
}

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Verifies a persisted FirebaseAuth user session on startup.
 * Keeps offline sessions intact unless Firebase explicitly reports the user/credentials are invalid.
 */
suspend fun verifyPersistedSession(auth: FirebaseAuth, user: FirebaseUser): Boolean {
    return try {
        user.reload().await()
        true
    } catch (e: CancellationException) {
        throw e
    } catch (e: FirebaseAuthInvalidUserException) {
        Log.w("Auth", "Persisted user session no longer valid: ${e.message}")
        auth.signOut()
        false
    } catch (e: FirebaseAuthInvalidCredentialsException) {
        Log.w("Auth", "Persisted credentials no longer valid: ${e.message}")
        auth.signOut()
        false
    } catch (e: Exception) {
        // Offline or transient network failure: preserve Firebase Auth's persisted login session
        Log.d("Auth", "Skipping remote reload while checking persisted session: ${e.message}")
        auth.currentUser != null
    }
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: (FirebaseUser) -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope,
    auth: FirebaseAuth = Firebase.auth
) {
    auth.currentUser?.let { existingUser ->
        onAuthSuccess(existingUser)
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id).trim()
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }
    if (clientId.isEmpty()) {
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
            val cred = credentialManager.getCredential(context, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                if (token.isBlank()) {
                    onUnauthenticated()
                    return@launch
                }
                val result = auth.signInWithCredential(
                    GoogleAuthProvider.getCredential(token, null)
                ).await()
                val signedInUser = result.user ?: auth.currentUser
                if (signedInUser != null) {
                    onAuthSuccess(signedInUser)
                } else {
                    onUnauthenticated()
                }
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

internal fun formatCancellationMessage(e: GetCredentialCancellationException): String {
    val detail = e.errorMessage?.toString()?.trim()?.takeIf { it.isNotBlank() }
        ?: e.message?.trim()?.takeIf { it.isNotBlank() }
    val isGenericCancel = detail == null ||
        detail.equals("activity is cancelled by the user.", ignoreCase = true) ||
        detail.equals("activity is cancelled by the user", ignoreCase = true) ||
        detail.equals("activity is cancelled", ignoreCase = true)

    return if (isGenericCancel) {
        "Google Sign-In did not complete. Please try again. If this happens right after selecting your Google account, check your internet connection, Google Play Services, and the APK's SHA-1 fingerprint in Firebase."
    } else {
        "Google Sign-In could not be authorized ($detail). Verify your network connection, Google Play Services, and Firebase SHA-1 / Web Client ID settings."
    }
}

internal fun formatCredentialException(e: GetCredentialException): String {
    val detail = e.errorMessage?.toString()?.trim()?.takeIf { it.isNotBlank() }
        ?: e.message?.trim()?.takeIf { it.isNotBlank() }
    return when (e) {
        is NoCredentialException -> {
            "No Google account credential could be retrieved" +
                (detail?.let { ": $it" } ?: ". Ensure a Google account is signed in on this device and Google Play Services is enabled.")
        }
        is GetCredentialInterruptedException -> {
            "Google Sign-In was interrupted" + (detail?.let { " ($it)" } ?: "") + ". Please try again."
        }
        is GetCredentialProviderConfigurationException -> {
            "Google Sign-In provider is unavailable on this device" + (detail?.let { ": $it" } ?: ".")
        }
        is GetCredentialUnsupportedException -> {
            "Google Sign-In via Credential Manager is unsupported or Google Play Services needs an update on this device."
        }
        else -> {
            "Google Sign-In failed" + (detail?.let { ": $it" } ?: " (${e.type}).")
        }
    }
}

internal fun formatFirebaseAuthException(e: FirebaseAuthException): String {
    val detail = e.localizedMessage?.trim()?.takeIf { it.isNotBlank() } ?: e.errorCode
    return when (e.errorCode) {
        "ERROR_OPERATION_NOT_ALLOWED" ->
            "Google Sign-In is disabled in Firebase Authentication."
        "ERROR_INVALID_CREDENTIAL" ->
            "Google credential was rejected by Firebase ($detail). Verify that default_web_client_id matches your Firebase project."
        "ERROR_USER_DISABLED" ->
            "This Google account has been disabled in Firebase Authentication."
        "ERROR_NETWORK_REQUEST_FAILED" ->
            "Network error while signing in to Firebase. Please check your internet connection and try again."
        else ->
            "Firebase authentication failed [${e.errorCode}]: $detail"
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: (FirebaseUser) -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    auth: FirebaseAuth = Firebase.auth,
    onAuthCancelled: (String) -> Unit = {}
) {
    val activity = context.findActivity()
    if (activity == null) {
        onAuthError("Unable to launch Google Sign-In: active screen context unavailable.")
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id).trim()
    } catch (_: Exception) {
        ""
    }
    if (clientId.isEmpty()) {
        onAuthError("Google Sign-In configuration missing: default_web_client_id not found.")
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
                val googleCred = GoogleIdTokenCredential.createFrom(cred.data)
                val token = googleCred.idToken
                if (token.isBlank()) {
                    onAuthError("Google Sign-In returned an empty ID token. Please try again.")
                    return@launch
                }
                val authResult = auth.signInWithCredential(
                    GoogleAuthProvider.getCredential(token, null)
                ).await()
                val signedInUser = authResult.user ?: auth.currentUser
                if (signedInUser != null) {
                    Log.d("Auth", "Firebase Google Sign-In succeeded for uid=${signedInUser.uid}")
                    onAuthSuccess(signedInUser)
                } else {
                    Log.e("Auth", "Firebase signInWithCredential finished with null currentUser")
                    onAuthError("Firebase Sign-In finished without an active user session. Please try again.")
                }
            } else {
                Log.e("Auth", "Unexpected credential type: ${cred::class.java.simpleName} (${cred.type})")
                onAuthError("Unexpected credential type returned by Google Sign-In (${cred.type}).")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialCancellationException) {
            val message = formatCancellationMessage(e)
            Log.w("Auth", "Google Sign-In cancelled/aborted [${e.type}]: ${e.errorMessage ?: e.message}", e)
            onAuthCancelled(message)
        } catch (e: GetCredentialException) {
            val message = formatCredentialException(e)
            Log.e("Auth", "Credential Manager failure [${e.type}]: ${e.errorMessage ?: e.message}", e)
            onAuthError(message)
        } catch (e: GoogleIdTokenParsingException) {
            val message = "Failed to parse Google ID token: ${e.message ?: "invalid token payload"}."
            Log.e("Auth", message, e)
            onAuthError(message)
        } catch (e: FirebaseAuthException) {
            val message = formatFirebaseAuthException(e)
            Log.e("Auth", "FirebaseAuth failure [${e.errorCode}]: ${e.message}", e)
            onAuthError(message)
        } catch (e: FirebaseNetworkException) {
            val message = "Network error while signing in to Firebase. Check your connection and try again."
            Log.e("Auth", message, e)
            onAuthError(message)
        } catch (e: Exception) {
            val message = e.localizedMessage?.takeIf { it.isNotBlank() }
                ?: e.message?.takeIf { it.isNotBlank() }
                ?: "Google Sign-In failed (${e::class.java.simpleName})."
            Log.e("Auth", "Google Sign-In failed", e)
            onAuthError(message)
        }
    }
}

fun signOutUser(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    auth: FirebaseAuth = Firebase.auth,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                auth.signOut()
                onSignOutComplete()
            }
        }
    }
}

internal const val RECENT_LOGIN_THRESHOLD_MS = 270_000L // 4.5 minutes (buffer below Firebase's 5-min window)

internal fun requiresReauthentication(
    lastSignInTimestampMs: Long?,
    nowMs: Long = System.currentTimeMillis()
): Boolean {
    if (lastSignInTimestampMs == null || lastSignInTimestampMs <= 0L) return true
    return (nowMs - lastSignInTimestampMs) >= RECENT_LOGIN_THRESHOLD_MS
}

internal suspend fun performAccountDeletionFlow(
    uid: String,
    needsReauth: Boolean,
    reauthenticate: suspend () -> Result<Unit>,
    cleanupFirestoreData: suspend (String) -> Result<Unit>,
    deleteAuthUser: suspend () -> Unit,
    clearLocalAndSignOut: suspend () -> Unit
): Result<Unit> {
    if (needsReauth) {
        val reauthResult = reauthenticate()
        if (reauthResult.isFailure) {
            return Result.failure(
                reauthResult.exceptionOrNull()
                    ?: IllegalStateException("Google verification is required before deleting your account.")
            )
        }
    }

    // Only delete Firestore records once recent authentication is confirmed
    val cleanupResult = cleanupFirestoreData(uid)
    if (cleanupResult.isFailure) {
        return Result.failure(
            cleanupResult.exceptionOrNull()
                ?: IllegalStateException("Could not remove your game data. Please try again.")
        )
    }

    return try {
        deleteAuthUser()
        withContext(NonCancellable) {
            runCatching { clearLocalAndSignOut() }
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (recentLogin: FirebaseAuthRecentLoginRequiredException) {
        // Handle clock skew between device and Firebase server
        val reauthResult = reauthenticate()
        if (reauthResult.isFailure) {
            return Result.failure(
                reauthResult.exceptionOrNull()
                    ?: IllegalStateException("Please verify your Google account again to finish deletion.")
            )
        }
        deleteAuthUser()
        withContext(NonCancellable) {
            runCatching { clearLocalAndSignOut() }
        }
        Result.success(Unit)
    }
}

private suspend fun reauthenticateWithGoogle(
    context: Context,
    credentialManager: CredentialManager,
    user: FirebaseUser
): Result<Unit> {
    val activity = context.findActivity()
        ?: return Result.failure(
            IllegalStateException("Please sign out and sign in again before deleting your account.")
        )
    val clientId = try {
        context.getString(R.string.default_web_client_id).trim()
    } catch (_: Exception) {
        ""
    }
    if (clientId.isEmpty()) {
        return Result.failure(
            IllegalStateException("Google Sign-In configuration missing for re-authentication.")
        )
    }
    return try {
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()
        val cred = credentialManager.getCredential(activity, request).credential
        if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
            if (token.isBlank()) {
                return Result.failure(IllegalStateException("Re-authentication returned an empty token."))
            }
            user.reauthenticate(GoogleAuthProvider.getCredential(token, null)).await()
            Result.success(Unit)
        } else {
            Result.failure(IllegalStateException("Unexpected credential returned during re-authentication."))
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: GetCredentialCancellationException) {
        Result.failure(IllegalStateException("Account deletion cancelled during Google verification."))
    } catch (e: GetCredentialException) {
        Result.failure(IllegalStateException(formatCredentialException(e)))
    } catch (e: FirebaseAuthException) {
        Result.failure(IllegalStateException(formatFirebaseAuthException(e)))
    } catch (e: Exception) {
        Result.failure(e)
    }
}

suspend fun deleteCurrentUserAccount(
    context: Context,
    credentialManager: CredentialManager,
    auth: FirebaseAuth = Firebase.auth,
    onCleanupFirestoreData: suspend (String) -> Result<Unit>,
    onClearLocalData: suspend () -> Unit = {}
): Result<Unit> {
    val user = auth.currentUser
        ?: return Result.failure(IllegalStateException("No signed-in Google account found."))
    val uid = user.uid
    val lastSignInMs = user.metadata?.lastSignInTimestamp

    return try {
        performAccountDeletionFlow(
            uid = uid,
            needsReauth = requiresReauthentication(lastSignInMs),
            reauthenticate = {
                Log.i("Auth", "Re-authentication required before deleting account; launching Credential Manager.")
                reauthenticateWithGoogle(context, credentialManager, user)
            },
            cleanupFirestoreData = onCleanupFirestoreData,
            deleteAuthUser = { user.delete().await() },
            clearLocalAndSignOut = {
                runCatching { onClearLocalData() }
                runCatching { credentialManager.clearCredentialState(ClearCredentialStateRequest()) }
                auth.signOut()
            }
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: GetCredentialCancellationException) {
        Result.failure(IllegalStateException("Account deletion cancelled during Google verification."))
    } catch (e: GetCredentialException) {
        Result.failure(IllegalStateException(formatCredentialException(e)))
    } catch (e: FirebaseAuthException) {
        Result.failure(IllegalStateException(formatFirebaseAuthException(e)))
    } catch (e: Exception) {
        Result.failure(e)
    }
}
