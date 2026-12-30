// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.lama

import dev.victorialauncher.data.Folder
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ViewWeek
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.AutoAwesome
import dev.victorialauncher.BuildConfig
import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Height
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwipeUp
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.victorialauncher.data.AppInfo
import dev.victorialauncher.data.EntryKind
import dev.victorialauncher.ui.common.AppIcon
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.roundToInt

enum class SheetPage(val title: String, val parent: SheetPage?) {
    ROOT("Réglages", null),
    LOOK("Taille et fond", ROOT),
    COLORS("Couleurs", ROOT),
    SECOND("Deuxième ville", ROOT),
    WIDGETS("Widgets", ROOT),
    THEMES("Thèmes", ROOT),
    UPDATES("Mises à jour", ROOT),
    BACKUP("Sauvegarde", ROOT),
    CLOCK("Horloge", ROOT),
    WEATHER("Météo", ROOT),
    WEATHER_APP("Appli météo", WEATHER),
    RECENT("Dernières applis", ROOT),
    INSTALLED("Dernières téléchargées", ROOT),
    TIDY("Ranger mes applis", ROOT),
    TIDY_PICK("Quel dossier ?", TIDY),
    REPORT("Signaler un problème", ROOT),
    INSTALLED_BAR("Ne jamais afficher", INSTALLED),
    USUAL("Rangée du haut", ROOT),
    USUAL_PIN("Toujours afficher", USUAL),
    USUAL_BAR("Ne jamais afficher", USUAL),
    MUSIC("Lecteur de musique", ROOT),
    MY_WIDGETS("Mes widgets", ROOT),
    MY_WIDGET("Mon widget", MY_WIDGETS),
    MY_WIDGET_APP("Ajouter une appli", MY_WIDGET),
    RECENT_PIN("Toujours afficher", RECENT),
    RECENT_BAR("Ne jamais afficher", RECENT),
}

/** The sliders the sheet offers itself, for what is best judged with the home screen in view. */
data class LookValues(
    val iconSizeDp: Int,
    val labelSizeSp: Int,
    val spacingDp: Int,
    val dimHome: Float,
    val dimList: Float,
)

