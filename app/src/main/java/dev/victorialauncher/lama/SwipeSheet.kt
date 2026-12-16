// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.lama

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.victorialauncher.VictoriaApp
import dev.victorialauncher.data.AppInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Picks what sliding [app] to the right does: something the app offers itself, or another app. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwipeSheet(
    app: AppInfo,
    current: SwipeTarget?,
    apps: Map<String, AppInfo>,
    displayName: (AppInfo) -> String,
    onPick: (SwipeTarget?) -> Unit,
    onDismiss: () -> Unit,
) = PlainText {
    val context = LocalContext.current
    var others by remember { mutableStateOf(false) }
    val offered by produceState(emptyList<SwipeTarget>(), app.key) {
        value = withContext(Dispatchers.IO) {
            (context.applicationContext as VictoriaApp).appRepository.appShortcuts(app).mapNotNull { shortcut ->
                val label = (shortcut.shortLabel ?: shortcut.longLabel)?.toString()?.trim().orEmpty()
                if (label.isEmpty()) null else SwipeTarget(label, shortcut = shortcut.id)
            }
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Text(
            if (others) "Ouvrir quelle appli ?" else "Glisser ${displayName(app)} à droite",
            fontSize = 24.sp, lineHeight = 29.sp,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 14.dp),
        )
        if (others) {
            AppPage(apps, displayName, current?.app) { onPick(SwipeTarget(displayName(it), app = it.key)) }
        } else {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 20.dp)) {
                val rows = buildList<@Composable () -> Unit> {
                    offered.forEach { target ->
                        add {
                            LinkRow(Icons.Filled.Bolt, target.label, "Choisi".takeIf { current?.shortcut == target.shortcut }) { onPick(target) }
                        }
                    }
                    add { LinkRow(Icons.Filled.Apps, "Ouvrir une autre appli", current?.label?.takeIf { current.app.isNotEmpty() }) { others = true } }
                    if (current != null) add { LinkRow(Icons.Filled.Block, "Aucun geste") { onPick(null) } }
                }
                rows.forEachIndexed { i, row -> GroupItem(i, rows.size, row) }
                if (offered.isEmpty()) {
                    Text(
                        "Cette appli ne propose pas d'action directe.",
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                        modifier = Modifier.padding(start = 8.dp, top = 12.dp),
                    )
                }
            }
        }
    }
}
