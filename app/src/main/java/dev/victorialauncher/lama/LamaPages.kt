// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.lama

import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.WbSunny
import androidx.activity.result.PickVisualMediaRequest
import android.widget.Toast
import androidx.compose.material.icons.filled.NewReleases
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.Lifecycle
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.runtime.DisposableEffect
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Circle
import dev.victorialauncher.ui.common.AppIcon
import dev.victorialauncher.data.AppInfo
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Close
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.ImportExport
import androidx.compose.material.icons.filled.MarkChatUnread
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import dev.victorialauncher.BuildConfig
import dev.victorialauncher.media.isListenerEnabled
import dev.victorialauncher.ui.theme.toFontFamily
import kotlinx.coroutines.launch

/** A switch that only counts as on once Android has agreed, and asks it when turned on. */
@Composable
internal fun AllowedSwitch(
    icon: ImageVector,
    title: String,
    detail: String,
    on: Boolean,
    permission: String,
    onChange: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    var refused by remember { mutableStateOf(false) }
    val allowed = remember(tick) {
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        tick++
        refused = !granted
        if (granted) onChange(true)
    }
    SwitchRow(
        icon, title,
        if (refused) "Autorisation refusée. Elle se redonne dans les infos de l'appli." else detail,
        on && allowed,
    ) { want -> if (want && !allowed) ask.launch(permission) else onChange(want) }
}

/** Messages under the favorites, where the edition installed is one that can read them. */
@Composable
internal fun PreviewsRow(on: Boolean, onChange: (Boolean) -> Unit) {
    val context = LocalContext.current
    val full = BuildConfig.FLAVOR == "complet"
    val allowed = full && isListenerEnabled(context)
    SwitchRow(
        Icons.Filled.MarkChatUnread, "Messages sous les favoris",
        if (full) "Les lire et y répondre depuis l'accueil" else "Seulement dans la version complète",
        on && allowed,
    ) { want ->
        if (!full) return@SwitchRow
        onChange(want)
        if (want && !allowed) {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        }
    }
}

@Composable
internal fun ThemesPage(
    prefs: LamaPrefs,
    current: LamaTheme,
    onSet: (LamaPrefs) -> Unit,
    onApply: (LamaTheme) -> Unit,
) = Page {
    val own = remember(prefs.themes) { themesFromJson(prefs.themes) }
    val known = (own + BUILT_IN_THEMES).any { it.looksLike(current) }
    if (!known) {
        Group({
            LinkRow(Icons.Filled.Add, "Enregistrer mon style actuel", "Fait tout seul quand tu essaies un thème") {
                onSet(prefs.copy(themes = keepOwn(prefs.themes, current)))
            }
        })
    }
    (own + BUILT_IN_THEMES).chunked(2).forEach { pair ->
        Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            pair.forEach { theme ->
                ThemeCard(
                    theme, theme.looksLike(current), Modifier.weight(1f),
                    onDelete = if (theme !in own) null else ({ onSet(prefs.copy(themes = themesToJson(own - theme))) }),
                ) { onApply(theme) }
            }
            if (pair.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun ThemeCard(
    theme: LamaTheme,
    chosen: Boolean,
    modifier: Modifier,
    onDelete: (() -> Unit)?,
    onClick: () -> Unit,
) {
    val accent = if (theme.accent == AUTO_COLOR) MaterialTheme.colorScheme.primary else Color(theme.accent)
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier
            .clip(shape)
            .background(Brush.verticalGradient(listOf(lerp(accent, Color.Black, 0.30f), lerp(accent, Color.Black, 0.72f))))
            .then(if (chosen) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, shape) else Modifier)
            .clickable(onClickLabel = "Appliquer ${theme.name}", onClick = onClick)
            .padding(14.dp),
    ) {
        Box(Modifier.height(84.dp), contentAlignment = Alignment.CenterStart) {
            ClockFace(
                theme.layout, theme.font, theme.tint, rememberNow(), true, Color.White,
                baseSizeSp = if (theme.layout == ClockLayout.EMPILEE || theme.layout == ClockLayout.JOUR_COUPE) 34f else 38f,
                main = theme.clockMain,
                accent = if (theme.clockAccent == AUTO_COLOR) 0xFFFFFFFF.toInt() else theme.clockAccent,
            )
        }
        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                theme.name, color = Color.White, fontSize = 16.sp, fontFamily = theme.text.toFontFamily(),
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
            )
            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = "Supprimer ${theme.name}", tint = Color.White)
                }
            }
        }
    }
}

