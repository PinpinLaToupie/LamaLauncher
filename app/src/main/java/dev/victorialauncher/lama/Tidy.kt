// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.lama

import android.content.Context
import android.content.pm.ApplicationInfo
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.victorialauncher.data.AppInfo
import dev.victorialauncher.data.EntryKind
import dev.victorialauncher.data.Folder
import dev.victorialauncher.ui.common.AppIcon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/** What is known of an app without opening it. [category] is the one its maker declared, or -1. */
class AppTraits(val pkg: String, val label: String, val category: Int)

class FolderTraits(val id: String, val name: String, val members: List<AppTraits>)

/** A family of apps: what its folder tends to be called, and what its apps tend to be called. */
private class Family(names: String, words: String, val category: Int = -1) {
    val names = names.split(' ')
    val words = words.split(' ')
}

private val FAMILIES = listOf(
    Family("jeu game", "game games jeu jeux nintendo steam xbox playstation roblox minecraft", ApplicationInfo.CATEGORY_GAME),
    Family("banque bank finance argent compte", "bank banque bourso boursorama revolut paypal lydia n26 credit fortuneo wise sumeria qonto traderepublic assurance"),
    Family("crypto bitcoin", "crypto binance coinbase metamask kraken bitcoin ledger phantom coinmarketcap bitpanda bybit"),
    Family("bouffe food manger resto cuisine repas", "ubereats deliveroo justeat mcdonald mcdo burger burgerking kfc tacos marmiton yuka toogoodtogo recette thefork restaurant pizza"),
    Family("code dev program", "github gitlab termux developer vercel railway expo stackoverflow terminal"),
    Family("film video serie stream tv cinema", "netflix primevideo disney canal twitch molotov plex youtube crunchyroll allocine letterboxd vlc", ApplicationInfo.CATEGORY_VIDEO),
    Family("musique music audio son", "spotify deezer soundcloud shazam music musique bandcamp tidal", ApplicationInfo.CATEGORY_AUDIO),
    Family("radio podcast", "radio podcast franceinter radiofrance skyrock"),
    Family("photo image galerie", "camera photo photos gallery galerie lightroom snapseed canva picsart", ApplicationInfo.CATEGORY_IMAGE),
    Family("reseau social message discussion chat", "instagram tiktok facebook twitter snapchat discord telegram whatsapp reddit linkedin messenger threads bereal signal pinterest bluesky", ApplicationInfo.CATEGORY_SOCIAL),
    Family("voyage travel vacances", "booking airbnb hotel ryanair easyjet airfrance tripadvisor trivago skyscanner transavia hostelworld"),
    Family("transport voiture auto trajet gps", "sncf uber bolt blablacar waze ratp tbm metro citymapper parking taxi ulys maps essence carburant", ApplicationInfo.CATEGORY_MAPS),
    Family("sante health medic", "doctolib ameli health sante medic pharmacie mutuelle"),
    Family("sport fitness", "strava sport sports fitness garmin running gym football lequipe onefootball basket decathlon"),
    Family("shopping achat course magasin", "amazon vinted leboncoin shop shopping zalando aliexpress temu shein cdiscount fnac ebay ikea lidl carrefour leclerc auchan intermarche darty"),
    Family("ia ai intelligence", "chatgpt openai claude anthropic gemini perplexity mistral copilot midjourney deepseek grok"),
    Family("maison home domotique", "smartthings hue tapo netatmo leroymerlin castorama domotique alexa"),
    Family("outil utilitaire tool systeme", "calculator calculatrice scanner vpn cleaner flashlight translate traduction files"),
    Family("pro travail bureau work", "slack teams zoom notion trello office docs sheets", ApplicationInfo.CATEGORY_PRODUCTIVITY),
    Family("actu info news presse journal", "lemonde figaro liberation bfm actu news franceinfo", ApplicationInfo.CATEGORY_NEWS),
)

/** Folders named after a maker whose name is in every one of its packages, whatever the app does. */
private val MAKERS = setOf("google", "microsoft", "samsung")

private fun wordsOf(text: String) = plain(text).split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }

/** Short words have to stand alone: "bolt" is in too many others to be looked for inside them. */
private fun List<String>.has(word: String) = any { it == word || word.length >= 6 && word in it }

private fun vendorOf(pkg: String): String? =
    pkg.split('.').take(2).takeIf { it.size == 2 && it[1].length > 3 }?.joinToString(".")
        ?.takeIf { it !in setOf("com.google", "com.android", "com.samsung", "com.microsoft") }

