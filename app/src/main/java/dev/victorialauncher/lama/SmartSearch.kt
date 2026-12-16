// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.lama

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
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
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.Normalizer

data class Contact(val id: Long, val lookup: String, val name: String, val number: String?)

/** A screen of the phone's settings, and the words someone would look for it by. */
data class PhoneSetting(val title: String, val action: String, val words: String = "")

val PHONE_SETTINGS = listOf(
    PhoneSetting("Wi-Fi", Settings.ACTION_WIFI_SETTINGS, "internet reseau connexion"),
    PhoneSetting("Bluetooth", Settings.ACTION_BLUETOOTH_SETTINGS, "casque ecouteurs enceinte"),
    PhoneSetting("Données mobiles", Settings.ACTION_DATA_ROAMING_SETTINGS, "itinerance 4g 5g reseau forfait"),
    PhoneSetting("Partage de connexion", "android.settings.TETHER_SETTINGS", "hotspot point acces"),
    PhoneSetting("Mode Avion", Settings.ACTION_AIRPLANE_MODE_SETTINGS, "vol"),
    PhoneSetting("NFC", Settings.ACTION_NFC_SETTINGS, "sans contact paiement"),
    PhoneSetting("VPN", Settings.ACTION_VPN_SETTINGS, "reseau prive"),
    PhoneSetting("Affichage", Settings.ACTION_DISPLAY_SETTINGS, "ecran luminosite sombre veille"),
    PhoneSetting("Son et vibreur", Settings.ACTION_SOUND_SETTINGS, "volume sonnerie silencieux"),
    PhoneSetting("Batterie", Intent.ACTION_POWER_USAGE_SUMMARY, "charge energie autonomie"),
    PhoneSetting("Stockage", Settings.ACTION_INTERNAL_STORAGE_SETTINGS, "memoire espace place"),
    PhoneSetting("Applications", Settings.ACTION_MANAGE_ALL_APPLICATIONS_SETTINGS, "applis desinstaller"),
    PhoneSetting("Applis par défaut", Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS, "navigateur accueil launcher"),
    PhoneSetting("Localisation", Settings.ACTION_LOCATION_SOURCE_SETTINGS, "gps position"),
    PhoneSetting("Sécurité", Settings.ACTION_SECURITY_SETTINGS, "empreinte code verrouillage visage"),
    PhoneSetting("Comptes", Settings.ACTION_SYNC_SETTINGS, "synchronisation google"),
    PhoneSetting("Langue", Settings.ACTION_LOCALE_SETTINGS, "francais"),
    PhoneSetting("Clavier", Settings.ACTION_INPUT_METHOD_SETTINGS, "saisie"),
    PhoneSetting("Date et heure", Settings.ACTION_DATE_SETTINGS, "fuseau"),
    PhoneSetting("Accessibilité", Settings.ACTION_ACCESSIBILITY_SETTINGS, "zoom lecture"),
    PhoneSetting("Options pour les développeurs", Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS, "usb debogage adb"),
    PhoneSetting("Mise à jour du téléphone", "android.settings.SYSTEM_UPDATE_SETTINGS", "logiciel android"),
    PhoneSetting("À propos du téléphone", Settings.ACTION_DEVICE_INFO_SETTINGS, "modele version imei"),
)

internal fun plain(s: String): String =
    Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase()

/** Those with a word starting like [query], the ones named so before the ones that only mean it. */
fun settingsFor(query: String): List<PhoneSetting> {
    val q = plain(query.trim())
    if (q.length < 3) return emptyList()
    fun starts(text: String) = plain(text).let { t -> t.startsWith(q) || t.split(' ', '-').any { it.startsWith(q) } }
    val named = PHONE_SETTINGS.filter { starts(it.title) }
    return (named + PHONE_SETTINGS.filter { it !in named && starts(it.words) }).take(3)
}

