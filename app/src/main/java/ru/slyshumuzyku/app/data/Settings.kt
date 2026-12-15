package ru.slyshumuzyku.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsStore by preferencesDataStore(name = "settings")
class Settings(context: Context) {
    private val store = context.settingsStore
    val darkTheme: Flow<Boolean> = store.data.map { it[booleanPreferencesKey("dark_theme")] ?: false }
    suspend fun setDarkTheme(enabled: Boolean) { store.edit { it[booleanPreferencesKey("dark_theme")] = enabled } }
}
