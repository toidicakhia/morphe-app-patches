// patches/src/main/kotlin/me/toidicakhia/patches/locket/privacy/LocalFriendMutePatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / Locket Widget Local friend feed mute patch

package me.toidicakhia.patches.locket.privacy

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
 * Attachment:
 * - HBC (`isVisibleInHistory` `fn#43659`, `resolveCatchUpStack` -> `isEligible` `fn#38919`,
 *   `FriendsProvider` sync `fn#43104`, and `MainNavigator` `CommandChannel` `fn#36102` inside
 *   `assets/index.android.bundle`, HBC v96).
 * - Extension (`LocketFriendMuteStore` + `LocketFriendMuteDialog`): persists per-friend feed mute
 *   flags in `files/locket_patches_friend_mutes.json`, publishes the startup UID array on
 *   `RNFBConfigModule["friendsMinusHidden"]`, and pushes live updates over `CommandChannel` (`"friends"`).
 * Mechanism: Filters moments whose `moment.user` is in `globalThis.hiddenFriendUids` (never
 * filtering `authUserId`) out of History and Catch Up while leaving `FriendsProvider.friendsMinusHidden`
 * recipient pickers and raw `HistoryProvider` storage untouched.
 * Constraint: Master toggle reads startup `RNFBConfigModule["toggleFriendHidden"]` (`Restart`);
 * home-screen widget background updates remain driven by Locket's widget worker / server feed.
 */
@Suppress("unused")
val localFriendMutePatch = bytecodePatch(
    name = "Local friend feed mute",
    description = "Hides chosen friends' moments from your History feed and Catch Up deck locally without unadding or notifying them, while keeping recipient pickers intact. [Toggle in Settings: Restart]",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_FEED_PRIVACY)

    dependsOn(locketSpoofFirebaseCertPatch, locketSettingsMenuPatch)

    execute {
        markFeatureAppliedInMainApplication(PatchFeatureId.LOCAL_FRIEND_MUTE)

        queueBundleMutations(
            "Local friend feed mute",
            HermesMutation.CommandChannel,
            HermesMutation.FriendDirectorySync,
            HermesMutation.LocalFriendMute(
                configKey = "toggleFriendHidden",
                mutedUidsValueKey = "friendsMinusHidden",
            ),
        )
    }
}
