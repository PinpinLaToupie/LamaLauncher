// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.lama

import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOff
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.victorialauncher.data.AppInfo
import dev.victorialauncher.data.Folder
import dev.victorialauncher.ui.common.AppIcon
import dev.victorialauncher.ui.home.FolderIcon

/** How many folders stand side by side in the list. */
const val FOLDER_COLUMNS = 4

/** How much larger an icon over its name is drawn than one beside it. */
const val FOLDER_TILE_EXTRA_DP = 6

/** An icon over its name, as folders and the apps in them are shown. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Tile(
    /** Written under the icon, or null for the icon alone. */
    name: String?,
    color: Color,
    lines: Int,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    /** What a screen reader says of an icon standing alone. */
    label: String? = name,
    icon: @Composable () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Column(
        modifier = modifier
            .background(
                if (pressed || highlighted) color.copy(alpha = 0.15f) else Color.Transparent,
                RoundedCornerShape(20.dp),
            )
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClickLabel = label.takeIf { name == null },
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(horizontal = 2.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        icon()
        if (name == null) return@Column
        Spacer(Modifier.height(6.dp))
        Text(
            name,
            color = color,
            fontSize = 13.sp,
            lineHeight = 16.sp,
            maxLines = lines,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

/** One line of the folder grid. [hoveredId] is read here so a moving finger redraws only tiles. */
@Composable
fun FolderGridRow(
    folders: List<Pair<Folder, List<AppInfo>>>,
    contentColor: Color,
    iconSizeDp: Int,
    hoveredId: () -> String?,
    onOpen: (Folder) -> Unit,
    onEdit: (Folder) -> Unit,
    onManage: (Folder) -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
        folders.forEach { (folder, members) ->
            var menu by remember(folder.id) { mutableStateOf(false) }
            Box(Modifier.weight(1f)) {
                Tile(
                    name = folder.name,
                    color = contentColor,
                    lines = 1,
                    highlighted = hoveredId() == folder.id,
                    onClick = { onOpen(folder) },
                    onLongClick = { menu = true },
                    modifier = Modifier.fillMaxWidth(),
                ) { FolderIcon(members, iconSizeDp + FOLDER_TILE_EXTRA_DP, contentColor, folder.icon) }
                ActionSheet(
                    expanded = menu,
                    onDismissRequest = { menu = false },
                    title = folder.name,
                    icon = { FolderIcon(members, 44, MaterialTheme.colorScheme.onSurface, folder.icon) },
                ) {
                    MenuRow(
                        text = { Text("Modifier l'icône et le nom") },
                        leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                        onClick = { menu = false; onEdit(folder) },
                    )
                    MenuRow(
                        text = { Text("Choisir les applis") },
                        leadingIcon = { Icon(Icons.Filled.Tune, contentDescription = null) },
                        onClick = { menu = false; onManage(folder) },
                    )
                }
            }
        }
        repeat(FOLDER_COLUMNS - folders.size) { Spacer(Modifier.weight(1f)) }
    }
}

/** An open folder: a panel over the list, dragged down to close. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderPanel(
    folder: Folder,
    members: List<AppInfo>,
    displayName: (AppInfo) -> String,
    iconSizeDp: Int,
    onLaunch: (AppInfo) -> Unit,
    onManage: () -> Unit,
    onAppInfo: (AppInfo) -> Unit,
    onRemove: (AppInfo) -> Unit,
    onDismiss: () -> Unit,
) = PlainText {
    val ink = MaterialTheme.colorScheme.onSurface
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        scrimColor = Color.Black.copy(alpha = 0.35f),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(folder.name, color = ink, fontSize = 26.sp, modifier = Modifier.weight(1f))
            IconButton(onClick = onManage) {
                Icon(Icons.Filled.Tune, contentDescription = "Choisir les applis", tint = ink)
            }
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(FOLDER_COLUMNS),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 16.dp),
        ) {
            itemsIndexed(members, key = { _, it -> it.key }) { index, app ->
                var menu by remember { mutableStateOf(false) }
                Box(Modifier.popIn(index)) {
                    Tile(
                        name = displayName(app),
                        color = ink,
                        lines = 2,
                        onClick = { onLaunch(app) },
                        onLongClick = { menu = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) { AppIcon(app, iconSizeDp + FOLDER_TILE_EXTRA_DP) }
                    ActionSheet(
                        expanded = menu,
                        onDismissRequest = { menu = false },
                        title = displayName(app),
                        icon = { AppIcon(app, 44) },
                    ) {
                        MenuRow(
                            text = { Text("Infos sur l'appli") },
                            leadingIcon = { Icon(Icons.Filled.Info, contentDescription = null) },
                            onClick = { menu = false; onAppInfo(app) },
                        )
                        MenuRow(
                            text = { Text("Retirer du dossier") },
                            leadingIcon = { Icon(Icons.Filled.FolderOff, contentDescription = null) },
                            onClick = { menu = false; onRemove(app) },
                        )
                    }
                }
            }
        }
    }
}
