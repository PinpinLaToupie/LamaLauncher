// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.lama

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey

/** How far a push past the end of the favorites has to go before letting go opens the search. */
enum class SearchPull(
    val label: String,
    val distanceDp: Int,
    /** Let go faster than this and it was a flick, one more swipe than the list had left. */
    val fastestDpPerSecond: Int,
) {
    FACILE("Facile", 80, Int.MAX_VALUE),
    NORMAL("Normal", 110, 450),
    FERME("Ferme", 170, 450),
    OFF("Désactivé", 110, 0),
}

/** What LamaLauncher adds to Victoria's settings, kept in the same store so backups carry it. */
data class LamaPrefs(
    val clockOn: Boolean = true,
    val clockLayout: ClockLayout = ClockLayout.LIGNE,
    val clockFont: ClockFont = ClockFont.FINE,
    val clockTint: ClockTint = ClockTint.UNIE,
    val clockSizePercent: Int = 100,
    val weatherOn: Boolean = true,
    val city: String = "",
    val latitude: Float = 0f,
    val longitude: Float = 0f,
    val fahrenheit: Boolean = false,
    /** The key of the app a tap on the weather opens, or empty to look for one by name. */
    val weatherApp: String = "",
    val folderGrid: Boolean = true,
    val fullScreenList: Boolean = true,
    val searchPull: SearchPull = SearchPull.NORMAL,
) {
    val hasCity: Boolean get() = city.isNotBlank()

    fun write(to: MutablePreferences) {
        to[CLOCK_ON] = clockOn
        to[CLOCK_LAYOUT] = clockLayout.name
        to[CLOCK_FONT] = clockFont.name
        to[CLOCK_TINT] = clockTint.name
        to[CLOCK_SIZE] = clockSizePercent.coerceIn(CLOCK_SIZE_RANGE)
        to[WEATHER_ON] = weatherOn
        to[CITY] = city
        to[LATITUDE] = latitude
        to[LONGITUDE] = longitude
        to[FAHRENHEIT] = fahrenheit
        to[WEATHER_APP] = weatherApp
        to[FOLDER_GRID] = folderGrid
        to[FULL_SCREEN_LIST] = fullScreenList
        to[SEARCH_PULL] = searchPull.name
    }

    companion object {
        val CLOCK_SIZE_RANGE = 60..160

        private val CLOCK_ON = booleanPreferencesKey("lama_clock_on")
        private val CLOCK_LAYOUT = stringPreferencesKey("lama_clock_layout")
        private val CLOCK_FONT = stringPreferencesKey("lama_clock_font")
        private val CLOCK_TINT = stringPreferencesKey("lama_clock_tint")
        private val CLOCK_SIZE = intPreferencesKey("lama_clock_size")
        private val WEATHER_ON = booleanPreferencesKey("lama_weather_on")
        private val CITY = stringPreferencesKey("lama_weather_city")
        private val LATITUDE = floatPreferencesKey("lama_weather_latitude")
        private val LONGITUDE = floatPreferencesKey("lama_weather_longitude")
        private val FAHRENHEIT = booleanPreferencesKey("lama_weather_fahrenheit")
        private val WEATHER_APP = stringPreferencesKey("lama_weather_app")
        private val FOLDER_GRID = booleanPreferencesKey("lama_folder_grid")
        private val FULL_SCREEN_LIST = booleanPreferencesKey("lama_full_screen_list")
        private val SEARCH_PULL = stringPreferencesKey("lama_search_pull")

        fun read(from: Preferences): LamaPrefs {
            val base = LamaPrefs()
            return LamaPrefs(
                clockOn = from[CLOCK_ON] ?: base.clockOn,
                clockLayout = ClockLayout.entries.firstOrNull { it.name == from[CLOCK_LAYOUT] } ?: base.clockLayout,
                clockFont = ClockFont.entries.firstOrNull { it.name == from[CLOCK_FONT] } ?: base.clockFont,
                clockTint = ClockTint.entries.firstOrNull { it.name == from[CLOCK_TINT] } ?: base.clockTint,
                clockSizePercent = (from[CLOCK_SIZE] ?: base.clockSizePercent).coerceIn(CLOCK_SIZE_RANGE),
                weatherOn = from[WEATHER_ON] ?: base.weatherOn,
                city = from[CITY] ?: base.city,
                latitude = from[LATITUDE] ?: base.latitude,
                longitude = from[LONGITUDE] ?: base.longitude,
                fahrenheit = from[FAHRENHEIT] ?: base.fahrenheit,
                weatherApp = from[WEATHER_APP] ?: base.weatherApp,
                folderGrid = from[FOLDER_GRID] ?: base.folderGrid,
                fullScreenList = from[FULL_SCREEN_LIST] ?: base.fullScreenList,
                searchPull = SearchPull.entries.firstOrNull { it.name == from[SEARCH_PULL] } ?: base.searchPull,
            )
        }
    }
}