@Composable
internal fun UpdatesPage(prefs: LamaPrefs, onSet: (LamaPrefs) -> Unit) = Page {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by Updater.state.collectAsState()
    var waiting by remember { mutableStateOf<Release?>(null) }

    fun install(release: Release) {
        // Outlives the sheet: Android's own question closes it, and the download must not stop there.
        Updater.start(context.applicationContext, release)
    }
    val allow = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        val release = waiting
        waiting = null
        if (release != null && Updater.mayInstall(context)) install(release)
    }
    fun want(release: Release) {
        if (Updater.mayInstall(context)) {
            install(release)
        } else {
            waiting = release
            allow.launch(Updater.permissionIntent(context))
        }
    }

    Surface(
        shape = RoundedCornerShape(24.dp), color = cardColor(),
        modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
    ) {
        Column(Modifier.padding(18.dp)) {
            val release = when (val s = state) {
                is Updater.State.Available -> s.release
                is Updater.State.Downloading -> s.release
                is Updater.State.Installing -> s.release
                is Updater.State.Failed -> s.release
                else -> null
            }
            Text(
                when (val s = state) {
                    is Updater.State.Available -> "${s.release.name} est prête"
                    is Updater.State.Downloading -> "Téléchargement, ${s.percent} %"
                    is Updater.State.Installing -> "Installation"
                    is Updater.State.Failed -> s.message
                    Updater.State.Checking -> "Vérification"
                    Updater.State.UpToDate -> "Tu as la dernière version"
                    Updater.State.Idle -> "Version ${BuildConfig.VERSION_NAME}"
                },
                fontSize = 19.sp, lineHeight = 25.sp,
            )
            (state as? Updater.State.Downloading)?.let {
                LinearProgressIndicator(progress = { it.percent / 100f }, modifier = Modifier.fillMaxWidth().padding(top = 14.dp))
            }
            release?.notes?.trim()?.takeIf { it.isNotEmpty() }?.let {
                Text(it, color = quietColor(), fontSize = 15.sp, lineHeight = 21.sp, modifier = Modifier.padding(top = 10.dp))
            }
        }
    }
    val ready = (state as? Updater.State.Available)?.release ?: (state as? Updater.State.Failed)?.release
    Group(
        {
            if (ready != null) {
                LinkRow(Icons.Filled.Download, "Installer la mise à jour", "Tes réglages sont gardés") { want(ready) }
            } else {
                LinkRow(Icons.Filled.Refresh, "Vérifier maintenant", "Version installée : ${BuildConfig.VERSION_NAME}") {
                    scope.launch { Updater.check(context.applicationContext, force = true) }
                }
            }
        },
        *(if (state !is Updater.State.Failed || ready == null) emptyArray() else arrayOf<@Composable () -> Unit>({
            LinkRow(Icons.Filled.Download, "Télécharger avec le navigateur", "Puis ouvre le fichier : Android l'installe par-dessus") {
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ready.apk)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
        })),
        {
            SwitchRow(Icons.Filled.Autorenew, "Vérifier toute seule", "Plusieurs fois par jour, sur GitHub", prefs.updatesOn) {
                onSet(prefs.copy(updatesOn = it))
            }
        },
    )
}

@Composable
internal fun BackupPage(onBackupNow: suspend () -> Boolean, onManual: () -> Unit) = Page {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tick by remember { mutableIntStateOf(0) }
    var message by remember { mutableStateOf<String?>(null) }
    val folder = remember(tick) { AutoBackup.folder(context) }

    fun now() {
        scope.launch {
            message = if (onBackupNow()) "Sauvegarde faite et relue." else "La sauvegarde n'a pas pu être écrite. Choisis un autre dossier."
            tick++
        }
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        if (uri != null) {
            AutoBackup.choose(context, uri)
            tick++
            now()
        }
    }
    val last = remember(tick) { AutoBackup.lastAt(context) }
    Group(
        {
            SwitchRow(
                Icons.Filled.Autorenew, "Sauvegarde automatique",
                if (folder == null) "Choisis un dossier, par exemple Documents" else "Chaque semaine, les 5 dernières sont gardées",
                folder != null,
            ) { on ->
                if (on) {
                    pick.launch(null)
                } else {
                    AutoBackup.stop(context)
                    tick++
                }
            }
        },
        *(if (folder == null) emptyArray() else arrayOf<@Composable () -> Unit>(
            {
                LinkRow(
                    Icons.Filled.Save, "Sauvegarder maintenant",
                    if (last == 0L) null else "Dernière : " + DateUtils.getRelativeTimeSpanString(last).toString(),
                ) { now() }
            },
            { LinkRow(Icons.Filled.Folder, "Changer de dossier") { pick.launch(folder) } },
        )),
        { LinkRow(Icons.Filled.ImportExport, "Exporter ou importer à la main", onClick = onManual) },
    )
    message?.let { Text(it, color = quietColor(), modifier = Modifier.padding(start = 8.dp)) }
}