fun mayReadContacts(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

private fun contactsFor(context: Context, query: String): List<Contact> = runCatching {
    val uri = Uri.withAppendedPath(ContactsContract.Contacts.CONTENT_FILTER_URI, Uri.encode(query.trim()))
    val columns = arrayOf(
        ContactsContract.Contacts._ID, ContactsContract.Contacts.LOOKUP_KEY,
        ContactsContract.Contacts.DISPLAY_NAME_PRIMARY, ContactsContract.Contacts.HAS_PHONE_NUMBER,
    )
    context.contentResolver.query(uri, columns, null, null, "${ContactsContract.Contacts.STARRED} DESC")?.use { c ->
        buildList {
            while (c.moveToNext() && size < 3) {
                val id = c.getLong(0)
                val name = c.getString(2) ?: continue
                add(Contact(id, c.getString(1).orEmpty(), name, if (c.getInt(3) > 0) numberOf(context, id) else null))
            }
        }
    }.orEmpty()
}.getOrDefault(emptyList())

private fun numberOf(context: Context, id: Long): String? =
    context.contentResolver.query(
        ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
        arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
        "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?", arrayOf(id.toString()),
        "${ContactsContract.CommonDataKinds.Phone.IS_SUPER_PRIMARY} DESC",
    )?.use { if (it.moveToFirst()) it.getString(0) else null }

private fun Context.go(intent: Intent) {
    runCatching { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

private fun copy(context: Context, text: String) {
    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Résultat", text))
}

/** Copies the answer to a sum, for the keyboard's own search key. False if [query] is not one. */
fun copySum(context: Context, query: String): Boolean {
    copy(context, calculate(query) ?: return false)
    return true
}

/** The answer to a sum, above everything else. */
@Composable
fun SumResult(query: String, color: Color) {
    val context = LocalContext.current
    val sum = calculate(query) ?: return
    Result(color, { copy(context, sum) }) {
        Column(Modifier.weight(1f)) {
            Text(sum, color = color, fontSize = 30.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("Toucher pour copier", color = color.copy(alpha = 0.75f), fontSize = 13.sp)
        }
        Icon(Icons.Filled.ContentCopy, contentDescription = null, tint = color, modifier = Modifier.padding(12.dp))
    }
}

/** What a search finds besides apps: people, and screens of the settings. */
@Composable
fun SmartResults(
    query: String,
    contacts: Boolean,
    color: Color,
    /** Told what the first result opens, for the keyboard's own key; null when there is none. */
    onFirst: ((() -> Unit)?) -> Unit,
    onLeave: () -> Unit,
) {
    val context = LocalContext.current
    val people by produceState(emptyList<Contact>(), query, contacts) {
        if (!contacts || query.trim().length < 2 || !mayReadContacts(context)) {
            value = emptyList()
            return@produceState
        }
        // Not once per key: what is being typed is only worth looking up when it pauses.
        delay(120)
        value = withContext(Dispatchers.IO) { contactsFor(context, query) }
    }
    val settings = settingsFor(query)
    fun open(person: Contact) {
        context.go(Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.getLookupUri(person.id, person.lookup)))
        onLeave()
    }
    fun open(setting: PhoneSetting) {
        context.go(Intent(setting.action))
        onLeave()
    }
    SideEffect {
        val person = people.firstOrNull()
        val setting = settings.firstOrNull()
        onFirst(if (person != null) ({ open(person) }) else if (setting != null) ({ open(setting) }) else null)
    }
    DisposableEffect(Unit) { onDispose { onFirst(null) } }
    Column(Modifier.fillMaxWidth()) {
        people.forEach { person ->
            Result(color, { open(person) }) {
                Dot(color) { Text(person.name.take(1).uppercase(), color = color, fontSize = 18.sp) }
                Spacer(Modifier.width(14.dp))
                Text(
                    person.name, color = color, fontSize = 17.sp, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                )
                person.number?.let { number ->
                    IconButton(onClick = { context.go(Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", number, null))); onLeave() }) {
                        Icon(Icons.AutoMirrored.Filled.Message, contentDescription = "Message à ${person.name}", tint = color)
                    }
                    IconButton(onClick = { context.go(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null))); onLeave() }) {
                        Icon(Icons.Filled.Call, contentDescription = "Appeler ${person.name}", tint = color)
                    }
                }
            }
        }
        settings.forEach { setting ->
            Result(color, { open(setting) }) {
                Dot(color) { Icon(Icons.Filled.Settings, contentDescription = null, tint = color, modifier = Modifier.size(20.dp)) }
                Spacer(Modifier.width(14.dp))
                Text(setting.title, color = color, fontSize = 17.sp, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Dot(color: Color, content: @Composable () -> Unit) {
    Box(Modifier.size(38.dp).background(color.copy(alpha = 0.16f), CircleShape), contentAlignment = Alignment.Center) { content() }
}

@Composable
private fun Result(color: Color, onClick: () -> Unit, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 3.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(color.copy(alpha = 0.10f))
            .clickable(onClick = onClick)
            .heightIn(min = 58.dp)
            .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}
