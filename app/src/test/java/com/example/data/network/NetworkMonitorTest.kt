package com.example.data.network

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkMonitorTest {

    @Test
    fun `hasValidatedInternetFlags requires both internet and validated capabilities`() {
        assertTrue(hasValidatedInternetFlags(hasInternet = true, hasValidated = true))
        assertFalse(hasValidatedInternetFlags(hasInternet = true, hasValidated = false))
        assertFalse(hasValidatedInternetFlags(hasInternet = false, hasValidated = true))
        assertFalse(hasValidatedInternetFlags(hasInternet = false, hasValidated = false))
    }

    @Test
    fun `hasValidatedInternet returns false for null capabilities`() {
        assertFalse(hasValidatedInternet(null))
    }
}