/**
 * Settings over the home screen: half way up on a long press, the whole screen on a push up,
 * gone on a pull down. What is not here is a row away in the full settings.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LamaSheet(
    start: SheetPage,
    prefs: LamaPrefs,
    onSetPrefs: ((LamaPrefs) -> LamaPrefs) -> Unit,
    widgetIds: List<Int>,
    onRemoveWidget: (Int) -> Unit,
    tidyIdeas: List<TidyIdea>,
    folders: List<Folder>,
    onFile: (Map<String, String>) -> Unit,
    onUnfile: (Map<String, String>) -> Unit,
    /** The look in use, to show which theme it is and to save it as one. */
    theme: LamaTheme,
    onApplyTheme: (LamaTheme) -> Unit,
    previews: Boolean,
    onSetPreviews: (Boolean) -> Unit,
    onBackupNow: suspend () -> Boolean,
    look: LookValues,
    onSetIconSize: (Int) -> Unit,
    onSetLabelSize: (Int) -> Unit,
    onSetSpacing: (Int) -> Unit,
    onSetDimHome: (Float) -> Unit,
    onSetDimList: (Float) -> Unit,
    apps: Map<String, AppInfo>,
    displayName: (AppInfo) -> String,
    favoriteCount: Int,
    folderCount: Int,
    hiddenCount: Int,
    onAddWidget: () -> Unit,
    onEditLayout: () -> Unit,
    onEditAlphabet: () -> Unit,
    /** A route of the full settings; the sheet is closed first. */
    onNavigate: (String) -> Unit,
    /** The widget of your own to open on, when the sheet starts on its page. */
    startWidget: String?,
    badges: Boolean,
    onSetBadges: (Boolean) -> Unit,
    doubleTap: Boolean,
    onSetDoubleTap: (Boolean) -> Unit,
    musicOn: Boolean,
    onSetMusic: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var tidyKey by remember { mutableStateOf("") }
    var widgetId by remember { mutableStateOf(startWidget.orEmpty()) }
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    val scope = rememberCoroutineScope()
    var page by remember { mutableStateOf(start) }
    // What the sheet shows can be a beat behind what is stored, and the place can be found while
    // it is open: anything but a change of city leaves the stored place alone.
    val set: (LamaPrefs) -> Unit = { next ->
        onSetPrefs { stored ->
            val kept = next.copy(phantomClockGone = stored.phantomClockGone)
            if (next.latitude == prefs.latitude && next.longitude == prefs.longitude) {
                kept.copy(city = stored.city, latitude = stored.latitude, longitude = stored.longitude)
            } else {
                kept
            }
        }
    }

    fun leave(then: () -> Unit) {
        scope.launch { state.hide() }.invokeOnCompletion { onDismiss(); then() }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = false),
        containerColor = MaterialTheme.colorScheme.surface,
        // Light, so what the sliders change can be seen changing above the sheet.
        scrimColor = Color.Black.copy(alpha = if (page == SheetPage.LOOK || page == SheetPage.CLOCK || page == SheetPage.SECOND || page == SheetPage.COLORS || page == SheetPage.THEMES) 0f else 0.3f),
    ) {
        // Back climbs out of a page first, and only then closes the sheet.
        BackHandler { page.parent?.let { page = it } ?: leave {} }
        AnimatedContent(
            targetState = page,
            transitionSpec = {
                val way = if (targetState.parent == initialState) 1 else -1
                (slideInHorizontally { it / 6 * way } + fadeIn()) togetherWith
                    (slideOutHorizontally { -it / 6 * way } + fadeOut())
            },
            label = "sheetPage",
            // Full height whatever the page holds, so the sheet never changes size under a finger.
            modifier = Modifier.fillMaxWidth().fillMaxHeight(),
        ) { shown ->
            Column(Modifier.fillMaxHeight()) {
                Row(
                    Modifier.fillMaxWidth().padding(start = if (shown.parent == null) 24.dp else 8.dp, end = 24.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    shown.parent?.let { parent ->
                        IconButton(onClick = { page = parent }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                        }
                    }
                    Text(shown.title, fontSize = 28.sp, color = MaterialTheme.colorScheme.onSurface)
                }
                when (shown) {
                    SheetPage.ROOT -> Page {
                        val context = LocalContext.current
                        Group(
                            { LinkRow(Icons.Filled.Schedule, "Horloge", if (prefs.clockOn) "${prefs.clockLayout.label}, ${prefs.clockFont.label.lowercase()}" else "Masquée") { page = SheetPage.CLOCK } },
                            { LinkRow(Icons.Filled.Public, "Deuxième ville", if (prefs.hasSecond) "${prefs.secondCity}, heure et météo" else "Heure et météo d'ailleurs") { page = SheetPage.SECOND } },
                            { LinkRow(Icons.Filled.WbSunny, "Météo", if (!prefs.weatherOn) "Masquée" else prefs.city.ifBlank { "Choisir une ville" }) { page = SheetPage.WEATHER } },
                            {
                                AllowedSwitch(
                                    Icons.Filled.Event, "Prochain rendez-vous", "Sous l'horloge, avec le temps restant",
                                    prefs.agendaOn, Manifest.permission.READ_CALENDAR,
                                ) { set(prefs.copy(agendaOn = it)) }
                            },
                            {
                                val mine = myWidgetsFromJson(prefs.myWidgets).size
                                LinkRow(Icons.Filled.Dashboard, "Mes widgets", if (mine == 0) "Crée le tien : heure, batterie, note, applis" else "$mine sur l'accueil") { page = SheetPage.MY_WIDGETS }
                            },
                            { LinkRow(Icons.Filled.Widgets, "Widgets des applis", if (widgetIds.isEmpty()) "Aucun" else "${widgetIds.size} sur l'accueil") { page = SheetPage.WIDGETS } },
                        )
                        Group(
                            { BadgesRow(badges, onSetBadges) },
                            { LockRow(doubleTap, onSetDoubleTap) },
                            { LinkRow(Icons.Filled.MusicNote, "Lecteur de musique", if (!musicOn) "Masqué" else if (prefs.musicFull) "Complet, avec la progression" else "Compact") { page = SheetPage.MUSIC } },
                            { PreviewsRow(previews, onSetPreviews) },
                        )
                        Group(
                            { LinkRow(Icons.Filled.AutoAwesome, "Thèmes", "Tout le style en un appui") { page = SheetPage.THEMES } },
                            { LinkRow(Icons.Filled.Tune, "Taille et fond", "Icônes ${look.iconSizeDp}, texte ${look.labelSizeSp}") { page = SheetPage.LOOK } },
                            { LinkRow(Icons.Filled.Palette, "Couleurs", "Appli, horloge, clair ou sombre") { page = SheetPage.COLORS } },
                            { LinkRow(Icons.Filled.TextFields, "Icônes, police et texte", "Forme, packs d'icônes, alignement") { leave { onNavigate("settings?section=APPEARANCE") } } },
                            {
                                LinkRow(Icons.Filled.Wallpaper, "Fond d'écran") {
                                    leave {
                                        runCatching {
                                            context.startActivity(
                                                Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), "Fond d'écran")
                                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                            )
                                        }
                                    }
                                }
                            },
                        )
                        Group(
                            { LinkRow(Icons.Filled.Star, "Favoris", "$favoriteCount sur l'accueil") { leave { onNavigate("favorites") } } },
                            { LinkRow(Icons.Filled.ViewWeek, "Rangée du haut", if (prefs.habitMode == HabitMode.RANGEE) "Applis du moment et épinglées" else prefs.habitMode.label) { page = SheetPage.USUAL } },
                            { LinkRow(Icons.Filled.Height, "Disposition de l'accueil", "Ordre, marges, widgets") { leave(onEditLayout) } },
                            {
                                SwitchRow(Icons.Filled.Lock, "Protéger les applis masquées", "Empreinte ou code du téléphone", prefs.vaultOn) { on ->
                                    Vault.unlock(context) { set(prefs.copy(vaultOn = on)) }
                                }
                            },
                            { LinkRow(Icons.Filled.VisibilityOff, "Applis masquées", if (hiddenCount == 0) "Aucune" else "$hiddenCount") { leave { onNavigate("settings/hidden") } } },
                        )
                        Group(
                            { SwitchRow(Icons.Filled.Fullscreen, "Liste en plein écran", "Chaque lettre remplit l'écran", prefs.fullScreenList) { set(prefs.copy(fullScreenList = it)) } },
                            { SwitchRow(Icons.Filled.Folder, "Dossiers en grille", "$folderCount dossiers", prefs.folderGrid) { set(prefs.copy(folderGrid = it)) } },
                            {
                                val ready = tidyIdeas.count { it.folderId != null }
                                LinkRow(Icons.Filled.CreateNewFolder, "Ranger mes applis", if (ready == 0) "Un dossier proposé pour chaque nouvelle appli" else "$ready à ranger dans tes dossiers") { page = SheetPage.TIDY }
                            },
                            { LinkRow(Icons.Filled.NewReleases, "Dernières téléchargées", if (prefs.installedOn) "${prefs.installedCount} applis sous les dossiers" else "Masquées") { page = SheetPage.INSTALLED } },
                            { LinkRow(Icons.Filled.SortByAlpha, "Position de l'alphabet", "Hauteur de départ et de fin") { leave(onEditAlphabet) } },
                            { LinkRow(Icons.Filled.Apps, "Vague, lettres et liste") { leave { onNavigate("settings?section=APP_LIST") } } },
                        )
                        Group(
                            { Chips("Tirer vers le haut pour chercher", SearchPull.entries, { it.label }, prefs.searchPull) { set(prefs.copy(searchPull = it)) } },
                            {
                                AllowedSwitch(
                                    Icons.Filled.Contacts, "Chercher dans les contacts", "Appeler ou écrire depuis la recherche",
                                    prefs.contactsOn, Manifest.permission.READ_CONTACTS,
                                ) { set(prefs.copy(contactsOn = it)) }
                            },
                            { SwitchRow(Icons.Filled.Search, "Bouton Rechercher", "Sous le dernier favori", prefs.searchButton) { set(prefs.copy(searchButton = it)) } },
                            { LinkRow(Icons.Filled.History, "Dernières applis", if (prefs.recentOn) "${prefs.recentCount} logos sous la recherche" else "Masquées") { page = SheetPage.RECENT } },
                            { LinkRow(Icons.Filled.SwipeUp, "Gestes") { leave { onNavigate("settings?section=GESTURES") } } },
                            { LinkRow(Icons.Filled.Notifications, "Autres réglages de notifications") { leave { onNavigate("settings?section=NOTIFICATIONS") } } },
                        )
                        Group(
                            { LinkRow(Icons.Filled.SystemUpdate, "Mises à jour", "Version ${BuildConfig.VERSION_NAME.substringAfterLast('-')}") { page = SheetPage.UPDATES } },
                            { LinkRow(Icons.Filled.Save, "Sauvegarde", if (AutoBackup.folder(context) == null) "Automatique ou à la main" else "Automatique, chaque semaine") { page = SheetPage.BACKUP } },
                            { LinkRow(Icons.Filled.BugReport, "Signaler un problème", "Envoyer un rapport de plantage") { page = SheetPage.REPORT } },
                            { LinkRow(Icons.Filled.Settings, "Tous les réglages", "Avec la recherche") { leave { onNavigate("settings") } } },
                        )
                    }
                    SheetPage.LOOK -> Page {
                        Group(
                            { LiveSlider("Icônes", look.iconSizeDp.toFloat(), 32f..72f, { "${it.roundToInt()}" }) { onSetIconSize(it.roundToInt()) } },
                            { LiveSlider("Texte", look.labelSizeSp.toFloat(), 12f..28f, { "${it.roundToInt()}" }) { onSetLabelSize(it.roundToInt()) } },
                            { LiveSlider("Espacement des favoris", look.spacingDp.toFloat(), 0f..32f, { "${it.roundToInt()}" }) { onSetSpacing(it.roundToInt()) } },
                        )
                        Group(
                            { LiveSlider("Assombrir l'accueil", look.dimHome, 0f..1f, { "${(it * 100).roundToInt()} %" }, onSetDimHome) },
                            { LiveSlider("Assombrir la liste", look.dimList, 0f..1f, { "${(it * 100).roundToInt()} %" }, onSetDimList) },
                        )
                    }
                    SheetPage.COLORS -> Page {
                        Group({
                            SwitchRow(
                                Icons.Filled.Wallpaper, "Suivre le fond d'écran", "Horloge, textes et réglages, toujours lisibles",
                                prefs.wallpaperColors,
                            ) { set(prefs.copy(wallpaperColors = it)) }
                        })
                        if (prefs.wallpaperColors) {
                            Text(
                                "Tes propres couleurs sont gardées : elles reviennent si tu coupes ce réglage.",
                                color = quietColor(), fontSize = 14.sp, lineHeight = 20.sp,
                                modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 12.dp),
                            )
                            Group({ Chips("Réglages et menus", ThemeMode.entries, { it.label }, prefs.themeMode) { set(prefs.copy(themeMode = it)) } })
                            return@Page
                        }
                        Group(
                            { ColorChoice("Couleur de l'appli", ACCENTS, prefs.accent) { set(prefs.copy(accent = it)) } },
                            { Chips("Réglages et menus", ThemeMode.entries, { it.label }, prefs.themeMode) { set(prefs.copy(themeMode = it)) } },
                        )
                        SectionTitle("Horloge")
                        Group(*clockColors(prefs, set))
                        Group(
                            { LinkRow(Icons.Filled.TextFields, "Couleur du texte de l'accueil") { leave { onNavigate("settings?section=APPEARANCE") } } },
                        )
                    }
                    SheetPage.THEMES -> ThemesPage(prefs, theme, set, onApplyTheme)
                    SheetPage.UPDATES -> UpdatesPage(prefs, set)
                    SheetPage.BACKUP -> BackupPage(onBackupNow) { leave { onNavigate("settings?section=BACKUP") } }
                    SheetPage.SECOND -> SecondCityPage(prefs, set)
                    SheetPage.WIDGETS -> WidgetsPage(widgetIds, onRemoveWidget) { leave(onAddWidget) }
                    SheetPage.CLOCK -> ClockPage(prefs, set)
                    SheetPage.WEATHER -> WeatherPage(prefs, set, apps, displayName) { page = SheetPage.WEATHER_APP }
                    SheetPage.TIDY -> TidyPage(prefs, set, tidyIdeas, folders, displayName, onFile, onUnfile) {
                        tidyKey = it.key
                        page = SheetPage.TIDY_PICK
                    }
                    SheetPage.TIDY_PICK -> TidyPickPage(folders) {
                        onFile(mapOf(tidyKey to it.id))
                        page = SheetPage.TIDY
                    }
                    SheetPage.REPORT -> ReportPage()
                    SheetPage.INSTALLED -> InstalledPage(prefs, set, apps, displayName) { page = SheetPage.INSTALLED_BAR }
                    SheetPage.INSTALLED_BAR -> AppPage(apps, displayName, null) {
                        set(prefs.copy(installedBarred = withKey(prefs.installedBarred, it.key, true)))
                        page = SheetPage.INSTALLED
                    }
                    SheetPage.RECENT -> RecentPage(prefs, set, apps, displayName) { page = it }
                    SheetPage.USUAL -> UsualPage(prefs, set, apps, displayName) { page = it }
                    SheetPage.USUAL_PIN -> AppPage(apps, displayName, null) {
                        set(prefs.copy(usualPinned = withKey(prefs.usualPinned, it.key, true), usualBarred = withKey(prefs.usualBarred, it.key, false)))
                        page = SheetPage.USUAL
                    }
                    SheetPage.USUAL_BAR -> AppPage(apps, displayName, null) {
                        set(prefs.copy(usualBarred = withKey(prefs.usualBarred, it.key, true), usualPinned = withKey(prefs.usualPinned, it.key, false)))
                        page = SheetPage.USUAL
                    }
                    SheetPage.MUSIC -> MusicPage(prefs, set, musicOn, onSetMusic)
                    SheetPage.MY_WIDGETS -> MyWidgetsPage(prefs, set) { widgetId = it; page = SheetPage.MY_WIDGET }
                    SheetPage.MY_WIDGET -> MyWidgetPage(prefs, set, widgetId, apps, displayName, { page = SheetPage.MY_WIDGET_APP }) { page = SheetPage.MY_WIDGETS }
                    SheetPage.MY_WIDGET_APP -> AppPage(apps, displayName, null) { picked ->
                        set(prefs.copy(myWidgets = withWidget(prefs.myWidgets, widgetId) { it.copy(apps = (it.apps + picked.key).distinct().take(MY_WIDGET_APPS)) }))
                        page = SheetPage.MY_WIDGET
                    }
                    SheetPage.RECENT_PIN -> AppPage(apps, displayName, null) {
                        set(
                            prefs.copy(
                                recentPinned = withKey(prefs.recentPinned, it.key, true),
                                recentBarred = withKey(prefs.recentBarred, it.key, false),
                            ),
                        )
                        page = SheetPage.RECENT
                    }
                    SheetPage.RECENT_BAR -> AppPage(apps, displayName, null) {
                        set(
                            prefs.copy(
                                recentBarred = withKey(prefs.recentBarred, it.key, true),
                                recentPinned = withKey(prefs.recentPinned, it.key, false),
                            ),
                        )
                        page = SheetPage.RECENT
                    }
                    SheetPage.WEATHER_APP -> AppPage(apps, displayName, weatherAppOf(prefs, apps)?.key) {
                        set(prefs.copy(weatherApp = it.key))
                        page = SheetPage.WEATHER
                    }
                }
            }
        }
    }
}

