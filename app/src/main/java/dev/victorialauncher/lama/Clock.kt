// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.lama

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.annotation.FontRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import dev.victorialauncher.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class ClockLayout(val label: String) {
    LIGNE("Ligne"),
    EMPILEE("Empilée"),
    CHEVAUCHEE("Chevauchée"),
    DECALEE("Décalée"),
    JOUR("Jour"),
    JOUR_COUPE("Jour et détails"),
    DATE("Date seule"),
}

/** [scale] evens out faces whose digits come out large or small for their size. */
enum class ClockFont(val label: String, @FontRes val res: Int, val scale: Float) {
    FINE("Fine", R.font.horloge_fine, 1f),
    GRASSE("Grasse", R.font.horloge_grasse, .95f),
    RONDE("Ronde", R.font.horloge_ronde, .95f),
    GEOMETRIQUE("Géométrique", R.font.horloge_geometrique, .95f),
    HAUTE("Haute", R.font.horloge_haute, 1.2f),
    BULLE("Bulle", R.font.horloge_bulle, .92f),
    PINCEAU("Pinceau", R.font.horloge_pinceau, .95f),
    MAIN("Manuscrite", R.font.horloge_main, 1.15f),
    CURSIVE("Cursive", R.font.horloge_cursive, 1.25f),
    PIXEL("Pixel", R.font.horloge_pixel, .78f),
    NEON("Néon", R.font.horloge_neon, .78f),
    GOTHIQUE("Gothique", R.font.horloge_gothique, 1.15f),
    ELEGANTE("Élégante", R.font.horloge_elegante, .95f),
    GLITCH("Glitch", R.font.horloge_glitch, .85f),
    DECO("Déco", R.font.horloge_deco, 1.05f),
    ;

    val family: FontFamily by lazy { FontFamily(Font(res)) }
}

enum class ClockTint(val label: String) { UNIE("Unie"), DEUX_TONS("Deux tons"), COULEUR("Couleur") }

data class ClockPreset(val layout: ClockLayout, val font: ClockFont, val tint: ClockTint)

val CLOCK_PRESETS = listOf(
    ClockPreset(ClockLayout.LIGNE, ClockFont.FINE, ClockTint.UNIE),
    ClockPreset(ClockLayout.LIGNE, ClockFont.GRASSE, ClockTint.COULEUR),
    ClockPreset(ClockLayout.CHEVAUCHEE, ClockFont.BULLE, ClockTint.DEUX_TONS),
    ClockPreset(ClockLayout.CHEVAUCHEE, ClockFont.HAUTE, ClockTint.DEUX_TONS),
    ClockPreset(ClockLayout.EMPILEE, ClockFont.FINE, ClockTint.UNIE),
    ClockPreset(ClockLayout.EMPILEE, ClockFont.GRASSE, ClockTint.DEUX_TONS),
    ClockPreset(ClockLayout.JOUR_COUPE, ClockFont.FINE, ClockTint.UNIE),
    ClockPreset(ClockLayout.JOUR_COUPE, ClockFont.DECO, ClockTint.COULEUR),
    ClockPreset(ClockLayout.JOUR, ClockFont.CURSIVE, ClockTint.UNIE),
    ClockPreset(ClockLayout.JOUR, ClockFont.GRASSE, ClockTint.COULEUR),
    ClockPreset(ClockLayout.DECALEE, ClockFont.RONDE, ClockTint.UNIE),
    ClockPreset(ClockLayout.DECALEE, ClockFont.ELEGANTE, ClockTint.DEUX_TONS),
    ClockPreset(ClockLayout.LIGNE, ClockFont.PINCEAU, ClockTint.UNIE),
    ClockPreset(ClockLayout.LIGNE, ClockFont.MAIN, ClockTint.UNIE),
    ClockPreset(ClockLayout.LIGNE, ClockFont.NEON, ClockTint.UNIE),
    ClockPreset(ClockLayout.LIGNE, ClockFont.PIXEL, ClockTint.UNIE),
    ClockPreset(ClockLayout.LIGNE, ClockFont.GOTHIQUE, ClockTint.UNIE),
    ClockPreset(ClockLayout.LIGNE, ClockFont.GLITCH, ClockTint.COULEUR),
    ClockPreset(ClockLayout.CHEVAUCHEE, ClockFont.ELEGANTE, ClockTint.DEUX_TONS),
    ClockPreset(ClockLayout.CHEVAUCHEE, ClockFont.GEOMETRIQUE, ClockTint.UNIE),
)

/**
 * The time, kept right by the system's own minute tick rather than by a delay: a delay does not
 * run while the phone sleeps, and would leave the old time up on waking.
 */
@Composable
fun rememberNow(): Date {
    val context = LocalContext.current
    var now by remember { mutableStateOf(Date()) }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) { now = Date() }
        }
        context.registerReceiver(
            receiver,
            IntentFilter().apply {
                addAction(Intent.ACTION_TIME_TICK)
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
                addAction(Intent.ACTION_SCREEN_ON)
            },
        )
        now = Date()
        onDispose { context.unregisterReceiver(receiver) }
    }
    return now
}

