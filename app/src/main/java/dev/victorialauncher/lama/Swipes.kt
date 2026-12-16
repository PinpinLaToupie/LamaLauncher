// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.lama

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.json.JSONObject

/** What sliding a favorite to the right opens: one of the app's own shortcuts, or another app. */
data class SwipeTarget(val label: String, val shortcut: String = "", val app: String = "")

fun swipesFromJson(raw: String): Map<String, SwipeTarget> = runCatching {
    val json = JSONObject(raw.ifBlank { "{}" })
    json.keys().asSequence().associateWith { key ->
        val o = json.getJSONObject(key)
        SwipeTarget(o.optString("label"), o.optString("shortcut"), o.optString("app"))
    }
}.getOrDefault(emptyMap())

fun swipesToJson(swipes: Map<String, SwipeTarget>): String = JSONObject().apply {
    swipes.forEach { (key, t) ->
        put(key, JSONObject().put("label", t.label).put("shortcut", t.shortcut).put("app", t.app))
    }
}.toString()

/** The row follows the finger a little way and comes back; far enough, [onSwipe] on letting go. */
@Composable
fun Modifier.swipeToOpen(enabled: Boolean, onSwipe: () -> Unit): Modifier {
    if (!enabled) return this
    val offset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val latest by rememberUpdatedState(onSwipe)
    return pointerInput(Unit) {
        val commit = 64.dp.toPx()
        var pulled = 0f
        var ready = false
        fun home() = scope.launch {
            offset.animateTo(0f, spring(Spring.DampingRatioLowBouncy, Spring.StiffnessMedium))
        }
        detectHorizontalDragGestures(
            onDragStart = { pulled = 0f; ready = false },
            onDragEnd = { home(); if (ready) latest() },
            onDragCancel = { home() },
        ) { change, amount ->
            pulled = (pulled + amount).coerceAtLeast(0f)
            if (pulled > 0f) change.consume()
            if ((pulled > commit) != ready) {
                ready = !ready
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            scope.launch { offset.snapTo(if (pulled < commit) pulled else commit + (pulled - commit) * 0.3f) }
        }
    }.graphicsLayer { translationX = offset.value }
}
