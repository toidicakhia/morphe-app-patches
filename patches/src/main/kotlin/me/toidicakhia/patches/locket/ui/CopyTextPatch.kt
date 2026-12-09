// patches/src/main/kotlin/me/toidicakhia/patches/locket/ui/CopyTextPatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / Locket Widget Long-press copy captions & group moment text patch

package me.toidicakhia.patches.locket.ui

import app.morphe.patcher.patch.bytecodePatch
import me.toidicakhia.patches.locket.network.locketSpoofFirebaseCertPatch
import me.toidicakhia.patches.locket.settings.locketSettingsMenuPatch
import me.toidicakhia.patches.locket.shared.Constants.CATEGORY_FEED_PRIVACY
import me.toidicakhia.patches.locket.shared.Constants.COMPATIBILITY_LOCKET
import me.toidicakhia.patches.locket.shared.PatchFeatureId
import me.toidicakhia.patches.locket.shared.hermes.HermesMutation
import me.toidicakhia.patches.locket.shared.markFeatureAppliedInMainApplication
import me.toidicakhia.patches.locket.shared.queueBundleMutations

/**
 * Attachment: `BasicCaptionOverlayWrapperForSentOverlayItem` (sent History moment captions ONLY)
 * and `getBodyText` inside `assets/index.android.bundle` (HBC v96), bridged natively via
 * `LocketBridgeDispatcher`.
 * Mechanism: Attaches passive `onTouchStart` / `onTouchEnd` / `onTouchCancel` observers onto the
 * outer sent-caption `<View>` (never attaching `onLongPress` to `DynamicAnimatedText` or camera
 * caption picker pills, so decoration taps remain instant 0ms!) and extends `getBodyText` so
 * Locket's built-in group message Copy action also copies group moment captions.
 * Constraint: Composes cleanly with `UnlimitedCaptionsPatch` on `BasicCaptionOverlayWrapperForSentOverlayItem`.
 */
@Suppress("unused")
val copyTextPatch = bytecodePatch(
    name = "Long-press copy captions",
    description = "Long-press any moment caption to copy it to your clipboard, and enables copying captions on Group Chat moments from the chat menu. [Toggle in Settings: Live]",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_FEED_PRIVACY)

    dependsOn(locketSpoofFirebaseCertPatch, locketSettingsMenuPatch)

    execute {
        markFeatureAppliedInMainApplication(PatchFeatureId.COPY_TEXT)

        queueBundleMutations(
            "Long-press copy captions",
            HermesMutation.CopyText(configKey = "getBodyText"),
        )
    }
}
