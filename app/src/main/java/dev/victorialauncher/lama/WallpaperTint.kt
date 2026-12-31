// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.lama

import android.app.WallpaperManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import kotlin.math.abs
import kotlin.math.pow

/** Colors drawn from the wallpaper: the text, its second color, and the one the settings use. */
data class WallpaperTint(
    val text: Int,
    val second: Int,
    val app: Int,
    /** Some of the wallpaper is too close to the text to read it there. */
    val mixed: Boolean = false,
)

private class Hsl(val hue: Float, val saturation: Float, val lightness: Float)

private fun hslOf(argb: Int): Hsl {
    val r = (argb shr 16 and 255) / 255f
    val g = (argb shr 8 and 255) / 255f
    val b = (argb and 255) / 255f
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val l = (max + min) / 2
    val d = max - min
    if (d == 0f) return Hsl(0f, 0f, l)
    val hue = when (max) {
        r -> ((g - b) / d).mod(6f)
        g -> (b - r) / d + 2
        else -> (r - g) / d + 4
    } * 60
    return Hsl(hue, (d / (1 - abs(2 * l - 1))).coerceIn(0f, 1f), l)
}

private fun colorOf(hue: Float, saturation: Float, lightness: Float): Int {
    val a = saturation * minOf(lightness, 1 - lightness)
    fun channel(n: Int): Int {
        val k = (n + hue / 30) % 12
        return Math.round((lightness - a * maxOf(-1f, minOf(k - 3, 9 - k, 1f))) * 255)
    }
    return 255 shl 24 or (channel(0) shl 16) or (channel(8) shl 8) or channel(4)
}

/** How far apart two colors read, from 1 to 21, as the accessibility guidelines count it. */
fun contrast(a: Int, b: Int): Double {
    fun light(argb: Int): Double {
        fun part(shift: Int): Double {
            val v = (argb shr shift and 255) / 255.0
            return if (v <= 0.03928) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * part(16) + 0.7152 * part(8) + 0.0722 * part(0)
    }
    val x = light(a)
    val y = light(b)
    return (maxOf(x, y) + 0.05) / (minOf(x, y) + 0.05)
}

/** [colors] as Android lists them, the one covering most of the wallpaper first. */
fun tintFrom(colors: List<Int>): WallpaperTint? {
    val ground = colors.firstOrNull() ?: return null
    val white = 0xFFFFFFFF.toInt()
    val black = 0xFF000000.toInt()
    // Text on a photo has a shadow under it, which helps white more than black.
    val darkText = contrast(black, ground) > contrast(white, ground) * 1.6
    val lively = colors.maxBy { hslOf(it).let { c -> c.saturation * (1 - abs(2 * c.lightness - 1)) } }
    val from = hslOf(lively)
    val wash = if (from.saturation < 0.08f) 0f else 1f
    val text = colorOf(from.hue, 0.35f * wash, if (darkText) 0.10f else 0.97f)
    // Kept as lively as it can be while still standing out from what is behind it.
    var l = if (darkText) 0.38f else 0.70f
    val step = if (darkText) -0.03f else 0.03f
    val strength = maxOf(from.saturation, 0.55f) * wash
    var second = colorOf(from.hue, strength, l)
    while (contrast(second, ground) < 4.5 && l + step in 0.08f..0.94f) {
        l += step
        second = colorOf(from.hue, strength, l)
    }
    return WallpaperTint(
        text, second, colorOf(from.hue, maxOf(from.saturation, 0.35f) * wash, 0.45f),
        mixed = colors.any { contrast(text, it) < 2.2 },
    )
}

/** Follows the wallpaper as it changes; null when [on] is false or Android will not say. */
@Composable
fun rememberWallpaperTint(on: Boolean): WallpaperTint? {
    val context = LocalContext.current
    var tint by remember { mutableStateOf<WallpaperTint?>(null) }
    DisposableEffect(on) {
        if (!on || Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) {
            tint = null
            return@DisposableEffect onDispose { }
        }
        val manager = WallpaperManager.getInstance(context)
        fun read() {
            val found = runCatching { manager.getWallpaperColors(WallpaperManager.FLAG_SYSTEM) }.getOrNull()
            tint = found?.let { tintFrom(listOfNotNull(it.primaryColor, it.secondaryColor, it.tertiaryColor).map { c -> c.toArgb() }) }
        }
        read()
        val listener = WallpaperManager.OnColorsChangedListener { _, which ->
            if (which and WallpaperManager.FLAG_SYSTEM != 0) read()
        }
        runCatching { manager.addOnColorsChangedListener(listener, Handler(Looper.getMainLooper())) }
        onDispose { runCatching { manager.removeOnColorsChangedListener(listener) } }
    }
    return tint
}

/** These settings with the clock in the wallpaper's colors, when it is to follow them. */
fun LamaPrefs.tinted(tint: WallpaperTint?): LamaPrefs =
    if (tint == null) this else copy(clockMain = tint.text, clockAccent = tint.second)
