// patches/src/main/kotlin/me/toidicakhia/patches/locket/ui/FullResAvatarSavePatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / Locket Widget Full-resolution avatar viewer & gallery save patch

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
 * Attachment: `AvatarV2InnerCircle` inside `assets/index.android.bundle` (HBC v96), bridged to
 * `LocketAvatarDialog` via `LocketBridgeDispatcher`.
 * Mechanism: Wraps the `profile_picture_url` `FastImage` element in a passive
 * `<View onTouchStart=...>` that never claims React Native's JS touch responder, so parent
 * `TouchableOpacity` / `Pressable` short-tap handlers (Settings avatar, friend rows, chat headers)
 * stay 100% intact. `LocketBridgeDispatcher.onActivityTouch` passively observes
 * `MainActivity.dispatchTouchEvent` and opens `LocketAvatarDialog` only after a clean 520 ms hold
 * with <14 dp finger movement (Save to Gallery via `MediaStore` + Copy URL).
 * Constraint: Live toggleable in `Locket Patches` Settings (`LocketBridgeDispatcher` gates live).
 */
@Suppress("unused")
val fullResAvatarSavePatch = bytecodePatch(
    name = "Full-res avatar viewer & save",
    description = "Long-press any profile avatar in chats, headers, or friend lists to preview it in full resolution and save it to Pictures/Locket. [Toggle in Settings: Live]",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_FEED_PRIVACY)

    dependsOn(locketSpoofFirebaseCertPatch, locketSettingsMenuPatch)

    execute {
        markFeatureAppliedInMainApplication(PatchFeatureId.FULL_RES_AVATAR_SAVE)

        queueBundleMutations(
            "Full-res avatar viewer & save",
            HermesMutation.FullResAvatarSave,
        )
    }
}
