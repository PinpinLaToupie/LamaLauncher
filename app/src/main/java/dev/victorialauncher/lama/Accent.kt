// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.lama

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import dev.victorialauncher.ui.settings.ColorPickerDialog

enum class ThemeMode(val label: String) { SYSTEME("Système"), CLAIR("Clair"), SOMBRE("Sombre") }

/** Stands for "whatever the launcher would have picked", which no opaque color can. */
const val AUTO_COLOR = 0

/** [base] with its colors moved to [accent]'s hue. Only the hue and its strength are kept. */
fun accentScheme(base: ColorScheme, accent: Int, dark: Boolean): ColorScheme {
    val hsl = FloatArray(3).also { ColorUtils.colorToHSL(accent, it) }
    val hue = hsl[0]
    val strength = hsl[1]
    fun tone(saturation: Float, lightness: Float) =
        Color(ColorUtils.HSLToColor(floatArrayOf(hue, saturation.coerceIn(0f, 1f), lightness)))
    // A grey has no hue to spread, so its surfaces stay grey as well.
    val wash = if (strength < 0.08f) 0f else 1f
    return if (dark) {
        base.copy(
            primary = tone(strength * 0.9f, 0.76f),
            onPrimary = tone(strength, 0.14f),
            primaryContainer = tone(strength * 0.7f, 0.28f),
            onPrimaryContainer = tone(strength, 0.90f),
            secondary = tone(strength * 0.45f, 0.74f),
            secondaryContainer = tone(strength * 0.35f, 0.26f),
            onSecondaryContainer = tone(strength * 0.5f, 0.90f),
            surface = tone(0.14f * wash, 0.09f),
            onSurface = tone(0.10f * wash, 0.91f),
            surfaceVariant = tone(0.13f * wash, 0.25f),
            onSurfaceVariant = tone(0.10f * wash, 0.78f),
            surfaceContainerLowest = tone(0.14f * wash, 0.06f),
            surfaceContainerLow = tone(0.14f * wash, 0.11f),
            surfaceContainer = tone(0.14f * wash, 0.13f),
            surfaceContainerHigh = tone(0.13f * wash, 0.17f),
            surfaceContainerHighest = tone(0.12f * wash, 0.21f),
            outline = tone(0.10f * wash, 0.55f),
        )
    } else {
        base.copy(
            primary = tone(strength, hsl[2].coerceIn(0.28f, 0.44f)),
            onPrimary = Color.White,
            primaryContainer = tone(strength * 0.75f, 0.89f),
            onPrimaryContainer = tone(strength, 0.16f),
            secondary = tone(strength * 0.4f, 0.38f),
            secondaryContainer = tone(strength * 0.5f, 0.90f),
            onSecondaryContainer = tone(strength * 0.6f, 0.15f),
            surface = tone(0.35f * wash, 0.98f),
            onSurface = tone(0.20f * wash, 0.11f),
            surfaceVariant = tone(0.28f * wash, 0.90f),
            onSurfaceVariant = tone(0.12f * wash, 0.32f),
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = tone(0.32f * wash, 0.965f),
            surfaceContainer = tone(0.30f * wash, 0.95f),
            surfaceContainerHigh = tone(0.28f * wash, 0.93f),
            surfaceContainerHighest = tone(0.26f * wash, 0.91f),
            outline = tone(0.10f * wash, 0.50f),
        )
    }
}

val ACCENTS = listOf(
    0xFF2473D8, 0xFF16877A, 0xFF3F9142, 0xFFE0A21B, 0xFFD9661F, 0xFFD13B3B, 0xFFE0476B, 0xFFA94BC2, 0xFF7C62E0, 0xFF5B6472,
).map { it.toInt() }

val CLOCK_COLORS = listOf(
    0xFFFFFFFF, 0xFF10151C, 0xFF8EC5FF, 0xFF7FE0D0, 0xFFB5E48C, 0xFFFFE08A, 0xFFFFB27A, 0xFFFF8A8A, 0xFFFFA3C4, 0xFFC9B6FF,
).map { it.toInt() }

/** A row of colors to touch, with "automatic" first and one of your own last. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColorChoice(title: String, colors: List<Int>, selected: Int, onPick: (Int) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    val ring = MaterialTheme.colorScheme.onSurface
    val faint = ring.copy(alpha = 0.12f)

    @Composable
    fun Dot(fill: Color, on: Boolean, label: String, onClick: () -> Unit, mark: @Composable () -> Unit = {}) {
        Box(
            Modifier
                .size(46.dp)
                .border(if (on) 2.dp else 1.dp, if (on) ring else faint, CircleShape)
                .padding(5.dp)
                .clip(CircleShape)
                .background(fill)
                .clickable(onClickLabel = label, role = Role.RadioButton, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) { mark() }
    }

    Column(Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
        Text(title, fontSize = 17.sp, modifier = Modifier.padding(bottom = 12.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Dot(MaterialTheme.colorScheme.primaryContainer, selected == AUTO_COLOR, "Automatique", { onPick(AUTO_COLOR) }) {
                Icon(
                    Icons.Filled.AutoAwesome,
                    contentDescription = "Automatique",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(18.dp),
                )
            }
            colors.forEach { argb ->
                val color = Color(argb)
                val on = argb == selected
                Dot(color, on, "Choisir cette couleur", { onPick(argb) }) {
                    if (on) {
                        Icon(
                            Icons.Filled.Check,
                            contentDescription = "Choisie",
                            tint = if (color.luminance() > 0.5f) Color.Black else Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
            val own = selected != AUTO_COLOR && selected !in colors
            Dot(if (own) Color(selected) else faint, own, "Une autre couleur", { picking = true }) {
                Icon(
                    Icons.Filled.Add,
                    contentDescription = "Une autre couleur",
                    tint = if (own && Color(selected).luminance() <= 0.5f) Color.White else ring,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
    if (picking) {
        ColorPickerDialog(
            initial = if (selected == AUTO_COLOR) MaterialTheme.colorScheme.primary.toArgb() else selected,
            onConfirm = { onPick(it or 0xFF000000.toInt()); picking = false },
            onDismiss = { picking = false },
        )
    }
}
