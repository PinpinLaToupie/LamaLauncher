// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher

import dev.victorialauncher.lama.RECENT_APPS_KEPT
import dev.victorialauncher.lama.withRecent
import org.junit.Assert.assertEquals
import org.junit.Test

class RecentAppsTest {
    @Test
    fun openingAgainMovesToTheFront() {
        assertEquals(listOf("b", "a", "c"), withRecent(listOf("a", "b", "c"), "b"))
    }

    @Test
    fun keepsOnlySoMany() {
        val many = (1..50).map { "$it" }
        assertEquals(RECENT_APPS_KEPT, withRecent(many, "new").size)
        assertEquals("new", withRecent(many, "new").first())
    }
}
