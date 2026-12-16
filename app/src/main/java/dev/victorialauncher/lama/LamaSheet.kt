// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.lama

import android.content.Intent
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
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Height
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
    CLOCK("Horloge", ROOT),
    WEATHER("Météo", ROOT),
    WEATHER_APP("Appli météo", WEATHER),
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
    onSetPrefs: (LamaPrefs) -> Unit,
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
    onDismiss: () -> Unit,
) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    val scope = rememberCoroutineScope()
    var page by remember { mutableStateOf(start) }

    fun leave(then: () -> Unit) {
        scope.launch { state.hide() }.invokeOnCompletion { onDismiss(); then() }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = false),
        containerColor = MaterialTheme.colorScheme.surface,
        // Light, so what the sliders change can be seen changing above the sheet.
        scrimColor = Color.Black.copy(alpha = if (page == SheetPage.LOOK || page == SheetPage.CLOCK) 0f else 0.3f),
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
                            { LinkRow(Icons.Filled.WbSunny, "Météo", if (!prefs.weatherOn) "Masquée" else prefs.city.ifBlank { "Choisir une ville" }) { page = SheetPage.WEATHER } },
                            { LinkRow(Icons.Filled.Widgets, "Ajouter un widget") { leave(onAddWidget) } },
                        )
                        Group(
                            { LinkRow(Icons.Filled.Tune, "Taille et fond", "Icônes ${look.iconSizeDp}, texte ${look.labelSizeSp}") { page = SheetPage.LOOK } },
                            { LinkRow(Icons.Filled.Palette, "Icônes, police et couleurs", "Forme, packs d'icônes, alignement") { leave { onNavigate("settings?section=APPEARANCE") } } },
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
                            { LinkRow(Icons.Filled.Height, "Disposition de l'accueil", "Ordre, marges, widgets") { leave(onEditLayout) } },
                            { LinkRow(Icons.Filled.VisibilityOff, "Applis masquées", if (hiddenCount == 0) "Aucune" else "$hiddenCount") { leave { onNavigate("settings/hidden") } } },
                        )
                        Group(
                            { SwitchRow(Icons.Filled.Fullscreen, "Liste en plein écran", "Chaque lettre remplit l'écran", prefs.fullScreenList) { onSetPrefs(prefs.copy(fullScreenList = it)) } },
                            { SwitchRow(Icons.Filled.Folder, "Dossiers en grille", "$folderCount dossiers", prefs.folderGrid) { onSetPrefs(prefs.copy(folderGrid = it)) } },
                            { LinkRow(Icons.Filled.SortByAlpha, "Position de l'alphabet", "Hauteur de départ et de fin") { leave(onEditAlphabet) } },
                            { LinkRow(Icons.Filled.Apps, "Vague, lettres et liste") { leave { onNavigate("settings?section=APP_LIST") } } },
                        )
                        Group(
                            { Chips("Tirer vers le haut pour chercher", SearchPull.entries, { it.label }, prefs.searchPull) { onSetPrefs(prefs.copy(searchPull = it)) } },
                            { LinkRow(Icons.Filled.SwipeUp, "Gestes") { leave { onNavigate("settings?section=GESTURES") } } },
                            { LinkRow(Icons.Filled.Notifications, "Notifications et musique") { leave { onNavigate("settings?section=NOTIFICATIONS") } } },
                        )
                        Group(
                            { LinkRow(Icons.Filled.Save, "Sauvegarde", "Exporter ou importer") { leave { onNavigate("settings?section=BACKUP") } } },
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
                    SheetPage.CLOCK -> ClockPage(prefs, onSetPrefs)
                    SheetPage.WEATHER -> WeatherPage(prefs, onSetPrefs, apps, displayName) { page = SheetPage.WEATHER_APP }
                    SheetPage.WEATHER_APP -> AppPage(apps, displayName, weatherAppOf(prefs, apps)?.key) {
                        onSetPrefs(prefs.copy(weatherApp = it.key))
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
        {
            LiveSlider(
                "Taille", prefs.clockSizePercent.toFloat(),
                LamaPrefs.CLOCK_SIZE_RANGE.first.toFloat()..LamaPrefs.CLOCK_SIZE_RANGE.last.toFloat(),
                { "${it.roundToInt()} %" },
            ) { onSet(prefs.copy(clockSizePercent = it.roundToInt())) }
        },
    )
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
    val weather by WeatherRepository.weather.collectAsState()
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
        { SwitchRow(null, "Degrés Fahrenheit", null, prefs.fahrenheit) { onSet(prefs.copy(fahrenheit = it)) } },
        {
            val app = weatherAppOf(prefs, apps)
            LinkRow(Icons.Filled.Apps, "Appli ouverte au toucher", app?.let(displayName) ?: "Aucune trouvée", onClick = onPickApp)
        },
    )
    SectionTitle(if (prefs.hasCity) "Changer de ville" else "Choisir une ville")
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
    if (found.isNotEmpty()) {
        Column {
            found.forEachIndexed { i, city ->
                GroupItem(i, found.size) {
                    LinkRow(Icons.Filled.LocationCity, city.name, city.region) {
                        val next = prefs.copy(
                            weatherOn = true, city = city.name, latitude = city.latitude, longitude = city.longitude,
                        )
                        onSet(next)
                        found = emptyList()
                        query = ""
                        scope.launch {
                            if (!WeatherRepository.refresh(context.applicationContext, next, force = true)) {
                                message = "Ville enregistrée. La météo arrivera dès que la connexion revient."
                            }
                        }
                    }
                }
            }
        }
    }
    Text(
        "Prévisions Open-Meteo. Seules les coordonnées de la ville choisie sont envoyées.",
        color = quietColor(),
        fontSize = 13.sp,
        modifier = Modifier.padding(8.dp),
    )
}

private fun dayName(iso: String): String = runCatching {
    shortDay(SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(iso)!!)
}.getOrDefault("")

@Composable
private fun AppPage(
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
private fun cardColor() = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)

@Composable
private fun quietColor() = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)

@Composable
private fun Page(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp),
    ) { content() }
}

@Composable
private fun SectionTitle(text: String) {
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
private fun Group(vararg rows: @Composable () -> Unit) {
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
private fun SwitchRow(icon: ImageVector?, title: String, detail: String?, on: Boolean, onChange: (Boolean) -> Unit) {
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
private fun <T> Chips(title: String, all: List<T>, label: (T) -> String, selected: T, onPick: (T) -> Unit) {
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