/** How many logos under the search button, how big, and which apps are always or never among them. */
@Composable
internal fun RecentPage(
    prefs: LamaPrefs,
    onSet: (LamaPrefs) -> Unit,
    apps: Map<String, AppInfo>,
    displayName: (AppInfo) -> String,
    onOpen: (SheetPage) -> Unit,
) = Page {
    Group(
        {
            SwitchRow(Icons.Filled.History, "Afficher les dernières applis", "Sous le bouton Rechercher", prefs.recentOn) {
                onSet(prefs.copy(recentOn = it))
            }
        },
        { Chips("Nombre", listOf(5, 10, 15), { "$it applis" }, prefs.recentCount) { onSet(prefs.copy(recentCount = it)) } },
        {
            Chips(
                "Taille des logos", listOf(85, 100, 115),
                { if (it < 100) "Petits" else if (it > 100) "Grands" else "Comme les favoris" }, prefs.recentSizePercent,
            ) { onSet(prefs.copy(recentSizePercent = it)) }
        },
    )
    SectionTitle("Toujours affichées")
    KeyList(
        keysOf(prefs.recentPinned), apps, displayName, "Les autres places suivent ce que tu ouvres", { onOpen(SheetPage.RECENT_PIN) },
        { key, by -> onSet(prefs.copy(recentPinned = moveKey(prefs.recentPinned, key, by))) },
    ) {
        onSet(prefs.copy(recentPinned = withKey(prefs.recentPinned, it, false)))
    }
    SectionTitle("Jamais affichées")
    KeyList(keysOf(prefs.recentBarred), apps, displayName, "Par exemple ta banque", { onOpen(SheetPage.RECENT_BAR) }) {
        onSet(prefs.copy(recentBarred = withKey(prefs.recentBarred, it, false)))
    }
}

@Composable
private fun KeyList(
    keys: List<String>,
    apps: Map<String, AppInfo>,
    displayName: (AppInfo) -> String,
    hint: String,
    onAdd: () -> Unit,
    onMove: ((String, Int) -> Unit)? = null,
    onRemove: (String) -> Unit,
) {
    val rows = keys.mapNotNull { apps[it] }.map<AppInfo, @Composable () -> Unit> { app ->
        {
            Row(
                Modifier.fillMaxWidth().padding(start = 18.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppIcon(app, 36)
                Text(displayName(app), fontSize = 17.sp, modifier = Modifier.weight(1f).padding(start = 16.dp))
                if (onMove != null) {
                    IconButton(onClick = { onMove(app.key, -1) }, enabled = keys.firstOrNull() != app.key) {
                        Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Monter ${displayName(app)}", tint = quietColor())
                    }
                    IconButton(onClick = { onMove(app.key, 1) }, enabled = keys.lastOrNull() != app.key) {
                        Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Descendre ${displayName(app)}", tint = quietColor())
                    }
                }
                IconButton(onClick = { onRemove(app.key) }) {
                    Icon(Icons.Filled.Close, contentDescription = "Retirer ${displayName(app)}", tint = quietColor())
                }
            }
        }
    }
    Group(*(rows + listOf<@Composable () -> Unit>({ LinkRow(Icons.Filled.Add, "Ajouter une appli", hint, onAdd) })).toTypedArray())
}

/** The row under the clock: what decides it, how many, and the apps always or never in it. */
@Composable
internal fun UsualPage(
    prefs: LamaPrefs,
    onSet: (LamaPrefs) -> Unit,
    apps: Map<String, AppInfo>,
    displayName: (AppInfo) -> String,
    onOpen: (SheetPage) -> Unit,
) = Page {
    Group(
        { Chips("Applis selon le moment", HabitMode.entries, { it.label }, prefs.habitMode) { onSet(prefs.copy(habitMode = it)) } },
        { Chips("Nombre", listOf(3, 4, 5), { "$it applis" }, prefs.usualCount) { onSet(prefs.copy(usualCount = it)) } },
    )
    SectionTitle("Toujours affichées, dans cet ordre")
    KeyList(
        keysOf(prefs.usualPinned), apps, displayName, "Les autres places suivent tes habitudes", { onOpen(SheetPage.USUAL_PIN) },
        { key, by -> onSet(prefs.copy(usualPinned = moveKey(prefs.usualPinned, key, by))) },
    ) { onSet(prefs.copy(usualPinned = withKey(prefs.usualPinned, it, false))) }
    SectionTitle("Jamais affichées")
    KeyList(keysOf(prefs.usualBarred), apps, displayName, "Par exemple ta banque", { onOpen(SheetPage.USUAL_BAR) }) {
        onSet(prefs.copy(usualBarred = withKey(prefs.usualBarred, it, false)))
    }
    Text(
        "Astuce : un appui long sur un logo de la rangée permet aussi de l'épingler, de le déplacer ou de changer son icône.",
        color = quietColor(), fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.padding(horizontal = 8.dp),
    )
}

/** Re-read when the screen comes back, as after granting an access in Android's settings. */
@Composable
private fun resumeTick(): Int {
    val owner = LocalLifecycleOwner.current
    var tick by remember { mutableIntStateOf(0) }
    DisposableEffect(owner) {
        val watch = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) tick++ }
        owner.lifecycle.addObserver(watch)
        onDispose { owner.lifecycle.removeObserver(watch) }
    }
    return tick
}

