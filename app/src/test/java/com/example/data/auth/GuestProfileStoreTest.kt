package com.example.data.auth

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GuestProfileStoreTest {

    private lateinit var store: GuestProfileStore

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        store = GuestProfileStore(context)
        runBlocking { store.clearAll() }
    }

    @Test
    fun `guest session activation edits profile and preserves details through google upgrade`() = runBlocking {
        val initial = store.getProfile()
        assertFalse(initial.isGuestActive)
        assertEquals(GuestProfile.DEFAULT_GUEST_NAME, initial.displayName)
        assertEquals(0, initial.avatarIndex)
        assertNull(initial.pendingUpgradeName)
        assertNull(initial.pendingUpgradeAvatar)

        store.activateGuestSession()
        val activated = store.getProfile()
        assertTrue(activated.isGuestActive)
        assertEquals(GuestProfile.DEFAULT_GUEST_NAME, activated.displayName)

        store.updateGuestProfile("  Raja CardMaster  ", 7)
        val updated = store.getProfile()
        assertTrue(updated.isGuestActive)
        assertEquals("Raja CardMaster", updated.displayName)
        assertEquals(7, updated.avatarIndex)

        store.prepareGoogleUpgrade()
        val pending = store.getProfile()
        assertEquals("Raja CardMaster", pending.pendingUpgradeName)
        assertEquals(7, pending.pendingUpgradeAvatar)

        // Reading pending upgrade before Firestore succeeds must keep flags & guest profile intact
        val peeked = store.getPendingGoogleUpgrade()
        assertEquals("Raja CardMaster" to 7, peeked)
        val stillPending = store.getProfile()
        assertTrue(stillPending.isGuestActive)
        assertEquals("Raja CardMaster", stillPending.displayName)
        assertEquals(7, stillPending.avatarIndex)
        assertEquals("Raja CardMaster", stillPending.pendingUpgradeName)
        assertEquals(7, stillPending.pendingUpgradeAvatar)

        // Clearing only happens once Firestore confirms the upgrade
        store.completePendingGoogleUpgrade()

        val afterUpgrade = store.getProfile()
        assertFalse(afterUpgrade.isGuestActive)
        assertNull(afterUpgrade.pendingUpgradeName)
        assertNull(afterUpgrade.pendingUpgradeAvatar)
        assertNull(store.getPendingGoogleUpgrade())
    }

    @Test
    fun `cancelPendingGoogleUpgrade and deactivateGuestSession reset transient upgrade state`() = runBlocking {
        store.activateGuestSession()
        store.updateGuestProfile("   ", 99)

        val clamped = store.getProfile()
        assertEquals(GuestProfile.DEFAULT_GUEST_NAME, clamped.displayName)
        assertEquals(11, clamped.avatarIndex)

        store.prepareGoogleUpgrade()
        store.cancelPendingGoogleUpgrade()
        val cancelled = store.getProfile()
        assertTrue(cancelled.isGuestActive)
        assertNull(cancelled.pendingUpgradeName)
        assertNull(cancelled.pendingUpgradeAvatar)

        store.deactivateGuestSession()
        val deactivated = store.getProfile()
        assertFalse(deactivated.isGuestActive)
    }
}