@Composable
private fun ClockPage(prefs: LamaPrefs, onSet: (LamaPrefs) -> Unit) = Page {
    val now = rememberNow()
    Group(
        { SwitchRow(Icons.Filled.Schedule, "Afficher l'horloge", null, prefs.clockOn) { onSet(prefs.copy(clockOn = it)) } },
    )
    CLOCK_PRESETS.chunked(2).forEach { pair ->
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            pair.forEach { preset ->
                val chosen = prefs.clockLayout == preset.layout && prefs.clockFont == preset.font && prefs.clockTint == preset.tint
                Box(
                    Modifier
                        .weight(1f)
                        .height(104.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(cardColor())
                        .then(
                            if (chosen) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(22.dp)) else Modifier,
                        )
                        .clickable(
                            onClickLabel = "${preset.layout.label}, ${preset.font.label}",
                        ) {
                            onSet(prefs.copy(clockOn = true, clockLayout = preset.layout, clockFont = preset.font, clockTint = preset.tint))
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    ClockFace(
                        preset.layout, preset.font, preset.tint, now, true, MaterialTheme.colorScheme.onSurface,
                        // Its own color only where it can be read: white digits on a white card
                        // would be an empty card.
                        baseSizeSp = if (preset.layout == ClockLayout.EMPILEE || preset.layout == ClockLayout.JOUR_COUPE) 34f else 40f,
                    )
                }
            }
        }
    }
    SectionTitle("Composer la tienne")
    Group(
        { Chips("Forme", ClockLayout.entries, { it.label }, prefs.clockLayout) { onSet(prefs.copy(clockLayout = it)) } },
        { Chips("Police", ClockFont.entries, { it.label }, prefs.clockFont) { onSet(prefs.copy(clockFont = it)) } },
        { Chips("Teinte", ClockTint.entries, { it.label }, prefs.clockTint) { onSet(prefs.copy(clockTint = it)) } },
        *clockColors(prefs, onSet),
        {
            LiveSlider(
                "Taille", prefs.clockSizePercent.toFloat(),
                LamaPrefs.CLOCK_SIZE_RANGE.first.toFloat()..LamaPrefs.CLOCK_SIZE_RANGE.last.toFloat(),
                { "${it.roundToInt()} %" },
            ) { onSet(prefs.copy(clockSizePercent = it.roundToInt())) }
        },
    )
}

