// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.lama

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * What a long press offers, in the settings sheet's own dress: a panel from the bottom, what it
 * is about at the top, and rows grouped into cards. Stands in for a dropdown menu and is called
 * like one, so it closes by itself after [expanded] goes false.
 */
@Composable
fun ActionSheet(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    title: String? = null,
    icon: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    // Every row of every list calls this, so nothing is set up until one is asked for.
    var present by remember { mutableStateOf(false) }
    if (!expanded && !present) return
    OpenSheet(expanded, { present = it }, onDismissRequest, title, icon, content)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OpenSheet(
    expanded: Boolean,
    onPresent: (Boolean) -> Unit,
    onDismissRequest: () -> Unit,
    title: String?,
    icon: (@Composable () -> Unit)?,
    content: @Composable () -> Unit,
) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    LaunchedEffect(expanded) {
        if (expanded) {
            onPresent(true)
        } else {
            state.hide()
            onPresent(false)
        }
    }
    PlainText {
        ModalBottomSheet(
            onDismissRequest = onDismissRequest,
            sheetState = state,
            containerColor = MaterialTheme.colorScheme.surface,
            scrimColor = Color.Black.copy(alpha = 0.3f),
        ) {
            if (title != null) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (icon != null) {
                        icon()
                        Spacer(Modifier.width(16.dp))
                    }
                    Text(title, fontSize = 26.sp, lineHeight = 30.sp, color = MaterialTheme.colorScheme.onSurface, maxLines = 2)
                }
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 20.dp),
            ) { CardGroups(content) }
        }
    }
}

/** Text without the shadow the home screen puts behind its own, which only blurs it on a panel. */
@Composable
internal fun PlainText(content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalTextStyle provides LocalTextStyle.current.copy(shadow = null),
        content = content,
    )
}

/** Where a row stands in its group, worked out by [CardGroups] and read when the row is drawn. */
private class Edges {
    var first by mutableStateOf(false)
    var last by mutableStateOf(false)
}

private val GAP = Any()

/** Stacks [MenuRow]s a hair apart, with a wider space and rounder corners at each [MenuGap]. */
@Composable
private fun CardGroups(content: @Composable () -> Unit) {
    Layout(content) { measurables, constraints ->
        val loose = Constraints(minWidth = constraints.maxWidth, maxWidth = constraints.maxWidth)
        val ids = measurables.map { it.layoutId }
        val placeables = measurables.map { it.measure(loose) }
        val hair = 3.dp.roundToPx()
        val wide = 14.dp.roundToPx()
        var y = 0
        var previousRow = false
        var gapBefore = false
        val tops = IntArray(placeables.size)
        placeables.forEachIndexed { i, p ->
            if (ids[i] === GAP) {
                gapBefore = previousRow
                return@forEachIndexed
            }
            val first = !previousRow || gapBefore
            if (previousRow) y += if (gapBefore) wide else hair
            val next = (i + 1..ids.lastIndex).firstOrNull()
            (ids[i] as? Edges)?.let {
                it.first = first
                it.last = next == null || ids[next] === GAP
            }
            tops[i] = y
            y += p.height
            previousRow = true
            gapBefore = false
        }
        layout(constraints.maxWidth, y) {
            placeables.forEachIndexed { i, p -> if (ids[i] !== GAP) p.place(0, tops[i]) }
        }
    }
}

@Composable
fun MenuGap() {
    Spacer(Modifier.layoutId(GAP))
}

@Composable
fun MenuRow(
    text: @Composable () -> Unit,
    onClick: () -> Unit,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    val edges = remember { Edges() }
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier
            .layoutId(edges)
            .fillMaxWidth()
            .graphicsLayer {
                val top = if (edges.first) 24.dp else 7.dp
                val bottom = if (edges.last) 24.dp else 7.dp
                shape = RoundedCornerShape(top, top, bottom, bottom)
                clip = true
            }
            .background(scheme.surfaceVariant.copy(alpha = 0.5f))
            .clickable(onClick = onClick)
            .heightIn(min = 58.dp)
            .padding(start = 18.dp, end = if (trailingIcon == null) 18.dp else 6.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            CompositionLocalProvider(LocalContentColor provides scheme.primary) {
                Box(Modifier.size(26.dp), contentAlignment = Alignment.Center) { leadingIcon() }
            }
            Spacer(Modifier.width(18.dp))
        }
        Box(Modifier.weight(1f)) {
            CompositionLocalProvider(
                LocalContentColor provides scheme.onSurface,
                LocalTextStyle provides LocalTextStyle.current.copy(fontSize = 17.sp, lineHeight = 22.sp),
            ) { text() }
        }
        if (trailingIcon != null) trailingIcon()
    }
}
