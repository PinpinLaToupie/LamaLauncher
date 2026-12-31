// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.lama

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.victorialauncher.BuildConfig
import dev.victorialauncher.data.CrashLog
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** What went wrong last, to be sent by hand. Nothing leaves the phone on its own. */
object Report {
    private const val STORE = "lama_report"
    private const val SEEN = "seen"
    /** Some apps drop a shared text that is longer than this. */
    private const val MAX_CHARS = 40_000

    /** A crash that has been neither sent nor waved away yet. */
    fun unseen(context: Context): Boolean {
        val crash = CrashLog.read(context) ?: return false
        return context.getSharedPreferences(STORE, Context.MODE_PRIVATE).getInt(SEEN, 0) != crash.hashCode()
    }

    fun markSeen(context: Context) {
        val crash = CrashLog.read(context) ?: return
        context.getSharedPreferences(STORE, Context.MODE_PRIVATE).edit().putInt(SEEN, crash.hashCode()).apply()
    }

    fun text(context: Context): String = buildString {
        appendLine("LamaLauncher ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}), ${BuildConfig.FLAVOR}")
        appendLine("Android ${Build.VERSION.RELEASE}, ${Build.MANUFACTURER} ${Build.MODEL}")
        // Freezes and crashes outside our own code leave no trace of ours, only Android's word.
        val ends = ends(context)
        if (ends.isNotEmpty()) {
            appendLine().appendLine("Derniers arrêts :")
            ends.forEach { appendLine(it) }
        }
        CrashLog.read(context)?.let { appendLine().appendLine("Dernier plantage :").append(it) }
    }.take(MAX_CHARS)

    private fun ends(context: Context): List<String> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return emptyList()
        val manager = context.getSystemService(ActivityManager::class.java) ?: return emptyList()
        val date = SimpleDateFormat("dd/MM HH:mm", Locale.FRENCH)
        return runCatching {
            manager.getHistoricalProcessExitReasons(context.packageName, 0, 10).mapNotNull { end ->
                val why = when (end.reason) {
                    ApplicationExitInfo.REASON_CRASH -> "plantage"
                    ApplicationExitInfo.REASON_CRASH_NATIVE -> "plantage natif"
                    ApplicationExitInfo.REASON_ANR -> "appli figée"
                    ApplicationExitInfo.REASON_LOW_MEMORY -> "mémoire pleine"
                    ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "trop de ressources"
                    ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> "démarrage raté"
                    else -> return@mapNotNull null
                }
                "${date.format(Date(end.timestamp))} $why ${end.description.orEmpty()}".trim()
            }
        }.getOrDefault(emptyList())
    }

    fun send(context: Context) {
        val share = Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_SUBJECT, "Rapport LamaLauncher")
            .putExtra(Intent.EXTRA_TEXT, text(context))
        runCatching {
            context.startActivity(Intent.createChooser(share, "Envoyer le rapport").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        markSeen(context)
    }
}

@Composable
internal fun ReportPage() = Page {
    val context = LocalContext.current
    var crash by remember { mutableStateOf(CrashLog.read(context)) }
    val report = remember(crash) { Report.text(context) }
    Group(
        *listOfNotNull<@Composable () -> Unit>(
            { LinkRow(Icons.Filled.Share, "Envoyer le rapport", "Par l'appli de ton choix, Claude par exemple") { Report.send(context) } },
            if (crash == null) null else ({
                LinkRow(Icons.Filled.Delete, "Effacer le dernier plantage") {
                    CrashLog.clear(context)
                    crash = null
                }
            }),
        ).toTypedArray(),
    )
    Text(
        (if (crash == null) "Aucun plantage enregistré. " else "") +
            "Le rapport contient la version, le modèle du téléphone et l'erreur, qui peut citer une appli dont le widget est en cause. Jamais tes contacts ni tes messages.",
        color = quietColor(), fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.padding(horizontal = 8.dp),
    )
    SectionTitle("Ce qui sera envoyé")
    SelectionContainer {
        Text(
            report.lines().take(40).joinToString("\n"),
            color = quietColor(), fontSize = 12.sp, lineHeight = 17.sp, fontFamily = FontFamily.Monospace, softWrap = false,
            modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
        )
    }
}
