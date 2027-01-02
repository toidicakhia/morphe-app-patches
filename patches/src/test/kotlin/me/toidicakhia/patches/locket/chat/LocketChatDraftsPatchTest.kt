/*
 * Copyright (C) 2026 toidicakhia
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package me.toidicakhia.patches.locket.chat

import me.toidicakhia.patches.locket.extra.locketExtraMenuPatch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LocketChatDraftsPatchTest {
    @Test
    fun `patch is opt in and depends on the Locket Extra menu`() {
        assertEquals("Save chat drafts", locketChatDraftsPatch.name)
        assertFalse(locketChatDraftsPatch.default)
        assertTrue(locketExtraMenuPatch in locketChatDraftsPatch.dependencies)
    }
}
