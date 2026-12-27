package com.xr232cg.corona.core.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "corona_settings")

data class IslandConfig(
    val offsetX: Float = 0f,
    val offsetY: Float = 10f,
    val widthDp: Float = 116f,
    val heightDp: Float = 32f,
    val cornerRadiusDp: Float = 24f
)

class IslandConfigStore(private val context: Context) {
    private object Keys {
        val OFFSET_X = floatPreferencesKey("island_offset_x")
        val OFFSET_Y = floatPreferencesKey("island_offset_y")
        val WIDTH_DP = floatPreferencesKey("island_width_dp")
        val HEIGHT_DP = floatPreferencesKey("island_height_dp")
        val CORNER_DP = floatPreferencesKey("island_corner_dp")
    }

    val configFlow: Flow<IslandConfig> = context.dataStore.data.map { prefs ->
        IslandConfig(
            offsetX = prefs[Keys.OFFSET_X] ?: 0f,
            offsetY = prefs[Keys.OFFSET_Y] ?: 10f,
            widthDp = prefs[Keys.WIDTH_DP] ?: 116f,
            heightDp = prefs[Keys.HEIGHT_DP] ?: 32f,
            cornerRadiusDp = prefs[Keys.CORNER_DP] ?: 24f
        )
    }

    suspend fun update(config: IslandConfig) {
        context.dataStore.edit { prefs ->
            prefs[Keys.OFFSET_X] = config.offsetX
            prefs[Keys.OFFSET_Y] = config.offsetY
            prefs[Keys.WIDTH_DP] = config.widthDp
            prefs[Keys.HEIGHT_DP] = config.heightDp
            prefs[Keys.CORNER_DP] = config.cornerRadiusDp
        }
    }
}