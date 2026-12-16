// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.lama

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * What a push past the end of the favorites is about to do, rising with the finger. It fills in
 * once letting go would open it, so the gesture can be read, and taken back, before it acts.
 */
@Composable
fun SearchPullHint(pulled: () -> Float, ready: Boolean, label: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val fill by animateColorAsState(if (ready) scheme.primary else scheme.surface, label = "pullFill")
    val ink by animateColorAsState(if (ready) scheme.onPrimary else scheme.onSurface, label = "pullInk")
    Row(
        modifier = modifier
            .navigationBarsPadding()
            .padding(bottom = 12.dp)
            .graphicsLayer {
                val p = pulled()
                alpha = ((p - 0.12f) / 0.35f).coerceIn(0f, 1f)
                translationY = (1f - p.coerceAtMost(1f)) * 56.dp.toPx() - (p - 1f).coerceAtLeast(0f) * 40.dp.toPx()
                val scale = 0.85f + 0.15f * p.coerceAtMost(1f)
                scaleX = scale
                scaleY = scale
            }
            .background(fill, CircleShape)
            .padding(horizontal = 20.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Search, contentDescription = null, tint = ink, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(if (ready) "Relâche pour ouvrir" else "Tire pour ouvrir $label", color = ink, fontSize = 15.sp, style = LocalTextStyle.current.copy(shadow = null))
    }
}
