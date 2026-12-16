// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.lama

import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.text.format.DateFormat
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Dehaze
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Thunderstorm
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbCloudy
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.victorialauncher.data.AppInfo
import dev.victorialauncher.data.EntryKind
import dev.victorialauncher.data.HomeAlignment
import java.text.Normalizer
import java.util.TimeZone

fun Sky.icon(isDay: Boolean = true): ImageVector = when (this) {
    Sky.CLEAR -> if (isDay) Icons.Filled.WbSunny else Icons.Filled.NightsStay
    Sky.PARTLY -> Icons.Filled.WbCloudy
    Sky.CLOUDY -> Icons.Filled.Cloud
    Sky.FOG -> Icons.Filled.Dehaze
    Sky.RAIN -> Icons.Filled.WaterDrop
    Sky.SNOW -> Icons.Filled.AcUnit
    Sky.STORM -> Icons.Filled.Thunderstorm
}

/** The app a tap on the weather opens: the one chosen, or else one whose name says weather. */
fun weatherAppOf(prefs: LamaPrefs, apps: Map<String, AppInfo>): AppInfo? {
    apps[prefs.weatherApp]?.let { return it }
    fun plain(s: String) = Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase()
    return apps.values.asSequence()
        .filter { it.kind == EntryKind.APP }
        .map { plain(it.label) to it }
        .filter { (name, _) -> "meteo" in name || "weather" in name }
        .minByOrNull { (name, _) -> name.length }
        ?.second
}

