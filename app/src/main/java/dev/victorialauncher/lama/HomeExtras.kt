// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.lama

import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material.icons.filled.BugReport
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.victorialauncher.data.AppInfo
import dev.victorialauncher.data.HomeAlignment
import dev.victorialauncher.ui.common.AppIcon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Under the clock: what is coming up, an update when there is one, and the apps usual at this hour. */
@Composable
fun HomeExtras(
    prefs: LamaPrefs,
    usual: List<AppInfo>,
    displayName: (AppInfo) -> String,
    iconSizeDp: Int,
    contentColor: Color,
    alignment: HomeAlignment,
    onLaunch: (AppInfo) -> Unit,
    onOpenSheet: (SheetPage) -> Unit,
    usualActions: IconRowActions,
    myWidgets: List<MyWidget>,
    apps: Map<String, AppInfo>,
    onEditWidget: (String) -> Unit,
    /** Room the letters take on each side, where a card would otherwise run under them. */
    stripStartDp: Int,
    stripEndDp: Int,
    onTasks: (String, List<Task>) -> Unit,
    /** The app just installed and the name of the folder offered for it. */
    newcomer: Pair<AppInfo, String>?,
    onFileNewcomer: () -> Unit,
    onOtherFolder: () -> Unit,
    onLeaveNewcomer: () -> Unit,
) {
    val context = LocalContext.current
    val now = rememberNow()
    val event by produceState<NextEvent?>(null, now, prefs.agendaOn) {
        value = if (prefs.agendaOn) withContext(Dispatchers.IO) { Agenda.next(context, now.time) } else null
    }
    val update by Updater.state.collectAsState()
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 22.dp),
        horizontalAlignment = when (alignment) {
            HomeAlignment.LEFT -> Alignment.Start
            HomeAlignment.CENTER -> Alignment.CenterHorizontally
            HomeAlignment.RIGHT -> Alignment.End
        },
    ) {
        event?.let { next ->
            Row(
                Modifier
                    .clickable(onClickLabel = "Ouvrir dans l'agenda") {
                        runCatching { context.startActivity(Agenda.intent(next).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    }
                    .heightIn(min = 36.dp)
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Event, contentDescription = null, tint = contentColor, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    Agenda.line(context, next, now),
                    color = contentColor, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        (update as? Updater.State.Available)?.let { found ->
            Row(
                Modifier
                    .padding(vertical = 6.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .clickable { onOpenSheet(SheetPage.UPDATES) }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val ink = MaterialTheme.colorScheme.onPrimary
                Icon(Icons.Filled.SystemUpdate, contentDescription = null, tint = ink, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                PlainText { Text("${found.release.name.ifBlank { "Nouvelle version" }} est prête", color = ink, fontSize = 15.sp) }
            }
        }
        var crashed by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { crashed = withContext(Dispatchers.IO) { Report.unseen(context) } }
        Column(Modifier.padding(start = stripStartDp.dp, end = stripEndDp.dp)) {
            if (crashed) {
                HomeNotice(
                    text = "LamaLauncher s'est arrêté tout seul.",
                    action = "Envoyer le rapport",
                    onAction = { crashed = false; Report.send(context) },
                    onDismiss = { crashed = false; Report.markSeen(context) },
                ) { Icon(Icons.Filled.BugReport, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
            } else if (newcomer != null) {
                HomeNotice(
                    text = "Ranger ${displayName(newcomer.first)} dans «\u00A0${newcomer.second}\u00A0»\u00A0?",
                    action = "Ranger",
                    onAction = onFileNewcomer,
                    onDismiss = onLeaveNewcomer,
                    other = "Autre dossier",
                    onOther = onOtherFolder,
                ) { AppIcon(newcomer.first, 38) }
            }
        }
        if (prefs.habitMode == HabitMode.RANGEE && usual.isNotEmpty()) {
            Row(
                Modifier.padding(top = 8.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                usual.forEachIndexed { i, app ->
                    LamaIcon(app, i, iconSizeDp, displayName, onLaunch, usualActions, Modifier.padding(5.dp))
                }
            }
        }
        Column(Modifier.padding(start = stripStartDp.dp, end = stripEndDp.dp)) {
            myWidgets.forEach { widget ->
                MyWidgetCard(
                    widget, apps, contentColor, iconSizeDp, prefs.fahrenheit, { onTasks(widget.id, it) }, onLaunch,
                ) { onEditWidget(widget.id) }
            }
        }
    }
}
