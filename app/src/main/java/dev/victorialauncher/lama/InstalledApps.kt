// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.lama

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.victorialauncher.data.AppInfo
import dev.victorialauncher.data.EntryKind
import dev.victorialauncher.ui.common.AppIcon

private const val COLUMNS = 5

/** What the row of new apps under the folders shows. */
data class InstalledRow(val count: Int, val barred: Set<String>)

/**
 * The apps installed last, newest first. An update does not bring one back up, and an app with
 * several icons of its own counts once.
 */
fun lastInstalled(apps: List<AppInfo>, row: InstalledRow): List<AppInfo> =
    apps.filter { it.kind == EntryKind.APP && it.installedAt > 0L && !it.privateProfile && it.key !in row.barred }
        .sortedByDescending { it.installedAt }
        .distinctBy { it.key.substringBefore('/') }
        .take(row.count)

/** The apps installed last, five to a line, each one ready to be put away in a folder. */
@Composable
fun InstalledAppsGrid(
    apps: List<AppInfo>,
    displayName: (AppInfo) -> String,
    names: Boolean,
    contentColor: Color,
    iconSizeDp: Int,
    favoriteKeys: Set<String>,
    /** False when the favorites are computed, so adding one would change nothing. */
    favoritesEditable: Boolean,
    onLaunch: (AppInfo) -> Unit,
    onSetFavorite: (AppInfo, Boolean) -> Unit,
    onMoveToFolder: (AppInfo) -> Unit,
    onAppInfo: (AppInfo) -> Unit,
    onBar: (AppInfo) -> Unit,
    onEdit: () -> Unit,
) {
    val context = LocalContext.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
        apps.chunked(COLUMNS).forEach { line ->
            Row(Modifier.fillMaxWidth()) {
                line.forEach { app ->
                    var menu by remember(app.key) { mutableStateOf(false) }
                    Box(Modifier.weight(1f)) {
                        Tile(
                            name = displayName(app).takeIf { names },
                            label = displayName(app),
                            color = contentColor,
                            lines = 1,
                            onClick = { onLaunch(app) },
                            onLongClick = { menu = true },
                            modifier = Modifier.fillMaxWidth(),
                        ) { AppIcon(app, iconSizeDp) }
                        ActionSheet(
                            expanded = menu,
                            onDismissRequest = { menu = false },
                            title = displayName(app),
                            icon = { AppIcon(app, 44) },
                        ) {
                            MenuRow(
                                text = { Text("Ranger dans un dossier") },
                                leadingIcon = { Icon(Icons.Filled.Folder, contentDescription = null) },
                                onClick = { menu = false; onMoveToFolder(app) },
                            )
                            if (favoritesEditable) {
                                val kept = app.key in favoriteKeys
                                MenuRow(
                                    text = { Text(if (kept) "Retirer des favoris" else "Ajouter aux favoris") },
                                    leadingIcon = {
                                        Icon(if (kept) Icons.Filled.Star else Icons.Filled.StarBorder, contentDescription = null)
                                    },
                                    onClick = { menu = false; onSetFavorite(app, !kept) },
                                )
                            }
                            MenuRow(
                                text = { Text("Ne plus l'afficher ici") },
                                leadingIcon = { Icon(Icons.Filled.VisibilityOff, contentDescription = null) },
                                onClick = { menu = false; onBar(app) },
                            )
                            MenuGap()
                            MenuRow(
                                text = { Text("Infos sur l'appli") },
                                leadingIcon = { Icon(Icons.Filled.Info, contentDescription = null) },
                                onClick = { menu = false; onAppInfo(app) },
                            )
                            // Another profile's copy is not this one's to remove; its info page is.
                            if (app.userSerial == 0L) {
                                MenuRow(
                                    text = { Text("Désinstaller") },
                                    leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null) },
                                    onClick = {
                                        menu = false
                                        runCatching {
                                            context.startActivity(
                                                Intent(Intent.ACTION_DELETE, Uri.fromParts("package", app.componentName.packageName, null))
                                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                            )
                                        }
                                    },
                                )
                            }
                            MenuRow(
                                text = { Text("Modifier cette rangée") },
                                leadingIcon = { Icon(Icons.Filled.Tune, contentDescription = null) },
                                onClick = { menu = false; onEdit() },
                            )
                        }
                    }
                }
                repeat(COLUMNS - line.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
