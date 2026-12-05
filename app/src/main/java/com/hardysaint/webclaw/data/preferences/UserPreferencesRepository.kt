package com.hardysaint.webclaw.data.preferences

import android.content.Context
import java.io.IOException
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.hardysaint.webclaw.domain.model.ThemeMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.webClawSettings by preferencesDataStore(name = "webclaw_settings")

@Singleton
class UserPreferencesRepository @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val dataStore = context.webClawSettings

    val themeMode: Flow<ThemeMode> = dataStore.data
        .catch { error ->
            if (error is IOException) emit(androidx.datastore.preferences.core.emptyPreferences()) else throw error
        }
        .map { preferences -> ThemeMode.fromStorage(preferences[Keys.themeMode]) }

    val gridColumns: Flow<Int> = dataStore.data
        .catch { error ->
            if (error is IOException) emit(androidx.datastore.preferences.core.emptyPreferences()) else throw error
        }
        .map { preferences -> (preferences[Keys.gridColumns] ?: DEFAULT_GRID_COLUMNS).coerceIn(MIN_GRID_COLUMNS, MAX_GRID_COLUMNS) }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[Keys.themeMode] = mode.storageValue }
    }

    suspend fun setGridColumns(columns: Int) {
        dataStore.edit { it[Keys.gridColumns] = columns.coerceIn(MIN_GRID_COLUMNS, MAX_GRID_COLUMNS) }
    }

    private object Keys {
        val themeMode = stringPreferencesKey("theme_mode")
        val gridColumns = intPreferencesKey("grid_columns")
    }

    private companion object {
        const val DEFAULT_GRID_COLUMNS = 2
        const val MIN_GRID_COLUMNS = 2
        const val MAX_GRID_COLUMNS = 4
    }
}
