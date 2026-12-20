package me.toidicakhia.patches.azota

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class AllowScreenshotsPatchTest {
    @Test
    fun `patch metadata targets Azota Student 9_7_2`() {
        assertEquals("Allow screenshots", allowScreenshotsPatch.name)
        assertFalse(allowScreenshotsPatch.default)

        val compat = assertNotNull(allowScreenshotsPatch.compatibility)
            .single { it.packageName == AzotaConstants.PACKAGE_NAME }
        assertTrue(compat.targets.any { it.version == AzotaConstants.VERSION_NAME })
    }
}
