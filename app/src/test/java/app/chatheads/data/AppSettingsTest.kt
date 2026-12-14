package app.chatheads.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppSettingsTest {

    @Test fun allAppsByDefaultTreatsExceptionsAsBlocked() {
        val s = AppSettings(allAppsByDefault = true).toggleApp("a")
        assertFalse(s.isAppEnabled("a"))
        assertTrue(s.isAppEnabled("b"))
    }

    @Test fun allOffTreatsExceptionsAsAllowed() {
        val s = AppSettings().allOff().toggleApp("a")
        assertTrue(s.isAppEnabled("a"))
        assertFalse(s.isAppEnabled("b"))
    }

    @Test fun toggleTwiceRestores() {
        val s = AppSettings()
        assertEquals(s, s.toggleApp("a").toggleApp("a"))
    }

    @Test fun allOnAndAllOffClearExceptions() {
        val s = AppSettings().toggleApp("a").toggleApp("b")
        assertTrue(s.allOn().appExceptions.isEmpty())
        assertTrue(s.allOff().appExceptions.isEmpty())
        assertTrue(s.allOn().isAppEnabled("a"))
        assertFalse(s.allOff().isAppEnabled("a"))
    }

    @Test fun everyPresetMatchesAfterApplying() {
        ThemePresets.forEach { p ->
            val s = AppSettings(dynamicColor = true).withPreset(p)
            assertTrue(p.name, s.matches(p))
            assertEquals(1, ThemePresets.count { s.matches(it) })
        }
    }

    @Test fun defaultsMatchLiquidGlassPreset() {
        assertTrue(AppSettings().matches(ThemePresets.first()))
    }

    @Test fun dynamicColorNeverMatchesPreset() {
        assertFalse(AppSettings().copy(dynamicColor = true).matches(ThemePresets.first()))
    }
}
