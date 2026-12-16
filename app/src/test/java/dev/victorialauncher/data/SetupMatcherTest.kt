// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SetupMatcherTest {

    private val installed = listOf(
        SetupCandidate("a", "YT Music", "com.google.music"),
        SetupCandidate("b", "Yt Music", "app.other.music"),
        SetupCandidate("c", "Wallet", "com.google.wallet"),
        SetupCandidate("d", "Wallet", "com.samsung.wallet"),
        SetupCandidate("e", "Mon compte retraite", "fr.retraite"),
        SetupCandidate("f", "Échecs", "com.chess"),
    )

    @Test
    fun `labels that differ only by case stay apart`() {
        assertEquals(listOf("b"), matchSetupApp(SetupApp("Yt Music"), installed))
    }

    @Test
    fun `a package tells two apps of one name apart`() {
        assertEquals(listOf("d"), matchSetupApp(SetupApp("Wallet", "com.samsung"), installed))
    }

    @Test
    fun `a shortened label matches what it begins`() {
        assertEquals(listOf("e"), matchSetupApp(SetupApp("Mon compte…"), installed))
    }

    @Test
    fun `accents and case are forgiven`() {
        assertEquals(listOf("f"), matchSetupApp(SetupApp("echecs"), installed))
    }

    @Test
    fun `an app that is not installed is left out`() {
        assertTrue(matchSetupApp(SetupApp("Inconnue"), installed).isEmpty())
    }
}
