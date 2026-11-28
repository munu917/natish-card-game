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
}
