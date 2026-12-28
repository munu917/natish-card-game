package com.example.data.auth

import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialInterruptedException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnknownException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthManagerTest {

    @Test
    fun `formatCancellationMessage returns readable message for technical Play Services abort`() {
        val ex = GetCredentialCancellationException("16: Caller not whitelisted to call this API")
        val msg = formatCancellationMessage(ex)
        assertTrue(msg.contains("Caller not whitelisted"))
        assertTrue(msg.contains("SHA-1"))
    }

    @Test
    fun `formatCancellationMessage returns readable message for generic cancel`() {
        val ex = GetCredentialCancellationException("Activity is cancelled by the user.")
        val msg = formatCancellationMessage(ex)
        assertTrue(msg.contains("did not complete"))
        assertTrue(msg.contains("SHA-1"))
    }

    @Test
    fun `formatCredentialException produces clear messages for credential failures`() {
        assertTrue(
            formatCredentialException(NoCredentialException("No matching credentials"))
                .contains("No Google account credential")
        )
        assertTrue(
            formatCredentialException(GetCredentialInterruptedException("Interrupted"))
                .contains("interrupted")
        )
        assertTrue(
            formatCredentialException(GetCredentialProviderConfigurationException("No provider"))
                .contains("provider is unavailable")
        )
        assertTrue(
            formatCredentialException(GetCredentialUnsupportedException("Unsupported"))
                .contains("unsupported")
        )
        assertTrue(
            formatCredentialException(GetCredentialUnknownException("Unknown error"))
                .contains("Unknown error")
        )
    }

    @Test
    fun `requiresReauthentication checks recent sign-in window safely`() {
        val now = 1_000_000L
        assertTrue(requiresReauthentication(null, now))
        assertTrue(requiresReauthentication(0L, now))
        assertTrue(requiresReauthentication(now - RECENT_LOGIN_THRESHOLD_MS, now))
        assertTrue(requiresReauthentication(now - RECENT_LOGIN_THRESHOLD_MS - 1_000L, now))
        org.junit.Assert.assertFalse(requiresReauthentication(now - 60_000L, now))
    }

    @Test
    fun `performAccountDeletionFlow aborts before Firestore cleanup when reauth fails`() = kotlinx.coroutines.test.runTest {
        val events = mutableListOf<String>()
        val result = performAccountDeletionFlow(
            uid = "uid_1",
            needsReauth = true,
            reauthenticate = {
                events.add("reauth_fail")
                Result.failure(IllegalStateException("Cancelled"))
            },
            cleanupFirestoreData = {
                events.add("cleanup")
                Result.success(Unit)
            },
            deleteAuthUser = { events.add("delete_auth") },
            clearLocalAndSignOut = { events.add("clear_local") }
        )
        assertTrue(result.isFailure)
        org.junit.Assert.assertEquals(listOf("reauth_fail"), events)
    }

    @Test
    fun `performAccountDeletionFlow reauths then cleans Firestore then deletes auth user`() = kotlinx.coroutines.test.runTest {
        val events = mutableListOf<String>()
        val result = performAccountDeletionFlow(
            uid = "uid_1",
            needsReauth = true,
            reauthenticate = {
                events.add("reauth_ok")
                Result.success(Unit)
            },
            cleanupFirestoreData = {
                events.add("cleanup")
                Result.success(Unit)
            },
            deleteAuthUser = { events.add("delete_auth") },
            clearLocalAndSignOut = { events.add("clear_local") }
        )
        assertTrue(result.isSuccess)
        org.junit.Assert.assertEquals(listOf("reauth_ok", "cleanup", "delete_auth", "clear_local"), events)
    }

    @Test
    fun `performAccountDeletionFlow preserves auth user when Firestore cleanup fails`() = kotlinx.coroutines.test.runTest {
        val events = mutableListOf<String>()
        val result = performAccountDeletionFlow(
            uid = "uid_1",
            needsReauth = false,
            reauthenticate = {
                events.add("reauth")
                Result.success(Unit)
            },
            cleanupFirestoreData = {
                events.add("cleanup_fail")
                Result.failure(IllegalStateException("Network error"))
            },
            deleteAuthUser = { events.add("delete_auth") },
            clearLocalAndSignOut = { events.add("clear_local") }
        )
        assertTrue(result.isFailure)
        org.junit.Assert.assertEquals(listOf("cleanup_fail"), events)
    }
}
