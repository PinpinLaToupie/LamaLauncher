// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.lama

import android.content.Context
import android.os.BatteryManager
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.victorialauncher.data.AppInfo
import dev.victorialauncher.ui.common.AppIcon
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Locale

/** A card of your own on the home: any of the time, the battery, a countdown, a note and apps. */
data class MyWidget(
    val id: String,
    val title: String = "",
    val clock: Boolean = false,
    val battery: Boolean = false,
    val note: String = "",
    val untilAt: Long = 0L,
    val untilLabel: String = "",
    val apps: List<String> = emptyList(),
)

const val MY_WIDGET_APPS = 5

fun myWidgetsFromJson(text: String): List<MyWidget> = runCatching {
    val all = JSONArray(text)
    (0 until all.length()).map { i ->
        val o = all.getJSONObject(i)
        val apps = o.optJSONArray("apps")
        MyWidget(
            id = o.getString("id"),
            title = o.optString("title"),
            clock = o.optBoolean("clock"),
            battery = o.optBoolean("battery"),
            note = o.optString("note"),
            untilAt = o.optLong("until"),
            untilLabel = o.optString("untilLabel"),
            apps = if (apps == null) emptyList() else (0 until apps.length()).map { apps.getString(it) },
        )
    }
}.getOrDefault(emptyList())

fun myWidgetsToJson(all: List<MyWidget>): String = JSONArray().apply {
    all.forEach { w ->
        put(
            JSONObject()
                .put("id", w.id).put("title", w.title).put("clock", w.clock).put("battery", w.battery)
                .put("note", w.note).put("until", w.untilAt).put("untilLabel", w.untilLabel)
                .put("apps", JSONArray().apply { w.apps.forEach { put(it) } }),
        )
    }
}.toString()

/** [stored] with the widget [id] changed, or added when it is not there yet. */
fun withWidget(stored: String, id: String, change: (MyWidget) -> MyWidget): String {
    val all = myWidgetsFromJson(stored)
    val next = change(all.firstOrNull { it.id == id } ?: MyWidget(id))
    return myWidgetsToJson(if (all.any { it.id == id }) all.map { if (it.id == id) next else it } else all + next)
}

/** "Dans 12 j", "Demain", "Aujourd'hui", "Il y a 3 j". */
fun countdownTo(at: Long, today: LocalDate, zone: ZoneId = ZoneId.systemDefault()): String {
    val days = ChronoUnit.DAYS.between(today, Instant.ofEpochMilli(at).atZone(zone).toLocalDate())
    return when {
        days == 0L -> "Aujourd'hui"
        days == 1L -> "Demain"
        days > 1 -> "Dans $days j"
        else -> "Il y a ${-days} j"
    }
}

private fun batteryOf(context: Context): Pair<Int, Boolean>? {
    val manager = context.getSystemService(BatteryManager::class.java) ?: return null
    val level = manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
    return if (level !in 0..100) null else level to manager.isCharging
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MyWidgetCard(
    widget: MyWidget,
    apps: Map<String, AppInfo>,
    color: Color,
    iconSizeDp: Int,
    onLaunch: (AppInfo) -> Unit,
    onEdit: () -> Unit,
) {
    val context = LocalContext.current
    val now = rememberNow()
    val minute = now.time / 60_000
    Column(
        Modifier
            .padding(top = 12.dp)
            .fillMaxWidth()
            .popIn(0)
            .clip(RoundedCornerShape(26.dp))
            .background(color.copy(alpha = 0.12f))
            .combinedClickable(onClickLabel = "Modifier", onClick = {}, onLongClick = onEdit)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (widget.title.isNotBlank()) {
            Text(widget.title, color = color.copy(alpha = 0.8f), fontSize = 15.sp, fontWeight = FontWeight.Medium)
        }
        if (widget.clock) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(remember(minute) { SimpleDateFormat("HH:mm", Locale.FRENCH).format(now) }, color = color, fontSize = 40.sp, lineHeight = 42.sp)
                Spacer(Modifier.width(12.dp))
                Text(
                    remember(minute) { SimpleDateFormat("EEEE d MMMM", Locale.FRENCH).format(now) },
                    color = color.copy(alpha = 0.8f), fontSize = 15.sp, modifier = Modifier.padding(bottom = 6.dp),
                )
            }
        }
        if (widget.battery) {
            remember(minute) { batteryOf(context) }?.let { (level, charging) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (charging) Icons.Filled.BatteryChargingFull else Icons.Filled.BatteryFull, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("$level %" + if (charging) " · en charge" else "", color = color, fontSize = 16.sp)
                }
            }
        }
        if (widget.untilAt != 0L) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Flag, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                val left = remember(minute, widget.untilAt) { countdownTo(widget.untilAt, LocalDate.now()) }
                Text(listOf(left, widget.untilLabel).filter { it.isNotBlank() }.joinToString(" · "), color = color, fontSize = 16.sp)
            }
        }
        if (widget.note.isNotBlank()) Text(widget.note, color = color, fontSize = 16.sp, lineHeight = 22.sp)
        val shown = widget.apps.mapNotNull { apps[it] }
        if (shown.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                shown.forEach { app ->
                    AppIcon(app, iconSizeDp, Modifier.clip(CircleShape).clickable(onClickLabel = app.label) { onLaunch(app) })
                }
            }
        }
    }
}
