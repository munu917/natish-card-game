package com.example.update

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.R
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.updateSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "natish_update_settings"
)

interface UpdateSettingsSource {
    val settingsFlow: Flow<UpdateSettings>
    suspend fun getSettings(): UpdateSettings
    suspend fun saveSettings(githubRepoInput: String, customManifestUrlInput: String): Result<UpdateSettings>
}

class UpdateSettingsStore(context: Context) : UpdateSettingsSource {

    private val appContext = context.applicationContext
    private val defaultRepo = appContext.getString(R.string.update_github_repo).trim()
    private val defaultManifestUrl = appContext.getString(R.string.update_manifest_url).trim()

    private object Keys {
        val GITHUB_REPO = stringPreferencesKey("github_repo")
        val CUSTOM_MANIFEST_URL = stringPreferencesKey("custom_manifest_url")
    }

    override val settingsFlow: Flow<UpdateSettings> = appContext.updateSettingsDataStore.data.map { prefs ->
        val storedRepo = prefs[Keys.GITHUB_REPO]?.trim().orEmpty()
        val storedManifestUrl = prefs[Keys.CUSTOM_MANIFEST_URL]?.trim().orEmpty()
        UpdateSettings(
            githubRepo = storedRepo.ifBlank { defaultRepo },
            customManifestUrl = storedManifestUrl.ifBlank { defaultManifestUrl }
        )
    }

    override suspend fun getSettings(): UpdateSettings = settingsFlow.first()

    override suspend fun saveSettings(githubRepoInput: String, customManifestUrlInput: String): Result<UpdateSettings> {
        val trimmedRepo = githubRepoInput.trim()
        val trimmedManifestUrl = customManifestUrlInput.trim()

        val normalizedRepo = if (trimmedRepo.isNotEmpty()) {
            TrustedGitHubUrlValidator.normalizeGitHubRepoSlug(trimmedRepo)
                ?: return Result.failure(
                    IllegalArgumentException("Enter a valid GitHub repository like owner/repo.")
                )
        } else {
            ""
        }

        if (trimmedManifestUrl.isNotEmpty() && !TrustedGitHubUrlValidator.isTrustedGitHubUrl(trimmedManifestUrl)) {
            return Result.failure(
                IllegalArgumentException("Manifest URL must use HTTPS on GitHub (github.com or raw.githubusercontent.com).")
            )
        }

        appContext.updateSettingsDataStore.edit { prefs ->
            prefs[Keys.GITHUB_REPO] = normalizedRepo
            prefs[Keys.CUSTOM_MANIFEST_URL] = trimmedManifestUrl
        }
        return Result.success(
            UpdateSettings(
                githubRepo = normalizedRepo.ifBlank { defaultRepo },
                customManifestUrl = trimmedManifestUrl.ifBlank { defaultManifestUrl }
            )
        )
    }
}