private fun format(pattern: String, at: Date, zone: TimeZone = TimeZone.getDefault()) =
    SimpleDateFormat(pattern, Locale.getDefault()).apply { timeZone = zone }.format(at)

fun shortDay(at: Date, zone: TimeZone = TimeZone.getDefault()): String = format("EEE", at, zone).trimEnd('.')
fun shortDate(at: Date, zone: TimeZone = TimeZone.getDefault()): String = format("d MMM", at, zone)
fun hourAndMinute(at: Date, twentyFour: Boolean): String = format(if (twentyFour) "HH:mm" else "h:mm", at)

/** Only the big part of the clock; the line of details is drawn by whoever shows it. */
@Composable
fun ClockFace(
    layout: ClockLayout,
    font: ClockFont,
    tint: ClockTint,
    now: Date,
    twentyFour: Boolean,
    color: Color,
    baseSizeSp: Float,
    modifier: Modifier = Modifier,
    /** The colors chosen for it, or [AUTO_COLOR] for the text's own and one from the theme. */
    main: Int = AUTO_COLOR,
    accent: Int = AUTO_COLOR,
    zone: TimeZone = TimeZone.getDefault(),
) {
    val base = if (main == AUTO_COLOR) color else Color(main)
    val lite = if (accent == AUTO_COLOR) lerp(MaterialTheme.colorScheme.primary, color, 0.25f) else Color(accent)
    val first = if (tint == ClockTint.UNIE) base else lite
    val second = if (tint == ClockTint.COULEUR) lite else base
    val hours = format(if (twentyFour) "HH" else "hh", now, zone)
    val minutes = format("mm", now, zone)
    val size = baseSizeSp * font.scale

    @Composable
    fun Big(text: AnnotatedString, scale: Float = 1f, lineHeight: Float = 1.05f) {
        Text(
            text,
            modifier = modifier,
            color = color,
            maxLines = 2,
            softWrap = false,
            style = TextStyle(
                fontFamily = font.family,
                fontSize = (size * scale).sp,
                lineHeight = (size * scale * lineHeight).sp,
            ),
        )
    }

    when (layout) {
        ClockLayout.LIGNE -> Big(tinted(hours to first, ":$minutes" to second))
        ClockLayout.EMPILEE -> Big(
            tinted(
                hours.take(1) to first, hours.drop(1) + "\n" to second,
                minutes.take(1) to second, minutes.drop(1) to first,
            ),
            scale = 1.05f,
            lineHeight = 0.92f,
        )
        ClockLayout.DECALEE -> Row(modifier) {
            Text(
                hours,
                color = first,
                style = TextStyle(fontFamily = font.family, fontSize = (size * 1.2f).sp, lineHeight = (size * 1.25f).sp),
            )
            Text(
                " $minutes",
                color = second,
                style = TextStyle(fontFamily = font.family, fontSize = (size * 0.7f).sp, lineHeight = (size * 1.0f).sp),
            )
        }
        ClockLayout.JOUR -> Big(tinted(shortDay(now) to first), scale = 1.15f)
        ClockLayout.JOUR_COUPE -> Big(tinted(shortDay(now).uppercase() to first), scale = 1.35f, lineHeight = 1f)
        ClockLayout.DATE -> Big(tinted(shortDay(now) + " " to first, shortDate(now) to second), scale = 0.62f)
        ClockLayout.CHEVAUCHEE -> OverlappingDigits(hours + minutes, font, (size * 1.2f).sp, first, second, modifier)
    }
}

private fun tinted(vararg parts: Pair<String, Color>): AnnotatedString = buildAnnotatedString {
    parts.forEach { (text, color) -> withStyle(SpanStyle(color = color)) { append(text) } }
}

/** Digits tucked under one another, each cutting a clear outline into the one before. */
@Composable
private fun OverlappingDigits(
    digits: String,
    font: ClockFont,
    size: TextUnit,
    first: Color,
    second: Color,
    modifier: Modifier,
) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val glyphs = remember(digits, font, size, density) {
        digits.map { measurer.measure(it.toString(), TextStyle(fontFamily = font.family, fontSize = size)) }
    }
    val sizePx = with(density) { size.toPx() }
    val lefts = remember(glyphs, sizePx) {
        var x = 0f
        glyphs.mapIndexed { i, g -> x.also { x += g.size.width - sizePx * if (i == 1) 0.03f else 0.1f } }
    }
    val last = glyphs.last()
    val width = lefts.last() + last.size.width
    Column(modifier) {
        Canvas(
            Modifier
                .size(with(density) { width.toDp() }, with(density) { last.size.height.toDp() })
                // The outline is cut out of the digits alone, not out of the wallpaper's dim.
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
        ) {
            glyphs.forEachIndexed { i, glyph ->
                val at = Offset(lefts[i], 0f)
                if (i > 0) {
                    drawText(
                        glyph, Color.Black, at,
                        drawStyle = Stroke(width = sizePx * 0.06f, join = StrokeJoin.Round),
                        blendMode = BlendMode.Clear,
                    )
                }
                // Said out loud: the glyph's paint is shared with the outline above and stays hollow
                // until it is told to fill again.
                drawText(glyph, if (i % 2 == 0) first else second, at, drawStyle = Fill)
            }
        }
    }
}