private const val RESTRICTED = "Grisé ? Infos de l'appli LamaLauncher, menu ⋮, Autoriser les paramètres restreints"

@Composable
internal fun BadgesRow(on: Boolean, onChange: (Boolean) -> Unit) {
    val context = LocalContext.current
    val tick = resumeTick()
    val full = BuildConfig.FLAVOR == "complet"
    val allowed = remember(tick) { full && isListenerEnabled(context) }
    SwitchRow(
        Icons.Filled.Circle, "Pastilles de notifications",
        when {
            !full -> "Seulement dans la version complète"
            on && !allowed -> "Autorise l'accès aux notifications. $RESTRICTED"
            else -> "Le nombre de notifications sur chaque logo"
        },
        on && allowed,
    ) { want ->
        if (!full) return@SwitchRow
        onChange(want)
        if (want && !allowed) {
            runCatching { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }
}

fun accessibilityOn(context: android.content.Context): Boolean =
    Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
        ?.contains(context.packageName) == true

@Composable
internal fun LockRow(on: Boolean, onChange: (Boolean) -> Unit) {
    val context = LocalContext.current
    val tick = resumeTick()
    val full = BuildConfig.FLAVOR == "complet"
    val allowed = remember(tick) { full && accessibilityOn(context) }
    SwitchRow(
        Icons.Filled.Lock, "Toucher deux fois pour verrouiller",
        when {
            !full -> "Seulement dans la version complète"
            on && !allowed -> "Active LamaLauncher dans Accessibilité. $RESTRICTED"
            else -> "Sur le fond d'écran de l'accueil"
        },
        on && allowed,
    ) { want ->
        if (!full) return@SwitchRow
        onChange(want)
        if (want && !allowed) {
            runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }
}

@Composable
internal fun MusicPage(prefs: LamaPrefs, onSet: (LamaPrefs) -> Unit, on: Boolean, onShow: (Boolean) -> Unit) = Page {
    val context = LocalContext.current
    val full = BuildConfig.FLAVOR == "complet"
    Group(
        {
            SwitchRow(
                Icons.Filled.MusicNote, "Afficher le lecteur",
                if (full) "Sur l'accueil, quand de la musique joue" else "Seulement dans la version complète",
                on && full,
            ) { want ->
                if (!full) return@SwitchRow
                onShow(want)
                if (want && !isListenerEnabled(context)) {
                    runCatching { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }
            }
        },
        { Chips("Style", listOf(true, false), { if (it) "Complet" else "Compact" }, prefs.musicFull) { onSet(prefs.copy(musicFull = it)) } },
    )
    Text(
        "Complet : pochette, barre de progression à faire glisser, temps écoulé. Glisse le lecteur compact vers la droite pour arrêter la musique.",
        color = quietColor(), fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.padding(horizontal = 8.dp),
    )
}

@Composable
internal fun MyWidgetsPage(prefs: LamaPrefs, onSet: (LamaPrefs) -> Unit, onOpen: (String) -> Unit) = Page {
    val all = myWidgetsFromJson(prefs.myWidgets)
    val rows = all.mapIndexed<MyWidget, @Composable () -> Unit> { i, w ->
        {
            val parts = listOfNotNull(
                "heure".takeIf { w.clock }, "météo".takeIf { w.forecast }, "photo".takeIf { w.photoAt != 0L }, "tâches".takeIf { w.tasks.isNotEmpty() }, "batterie".takeIf { w.battery }, "compte à rebours".takeIf { w.untilAt != 0L },
                "note".takeIf { w.note.isNotBlank() }, "${w.apps.size} applis".takeIf { w.apps.isNotEmpty() },
            )
            LinkRow(Icons.Filled.Dashboard, w.title.ifBlank { "Widget ${i + 1}" }, parts.joinToString(", ").ifEmpty { "Vide" }) { onOpen(w.id) }
        }
    }
    Group(
        *(rows + listOf<@Composable () -> Unit>({
            LinkRow(Icons.Filled.Add, "Créer un widget", "Il s'affiche sous l'horloge") {
                val id = "w" + System.currentTimeMillis()
                onSet(prefs.copy(myWidgets = withWidget(prefs.myWidgets, id) { it.copy(clock = true) }))
                onOpen(id)
            }
        })).toTypedArray(),
    )
    Text(
        "Un appui long sur un widget de l'accueil l'ouvre ici.",
        color = quietColor(), fontSize = 14.sp, modifier = Modifier.padding(horizontal = 8.dp),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MyWidgetPage(
    prefs: LamaPrefs,
    onSet: (LamaPrefs) -> Unit,
    id: String,
    apps: Map<String, AppInfo>,
    displayName: (AppInfo) -> String,
    onAddApp: () -> Unit,
    onGone: () -> Unit,
) = Page {
    val widget = myWidgetsFromJson(prefs.myWidgets).firstOrNull { it.id == id } ?: MyWidget(id)
    fun save(change: (MyWidget) -> MyWidget) = onSet(prefs.copy(myWidgets = withWidget(prefs.myWidgets, id, change)))
    var title by remember(id) { mutableStateOf(widget.title) }
    var note by remember(id) { mutableStateOf(widget.note) }
    var label by remember(id) { mutableStateOf(widget.untilLabel) }
    var picking by remember { mutableStateOf(false) }
    var task by remember(id) { mutableStateOf("") }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                if (WidgetPhotos.keep(context, id, uri)) {
                    save { it.copy(photoAt = System.currentTimeMillis()) }
                } else {
                    Toast.makeText(context, "Cette photo n'a pas pu être lue", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
    fun addTask() {
        val text = task.trim()
        if (text.isEmpty()) return
        save { it.copy(tasks = it.tasks + Task(text)) }
        task = ""
    }
    val field = Modifier.fillMaxWidth().padding(bottom = 12.dp)
    OutlinedTextField(
        title, { title = it; save { w -> w.copy(title = it) } }, label = { Text("Titre, si tu veux") },
        singleLine = true, shape = RoundedCornerShape(20.dp), modifier = field,
    )
    Group(
        { SwitchRow(Icons.Filled.Schedule, "Heure et date", null, widget.clock) { on -> save { it.copy(clock = on) } } },
        {
            SwitchRow(Icons.Filled.WbSunny, "Météo sur 5 jours", if (prefs.hasCity && prefs.weatherOn) null else "Active d'abord la météo", widget.forecast) { on ->
                save { it.copy(forecast = on) }
            }
        },
        {
            LinkRow(Icons.Filled.Image, if (widget.photoAt == 0L) "Ajouter une photo" else "Changer la photo") {
                pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
        },
        *(if (widget.photoAt == 0L) emptyArray() else arrayOf<@Composable () -> Unit>({
            LinkRow(Icons.Filled.Delete, "Retirer la photo") {
                WidgetPhotos.drop(context, id)
                save { it.copy(photoAt = 0L) }
            }
        })),
        { SwitchRow(Icons.Filled.BatteryFull, "Batterie", null, widget.battery) { on -> save { it.copy(battery = on) } } },
        {
            LinkRow(
                Icons.Filled.Flag, "Compte à rebours",
                if (widget.untilAt == 0L) "Choisir une date" else countdownTo(widget.untilAt, java.time.LocalDate.now()),
            ) { picking = true }
        },
    )
    if (widget.untilAt != 0L) {
        OutlinedTextField(
            label, { label = it; save { w -> w.copy(untilLabel = it) } }, label = { Text("Pour quoi ? Par exemple Vacances") },
            singleLine = true, shape = RoundedCornerShape(20.dp), modifier = field,
        )
    }
    OutlinedTextField(
        note, { note = it; save { w -> w.copy(note = it) } }, label = { Text("Note") },
        minLines = 2, shape = RoundedCornerShape(20.dp), modifier = field,
    )
    SectionTitle("Tâches à cocher")
    OutlinedTextField(
        task, { task = it }, label = { Text("Nouvelle tâche") }, singleLine = true,
        shape = RoundedCornerShape(20.dp), modifier = field,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done, capitalization = KeyboardCapitalization.Sentences),
        keyboardActions = KeyboardActions(onDone = { addTask() }),
        trailingIcon = {
            IconButton(onClick = { addTask() }) { Icon(Icons.Filled.Add, contentDescription = "Ajouter la tâche") }
        },
    )
    if (widget.tasks.isNotEmpty()) {
        Group(
            *widget.tasks.mapIndexed<Task, @Composable () -> Unit> { i, t ->
                {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 18.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(t.text, color = if (t.done) quietColor() else Color.Unspecified, fontSize = 17.sp, modifier = Modifier.weight(1f))
                        IconButton(onClick = { save { w -> w.copy(tasks = w.tasks.filterIndexed { k, _ -> k != i }) } }) {
                            Icon(Icons.Filled.Close, contentDescription = "Retirer ${t.text}", tint = quietColor())
                        }
                    }
                }
            }.toTypedArray(),
            *(if (widget.tasks.none { it.done }) emptyArray() else arrayOf<@Composable () -> Unit>({
                LinkRow(Icons.Filled.Delete, "Effacer les tâches cochées") { save { w -> w.copy(tasks = w.tasks.filterNot { it.done }) } }
            })),
        )
    }
    SectionTitle("Applis, ${MY_WIDGET_APPS} au plus")
    KeyList(
        widget.apps, apps, displayName,
        if (widget.apps.size >= MY_WIDGET_APPS) "C'est complet" else "Elles s'ouvrent d'un appui",
        { if (widget.apps.size < MY_WIDGET_APPS) onAddApp() },
        { key, by -> save { w -> w.copy(apps = moveKey(w.apps.joinToString("\n"), key, by).split('\n')) } },
    ) { key -> save { it.copy(apps = it.apps - key) } }
    Group({
        LinkRow(Icons.Filled.Delete, "Supprimer ce widget") {
            WidgetPhotos.drop(context, id)
            onSet(prefs.copy(myWidgets = myWidgetsToJson(myWidgetsFromJson(prefs.myWidgets).filterNot { it.id == id })))
            onGone()
        }
    })
    if (picking) {
        val state = rememberDatePickerState(initialSelectedDateMillis = widget.untilAt.takeIf { it > 0 } ?: System.currentTimeMillis())
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { at -> save { it.copy(untilAt = at) } }
                    picking = false
                }) { Text("OK") }
            },
            dismissButton = {
                if (widget.untilAt != 0L) {
                    TextButton(onClick = { save { it.copy(untilAt = 0L, untilLabel = "") }; picking = false }) { Text("Retirer") }
                }
            },
        ) { DatePicker(state) }
    }
}

/** The apps installed last, under the folders: whether, how many, named or not, and those never there. */
@Composable
internal fun InstalledPage(
    prefs: LamaPrefs,
    onSet: (LamaPrefs) -> Unit,
    apps: Map<String, AppInfo>,
    displayName: (AppInfo) -> String,
    onAdd: () -> Unit,
) = Page {
    Group(
        {
            SwitchRow(Icons.Filled.NewReleases, "Afficher les dernières téléchargées", "Sous les dossiers, dans la liste", prefs.installedOn) {
                onSet(prefs.copy(installedOn = it))
            }
        },
        { Chips("Nombre", listOf(5, 10, 15), { "$it applis" }, prefs.installedCount) { onSet(prefs.copy(installedCount = it)) } },
        {
            Chips("Affichage", listOf(true, false), { if (it) "Logo et nom" else "Logo seul" }, prefs.installedNames) {
                onSet(prefs.copy(installedNames = it))
            }
        },
    )
    SectionTitle("Jamais affichées")
    KeyList(keysOf(prefs.installedBarred), apps, displayName, "Elles restent dans la liste", onAdd) {
        onSet(prefs.copy(installedBarred = withKey(prefs.installedBarred, it, false)))
    }
}