private fun Context.open(intent: Intent) {
    runCatching { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

/** How often the phone is asked where it is while the home screen is in use. */
private const val LOCATE_EVERY_MS = 30 * 60_000L

/** The clock, the date and the weather above the favorites, and another city's beside them. */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun HomeHeader(
    prefs: LamaPrefs,
    apps: Map<String, AppInfo>,
    contentColor: Color,
    alignment: HomeAlignment,
    onLaunch: (AppInfo) -> Unit,
    onOpenSheet: (SheetPage) -> Unit,
    onLocated: (City) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val now = rememberNow()
    val weather by WeatherRepository.weather(WeatherRepository.Slot.HERE).collectAsState()
    val elsewhere by WeatherRepository.weather(WeatherRepository.Slot.SECOND).collectAsState()
    var locatedAt by rememberSaveable { mutableLongStateOf(0L) }
    LaunchedEffect(now, prefs.autoLocation, prefs.weatherOn) {
        if (!prefs.autoLocation || !prefs.weatherOn) return@LaunchedEffect
        if (now.time - locatedAt in 0 until LOCATE_EVERY_MS) return@LaunchedEffect
        val place = Locator.find(context.applicationContext) ?: return@LaunchedEffect
        locatedAt = now.time
        if (place.latitude != prefs.latitude || place.longitude != prefs.longitude) onLocated(place)
    }
    // Asked on every minute the home screen is up; the repository answers from what it has
    // until that is half an hour old.
    LaunchedEffect(now, prefs.weatherOn, prefs.latitude, prefs.longitude, prefs.city) {
        WeatherRepository.refresh(context.applicationContext, prefs)
    }
    LaunchedEffect(now, prefs.secondOn, prefs.secondLatitude, prefs.secondLongitude) {
        WeatherRepository.refresh(context.applicationContext, prefs, WeatherRepository.Slot.SECOND)
    }
    if (!prefs.clockOn && !prefs.weatherOn && !prefs.hasSecond) return

    @Composable
    fun Modifier.press(label: String, page: SheetPage, onClick: () -> Unit) = combinedClickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClickLabel = label,
        onLongClick = { onOpenSheet(page) },
        onClick = onClick,
    )

    @Composable
    fun Temperature(w: Weather?, text: String, onClick: () -> Unit, page: SheetPage) {
        Row(
            modifier = Modifier
                .press("Météo", page, onClick)
                .heightIn(min = 36.dp)
                .padding(vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                (w?.sky ?: Sky.PARTLY).icon(w?.isDay ?: true),
                contentDescription = w?.sky?.label ?: "Météo",
                tint = contentColor,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(text, color = contentColor, fontSize = 16.sp)
        }
    }

    fun openWeatherApp(page: SheetPage) {
        val app = weatherAppOf(prefs, apps)
        if (app != null) onLaunch(app) else onOpenSheet(page)
    }

    val twentyFour = DateFormat.is24HourFormat(context)
    val side = when (alignment) {
        HomeAlignment.LEFT -> Alignment.Start
        HomeAlignment.CENTER -> Alignment.CenterHorizontally
        HomeAlignment.RIGHT -> Alignment.End
    }
    // The second city goes beside the clock while there is room, and under it when a large
    // clock leaves none.
    FlowRow(
        modifier = modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(26.dp, side),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (prefs.clockOn || prefs.weatherOn) Column(Modifier.align(Alignment.Bottom), horizontalAlignment = side) {
            if (prefs.clockOn) {
                ClockFace(
                    layout = prefs.clockLayout,
                    font = prefs.clockFont,
                    tint = prefs.clockTint,
                    now = now,
                    twentyFour = twentyFour,
                    color = contentColor,
                    baseSizeSp = 60f * prefs.clockSizePercent / 100f,
                    modifier = Modifier.press("Alarmes", SheetPage.ROOT) {
                        context.open(Intent(AlarmClock.ACTION_SHOW_ALARMS))
                    },
                    main = prefs.clockMain,
                    accent = prefs.clockAccent,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (prefs.clockOn && prefs.clockLayout != ClockLayout.DATE) {
                    val showsDay = prefs.clockLayout == ClockLayout.JOUR || prefs.clockLayout == ClockLayout.JOUR_COUPE
                    val text = if (showsDay) {
                        hourAndMinute(now, twentyFour) + " · " + shortDate(now)
                    } else {
                        shortDay(now) + " " + shortDate(now)
                    }
                    Text(
                        text,
                        color = contentColor,
                        fontSize = 16.sp,
                        modifier = Modifier
                            .press("Agenda", SheetPage.ROOT) {
                                val day = CalendarContract.CONTENT_URI.buildUpon()
                                    .appendPath("time").appendPath(now.time.toString()).build()
                                context.open(Intent(Intent.ACTION_VIEW, day))
                            }
                            .heightIn(min = 36.dp)
                            .padding(vertical = 7.dp),
                    )
                }
                if (prefs.weatherOn) {
                    val w = weather
                    Temperature(
                        w,
                        when {
                            !prefs.hasCity -> "Activer la météo"
                            w == null -> "--°"
                            else -> degrees(w.temperature, prefs.fahrenheit)
                        },
                        { if (prefs.hasCity) openWeatherApp(SheetPage.WEATHER) else onOpenSheet(SheetPage.WEATHER) },
                        SheetPage.WEATHER,
                    )
                }
            }
        }
        if (prefs.hasSecond) {
            val zone = remember(prefs.secondZone) { TimeZone.getTimeZone(prefs.secondZone) }
            val otherDay = shortDay(now, zone).takeIf { it != shortDay(now) }
            Column(Modifier.align(Alignment.Bottom), horizontalAlignment = side) {
                val open = Modifier.press("Deuxième ville", SheetPage.SECOND) { onOpenSheet(SheetPage.SECOND) }
                Text(
                    prefs.secondCity,
                    color = contentColor,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = open.widthIn(max = 150.dp),
                )
                ClockFace(
                    layout = ClockLayout.LIGNE,
                    font = prefs.clockFont,
                    tint = prefs.clockTint,
                    now = now,
                    twentyFour = twentyFour,
                    color = contentColor,
                    baseSizeSp = 30f,
                    modifier = open,
                    main = prefs.clockMain,
                    accent = prefs.clockAccent,
                    zone = zone,
                )
                val w = elsewhere
                val degrees = if (w == null) "--°" else degrees(w.temperature, prefs.fahrenheit)
                Temperature(
                    w,
                    if (otherDay == null) degrees else "$degrees · $otherDay",
                    { openWeatherApp(SheetPage.SECOND) },
                    SheetPage.SECOND,
                )
            }
        }
    }
}
