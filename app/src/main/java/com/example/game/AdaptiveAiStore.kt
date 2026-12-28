package com.example.game

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.adaptiveAiDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "natish_ai_profile"
)

class AdaptiveAiStore(context: Context) {
    private val appContext = context.applicationContext

    private object Keys {
        val DIFFICULTY = stringPreferencesKey("ai_difficulty")
        val MATCHES = intPreferencesKey("ai_matches_analyzed")
        val RECENT_RESULTS = stringPreferencesKey("ai_recent_results") // "10110..."
        val ACE_LEAD_RATE = doublePreferencesKey("ai_obs_ace_lead_rate")
        val EARLY_TRUMP_RATE = doublePreferencesKey("ai_obs_early_trump_rate")
        val HIGH_BID_RATE = doublePreferencesKey("ai_obs_high_bid_rate")
        val BID_SUCCESS_RATE = doublePreferencesKey("ai_obs_bid_success_rate")
        val ADAPTIVE_SKILL = doublePreferencesKey("ai_adaptive_skill")
    }

    val difficultyFlow: Flow<AiDifficulty> = appContext.adaptiveAiDataStore.data.map { prefs ->
        val raw = prefs[Keys.DIFFICULTY]
        AiDifficulty.entries.firstOrNull { it.name == raw } ?: AiDifficulty.BALANCED
    }

    val profileFlow: Flow<AdaptiveAiProfile> = appContext.adaptiveAiDataStore.data.map { prefs ->
        val bits = prefs[Keys.RECENT_RESULTS].orEmpty()
        AdaptiveAiProfile(
            matchesAnalyzed = prefs[Keys.MATCHES] ?: 0,
            recentResults = bits.mapNotNull { ch ->
                when (ch) {
                    '1' -> true
                    '0' -> false
                    else -> null
                }
            }.takeLast(10),
            observedAceLeadRate = (prefs[Keys.ACE_LEAD_RATE] ?: 0.35).coerceIn(0.0, 1.0),
            observedEarlyTrumpRevealRate = (prefs[Keys.EARLY_TRUMP_RATE] ?: 0.45).coerceIn(0.0, 1.0),
            observedHighBidRate = (prefs[Keys.HIGH_BID_RATE] ?: 0.30).coerceIn(0.0, 1.0),
            observedBidSuccessRate = (prefs[Keys.BID_SUCCESS_RATE] ?: 0.55).coerceIn(0.0, 1.0),
            adaptiveSkillLevel = (prefs[Keys.ADAPTIVE_SKILL] ?: 0.50).coerceIn(0.18, 0.88)
        )
    }

    suspend fun getDifficulty(): AiDifficulty = difficultyFlow.first()
    suspend fun getProfile(): AdaptiveAiProfile = profileFlow.first()

    suspend fun setDifficulty(difficulty: AiDifficulty) {
        appContext.adaptiveAiDataStore.edit { prefs ->
            prefs[Keys.DIFFICULTY] = difficulty.name
        }
    }

    suspend fun saveProfile(profile: AdaptiveAiProfile) {
        appContext.adaptiveAiDataStore.edit { prefs ->
            prefs[Keys.MATCHES] = profile.matchesAnalyzed
            prefs[Keys.RECENT_RESULTS] = profile.recentResults.takeLast(10).joinToString("") { if (it) "1" else "0" }
            prefs[Keys.ACE_LEAD_RATE] = profile.observedAceLeadRate
            prefs[Keys.EARLY_TRUMP_RATE] = profile.observedEarlyTrumpRevealRate
            prefs[Keys.HIGH_BID_RATE] = profile.observedHighBidRate
            prefs[Keys.BID_SUCCESS_RATE] = profile.observedBidSuccessRate
            prefs[Keys.ADAPTIVE_SKILL] = profile.adaptiveSkillLevel
        }
    }

    suspend fun recordMatch(
        humanWon: Boolean,
        humanLedAceRatio: Double? = null,
        humanRevealedTrumpEarly: Boolean? = null,
        humanBidHigh: Boolean? = null,
        humanBidSucceeded: Boolean? = null
    ): AdaptiveAiProfile {
        val updated = getProfile().recordCompletedMatch(
            humanWon = humanWon,
            humanLedAceRatio = humanLedAceRatio,
            humanRevealedTrumpEarly = humanRevealedTrumpEarly,
            humanBidHigh = humanBidHigh,
            humanBidSucceeded = humanBidSucceeded
        )
        saveProfile(updated)
        return updated
    }
}
