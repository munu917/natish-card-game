package com.example.data.network

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FirestoreErrorHandlerTest {

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        if (FirebaseApp.getApps(context).isEmpty()) {
            val initialized = FirebaseApp.initializeApp(context)
            if (initialized == null) {
                FirebaseApp.initializeApp(
                    context,
                    FirebaseOptions.Builder()
                        .setApplicationId("1:1234567890:android:abcdef123456")
                        .setApiKey("test-api-key")
                        .setProjectId("natish-test-project")
                        .build()
                )
            }
        }
    }

    @Test
    fun `handleFirestoreError omits email fields from serialized payload`() {
        val jsonPayload = handleFirestoreError(
            exception = RuntimeException("Simulated permission denied"),
            operationType = OperationType.DELETE,
            path = "users/test-uid"
        )

        val root = JSONObject(jsonPayload)
        assertEquals("delete", root.getString("operationType"))
        assertEquals("users/test-uid", root.getString("path"))
        assertTrue(root.getString("error").contains("Simulated permission denied"))

        val authInfo = root.getJSONObject("authInfo")
        assertFalse("authInfo must not contain email field", authInfo.has("email"))
        assertFalse("Serialized JSON must not contain email key", jsonPayload.contains("\"email\""))
    }
}
