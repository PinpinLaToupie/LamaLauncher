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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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

/** The clock, the date and the weather above the favorites. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeHeader(
    prefs: LamaPrefs,
    apps: Map<String, AppInfo>,
    contentColor: Color,
    alignment: HomeAlignment,
    onLaunch: (AppInfo) -> Unit,
    onOpenSheet: (SheetPage) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val now = rememberNow()
    val weather by WeatherRepository.weather.collectAsState()
    // Asked on every minute the home screen is up; the repository answers from what it has
    // until that is half an hour old.
    LaunchedEffect(now, prefs.weatherOn, prefs.latitude, prefs.longitude, prefs.city) {
        WeatherRepository.refresh(context.applicationContext, prefs)
    }
    if (!prefs.clockOn && !prefs.weatherOn) return

    @Composable
    fun Modifier.press(label: String, page: SheetPage, onClick: () -> Unit) = combinedClickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClickLabel = label,
        onLongClick = { onOpenSheet(page) },
        onClick = onClick,
    )

    val twentyFour = DateFormat.is24HourFormat(context)
    val side = when (alignment) {
        HomeAlignment.LEFT -> Alignment.Start
        HomeAlignment.CENTER -> Alignment.CenterHorizontally
        HomeAlignment.RIGHT -> Alignment.End
    }
    Column(
        modifier = modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 6.dp),
        horizontalAlignment = side,
    ) {
        if (prefs.clockOn) {
            ClockFace(
                layout = prefs.clockLayout,
                font = prefs.clockFont,
                tint = prefs.clockTint,
                now = now,
                twentyFour = twentyFour,
                color = contentColor,
                baseSizeSp = 60f * prefs.clockSizePercent / 100f,
                modifier = Modifier.press("Alarmes", SheetPage.CLOCK) {
                    context.open(Intent(AlarmClock.ACTION_SHOW_ALARMS))
                },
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
                        .press("Agenda", SheetPage.CLOCK) {
                            val day = CalendarContract.CONTENT_URI.buildUpon()
                                .appendPath("time").appendPath(now.time.toString()).build()
                            context.open(Intent(Intent.ACTION_VIEW, day))
                        }
                        .heightIn(min = 36.dp)
                        .padding(vertical = 7.dp),
                )
            }
            if (prefs.weatherOn) {
                Row(
                    modifier = Modifier
                        .press("Météo", SheetPage.WEATHER) {
                            val app = weatherAppOf(prefs, apps)
                            if (prefs.hasCity && app != null) onLaunch(app) else onOpenSheet(SheetPage.WEATHER)
                        }
                        .heightIn(min = 36.dp)
                        .padding(vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val w = weather
                    Icon(
                        (w?.sky ?: Sky.PARTLY).icon(w?.isDay ?: true),
                        contentDescription = w?.sky?.label ?: "Météo",
                        tint = contentColor,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        when {
                            !prefs.hasCity -> "Choisir ma ville"
                            w == null -> "--°"
                            else -> degrees(w.temperature, prefs.fahrenheit)
                        },
                        color = contentColor,
                        fontSize = 16.sp,
                    )
                }
            }
        }
    }
}