/** Only the colors the chosen tint draws with, so none of them does nothing. */
private fun clockColors(prefs: LamaPrefs, onSet: (LamaPrefs) -> Unit): Array<@Composable () -> Unit> = buildList<@Composable () -> Unit> {
    if (prefs.clockTint != ClockTint.COULEUR) {
        add { ColorChoice("Couleur principale", CLOCK_COLORS, prefs.clockMain) { onSet(prefs.copy(clockMain = it)) } }
    }
    if (prefs.clockTint != ClockTint.UNIE) {
        add { ColorChoice("Deuxième couleur", CLOCK_COLORS, prefs.clockAccent) { onSet(prefs.copy(clockAccent = it)) } }
    }
}.toTypedArray()

@Composable
private fun SecondCityPage(prefs: LamaPrefs, onSet: (LamaPrefs) -> Unit) = Page {
    Group(
        {
            SwitchRow(
                Icons.Filled.Public, "Afficher à côté de l'heure",
                prefs.secondCity.ifBlank { "Choisis une ville plus bas" }, prefs.secondOn,
            ) { onSet(prefs.copy(secondOn = it)) }
        },
    )
    CitySearch(if (prefs.secondCity.isBlank()) "Choisir la ville" else "Changer de ville") { city ->
        onSet(
            prefs.copy(
                secondOn = true, secondCity = city.name, secondZone = city.zone,
                secondLatitude = city.latitude, secondLongitude = city.longitude,
            ),
        )
        null
    }
}

