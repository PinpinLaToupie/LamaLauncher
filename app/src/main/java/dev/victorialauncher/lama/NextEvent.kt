// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.lama

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import android.text.format.DateFormat
import dev.victorialauncher.widget.ClockWidgetAgenda
import java.util.Date

data class NextEvent(val id: Long, val title: String, val begin: Long, val end: Long)

/** "dans 25 min" and the like, "en cours" once begun, or null while a clock time says it better. */
fun countdown(begin: Long, end: Long, now: Long): String? {
    if (now >= begin) return if (now < end) "en cours" else null
    val minutes = (begin - now + 59_999) / 60_000
    return when {
        minutes <= 90 -> "dans $minutes min"
        minutes < 12 * 60 -> "dans ${(minutes + 30) / 60} h"
        else -> null
    }
}

object Agenda {
    private const val AHEAD_MS = 36 * 3_600_000L

    /** The meeting being held or the next one to come, all-day events aside. */
    fun next(context: Context, now: Long): NextEvent? {
        if (!ClockWidgetAgenda.hasCalendarPermission(context)) return null
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon()
            .appendPath(now.toString()).appendPath((now + AHEAD_MS).toString()).build()
        val columns = arrayOf(
            CalendarContract.Instances.EVENT_ID, CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN, CalendarContract.Instances.END,
        )
        val found = runCatching {
            context.contentResolver.query(
                uri, columns,
                "${CalendarContract.Instances.ALL_DAY} = 0 AND ${CalendarContract.Instances.VISIBLE} = 1" +
                    " AND ${CalendarContract.Instances.SELF_ATTENDEE_STATUS} != ${CalendarContract.Attendees.ATTENDEE_STATUS_DECLINED}",
                null, "${CalendarContract.Instances.BEGIN} ASC",
            )?.use { c ->
                buildList {
                    while (c.moveToNext() && size < 12) {
                        add(NextEvent(c.getLong(0), c.getString(1)?.trim().orEmpty().ifEmpty { "Sans titre" }, c.getLong(2), c.getLong(3)))
                    }
                }
            }
        }.getOrNull().orEmpty()
        // Something about to begin matters more than what is already under way.
        return found.firstOrNull { it.begin - now in 0..30 * 60_000L } ?: found.firstOrNull { it.end > now }
    }

    fun line(context: Context, event: NextEvent, now: Date): String {
        val at = Date(event.begin)
        val day = if (shortDate(at) == shortDate(now)) "" else shortDay(at) + " "
        val clock = day + hourAndMinute(at, DateFormat.is24HourFormat(context))
        val left = countdown(event.begin, event.end, now.time)
        return clock + " · " + event.title + if (left == null) "" else " · $left"
    }

    fun intent(event: NextEvent): Intent =
        Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, event.id))
            .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, event.begin)
            .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, event.end)
}
