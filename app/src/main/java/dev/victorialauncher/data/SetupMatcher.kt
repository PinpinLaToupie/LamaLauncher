// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.data

import java.text.Normalizer

/** An app as a setup file names it: by its label, and by package only where two share one. */
data class SetupApp(val label: String, val packagePrefix: String? = null)

/** What matching needs to know about an installed app. */
data class SetupCandidate(val key: String, val label: String, val packageName: String)

private val COMBINING_MARKS = Regex("\\p{Mn}+")

/** A label with accents, case, spacing and punctuation taken out of it. */
private fun plain(label: String): String =
    Normalizer.normalize(label, Normalizer.Form.NFD)
        .replace(COMBINING_MARKS, "")
        .lowercase()
        .filter { it.isLetterOrDigit() }

/**
 * The installed apps [wanted] stands for, or none when it is not on this phone.
 *
 * The label exactly as written wins, because two apps can differ by nothing but case. Only then
 * is it compared loosely, and a label the launcher it was read from had cut short ("Mon comp…")
 * matches whatever begins with it.
 */
fun matchSetupApp(wanted: SetupApp, installed: List<SetupCandidate>): List<String> {
    val pool = wanted.packagePrefix
        ?.let { prefix -> installed.filter { it.packageName.startsWith(prefix) } }
        ?: installed
    val exact = pool.filter { it.label == wanted.label }
    if (exact.isNotEmpty()) return exact.map { it.key }
    val target = plain(wanted.label)
    if (target.isEmpty()) return emptyList()
    val loose = pool.filter { plain(it.label) == target }
    if (loose.isNotEmpty() || !wanted.label.endsWith("…")) return loose.map { it.key }
    return pool.filter { plain(it.label).startsWith(target) }.map { it.key }
}

/** [matchSetupApp] over a whole list, in its order and without repeats. */
fun matchSetupApps(wanted: List<SetupApp>, installed: List<SetupCandidate>): List<String> =
    wanted.flatMap { matchSetupApp(it, installed) }.distinct()