@Composable
private fun WidgetsPage(ids: List<Int>, onRemove: (Int) -> Unit, onAdd: () -> Unit) = Page {
    val context = LocalContext.current
    if (ids.isNotEmpty()) {
        Column(Modifier.padding(bottom = 16.dp)) {
            ids.forEachIndexed { i, id ->
                val name = remember(id) {
                    runCatching { AppWidgetManager.getInstance(context).getAppWidgetInfo(id)?.loadLabel(context.packageManager) }
                        .getOrNull() ?: "Widget indisponible"
                }
                GroupItem(i, ids.size) {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = 18.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(name, fontSize = 17.sp, modifier = Modifier.weight(1f))
                        IconButton(onClick = { onRemove(id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Supprimer $name", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
    Group({ LinkRow(Icons.Filled.Add, "Ajouter un widget", onClick = onAdd) })
}

/** Finds a city by name. [onPick] may answer with something to say about it. */
@Composable
private fun CitySearch(title: String, onPick: suspend (City) -> String?) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var found by remember { mutableStateOf<List<City>>(emptyList()) }

    fun search() {
        if (query.isBlank() || searching) return
        searching = true
        message = null
        scope.launch {
            val cities = WeatherRepository.searchCity(query)
            found = cities.orEmpty()
            message = when {
                cities == null -> "Pas de connexion. Réessaie dans un instant."
                cities.isEmpty() -> "Aucune ville trouvée à ce nom."
                else -> null
            }
            searching = false
        }
    }

    SectionTitle(title)
    OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        placeholder = { Text("Nom de la ville") },
        singleLine = true,
        shape = RoundedCornerShape(24.dp),
        trailingIcon = {
            if (searching) {
                CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
            } else {
                IconButton(onClick = ::search) { Icon(Icons.Filled.Search, contentDescription = "Chercher") }
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { search() }),
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
    )
    message?.let { Text(it, color = quietColor(), modifier = Modifier.padding(start = 8.dp, bottom = 12.dp)) }
    Column {
        found.forEachIndexed { i, city ->
            GroupItem(i, found.size) {
                LinkRow(Icons.Filled.LocationCity, city.name, city.region) {
                    found = emptyList()
                    query = ""
                    scope.launch { message = onPick(city) }
                }
            }
        }
    }
}

@Composable
private fun WeatherPage(
    prefs: LamaPrefs,
    onSet: (LamaPrefs) -> Unit,
    apps: Map<String, AppInfo>,
    displayName: (AppInfo) -> String,
    onPickApp: () -> Unit,
) = Page {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val weather by WeatherRepository.weather(WeatherRepository.Slot.HERE).collectAsState()
    var asked by remember { mutableStateOf(false) }
    var locating by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }

    suspend fun follow() {
        locating = true
        // Kept first: leaving the page ends the search here, and the home screen takes it up.
        val next = prefs.copy(weatherOn = true, autoLocation = true)
        onSet(next)
        val place = Locator.find(context.applicationContext)
        locating = false
        note = if (place == null) "Position introuvable. Vérifie que la localisation du téléphone est activée." else null
        if (place == null) return
        onSet(next.at(place))
        WeatherRepository.refresh(context.applicationContext, next.at(place), force = true)
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        asked = true
        if (granted) scope.launch { follow() }
    }

    val w = weather
    if (prefs.weatherOn && prefs.hasCity && w != null) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = cardColor(),
            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
        ) {
            Column(Modifier.padding(18.dp)) {
                Text("${prefs.city} · ${degrees(w.temperature, prefs.fahrenheit)} · ${w.sky.label}", fontSize = 18.sp)
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    w.days.take(6).forEach { day ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(dayName(day.date), fontSize = 14.sp)
                            Icon(day.sky.icon(), contentDescription = day.sky.label, Modifier.padding(vertical = 8.dp).size(22.dp))
                            Text(degrees(day.max, prefs.fahrenheit), fontSize = 15.sp)
                            Text(degrees(day.min, prefs.fahrenheit), fontSize = 14.sp, color = quietColor())
                        }
                    }
                }
            }
        }
    }
    Group(
        { SwitchRow(Icons.Filled.WbSunny, "Afficher la météo", null, prefs.weatherOn) { onSet(prefs.copy(weatherOn = it)) } },
        {
            SwitchRow(
                Icons.Filled.MyLocation, "Position automatique",
                if (locating) "Recherche en cours" else if (prefs.autoLocation) prefs.city.ifBlank { null } else "Suit l'endroit où tu es",
                locating || (prefs.autoLocation && Locator.allowed(context)),
            ) { on ->
                when {
                    !on -> onSet(prefs.copy(autoLocation = false))
                    Locator.allowed(context) -> scope.launch { follow() }
                    else -> permission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                }
            }
        },
        { SwitchRow(null, "Degrés Fahrenheit", null, prefs.fahrenheit) { onSet(prefs.copy(fahrenheit = it)) } },
        {
            val app = weatherAppOf(prefs, apps)
            LinkRow(Icons.Filled.Apps, "Appli ouverte au toucher", app?.let(displayName) ?: "Aucune trouvée", onClick = onPickApp)
        },
    )
    note?.let { Text(it, color = quietColor(), modifier = Modifier.padding(start = 8.dp, bottom = 12.dp)) }
    if (asked && !Locator.allowed(context)) {
        Text(
            "Sans cette autorisation, choisis ta ville à la main. Tu peux la redonner dans les infos de l'appli, Autorisations.",
            color = quietColor(),
            modifier = Modifier.padding(start = 8.dp, bottom = 12.dp),
        )
    }
    if (!prefs.autoLocation) CitySearch(if (prefs.hasCity) "Changer de ville" else "Choisir une ville") { city ->
        val next = prefs.at(city).copy(weatherOn = true)
        onSet(next)
        if (WeatherRepository.refresh(context.applicationContext, next, force = true)) null
        else "Ville enregistrée. La météo arrivera dès que la connexion revient."
    }
    Text(
        "Prévisions Open-Meteo. Seule une position arrondie à environ un kilomètre est envoyée.",
        color = quietColor(),
        fontSize = 13.sp,
        modifier = Modifier.padding(8.dp),
    )
}

private fun dayName(iso: String): String = runCatching {
    shortDay(SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(iso)!!)
}.getOrDefault("")

@Composable
internal fun AppPage(
    apps: Map<String, AppInfo>,
    displayName: (AppInfo) -> String,
    selected: String?,
    onPick: (AppInfo) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val sorted = remember(apps) {
        apps.values.filter { it.kind == EntryKind.APP }.sortedBy { displayName(it).lowercase() }
    }
    val shown = sorted.filter { displayName(it).contains(query.trim(), ignoreCase = true) }
    Column(Modifier.padding(horizontal = 16.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Rechercher une appli") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        )
        LazyColumn(Modifier.fillMaxWidth()) {
            items(shown, key = { it.key }) { app ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onPick(app) }
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppIcon(app, 40)
                    Spacer(Modifier.width(16.dp))
                    Text(displayName(app), fontSize = 17.sp, modifier = Modifier.weight(1f))
                    if (app.key == selected) {
                        Icon(Icons.Filled.Check, contentDescription = "Choisie", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

@Composable
internal fun cardColor() = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)

@Composable
internal fun quietColor() = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)

@Composable
internal fun Page(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp),
    ) { content() }
}

@Composable
internal fun SectionTitle(text: String) {
    Text(
        text,
        fontSize = 15.sp,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 8.dp, top = 8.dp, bottom = 10.dp),
    )
}

/** Cards a hair apart, round where the group ends: the prototype's way of grouping rows. */
@Composable
internal fun Group(vararg rows: @Composable () -> Unit) {
    Column(Modifier.padding(bottom = 16.dp)) {
        rows.forEachIndexed { i, row -> GroupItem(i, rows.size, row) }
    }
}

@Composable
internal fun GroupItem(index: Int, count: Int, content: @Composable () -> Unit) {
    val top = if (index == 0) 24.dp else 7.dp
    val bottom = if (index == count - 1) 24.dp else 7.dp
    Surface(
        shape = RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom),
        color = cardColor(),
        modifier = Modifier.fillMaxWidth().padding(bottom = if (index == count - 1) 0.dp else 3.dp),
        content = content,
    )
}

@Composable
private fun RowText(title: String, detail: String?, modifier: Modifier) {
    Column(modifier) {
        Text(title, fontSize = 17.sp)
        if (detail != null) Text(detail, fontSize = 14.sp, color = quietColor())
    }
}

@Composable
internal fun LinkRow(icon: ImageVector?, title: String, detail: String? = null, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 64.dp)
            .padding(horizontal = 18.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(18.dp))
        }
        RowText(title, detail, Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = quietColor())
    }
}

