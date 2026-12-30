package me.toidicakhia.patches.quickedit

import app.morphe.patcher.patch.*

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.util.matchSingle
import app.morphe.patcher.util.returnEarly
import me.toidicakhia.patches.shared.Constants.QUICKEDIT_COMPATIBILITY

private val FINISH_ACTIVITY_SMALI =
    """
    invoke-virtual {p1}, Landroid/app/Activity;->finish()V
    return-void
    """.trimIndent()

@Suppress("unused")
val quickEditRemoveAdsPatch = patch(name = "Remove ads",
    description = "Removes the banner, native, interstitial and app-open ads along with the Google consent prompt.",
    default = true) {
    compatibleWith(QUICKEDIT_COMPATIBILITY)

    execute {
        // Banner strip: the AdView is built here and attached to the editor.
        QuickEditBannerPlayerFingerprint.matchSingle().method.returnEarly()

        // Native ad request (file list, save dialog).
        QuickEditNativeAdLoadFingerprint.matchSingle().method.returnEarly()

        // Anchor/rect AdView request.
        QuickEditRectAdLoadFingerprint.matchSingle().method.returnEarly()

        // Exit confirmation ad dialog. Both exit paths (VQ.b callers) return right
        // after it, so replacing the dialog with a no-op would leave Exit unable
        // to close the app; close the activity directly instead.
        QuickEditNativeAdDialogFingerprint.matchSingle().method.addInstructions(0, FINISH_ACTIVITY_SMALI)

        // Native/rect selector and its cooldown state.
        QuickEditNativeAdSelectorFingerprint.matchSingle().method.returnEarly()

        // App-open ad preloaded when the app comes back to the foreground.
        QuickEditAppOpenAdPreloadFingerprint.matchSingle().method.returnEarly()
        QuickEditAppOpenAdShowFingerprint.matchSingle().method.returnEarly()

        // Interstitial ad shown after saving or leaving with unsaved text.
        QuickEditInterstitialAdLoadFingerprint.matchSingle().method.returnEarly()
        QuickEditInterstitialAdShowFingerprint.matchSingle().method.returnEarly(false)

        // Google UMP consent form, only needed when ads are requested.
        QuickEditConsentPromptFingerprint.matchSingle().method.returnEarly()
    }
}
