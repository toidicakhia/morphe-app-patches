/*
 * Copyright (C) 2026 toidicakhia
 * SPDX-License-Identifier: GPL-3.0-only
 */
package me.toidicakhia.patches.claude.system

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.*
import com.android.tools.smali.dexlib2.AccessFlags
import me.toidicakhia.patches.shared.Constants.CLAUDE_COMPATIBILITY
import org.w3c.dom.Document
import org.w3c.dom.Element

private const val ANDROID_NS = "http://schemas.android.com/apk/res/android"
private const val WEB_LOGIN_ACTIVITY_CLASS =
    "me.toidicakhia.extension.claude.ClaudeWebLoginActivity"
private const val WEB_LOGIN_ENTRY =
    "Lme/toidicakhia/extension/claude/ClaudeWebLoginActivity;"

/**
 * Google sign-in start (`RX(Context, String)` in 1.261230.19). The method
 * logs "Ignored a Google sign-in start because Google sign-in is off…" and
 * "Google button tap ignored: a sign-in is already under way"; those literals
 * locate it without pinning the obfuscated class name.
 */
private object GoogleSignInStartFingerprint : Fingerprint(
    parameters = listOf("Landroid/content/Context;", "Ljava/lang/String;"),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    strings = listOf(
        "Ignored a Google sign-in start because Google sign-in is off. " +
            "Expected now and then right after it is turned off; frequent " +
            "reports mean a screen still offers it.",
    ),
)

/**
 * Email sign-in submit (`S1(int, Context, String, boolean)` in
 * 1.261230.19). It trims the entered email, checks it contains "@" and sends
 * the magic link request; that shape plus the "@" literal locates it.
 */
private object EmailSignInSubmitFingerprint : Fingerprint(
    parameters = listOf("I", "Landroid/content/Context;", "Ljava/lang/String;", "Z"),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    strings = listOf("@"),
)

private fun addWebLoginActivity(document: Document) {
    val application = document.getElementsByTagName("application").item(0) as? Element
        ?: throw PatchException("Claude Web sign-in: AndroidManifest.xml has no application element")
    for (index in 0 until application.childNodes.length) {
        val child = application.childNodes.item(index) as? Element ?: continue
        if (child.tagName == "activity" &&
            (child.getAttribute("android:name") == WEB_LOGIN_ACTIVITY_CLASS ||
                child.getAttributeNS(ANDROID_NS, "name") == WEB_LOGIN_ACTIVITY_CLASS)
        ) {
            return
        }
    }
    val activity = document.createElement("activity").apply {
        setAttribute("android:name", WEB_LOGIN_ACTIVITY_CLASS)
        setAttribute("android:exported", "false")
        setAttribute("android:launchMode", "singleTop")
        setAttribute("android:configChanges", "orientation|screenSize|screenLayout|keyboardHidden")
        setAttribute("android:windowSoftInputMode", "adjustResize")
        setAttribute("android:theme", "@android:style/Theme.Material.Light.NoActionBar")
    }
    application.appendChild(activity)
}

private fun openWebSignInSmali(contextParam: String): String =
    """
        invoke-static {$contextParam}, $WEB_LOGIN_ENTRY->start(Landroid/content/Context;)V
        return-void
    """.trimIndent()

/**
 * Routes Claude's sign-in buttons to the claude.ai website inside an in-app
 * WebView instead of the native login endpoints.
 *
 * Claude's `/auth/verify_google_mobile` and `/auth/verify_magic_link`
 * endpoints require Play Integrity app recognition tied to Anthropic's
 * signing certificate, which a re-signed build cannot obtain
 * (`missing_client_attestation`). The website login has no such gate, and the
 * app's API calls use the same `sessionKey` cookie the website sets. Once the
 * web page signs in, the extension writes that cookie and the account id into
 * the app's preference files and restarts Claude into the signed-in state.
 */
@Suppress("unused")
val claudeWebSignInPatch = patch(
    name = "Web sign-in",
    description = "Signs in through the claude.ai website in an in-app WebView: the " +
        "login screen's Google button and email continue open the web login, and the " +
        "resulting session cookie is saved as the app's account session. Works on " +
        "re-signed builds where the native sign-in endpoints reject Play Integrity.",
    default = true,
) {
    compatibleWith(CLAUDE_COMPATIBILITY)
    extendWith("extensions/extension.mpe")

    execute {
        document("AndroidManifest.xml").use(::addWebLoginActivity)

        // RX(Context, String): p0 = login manager, p1 = Context.
        GoogleSignInStartFingerprint.match().method.addInstructions(0, openWebSignInSmali("p1"))
        // S1(int, Context, String, boolean): p0 = login manager, p2 = Context.
        EmailSignInSubmitFingerprint.match().method.addInstructions(0, openWebSignInSmali("p2"))
    }
}
