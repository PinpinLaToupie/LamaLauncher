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
    /**
     * Right after scrolling, let go faster than this and it was a flick: one more swipe than the
     * list had left. Once the screen has been still for a moment, a flick is as good as a pull.
     */
    val fastestDpPerSecond: Int,
) {
    FACILE("Facile", 52, Int.MAX_VALUE),
    NORMAL("Normal", 72, 450),
    FERME("Ferme", 140, 450),
    OFF("Désactivé", 72, 0),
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
    val themeMode: ThemeMode = ThemeMode.SYSTEME,
    val habitMode: HabitMode = HabitMode.RANGEE,
    val updatesOn: Boolean = true,
    val agendaOn: Boolean = true,
    val contactsOn: Boolean = true,
    val swipes: String = "",
    val themes: String = "",
    val accent: Int = AUTO_COLOR,
    val clockMain: Int = AUTO_COLOR,
    val clockAccent: Int = AUTO_COLOR,
    val autoLocation: Boolean = false,
    val secondOn: Boolean = false,
    val secondCity: String = "",
    val secondLatitude: Float = 0f,
    val secondLongitude: Float = 0f,
    val secondZone: String = "",
    val searchButton: Boolean = true,
    /** Whether the last apps opened stand under that button. */
    /** The apps installed last, under the folders: how many, named or not, and those never there. */
    val installedOn: Boolean = true,
    val installedCount: Int = 10,
    val installedNames: Boolean = true,
    val installedBarred: String = "",
    /** Text, clock and settings in colors drawn from the wallpaper. */
    val wallpaperColors: Boolean = false,
    /** A folder is offered on the home screen for each app just installed. */
    val tidyOn: Boolean = true,
    /** Apps not to be offered a folder; one key to a line. */
    val tidyIgnored: String = "",
    val recentOn: Boolean = true,
    /** The full player with its progress bar, rather than Victoria's one line. */
    val musicFull: Boolean = true,
    /** Hidden apps shown only past the phone's own lock. */
    val vaultOn: Boolean = false,
    /** The row under the clock: apps always there in this order, apps never there, how many. */
    val usualPinned: String = "",
    val usualBarred: String = "",
    val usualCount: Int = 5,
    /** Cards of your own on the home, as JSON; see [MyWidget]. */
    val myWidgets: String = "",
    /** How many logos, five to a line. */
    val recentCount: Int = 10,
    val recentSizePercent: Int = 100,
    /** Apps always among them, in this order, and apps never shown there; one key to a line. */
    val recentPinned: String = "",
    val recentBarred: String = "",
    val phantomClockGone: Boolean = false,
) {
    val hasCity: Boolean get() = city.isNotBlank()
    val hasSecond: Boolean get() = secondOn && secondCity.isNotBlank()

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
        to[THEME_MODE] = themeMode.name
        to[HABIT_MODE] = habitMode.name
        to[UPDATES_ON] = updatesOn
        to[AGENDA_ON] = agendaOn
        to[CONTACTS_ON] = contactsOn
        to[SWIPES] = swipes
        to[THEMES] = themes
        to[ACCENT] = accent
        to[CLOCK_MAIN] = clockMain
        to[CLOCK_ACCENT] = clockAccent
        to[AUTO_LOCATION] = autoLocation
        to[SECOND_ON] = secondOn
        to[SECOND_CITY] = secondCity
        to[SECOND_LATITUDE] = secondLatitude
        to[SECOND_LONGITUDE] = secondLongitude
        to[SECOND_ZONE] = secondZone
        to[SEARCH_BUTTON] = searchButton
        to[INSTALLED_ON] = installedOn
        to[INSTALLED_COUNT] = installedCount
        to[INSTALLED_NAMES] = installedNames
        to[INSTALLED_BARRED] = installedBarred
        to[WALLPAPER_COLORS] = wallpaperColors
        to[TIDY_ON] = tidyOn
        to[TIDY_IGNORED] = tidyIgnored
        to[RECENT_ON] = recentOn
        to[MUSIC_FULL] = musicFull
        to[VAULT_ON] = vaultOn
        to[USUAL_PINNED] = usualPinned
        to[USUAL_BARRED] = usualBarred
        to[USUAL_COUNT] = usualCount
        to[MY_WIDGETS] = myWidgets
        to[RECENT_COUNT] = recentCount
        to[RECENT_SIZE] = recentSizePercent
        to[RECENT_PINNED] = recentPinned
        to[RECENT_BARRED] = recentBarred
        to[PHANTOM_CLOCK_GONE] = phantomClockGone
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
        private val RECENT_COUNT = intPreferencesKey("lama_recent_count")
        private val MUSIC_FULL = booleanPreferencesKey("lama_music_full")
        private val VAULT_ON = booleanPreferencesKey("lama_vault_on")
        private val USUAL_PINNED = stringPreferencesKey("lama_usual_pinned")
        private val USUAL_BARRED = stringPreferencesKey("lama_usual_barred")
        private val USUAL_COUNT = intPreferencesKey("lama_usual_count")
        private val MY_WIDGETS = stringPreferencesKey("lama_my_widgets")
        private val RECENT_SIZE = intPreferencesKey("lama_recent_size")
        private val RECENT_PINNED = stringPreferencesKey("lama_recent_pinned")
        private val RECENT_BARRED = stringPreferencesKey("lama_recent_barred")
        private val FOLDER_GRID = booleanPreferencesKey("lama_folder_grid")
        private val FULL_SCREEN_LIST = booleanPreferencesKey("lama_full_screen_list")
        private val SEARCH_PULL = stringPreferencesKey("lama_search_pull")
        private val THEME_MODE = stringPreferencesKey("lama_theme_mode")
        private val HABIT_MODE = stringPreferencesKey("lama_habit_mode")
        private val UPDATES_ON = booleanPreferencesKey("lama_updates_on")
        private val AGENDA_ON = booleanPreferencesKey("lama_agenda_on")
        private val CONTACTS_ON = booleanPreferencesKey("lama_contacts_on")
        private val SWIPES = stringPreferencesKey("lama_swipes")
        private val THEMES = stringPreferencesKey("lama_themes")
        private val ACCENT = intPreferencesKey("lama_accent")
        private val CLOCK_MAIN = intPreferencesKey("lama_clock_main")
        private val CLOCK_ACCENT = intPreferencesKey("lama_clock_accent")
        private val AUTO_LOCATION = booleanPreferencesKey("lama_auto_location")
        private val SECOND_ON = booleanPreferencesKey("lama_second_on")
        private val SECOND_CITY = stringPreferencesKey("lama_second_city")
        private val SECOND_LATITUDE = floatPreferencesKey("lama_second_latitude")
        private val SECOND_LONGITUDE = floatPreferencesKey("lama_second_longitude")
        private val SECOND_ZONE = stringPreferencesKey("lama_second_zone")
        private val INSTALLED_ON = booleanPreferencesKey("lama_installed_on")
        private val INSTALLED_COUNT = intPreferencesKey("lama_installed_count")
        private val INSTALLED_NAMES = booleanPreferencesKey("lama_installed_names")
        private val INSTALLED_BARRED = stringPreferencesKey("lama_installed_barred")
        private val WALLPAPER_COLORS = booleanPreferencesKey("lama_wallpaper_colors")
        private val TIDY_ON = booleanPreferencesKey("lama_tidy_on")
        private val TIDY_IGNORED = stringPreferencesKey("lama_tidy_ignored")
        private val RECENT_ON = booleanPreferencesKey("lama_recent_on")
        private val SEARCH_BUTTON = booleanPreferencesKey("lama_search_button")
        private val PHANTOM_CLOCK_GONE = booleanPreferencesKey("lama_phantom_clock_gone")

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
                habitMode = HabitMode.entries.firstOrNull { it.name == from[HABIT_MODE] } ?: base.habitMode,
                updatesOn = from[UPDATES_ON] ?: base.updatesOn,
                agendaOn = from[AGENDA_ON] ?: base.agendaOn,
                contactsOn = from[CONTACTS_ON] ?: base.contactsOn,
                swipes = from[SWIPES] ?: base.swipes,
                themes = from[THEMES] ?: base.themes,
                themeMode = ThemeMode.entries.firstOrNull { it.name == from[THEME_MODE] } ?: base.themeMode,
                accent = from[ACCENT] ?: base.accent,
                clockMain = from[CLOCK_MAIN] ?: base.clockMain,
                clockAccent = from[CLOCK_ACCENT] ?: base.clockAccent,
                autoLocation = from[AUTO_LOCATION] ?: base.autoLocation,
                secondOn = from[SECOND_ON] ?: base.secondOn,
                secondCity = from[SECOND_CITY] ?: base.secondCity,
                secondLatitude = from[SECOND_LATITUDE] ?: base.secondLatitude,
                secondLongitude = from[SECOND_LONGITUDE] ?: base.secondLongitude,
                secondZone = from[SECOND_ZONE] ?: base.secondZone,
                installedOn = from[INSTALLED_ON] ?: base.installedOn,
                installedCount = (from[INSTALLED_COUNT] ?: base.installedCount).coerceIn(5, 15),
                installedNames = from[INSTALLED_NAMES] ?: base.installedNames,
                installedBarred = from[INSTALLED_BARRED] ?: base.installedBarred,
                wallpaperColors = from[WALLPAPER_COLORS] ?: base.wallpaperColors,
                tidyOn = from[TIDY_ON] ?: base.tidyOn,
                tidyIgnored = from[TIDY_IGNORED] ?: base.tidyIgnored,
                recentOn = from[RECENT_ON] ?: base.recentOn,
                musicFull = from[MUSIC_FULL] ?: base.musicFull,
                vaultOn = from[VAULT_ON] ?: base.vaultOn,
                usualPinned = from[USUAL_PINNED] ?: base.usualPinned,
                usualBarred = from[USUAL_BARRED] ?: base.usualBarred,
                usualCount = (from[USUAL_COUNT] ?: base.usualCount).coerceIn(3, 5),
                myWidgets = from[MY_WIDGETS] ?: base.myWidgets,
                recentCount = (from[RECENT_COUNT] ?: base.recentCount).coerceIn(5, 15),
                recentSizePercent = (from[RECENT_SIZE] ?: base.recentSizePercent).coerceIn(70, 130),
                recentPinned = from[RECENT_PINNED] ?: base.recentPinned,
                recentBarred = from[RECENT_BARRED] ?: base.recentBarred,
                searchButton = from[SEARCH_BUTTON] ?: base.searchButton,
                phantomClockGone = from[PHANTOM_CLOCK_GONE] ?: base.phantomClockGone,
                searchPull = SearchPull.entries.firstOrNull { it.name == from[SEARCH_PULL] } ?: base.searchPull,
            )
        }
    }
}
