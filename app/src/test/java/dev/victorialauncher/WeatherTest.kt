// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher

import dev.victorialauncher.lama.Sky
import dev.victorialauncher.lama.degrees
import dev.victorialauncher.lama.parseCities
import dev.victorialauncher.lama.parseWeather
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherTest {
    @Test
    fun readsCurrentAndDaily() {
        val w = parseWeather(
            """{"current":{"temperature_2m":12.6,"weather_code":61,"is_day":0},
               "daily":{"time":["2026-12-16","2026-12-17"],"weather_code":[3,null],
               "temperature_2m_max":[14.1,null],"temperature_2m_min":[6.0,null]}}""",
            5L,
        )
        assertEquals(Sky.RAIN, w.sky)
        assertEquals("13°", degrees(w.temperature, false))
        assertEquals("55°", degrees(w.temperature, true))
        assertEquals(1, w.days.size)
        assertTrue(!w.isDay)
    }

    @Test
    fun noCityOfThatNameIsAnEmptyList() {
        assertTrue(parseCities("""{"generationtime_ms":0.3}""").isEmpty())
        assertEquals("Bretagne, France", parseCities(
            """{"results":[{"name":"Brest","admin1":"Bretagne","country":"France","latitude":48.39,"longitude":-4.49}]}""",
        ).single().region)
    }
}
