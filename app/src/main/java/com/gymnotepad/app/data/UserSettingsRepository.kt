package com.gymnotepad.app.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject

enum class WeightUnit { KILOGRAMS, POUNDS }
enum class Wallpaper { OLD_SCHOOL_GYM, CLASSIC_GYM }

private fun wallpaperFrom(value: String?, fallback: Wallpaper) =
    Wallpaper.entries.firstOrNull { it.name == value } ?: fallback

data class UserSettings(
    val weightUnit: WeightUnit = WeightUnit.KILOGRAMS,
    val restSeconds: Int = 90,
    val autoStartRestTimer: Boolean = false,
    val wallpaper: Wallpaper = Wallpaper.OLD_SCHOOL_GYM,
)

class UserSettingsRepository(context: Context) {
    private val preferences = context.getSharedPreferences("user-settings", Context.MODE_PRIVATE)
    private val mutableSettings = MutableStateFlow(read())
    val settings: StateFlow<UserSettings> = mutableSettings

    fun setWeightUnit(unit: WeightUnit) = update(mutableSettings.value.copy(weightUnit = unit))
    fun setWallpaper(value: Wallpaper) = update(mutableSettings.value.copy(wallpaper = value))
    fun setRestSeconds(seconds: Int) = update(mutableSettings.value.copy(restSeconds = seconds.coerceIn(30, 600)))
    fun setAutoStartRestTimer(enabled: Boolean) = update(mutableSettings.value.copy(autoStartRestTimer = enabled))

    fun parseBackup(json: JSONObject) = UserSettings(
        weightUnit = WeightUnit.valueOf(json.getString("weightUnit")),
        restSeconds = json.getInt("restSeconds").coerceIn(30, 600),
        autoStartRestTimer = json.getBoolean("autoStartRestTimer"),
        wallpaper = wallpaperFrom(json.optString("wallpaper"), mutableSettings.value.wallpaper),
    )

    fun replaceFromBackup(settings: UserSettings) = update(settings)

    private fun read() = UserSettings(
        weightUnit = runCatching { WeightUnit.valueOf(preferences.getString("weight-unit", null).orEmpty()) }
            .getOrDefault(WeightUnit.KILOGRAMS),
        restSeconds = preferences.getInt("rest-seconds", 90).coerceIn(30, 600),
        autoStartRestTimer = preferences.getBoolean("auto-rest", false),
        wallpaper = wallpaperFrom(preferences.getString("wallpaper", null), Wallpaper.OLD_SCHOOL_GYM),
    )

    private fun update(value: UserSettings) {
        preferences.edit {
            putString("weight-unit", value.weightUnit.name)
            putString("wallpaper", value.wallpaper.name)
            putInt("rest-seconds", value.restSeconds)
            putBoolean("auto-rest", value.autoStartRestTimer)
        }
        mutableSettings.value = value
    }
}
