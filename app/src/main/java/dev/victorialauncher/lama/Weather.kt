// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.lama

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

enum class Sky(val label: String) {
    CLEAR("Dégagé"),
    PARTLY("Éclaircies"),
    CLOUDY("Couvert"),
    FOG("Brouillard"),
    RAIN("Pluie"),
    SNOW("Neige"),
    STORM("Orage"),
    ;

    companion object {
        /** From the WMO codes Open-Meteo answers with. */
        fun of(code: Int): Sky = when (code) {
            0, 1 -> CLEAR
            2 -> PARTLY
            3 -> CLOUDY
            45, 48 -> FOG
            in 71..77, 85, 86 -> SNOW
            in 95..99 -> STORM
            in 51..67, in 80..82 -> RAIN
            else -> CLOUDY
        }
    }
}

data class DayForecast(val date: String, val sky: Sky, val min: Double, val max: Double)

/** Temperatures in Celsius, whatever they are shown in. */
data class Weather(
    val temperature: Double,
    val sky: Sky,
    val isDay: Boolean,
    val days: List<DayForecast>,
    val fetchedAt: Long,
)

data class City(
    val name: String,
    val region: String,
    val latitude: Float,
    val longitude: Float,
    val zone: String = "",
)

/** The same settings with the weather moved to [place]. */
fun LamaPrefs.at(place: City): LamaPrefs =
    copy(city = place.name, latitude = place.latitude, longitude = place.longitude)

fun degrees(celsius: Double, fahrenheit: Boolean): String {
    val shown = Math.round(if (fahrenheit) celsius * 9 / 5 + 32 else celsius)
    return "$shown°"
}

internal fun parseWeather(text: String, fetchedAt: Long): Weather {
    val json = JSONObject(text)
    val current = json.getJSONObject("current")
    val daily = json.getJSONObject("daily")
    val dates = daily.getJSONArray("time")
    val codes = daily.getJSONArray("weather_code")
    val mins = daily.getJSONArray("temperature_2m_min")
    val maxes = daily.getJSONArray("temperature_2m_max")
    return Weather(
        temperature = current.getDouble("temperature_2m"),
        sky = Sky.of(current.getInt("weather_code")),
        isDay = current.optInt("is_day", 1) == 1,
        days = (0 until dates.length()).mapNotNull { i ->
            if (codes.isNull(i) || mins.isNull(i) || maxes.isNull(i)) return@mapNotNull null
            DayForecast(dates.getString(i), Sky.of(codes.getInt(i)), mins.getDouble(i), maxes.getDouble(i))
        },
        fetchedAt = fetchedAt,
    )
}

internal fun parseCities(text: String): List<City> {
    val results = JSONObject(text).optJSONArray("results") ?: return emptyList()
    return (0 until results.length()).map { i ->
        val c = results.getJSONObject(i)
        City(
            name = c.getString("name"),
            region = listOf(c.optString("admin1"), c.optString("country")).filter { it.isNotBlank() }.joinToString(", "),
            latitude = c.getDouble("latitude").toFloat(),
            longitude = c.getDouble("longitude").toFloat(),
            zone = c.optString("timezone"),
        )
    }
}

/**
 * Forecasts from Open-Meteo, which asks for no account. All that leaves the phone is the
 * coordinates of a city, or the phone's own rounded to about a kilometer when asked to follow it.
 */
object WeatherRepository {
    private const val STORE = "lama_weather"
    private const val FRESH_MS = 30 * 60_000L
    /** Past this an old answer is not worth showing as the weather. */
    private const val STALE_MS = 6 * 3_600_000L

    /** The two places the header shows: where the phone is, and the city beside it. */
    enum class Slot { HERE, SECOND }

    private class Held {
        val state = MutableStateFlow<Weather?>(null)
        var place: String? = null
    }

    private val held = Slot.entries.associateWith { Held() }
    private val lock = Mutex()

    fun weather(slot: Slot): StateFlow<Weather?> = held.getValue(slot).state

    /** Returns false only when an answer was needed and could not be had. */
    suspend fun refresh(context: Context, prefs: LamaPrefs, slot: Slot = Slot.HERE, force: Boolean = false): Boolean =
        lock.withLock {
            val held = held.getValue(slot)
            val here = slot == Slot.HERE
            if (if (here) !prefs.weatherOn || !prefs.hasCity else !prefs.hasSecond) {
                held.state.value = null
                held.place = null
                return true
            }
            val latitude = if (here) prefs.latitude else prefs.secondLatitude
            val longitude = if (here) prefs.longitude else prefs.secondLongitude
            val place = "$latitude,$longitude"
            val store = context.getSharedPreferences(STORE, Context.MODE_PRIVATE)
            val key = if (here) "" else "2"
            if (held.place != place) {
                held.state.value = withContext(Dispatchers.IO) {
                    store.getString("json$key", null)
                        ?.takeIf { store.getString("place$key", null) == place }
                        ?.let { runCatching { parseWeather(it, store.getLong("at$key", 0L)) }.getOrNull() }
                }
                held.place = place
            }
            val now = System.currentTimeMillis()
            val age = held.state.value?.let { now - it.fetchedAt } ?: Long.MAX_VALUE
            if (!force && age in 0 until FRESH_MS) return true
            val fetched = attempt {
                val text = get(
                    "https://api.open-meteo.com/v1/forecast?latitude=$latitude&longitude=$longitude" +
                        "&current=temperature_2m,weather_code,is_day" +
                        "&daily=weather_code,temperature_2m_max,temperature_2m_min&forecast_days=6&timezone=auto",
                )
                val parsed = parseWeather(text, now)
                store.edit().putString("json$key", text).putString("place$key", place).putLong("at$key", now).apply()
                parsed
            }
            if (fetched != null) held.state.value = fetched else if (age > STALE_MS) held.state.value = null
            fetched != null
        }

    /** Null when the search itself failed, empty when nothing has that name. */
    suspend fun searchCity(name: String): List<City>? = attempt {
        parseCities(
            get(
                "https://geocoding-api.open-meteo.com/v1/search?count=6&format=json" +
                    "&language=${Locale.getDefault().language}&name=${URLEncoder.encode(name.trim(), "UTF-8")}",
            ),
        )
    }

    private suspend fun <T> attempt(block: () -> T): T? = withContext(Dispatchers.IO) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }

    private fun get(url: String): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 10_000
        connection.readTimeout = 10_000
        return try {
            check(connection.responseCode == 200) { "HTTP ${connection.responseCode}" }
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }
}
