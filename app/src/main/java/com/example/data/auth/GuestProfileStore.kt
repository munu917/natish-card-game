package com.example.data.auth

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.guestProfileDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "natish_guest_profile"
)

data class GuestProfile(
    val isGuestActive: Boolean = false,
    val displayName: String = DEFAULT_GUEST_NAME,
    val avatarIndex: Int = 0,
    val pendingUpgradeName: String? = null,
    val pendingUpgradeAvatar: Int? = null
) {
    companion object {
        const val DEFAULT_GUEST_NAME = "Guest Player"
    }
}

interface GuestUpgradeStorage {
    suspend fun getPendingGoogleUpgrade(): Pair<String, Int>?
    suspend fun completePendingGoogleUpgrade()
    suspend fun clearAll()
}

class GuestProfileStore(context: Context) : GuestUpgradeStorage {

    private val appContext = context.applicationContext

    private object Keys {
        val IS_GUEST_ACTIVE = booleanPreferencesKey("is_guest_active")
        val DISPLAY_NAME = stringPreferencesKey("guest_display_name")
        val AVATAR_INDEX = intPreferencesKey("guest_avatar_index")
        val PENDING_UPGRADE_NAME = stringPreferencesKey("pending_upgrade_name")
        val PENDING_UPGRADE_AVATAR = intPreferencesKey("pending_upgrade_avatar")
    }

    val profileFlow: Flow<GuestProfile> = appContext.guestProfileDataStore.data.map { prefs ->
        val rawName = prefs[Keys.DISPLAY_NAME]?.trim().orEmpty()
        GuestProfile(
            isGuestActive = prefs[Keys.IS_GUEST_ACTIVE] ?: false,
            displayName = rawName.ifBlank { GuestProfile.DEFAULT_GUEST_NAME }.take(40),
            avatarIndex = (prefs[Keys.AVATAR_INDEX] ?: 0).coerceIn(0, 11),
            pendingUpgradeName = prefs[Keys.PENDING_UPGRADE_NAME]?.takeIf { it.isNotBlank() },
            pendingUpgradeAvatar = prefs[Keys.PENDING_UPGRADE_AVATAR]?.coerceIn(0, 11)
        )
    }

    suspend fun getProfile(): GuestProfile = profileFlow.first()

    suspend fun activateGuestSession() {
        appContext.guestProfileDataStore.edit { prefs ->
            prefs[Keys.IS_GUEST_ACTIVE] = true
            if (prefs[Keys.DISPLAY_NAME].isNullOrBlank()) {
                prefs[Keys.DISPLAY_NAME] = GuestProfile.DEFAULT_GUEST_NAME
            }
            if (prefs[Keys.AVATAR_INDEX] == null) {
                prefs[Keys.AVATAR_INDEX] = 0
            }
        }
    }

    suspend fun deactivateGuestSession() {
        appContext.guestProfileDataStore.edit { prefs ->
            prefs[Keys.IS_GUEST_ACTIVE] = false
        }
    }

    suspend fun updateGuestProfile(displayName: String, avatarIndex: Int) {
        val safeName = displayName.trim().ifBlank { GuestProfile.DEFAULT_GUEST_NAME }.take(40)
        val safeAvatar = avatarIndex.coerceIn(0, 11)
        appContext.guestProfileDataStore.edit { prefs ->
            prefs[Keys.DISPLAY_NAME] = safeName
            prefs[Keys.AVATAR_INDEX] = safeAvatar
        }
    }

    suspend fun prepareGoogleUpgrade() {
        appContext.guestProfileDataStore.edit { prefs ->
            val currentName = prefs[Keys.DISPLAY_NAME]?.trim().orEmpty()
                .ifBlank { GuestProfile.DEFAULT_GUEST_NAME }
                .take(40)
            val currentAvatar = (prefs[Keys.AVATAR_INDEX] ?: 0).coerceIn(0, 11)
            prefs[Keys.PENDING_UPGRADE_NAME] = currentName
            prefs[Keys.PENDING_UPGRADE_AVATAR] = currentAvatar
        }
    }

    suspend fun cancelPendingGoogleUpgrade() {
        appContext.guestProfileDataStore.edit { prefs ->
            prefs.remove(Keys.PENDING_UPGRADE_NAME)
            prefs.remove(Keys.PENDING_UPGRADE_AVATAR)
        }
    }

    override suspend fun getPendingGoogleUpgrade(): Pair<String, Int>? {
        val current = getProfile()
        val pendingName = current.pendingUpgradeName
        val pendingAvatar = current.pendingUpgradeAvatar
        return if (pendingName != null && pendingAvatar != null) {
            pendingName to pendingAvatar
        } else {
            null
        }
    }

    override suspend fun completePendingGoogleUpgrade() {
        appContext.guestProfileDataStore.edit { prefs ->
            prefs[Keys.IS_GUEST_ACTIVE] = false
            prefs.remove(Keys.PENDING_UPGRADE_NAME)
            prefs.remove(Keys.PENDING_UPGRADE_AVATAR)
        }
    }

    suspend fun consumePendingGoogleUpgrade(): Pair<String, Int>? {
        val pending = getPendingGoogleUpgrade()
        completePendingGoogleUpgrade()
        return pending
    }

    override suspend fun clearAll() {
        appContext.guestProfileDataStore.edit { prefs ->
            prefs.clear()
        }
    }
}
