package ru.slyshumuzyku.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import ru.slyshumuzyku.app.music.IntervalExerciseSet

private val Context.settingsStore by preferencesDataStore(name = "settings")
class Settings(context: Context) {
    private val store = context.settingsStore
    val darkTheme: Flow<Boolean> = store.data.map { it[booleanPreferencesKey("dark_theme")] ?: false }
    val intervalSets: Flow<List<IntervalExerciseSet>> = store.data.map { preferences ->
        preferences[stringPreferencesKey("interval_sets")].orEmpty().lineSequence()
            .filter(String::isNotBlank).mapNotNull(IntervalExerciseSet::decode).toList()
    }
    suspend fun setDarkTheme(enabled: Boolean) { store.edit { it[booleanPreferencesKey("dark_theme")] = enabled } }
    suspend fun saveIntervalSets(sets: List<IntervalExerciseSet>) {
        store.edit { it[stringPreferencesKey("interval_sets")] = sets.filter { set -> set.custom && set.validationError() == null }.joinToString("\n", transform = IntervalExerciseSet::encode) }
    }
}
