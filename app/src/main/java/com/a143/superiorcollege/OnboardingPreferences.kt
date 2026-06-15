package com.a143.superiorcollege

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "onboarding_pref")

object OnboardingPreferences {
    private val ONBOARDING_COMPLETED_KEY = booleanPreferencesKey("onboarding_completed")
    private val INFO_SCREEN_SEEN_KEY = booleanPreferencesKey("info_screen_seen")

    // --- Onboarding Screen Logic ---
    fun isOnboardingCompleted(context: Context): Flow<Boolean> {
        return context.dataStore.data.map { preferences ->
            preferences[ONBOARDING_COMPLETED_KEY] ?: false
        }
    }

    // Save that onboarding is done
    suspend fun setOnboardingCompleted(context: Context) {
        context.dataStore.edit { preferences ->
            preferences[ONBOARDING_COMPLETED_KEY] = true
        }
    }
    // --- Info Screen Logic (Move them here) ---
    fun isInfoScreenSeen(context: Context): Flow<Boolean> {
        return context.dataStore.data.map { preferences ->
            preferences[INFO_SCREEN_SEEN_KEY] ?: false
        }
    }

    suspend fun setInfoScreenSeen(context: Context) {
        context.dataStore.edit { preferences ->
            preferences[INFO_SCREEN_SEEN_KEY] = true
        }
    }
}