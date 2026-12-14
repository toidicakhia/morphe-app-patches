/*
 * Copyright (C) 2026 hxreborn
 * SPDX-License-Identifier: GPL-3.0-only
 */
package me.toidicakhia.patches.claude.telemetry

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.returnEarly
import com.android.tools.smali.dexlib2.AccessFlags
import me.toidicakhia.patches.shared.Constants.CLAUDE_COMPATIBILITY

/**
 * Sift device-fingerprinting bootstrap, called once from
 * `ClaudeApplication.onCreate`. It injects the Sift upload trigger into
 * the app-events holder and registers the Sift lifecycle collector,
 * which gathers device signals (root/emulator artefacts, VPN transport,
 * system proxy, ADB state, SIM state, installer, Android ID, …) and
 * uploads them for server-side risk scoring. No-oping the bootstrap
 * keeps the holder field at its null default and the collector
 * unregistered, so no fingerprint events are produced.
 */
private object SiftInitFingerprint : Fingerprint(
    definingClass = "Lj70/l;",
    name = "D",
    parameters = listOf(
        "Lcom/anthropic/claude/application/ClaudeApplication;",
        "Lg16/m;",
    ),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC, AccessFlags.FINAL)
)

@Suppress("unused")
val claudeDisableSiftFingerprintingPatch = bytecodePatch(
    name = "Disable Sift device fingerprinting",
    description = "Stops collection and upload of the Sift device fingerprint " +
        "(root/emulator artefacts, VPN and proxy state, ADB, SIM and installer signals).",
    default = false
) {
    compatibleWith(CLAUDE_COMPATIBILITY)

    execute {
        SiftInitFingerprint.match().method.returnEarly()
    }
}
