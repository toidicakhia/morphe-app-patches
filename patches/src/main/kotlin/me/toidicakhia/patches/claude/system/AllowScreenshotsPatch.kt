/*
 * Copyright (C) 2026 hxreborn
 * SPDX-License-Identifier: GPL-3.0-only
 */
package me.toidicakhia.patches.claude.system

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.returnEarly
import com.android.tools.smali.dexlib2.AccessFlags
import me.toidicakhia.patches.shared.Constants.CLAUDE_COMPATIBILITY

/**
 * Hides the activity from the recents preview: sets
 * `setRecentsScreenshotEnabled(false)` (or the hidden
 * `setDisablePreviewScreenshots` fallback pre-API 33). The patch forces
 * the enabled argument to true.
 */
private object SetRecentsScreenshotEnabledFingerprint : Fingerprint(
    definingClass = "Lk56/c2;",
    name = "J",
    parameters = listOf(
        "Landroid/app/Activity;",
        "Z",
    ),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    strings = listOf("app_switcher_card_hidden_switch_failed")
)

/**
 * Adds an invisible 1x1 FLAG_SECURE window over the activity on
 * API 31–33 (in addition to hiding the preview) so Android cannot store a
 * snapshot of the screen in the app switcher. No-oping it leaves only
 * the preview toggle, which the sibling fingerprint forces on.
 */
private object AddSecureWindowFingerprint : Fingerprint(
    definingClass = "Lk56/c2;",
    name = "K",
    parameters = listOf("Landroid/app/Activity;"),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
    strings = listOf("app_switcher_card_secure_window_failed")
)

@Suppress("unused")
val claudeAllowScreenshotsPatch = bytecodePatch(
    name = "Allow screenshots",
    description = "Allows screenshots/screen recording and shows Claude in the " +
        "recents preview instead of blanking it with a secure window.",
    default = false
) {
    compatibleWith(CLAUDE_COMPATIBILITY)

    execute {
        AddSecureWindowFingerprint.match().method.returnEarly()

        // static (Activity, boolean): p0 = activity, p1 = enabled flag.
        SetRecentsScreenshotEnabledFingerprint.match().method.addInstructions(
            0,
            "const/4 p1, 0x1"
        )
    }
}
