// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.lama

import java.time.format.DateTimeFormatter
import java.io.File
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.runtime.produceState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.Image
import android.os.Build
import android.net.Uri
import android.graphics.ImageDecoder
import android.graphics.BitmapFactory
import android.graphics.Bitmap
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
    val forecast: Boolean = false,
    val tasks: List<Task> = emptyList(),
    /** When its photo was chosen, 0 without one. The picture itself is a file of ours. */
    val photoAt: Long = 0L,
)

data class Task(val text: String, val done: Boolean = false)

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
            forecast = o.optBoolean("forecast"),
            tasks = o.optJSONArray("tasks")?.let { list ->
                (0 until list.length()).map { list.getJSONObject(it) }.map { Task(it.getString("t"), it.optBoolean("d")) }
            }.orEmpty(),
            photoAt = o.optLong("photo"),
        )
    }
}.getOrDefault(emptyList())

fun myWidgetsToJson(all: List<MyWidget>): String = JSONArray().apply {
    all.forEach { w ->
        put(
            JSONObject()
                .put("id", w.id).put("title", w.title).put("clock", w.clock).put("battery", w.battery)
                .put("note", w.note).put("until", w.untilAt).put("untilLabel", w.untilLabel)
                .put("forecast", w.forecast).put("photo", w.photoAt)
                .put("tasks", JSONArray().apply { w.tasks.forEach { put(JSONObject().put("t", it.text).put("d", it.done)) } })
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
    fahrenheit: Boolean,
    onTasks: (List<Task>) -> Unit,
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
        if (widget.photoAt != 0L) WidgetPhoto(widget)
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
        if (widget.forecast) ForecastRow(color, fahrenheit)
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
        widget.tasks.forEachIndexed { i, task ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .toggleable(task.done, role = Role.Checkbox) { on ->
                        onTasks(widget.tasks.mapIndexed { k, t -> if (k == i) t.copy(done = on) else t })
                    }
                    .padding(vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    if (task.done) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                    contentDescription = null, tint = color, modifier = Modifier.size(22.dp),
                )
                Text(
                    task.text,
                    color = color.copy(alpha = if (task.done) 0.55f else 1f), fontSize = 16.sp,
                    textDecoration = if (task.done) TextDecoration.LineThrough else null,
                    modifier = Modifier.padding(start = 12.dp),
                )
            }
        }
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

/** The next five days where the phone is, from the forecast the header already keeps. */
@Composable
private fun ForecastRow(color: Color, fahrenheit: Boolean) {
    val weather by WeatherRepository.weather(WeatherRepository.Slot.HERE).collectAsState()
    val days = weather?.days.orEmpty().filter { it.date >= LocalDate.now().toString() }.take(5)
    if (days.isEmpty()) {
        Text("Active la météo dans les réglages pour voir les prévisions.", color = color.copy(alpha = 0.8f), fontSize = 14.sp)
        return
    }
    Row(Modifier.fillMaxWidth()) {
        days.forEachIndexed { i, day ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                val name = LocalDate.parse(day.date).format(DateTimeFormatter.ofPattern("EEE", Locale.FRENCH)).trimEnd('.')
                Text(if (i == 0) "auj" else name, color = color.copy(alpha = 0.75f), fontSize = 13.sp)
                Icon(day.sky.icon(), contentDescription = day.sky.label, tint = color, modifier = Modifier.padding(vertical = 5.dp).size(24.dp))
                Text(degrees(day.max, fahrenheit), color = color, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                Text(degrees(day.min, fahrenheit), color = color.copy(alpha = 0.65f), fontSize = 13.sp)
            }
        }
    }
}

/** The pictures of the widgets, copied so they outlive the permission to read the originals. */
object WidgetPhotos {
    private const val MAX_PX = 1400

    fun file(context: Context, id: String) = File(File(context.filesDir, "mes_widgets"), "$id.jpg")

    suspend fun keep(context: Context, id: String, from: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val picture = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, from)) { decoder, info, _ ->
                    val scale = MAX_PX.toFloat() / maxOf(info.size.width, info.size.height)
                    if (scale < 1f) decoder.setTargetSize((info.size.width * scale).toInt().coerceAtLeast(1), (info.size.height * scale).toInt().coerceAtLeast(1))
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            } else {
                context.contentResolver.openInputStream(from).use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = 4 }) }!!
            }
            val file = file(context, id)
            file.parentFile?.mkdirs()
            file.outputStream().use { picture.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        }.getOrDefault(false)
    }

    fun drop(context: Context, id: String) {
        runCatching { file(context, id).delete() }
    }
}

@Composable
private fun WidgetPhoto(widget: MyWidget) {
    val context = LocalContext.current
    val picture by produceState<ImageBitmap?>(null, widget.id, widget.photoAt) {
        value = withContext(Dispatchers.IO) {
            runCatching { BitmapFactory.decodeFile(WidgetPhotos.file(context, widget.id).path)?.asImageBitmap() }.getOrNull()
        }
    }
    picture?.let {
        Image(
            it, contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(18.dp)),
        )
    }
}
