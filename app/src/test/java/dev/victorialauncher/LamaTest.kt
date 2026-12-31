// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher

import dev.victorialauncher.lama.tintFrom
import dev.victorialauncher.lama.suggestFolder
import dev.victorialauncher.lama.contrast
import dev.victorialauncher.lama.Task
import dev.victorialauncher.lama.FolderTraits
import dev.victorialauncher.lama.AppTraits
import dev.victorialauncher.lama.BUILT_IN_THEMES
import dev.victorialauncher.lama.Habits
import dev.victorialauncher.lama.SwipeTarget
import dev.victorialauncher.lama.calculate
import dev.victorialauncher.lama.countdown
import dev.victorialauncher.lama.keepOwn
import dev.victorialauncher.lama.MyWidget
import dev.victorialauncher.lama.clockOf
import dev.victorialauncher.lama.countdownTo
import dev.victorialauncher.lama.moveKey
import dev.victorialauncher.lama.myWidgetsFromJson
import dev.victorialauncher.lama.withWidget
import dev.victorialauncher.lama.keysOf
import dev.victorialauncher.lama.withKey
import dev.victorialauncher.lama.parseRelease
import dev.victorialauncher.lama.settingsFor
import dev.victorialauncher.lama.swipesFromJson
import dev.victorialauncher.lama.swipesToJson
import dev.victorialauncher.lama.themesFromJson
import dev.victorialauncher.lama.themesToJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class LamaTest {
    @Test
    fun sums() {
        assertEquals("54", calculate("45*1,2"))
        assertEquals("54", calculate("45 x 1.2 ="))
        assertEquals("7", calculate("1+2*3"))
        assertEquals("9", calculate("(1+2)*3"))
        assertEquals("64", calculate("80-20%"))
        assertEquals("16", calculate("80*20%"))
        assertEquals("0,3", calculate("0,1+0,2"))
        assertEquals("0,33333333", calculate("1/3"))
        assertEquals("-4", calculate("-2^2"))
        assertEquals("-6", calculate("3*-2"))
    }

    @Test
    fun notSums() {
        listOf("3", "-3", "waze", "3d", "1/0", "2+", "(", "+", "2048", "x", "9^9^9^9", "1.2.3+1", "06-12a").forEach {
            assertNull(it, calculate(it))
        }
    }

    @Test
    fun releases() {
        val json = """{"tag_name":"lama-190","name":"lama12","body":"x","assets":[
            {"name":"LamaLauncher-leger.apk","browser_download_url":"https://e/l","size":5},
            {"name":"LamaLauncher-complet.apk","browser_download_url":"https://e/c","size":6}]}"""
        assertEquals("https://e/c", parseRelease(json, 189, "complet")!!.apk)
        assertNull(parseRelease(json, 190, "leger"))
        assertNull(runCatching { parseRelease("{}", 1, "leger") }.getOrNull())
        assertNull(parseRelease(json, 189, "autre"))
        assertNull(parseRelease(json.replace("lama-190", "v0.99.3"), 1, "leger"))
    }

    @Test
    fun habitsNeedRepeating() {
        val at = Date()
        var raw = Habits.record(null, "a", at)
        assertTrue(Habits.usual(Habits.parse(raw), at).isEmpty())
        raw = Habits.record(raw, "a", at)
        repeat(3) { raw = Habits.record(raw, "b", at) }
        assertEquals(listOf("b", "a"), Habits.usual(Habits.parse(raw), at))
        repeat(200) { raw = Habits.record(raw, "b", at) }
        assertEquals("b", Habits.usual(Habits.parse(raw), at).first())
        assertTrue(Habits.parse("pas du json").isEmpty())
    }

    @Test
    fun myWidgetsAndMoves() {
        val stored = withWidget("", "a") { it.copy(clock = true, apps = listOf("x", "y"), note = "hé \"là\"") }
        assertEquals(listOf(MyWidget("a", clock = true, apps = listOf("x", "y"), note = "hé \"là\"")), myWidgetsFromJson(stored))
        assertEquals("y", myWidgetsFromJson(withWidget(stored, "a") { it.copy(apps = it.apps - "x") }).single().apps.single())
        assertTrue(myWidgetsFromJson("pas du json").isEmpty())
        assertEquals("b\na\nc", moveKey("a\nb\nc", "a", 1))
        assertEquals("a\nb\nc", moveKey("a\nb\nc", "a", -1))
        assertEquals("c\na\nb", moveKey("a\nb\nc", "c", -5))
        val today = java.time.LocalDate.of(2026, 12, 29)
        val utc = java.time.ZoneOffset.UTC
        fun at(d: Int) = today.plusDays(d.toLong()).atStartOfDay(utc).toInstant().toEpochMilli()
        assertEquals("Aujourd'hui", countdownTo(at(0), today, utc))
        assertEquals("Demain", countdownTo(at(1), today, utc))
        assertEquals("Dans 12 j", countdownTo(at(12), today, utc))
        assertEquals("Il y a 3 j", countdownTo(at(-3), today, utc))
        assertEquals("3:07", clockOf(187_000))
        assertEquals("1:02:09", clockOf(3_729_000))
    }

    @Test
    fun foldersForNewApps() {
        fun app(pkg: String, label: String, category: Int = -1) = AppTraits(pkg, label, category)
        val folders = listOf(
            FolderTraits("jeux", "Jeux", listOf(app("a.b", "Zelda", 0))),
            FolderTraits("crypto", "Crypto", emptyList()),
            FolderTraits("bouffe", "Bouffe", emptyList()),
            FolderTraits("google", "Google", emptyList()),
            FolderTraits("video", "Vidéo", emptyList()),
            FolderTraits("ia", "IA", emptyList()),
            FolderTraits("pokemon", "Pokémon", listOf(app("com.nianticlabs.pokemongo", "Pokémon GO", 0))),
            FolderTraits("clients", "Clients", listOf(app("fr.hognon.app", "Hognon"))),
        )
        fun idea(pkg: String, label: String, category: Int = -1) = suggestFolder(app(pkg, label, category), folders)
        assertEquals("crypto", idea("com.binance.dev", "Binance"))
        assertEquals("bouffe", idea("com.ubercab.eats", "Uber Eats burger"))
        assertEquals("jeux", idea("com.supercell.clashroyale", "Clash Royale", 0))
        assertEquals("video", idea("com.google.android.youtube", "YouTube", 2))
        assertEquals("google", idea("com.google.android.keep", "Keep"))
        assertEquals("ia", idea("com.anthropic.claude", "Claude"))
        assertEquals("pokemon", idea("jp.pokemon.pokemontcgp", "Pokémon TCG Pocket", 0))
        assertEquals("clients", idea("fr.hognon.devis", "Devis"))
        assertNull(idea("com.inconnu.truc", "Truc"))
        assertNull(idea("com.media.aiguille", "Aiguille"))
    }

    @Test
    fun wallpaperColorsStayReadable() {
        assertNull(tintFrom(emptyList()))
        val grounds = listOf(0xFF1B5C93, 0xFFF5F1E8, 0xFF0A0A0A, 0xFFFFFFFF, 0xFFE0A21B, 0xFF7F7F7F, 0xFF2E7D32).map { it.toInt() }
        for (ground in grounds) {
            val tint = tintFrom(listOf(ground, 0xFFD9661F.toInt()))!!
            assertTrue("texte sur ${Integer.toHexString(ground)}", contrast(tint.text, ground) >= 3.0)
            assertTrue("accent sur ${Integer.toHexString(ground)}", contrast(tint.second, ground) >= 3.0)
        }
        assertTrue(tintFrom(listOf(0xFF10101A.toInt(), 0xFFE8E8F4.toInt()))!!.mixed)
        assertTrue(!tintFrom(listOf(0xFF10101A.toInt(), 0xFF1B5C93.toInt()))!!.mixed)
        assertEquals(21.0, contrast(0xFFFFFFFF.toInt(), 0xFF000000.toInt()), 0.01)
    }

    @Test
    fun widgetTasks() {
        val stored = withWidget("", "a") { it.copy(forecast = true, photoAt = 5, tasks = listOf(Task("Pain"), Task("Lait", true))) }
        assertEquals(listOf(MyWidget("a", forecast = true, photoAt = 5, tasks = listOf(Task("Pain"), Task("Lait", true)))), myWidgetsFromJson(stored))
        // As stored before there were tasks.
        assertEquals(listOf(MyWidget("b", clock = true)), myWidgetsFromJson("""[{"id":"b","clock":true}]"""))
    }

    @Test
    fun keptKeys() {
        assertEquals("a\nb", withKey("a", "b", true))
        assertEquals("b\na", withKey("a\nb", "a", true))
        assertEquals("", withKey("a", "a", false))
        assertTrue(keysOf("").isEmpty())
    }

    @Test
    fun countdowns() {
        val m = 60_000L
        assertEquals("dans 25 min", countdown(25 * m, 60 * m, 0))
        assertEquals("dans 3 h", countdown(180 * m, 200 * m, 0))
        assertNull(countdown(20 * 60 * m, 21 * 60 * m, 0))
        assertEquals("en cours", countdown(0, m, 1))
    }

    @Test
    fun phoneSettings() {
        assertEquals("Bluetooth", settingsFor("blue").first().title)
        assertEquals("Batterie", settingsFor("autonomie").first().title)
        assertTrue(settingsFor("wi").isEmpty())
    }

    @Test
    fun themesAndSwipesSurviveStorage() {
        assertEquals(BUILT_IN_THEMES, themesFromJson(themesToJson(BUILT_IN_THEMES)))
        assertTrue(themesFromJson("").isEmpty())
        val mine = BUILT_IN_THEMES.first().copy(clockMain = 0xFF123456.toInt())
        val kept = keepOwn("", mine)
        assertEquals("Mon style 1", themesFromJson(kept).single().name)
        assertEquals(kept, keepOwn(kept, mine))
        assertEquals("", keepOwn("", BUILT_IN_THEMES[2]))
        val swipes = mapOf("a/b" to SwipeTarget("Maison", shortcut = "home"), "c/d" to SwipeTarget("Waze", app = "w"))
        assertEquals(swipes, swipesFromJson(swipesToJson(swipes)))
    }
}