@Composable
internal fun SwitchRow(icon: ImageVector?, title: String, detail: String?, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = on, role = Role.Switch, onValueChange = onChange)
            .heightIn(min = 64.dp)
            .padding(horizontal = 18.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(18.dp))
        }
        RowText(title, detail, Modifier.weight(1f))
        Switch(checked = on, onCheckedChange = null)
    }
}

/** Follows the finger from its own copy of the value: the stored one comes back a beat late. */
@Composable
private fun LiveSlider(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    text: (Float) -> String,
    onChange: (Float) -> Unit,
) {
    var live by remember { mutableFloatStateOf(value) }
    Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 4.dp)) {
        Row {
            Text(title, fontSize = 17.sp, modifier = Modifier.weight(1f))
            Text(text(live), fontSize = 15.sp, color = quietColor())
        }
        Slider(
            value = live.coerceIn(range),
            onValueChange = {
                val changed = text(it) != text(live)
                live = it
                if (changed) onChange(it)
            },
            valueRange = range,
        )
    }
}

@Composable
internal fun <T> Chips(title: String, all: List<T>, label: (T) -> String, selected: T, onPick: (T) -> Unit) {
    Column(Modifier.padding(vertical = 12.dp)) {
        Text(title, fontSize = 17.sp, modifier = Modifier.padding(start = 18.dp, bottom = 8.dp))
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            all.forEach { item ->
                val on = item == selected
                Text(
                    label(item),
                    fontSize = 15.sp,
                    color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                        .clickable(role = Role.RadioButton) { onPick(item) }
                        .padding(horizontal = 16.dp, vertical = 11.dp),
                )
            }
        }
    }
}
