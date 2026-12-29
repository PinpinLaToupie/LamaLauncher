// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.lama

import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import dev.victorialauncher.data.AppInfo
import dev.victorialauncher.ui.common.AppIcon

private const val COLUMNS = 5
const val RECENT_APPS = 2 * COLUMNS

/** How many are kept: some of them may be hidden or gone by the time they are shown. */
const val RECENT_APPS_KEPT = 24

/** [opened] newest first with [key] brought to the front, as launching it does. */
fun withRecent(opened: List<String>, key: String): List<String> =
    (listOf(key) + (opened - key)).take(RECENT_APPS_KEPT)

/**
 * What to show: the last apps opened, and while there are not enough of those yet, the ones
 * opened most, so the rows are full from the first day. [pinned] come before all of them.
 */
fun recentApps(
    opened: List<String>,
    counts: Map<String, Int>,
    hidden: Set<String>,
    apps: Map<String, AppInfo>,
    pinned: List<String> = emptyList(),
    count: Int = RECENT_APPS,
): List<AppInfo> =
    (pinned + opened + counts.entries.sortedByDescending { it.value }.map { it.key })
        .distinct()
        .filter { it !in hidden }
        .mapNotNull { apps[it] }
        .filter { !it.privateProfile }
        .take(count)

/** The keys stored one to a line. */
fun keysOf(stored: String): List<String> = stored.split('\n').filter { it.isNotEmpty() }

/** [stored] with [key] put last, or taken out. */
fun withKey(stored: String, key: String, on: Boolean): String =
    (keysOf(stored) - key + listOfNotNull(key.takeIf { on })).joinToString("\n")

/** The last apps opened, logos alone, in centered rows of five. */
@Composable
fun RecentAppsGrid(
    apps: List<AppInfo>,
    displayName: (AppInfo) -> String,
    iconSizeDp: Int,
    onLaunch: (AppInfo) -> Unit,
    actions: IconRowActions,
    /** Room left on both sides, so the rows stay centered under the search button. */
    sideDp: Int,
    modifier: Modifier = Modifier,
) {
    if (apps.isEmpty()) return
    BoxWithConstraints(modifier.fillMaxWidth().padding(start = sideDp.dp, end = sideDp.dp, top = 22.dp)) {
        val cell = maxWidth / COLUMNS
        Column {
            apps.chunked(COLUMNS).forEachIndexed { r, line ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    line.forEachIndexed { c, app ->
                        LamaIcon(
                            app, r * COLUMNS + c, iconSizeDp, displayName, onLaunch, actions,
                            Modifier.width(cell).padding(vertical = 11.dp),
                        )
                    }
                }
            }
        }
    }
}
