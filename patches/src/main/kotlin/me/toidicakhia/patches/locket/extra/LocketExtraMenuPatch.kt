package me.toidicakhia.patches.locket.extra

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.matchSingle
import me.toidicakhia.patches.locket.*
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val EXTRA_MENU_ENTRY = "Lme/toidicakhia/extension/locket/extra/LocketExtraEntry;"

/**
 * Installs the Locket Extra floating button in the host activity and enables
 * the native Extra dialog.
 *
 * <p>Locket 2.2.0 renders its settings with Jetpack Compose, so the extra
 * settings row used by the React Native build no longer has a place to live.
 * Instead, `LocketExtraEntry.install` adds a small floating button over the
 * activity content; tapping it opens the same native Extra dialog. The
 * `com.locket.locket://x/extras` deep link is still intercepted in
 * `onNewIntent` as a fallback entry point.
 */
@Suppress("unused")
internal val locketExtraMenuPatch = bytecodePatch(
    description = "Adds a floating button that opens the Locket Extra menu with the Gold " +
        "runtime switches, camera capture mode, JPEG quality, a pause control and a " +
        "restart action."
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    extendWith("extensions/extension.mpe")

    execute {
        // MainActivity.onResume starts with super.onResume(), so install after it.
        LocketMainActivityOnResumeFingerprint.matchSingle().method.addInstruction(
            1,
            "invoke-static {p0}, $EXTRA_MENU_ENTRY->install(Landroid/app/Activity;)V"
        )

        // Insert before super so the handler can clear the deep-link data and
        // stop Locket's own deep-link handling from also consuming the
        // synthetic com.locket.locket:// URL.
        LocketMainActivityOnNewIntentFingerprint.matchSingle().method.addInstruction(
            0,
            "invoke-static {p0, p1}, $EXTRA_MENU_ENTRY->handleIntent(Landroid/app/Activity;Landroid/content/Intent;)V"
        )
    }
}
