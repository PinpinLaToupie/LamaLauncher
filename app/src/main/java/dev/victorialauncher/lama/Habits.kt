// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.lama

import org.json.JSONObject
import java.util.Calendar
import java.util.Date

enum class HabitMode(val label: String) { RANGEE("Rangée"), EN_TETE("En tête"), OFF("Désactivé") }

/** Which apps are opened at which time of day, weekdays and weekends apart. Never leaves the phone. */
object Habits {
    const val SHOWN = 5
    private const val ENOUGH = 2
    private const val MOST = 60

    /** Six parts of a day, so that a habit needs days to show rather than weeks. */
    fun slot(at: Date): String {
        val c = Calendar.getInstance().apply { time = at }
        val rest = c.get(Calendar.DAY_OF_WEEK) in listOf(Calendar.SATURDAY, Calendar.SUNDAY)
        return (if (rest) "w" else "s") + c.get(Calendar.HOUR_OF_DAY) / 4
    }

    fun parse(raw: String?): Map<String, Map<String, Int>> = runCatching {
        val json = JSONObject(raw ?: return emptyMap())
        json.keys().asSequence().associateWith { slot ->
            val apps = json.getJSONObject(slot)
            apps.keys().asSequence().associateWith { apps.getInt(it) }
        }
    }.getOrDefault(emptyMap())

    /** One more opening of [key]. Everything is halved now and then, so old habits fade. */
    fun record(raw: String?, key: String, at: Date): String {
        val all = parse(raw).toMutableMap()
        val slot = slot(at)
        var apps = all[slot].orEmpty() + (key to (all[slot]?.get(key) ?: 0) + 1)
        if (apps.getValue(key) >= MOST) apps = apps.mapValues { it.value / 2 }.filterValues { it > 0 }
        all[slot] = apps
        return JSONObject(all.mapValues { JSONObject(it.value) }).toString()
    }

    /** The apps usual at this time, or none until there is a habit to speak of. */
    fun usual(habits: Map<String, Map<String, Int>>, at: Date): List<String> =
        habits[slot(at)].orEmpty().entries
            .filter { it.value >= ENOUGH }
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .map { it.key }
            .take(SHOWN)
}