/** The folder [app] looks most at home in, or null when nothing says so clearly enough. */
fun suggestFolder(app: AppTraits, folders: List<FolderTraits>): String? {
    val words = wordsOf(app.label) + wordsOf(app.pkg)
    val vendor = vendorOf(app.pkg)
    var best: String? = null
    var bestScore = 2
    for (folder in folders) {
        val name = wordsOf(folder.name)
        var score = 0
        if (name.any { it.length > 2 && words.has(it) }) score += if (name.any { it in MAKERS }) 3 else 6
        FAMILIES.filter { family -> name.any { n -> family.names.any { if (it.length < 3) n == it else n.startsWith(it) } } }
            .maxOfOrNull { family ->
                (if (family.words.any { words.has(it) }) 5 else 0) +
                    (if (family.category >= 0 && family.category == app.category) 3 else 0)
            }?.let { score += it }
        if (vendor != null && folder.members.any { vendorOf(it.pkg) == vendor }) score += 3
        if (app.category >= 0 && folder.members.size >= 3) {
            val alike = folder.members.count { it.category == app.category }
            if (alike * 2 > folder.members.size) score += 3
        }
        if (score > bestScore) {
            bestScore = score
            best = folder.id
        }
    }
    return best
}

/** An app in no folder, and the folder it could go in when one stands out. */
data class TidyIdea(val app: AppInfo, val folderId: String?)

private val categories = ConcurrentHashMap<String, Int>()

private fun Context.traits(app: AppInfo) = AppTraits(
    app.componentName.packageName,
    app.label,
    categories.getOrPut(app.componentName.packageName) {
        runCatching { packageManager.getApplicationInfo(app.componentName.packageName, 0).category }.getOrDefault(-1)
    },
)

/** The apps in no folder and not among the favorites, newest first, each with its idea. */
@Composable
fun rememberTidyIdeas(
    apps: Map<String, AppInfo>,
    folders: List<Folder>,
    /** Hidden apps and favorites: they have their place already. */
    settled: Set<String>,
): State<List<TidyIdea>> {
    val context = LocalContext.current.applicationContext
    return produceState(emptyList(), apps, folders, settled) {
        value = withContext(Dispatchers.Default) {
            val filed = folders.flatMapTo(HashSet()) { it.apps }
            val traits = folders.map { f -> FolderTraits(f.id, f.name, f.apps.mapNotNull { apps[it] }.map { context.traits(it) }) }
            apps.values
                .filter {
                    it.kind == EntryKind.APP && !it.privateProfile && it.key !in filed && it.key !in settled &&
                        it.componentName.packageName != context.packageName
                }
                .sortedByDescending { it.installedAt }
                .map { TidyIdea(it, suggestFolder(context.traits(it), traits)) }
        }
    }
}

const val NEW_APP_MS = 3 * 24 * 3_600_000L

/** A card on the home screen that asks one thing and can be sent away. */
@Composable
fun HomeNotice(
    text: String,
    action: String,
    onAction: () -> Unit,
    onDismiss: () -> Unit,
    other: String? = null,
    onOther: () -> Unit = {},
    icon: @Composable () -> Unit,
) = PlainText {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier
            .padding(top = 10.dp)
            .fillMaxWidth()
            .popIn(0)
            .clip(RoundedCornerShape(24.dp))
            .background(colors.surface)
            .padding(start = 16.dp, top = 6.dp, bottom = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            icon()
            Text(
                text, color = colors.onSurface, fontSize = 16.sp, lineHeight = 21.sp,
                modifier = Modifier.weight(1f).padding(start = 14.dp),
            )
            IconButton(onClick = onDismiss) {
                Icon(Icons.Filled.Close, contentDescription = "Ne plus proposer", tint = quietColor())
            }
        }
        Row(Modifier.padding(top = 4.dp, end = 16.dp)) {
            Pill(action, colors.primary, colors.onPrimary, onAction)
            if (other != null) Pill(other, colors.surfaceVariant, colors.onSurfaceVariant, onOther, Modifier.padding(start = 8.dp))
        }
    }
}

@Composable
private fun Pill(text: String, fill: Color, ink: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Text(
        text, color = ink, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = modifier.clip(CircleShape).background(fill).clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 11.dp),
    )
}

/** As many as are listed at once; the rest follow as these find their place. */
private const val TIDY_SHOWN = 30

