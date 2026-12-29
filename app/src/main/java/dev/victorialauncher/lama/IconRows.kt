// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.lama

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import dev.victorialauncher.data.AppInfo
import dev.victorialauncher.ui.common.AppIcon
import kotlinx.coroutines.delay

/** What a long press offers on a logo of the row under the clock or of the last apps. */
class IconRowActions(
    /** Pinned keys in their order: those are the ones that can be moved. */
    val pinned: List<String>,
    val onPin: (AppInfo, Boolean) -> Unit,
    val onMove: (AppInfo, Int) -> Unit,
    val onBar: (AppInfo) -> Unit,
    val onChangeIcon: (AppInfo) -> Unit,
    val onAppInfo: (AppInfo) -> Unit,
    val editLabel: String,
    val onEdit: () -> Unit,
)

/** [stored] with [key] moved [by] places, held at the ends. */
fun moveKey(stored: String, key: String, by: Int): String {
    val keys = keysOf(stored).toMutableList()
    val at = keys.indexOf(key)
    if (at < 0) return stored
    keys.removeAt(at)
    keys.add((at + by).coerceIn(0, keys.size), key)
    return keys.joinToString("\n")
}

/** Grows in from a little smaller, one after the other by [index], when it first appears. */
fun Modifier.popIn(index: Int): Modifier = composed {
    val shown = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(index.coerceIn(0, 14) * 26L)
        shown.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 420f))
    }
    graphicsLayer {
        val v = shown.value
        alpha = v.coerceIn(0f, 1f)
        val s = 0.72f + 0.28f * v
        scaleX = s
        scaleY = s
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LamaIcon(
    app: AppInfo,
    index: Int,
    sizeDp: Int,
    displayName: (AppInfo) -> String,
    onLaunch: (AppInfo) -> Unit,
    actions: IconRowActions,
    modifier: Modifier = Modifier,
) {
    var menu by remember(app.key) { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.86f else 1f, spring(stiffness = 900f), label = "press")
    Box(
        modifier
            .popIn(index)
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClickLabel = displayName(app),
                onLongClick = { menu = true },
                onClick = { onLaunch(app) },
            )
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        contentAlignment = Alignment.Center,
    ) { AppIcon(app, sizeDp) }
    ActionSheet(
        expanded = menu,
        onDismissRequest = { menu = false },
        title = displayName(app),
        icon = { AppIcon(app, 44) },
    ) {
        val place = actions.pinned.indexOf(app.key)
        if (place > 0) {
            MenuRow(
                text = { Text("Déplacer vers la gauche") },
                leadingIcon = { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null) },
                onClick = { menu = false; actions.onMove(app, -1) },
            )
        }
        if (place >= 0 && place < actions.pinned.lastIndex) {
            MenuRow(
                text = { Text("Déplacer vers la droite") },
                leadingIcon = { Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null) },
                onClick = { menu = false; actions.onMove(app, 1) },
            )
        }
        MenuRow(
            text = { Text(if (place >= 0) "Ne plus l'épingler" else "L'épingler ici") },
            leadingIcon = { Icon(Icons.Filled.PushPin, contentDescription = null) },
            onClick = { menu = false; actions.onPin(app, place < 0) },
        )
        MenuRow(
            text = { Text("Ne plus l'afficher ici") },
            leadingIcon = { Icon(Icons.Filled.VisibilityOff, contentDescription = null) },
            onClick = { menu = false; actions.onBar(app) },
        )
        MenuGap()
        MenuRow(
            text = { Text("Changer l'icône") },
            leadingIcon = { Icon(Icons.Filled.Image, contentDescription = null) },
            onClick = { menu = false; actions.onChangeIcon(app) },
        )
        MenuRow(
            text = { Text("Infos sur l'appli") },
            leadingIcon = { Icon(Icons.Filled.Info, contentDescription = null) },
            onClick = { menu = false; actions.onAppInfo(app) },
        )
        MenuRow(
            text = { Text(actions.editLabel) },
            leadingIcon = { Icon(Icons.Filled.Tune, contentDescription = null) },
            onClick = { menu = false; actions.onEdit() },
        )
    }
}
