package me.toidicakhia.patches.azota

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class RemoveAppLeaveWatcherPatchTest {
    @Test
    fun `patch metadata targets Azota Student 9_7_2`() {
        assertEquals("Remove app-leave watcher", removeAppLeaveWatcherPatch.name)
        assertTrue(removeAppLeaveWatcherPatch.default)

        val compat = assertNotNull(removeAppLeaveWatcherPatch.compatibility)
            .single { it.packageName == AzotaConstants.PACKAGE_NAME }
        assertTrue(compat.targets.any { it.version == AzotaConstants.VERSION_NAME })
    }

    @Test
    fun `ANTI_WATCHER_JS is smali safe and blocks leave signals`() {
        assertFalse(ANTI_WATCHER_JS.contains('"'), "must not contain double quotes")
        assertFalse(ANTI_WATCHER_JS.contains('\\'), "must not contain backslashes")
        assertFalse(ANTI_WATCHER_JS.contains('\n'), "must not contain LF")
        assertFalse(ANTI_WATCHER_JS.contains('\r'), "must not contain CR")
        assertFalse(ANTI_WATCHER_JS.contains("onWindowBlur"), "must replace onWindowBlur handler")

        assertTrue(ANTI_WATCHER_JS.contains("visibilityState"))
        assertTrue(ANTI_WATCHER_JS.contains("hidden"))
        assertTrue(ANTI_WATCHER_JS.contains("hasFocus"))
        assertTrue(ANTI_WATCHER_JS.contains("visibilitychange"))
        assertTrue(ANTI_WATCHER_JS.contains("pagehide"))
        assertTrue(ANTI_WATCHER_JS.contains("freeze"))
        assertTrue(ANTI_WATCHER_JS.contains("blur"))
        assertTrue(ANTI_WATCHER_JS.contains("focusout"))
    }
}
