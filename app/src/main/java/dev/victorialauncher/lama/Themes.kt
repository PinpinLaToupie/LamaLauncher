// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.lama

import dev.victorialauncher.data.AppFont
import dev.victorialauncher.data.IconShape
import org.json.JSONArray
import org.json.JSONObject

/** A whole look, put on in one touch: the colors, the clock, the icons and the lettering. */
data class LamaTheme(
    val name: String,
    val accent: Int,
    val mode: ThemeMode,
    val layout: ClockLayout,
    val font: ClockFont,
    val tint: ClockTint,
    val clockMain: Int,
    val clockAccent: Int,
    val iconShape: IconShape = IconShape.SYSTEM,
    val themedIcons: Boolean = false,
    val text: AppFont = AppFont.SYSTEM,
) {
    /** The same look, whatever it is called. */
    fun looksLike(other: LamaTheme) = copy(name = "") == other.copy(name = "")

    fun applyTo(prefs: LamaPrefs) = prefs.copy(
        accent = accent, themeMode = mode, clockLayout = layout, clockFont = font, clockTint = tint,
        clockMain = clockMain, clockAccent = clockAccent,
    )

    companion object {
        fun of(name: String, prefs: LamaPrefs, shape: IconShape, themed: Boolean, text: AppFont) = LamaTheme(
            name, prefs.accent, prefs.themeMode, prefs.clockLayout, prefs.clockFont, prefs.clockTint,
            prefs.clockMain, prefs.clockAccent, shape, themed, text,
        )
    }
}

private fun c(argb: Long) = argb.toInt()

val BUILT_IN_THEMES = listOf(
    LamaTheme("Lagon", c(0xFF16877A), ThemeMode.SYSTEME, ClockLayout.CHEVAUCHEE, ClockFont.BULLE, ClockTint.DEUX_TONS, c(0xFFFFFFFF), c(0xFF7FE0D0)),
    LamaTheme("Désert", c(0xFFD9661F), ThemeMode.SYSTEME, ClockLayout.CHEVAUCHEE, ClockFont.HAUTE, ClockTint.DEUX_TONS, c(0xFFFFFFFF), c(0xFFFFB27A), IconShape.CIRCLE),
    LamaTheme("Crépuscule", c(0xFFE0476B), ThemeMode.SOMBRE, ClockLayout.EMPILEE, ClockFont.GRASSE, ClockTint.DEUX_TONS, c(0xFFFFFFFF), c(0xFFFFA3C4)),
    LamaTheme("Néon", c(0xFF7C62E0), ThemeMode.SOMBRE, ClockLayout.LIGNE, ClockFont.NEON, ClockTint.COULEUR, AUTO_COLOR, c(0xFFC9B6FF), IconShape.ROUNDED),
    LamaTheme("Papier", c(0xFF5B6472), ThemeMode.CLAIR, ClockLayout.JOUR_COUPE, ClockFont.DECO, ClockTint.UNIE, c(0xFFFFFFFF), AUTO_COLOR, IconShape.CIRCLE, true, AppFont.SERIF),
    LamaTheme("Minuit", c(0xFF2473D8), ThemeMode.SOMBRE, ClockLayout.DECALEE, ClockFont.RONDE, ClockTint.DEUX_TONS, c(0xFFFFFFFF), c(0xFF8EC5FF), IconShape.CIRCLE, true),
    LamaTheme("Carnet", c(0xFFE0A21B), ThemeMode.CLAIR, ClockLayout.LIGNE, ClockFont.MAIN, ClockTint.UNIE, c(0xFFFFFFFF), AUTO_COLOR),
    LamaTheme("Essentiel", AUTO_COLOR, ThemeMode.SYSTEME, ClockLayout.LIGNE, ClockFont.FINE, ClockTint.UNIE, AUTO_COLOR, AUTO_COLOR),
)

fun themesToJson(themes: List<LamaTheme>): String = JSONArray().apply {
    themes.forEach { t ->
        put(
            JSONObject().put("name", t.name).put("accent", t.accent).put("mode", t.mode.name)
                .put("layout", t.layout.name).put("font", t.font.name).put("tint", t.tint.name)
                .put("main", t.clockMain).put("second", t.clockAccent).put("shape", t.iconShape.name)
                .put("themed", t.themedIcons).put("text", t.text.name),
        )
    }
}.toString()

fun themesFromJson(raw: String): List<LamaTheme> = runCatching {
    val array = JSONArray(raw.ifBlank { "[]" })
    (0 until array.length()).mapNotNull { i ->
        runCatching {
            val o = array.getJSONObject(i)
            LamaTheme(
                o.getString("name"), o.getInt("accent"), ThemeMode.valueOf(o.getString("mode")),
                ClockLayout.valueOf(o.getString("layout")), ClockFont.valueOf(o.getString("font")),
                ClockTint.valueOf(o.getString("tint")), o.getInt("main"), o.getInt("second"),
                IconShape.valueOf(o.getString("shape")), o.getBoolean("themed"), AppFont.valueOf(o.getString("text")),
            )
        }.getOrNull()
    }
}.getOrDefault(emptyList())

/** [stored] with [style] added under a name of its own, or as it was when that look is there already. */
fun keepOwn(stored: String, style: LamaTheme): String {
    val own = themesFromJson(stored)
    if ((own + BUILT_IN_THEMES).any { it.looksLike(style) }) return stored
    val taken = own.map { it.name }.toSet()
    val name = generateSequence(1) { it + 1 }.map { "Mon style $it" }.first { it !in taken }
    return themesToJson(listOf(style.copy(name = name)) + own)
}