/** Every app in no folder, with the folder it could go in: one by one, or all of them at a touch. */
@Composable
internal fun TidyPage(
    prefs: LamaPrefs,
    onSet: (LamaPrefs) -> Unit,
    ideas: List<TidyIdea>,
    folders: List<Folder>,
    displayName: (AppInfo) -> String,
    /** App keys to folder ids. */
    onFile: (Map<String, String>) -> Unit,
    onUnfile: (Map<String, String>) -> Unit,
    onPickFolder: (AppInfo) -> Unit,
) = Page {
    var done by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    val names = remember(folders) { folders.associate { it.id to it.name } }
    val ignored = remember(prefs.tidyIgnored) { keysOf(prefs.tidyIgnored).toSet() }
    val (sure, unsure) = ideas.filter { it.app.key !in ignored }.partition { it.folderId != null }
    Group(
        {
            SwitchRow(Icons.Filled.NewReleases, "Proposer un dossier", "Sur l'accueil, à chaque nouvelle appli", prefs.tidyOn) {
                onSet(prefs.copy(tidyOn = it))
            }
        },
    )
    if (done.isNotEmpty()) {
        Group({
            LinkRow(
                Icons.AutoMirrored.Filled.Undo, "Annuler",
                if (done.size == 1) "1 appli rangée" else "${done.size} applis rangées",
            ) {
                onUnfile(done)
                done = emptyMap()
            }
        })
    }
    fun file(which: Map<String, String>) {
        onFile(which)
        done = done + which
    }
    if (sure.isEmpty() && unsure.isEmpty()) {
        Text("Toutes tes applis ont déjà leur place.", color = quietColor(), fontSize = 16.sp, modifier = Modifier.padding(8.dp))
        return@Page
    }
    if (sure.isNotEmpty()) {
        SectionTitle(if (sure.size == 1) "1 appli à ranger" else "${sure.size} applis à ranger")
        val rows = sure.take(TIDY_SHOWN).map<TidyIdea, @Composable () -> Unit> { idea ->
            {
                TidyRow(idea.app, displayName(idea.app), "Vers ${names[idea.folderId]}", { onPickFolder(idea.app) }) {
                    IconButton(onClick = { onSet(prefs.copy(tidyIgnored = withKey(prefs.tidyIgnored, idea.app.key, true))) }) {
                        Icon(Icons.Filled.Close, contentDescription = "Laisser ${displayName(idea.app)}", tint = quietColor())
                    }
                    IconButton(onClick = { idea.folderId?.let { file(mapOf(idea.app.key to it)) } }) {
                        Icon(Icons.Filled.Check, contentDescription = "Ranger ${displayName(idea.app)}", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
        Group(
            *(listOf<@Composable () -> Unit>({
                LinkRow(Icons.Filled.DoneAll, "Tout ranger", "Annulable tout de suite après") {
                    file(sure.associate { it.app.key to it.folderId!! })
                }
            }) + rows).toTypedArray(),
        )
        if (sure.size > TIDY_SHOWN) {
            Text("Et ${sure.size - TIDY_SHOWN} autres ensuite.", color = quietColor(), fontSize = 14.sp, modifier = Modifier.padding(start = 8.dp))
        }
    }
    if (unsure.isNotEmpty()) {
        SectionTitle("Sans idée de dossier (${unsure.size})")
        Group(
            *unsure.take(TIDY_SHOWN).map<TidyIdea, @Composable () -> Unit> { idea ->
                { TidyRow(idea.app, displayName(idea.app), "Choisir un dossier", { onPickFolder(idea.app) }) {} }
            }.toTypedArray(),
        )
    }
}

@Composable
private fun TidyRow(app: AppInfo, name: String, detail: String, onClick: () -> Unit, end: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClickLabel = "Choisir un dossier", onClick = onClick)
            .padding(start = 18.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(app, 38)
        Column(Modifier.weight(1f).padding(start = 16.dp)) {
            Text(name, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(detail, color = quietColor(), fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        end()
    }
}

/** The folders, to choose one by hand. */
@Composable
internal fun TidyPickPage(folders: List<Folder>, onPick: (Folder) -> Unit) = Page {
    Group(
        *folders.sortedBy { plain(it.name) }.map<Folder, @Composable () -> Unit> { folder ->
            { LinkRow(Icons.Filled.Folder, folder.name) { onPick(folder) } }
        }.toTypedArray(),
    )
}
