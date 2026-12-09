// patches/src/main/kotlin/me/toidicakhia/patches/locket/misc/MemoriesCalendarAndFavoritesPatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / Monthly Memories Heatmap Calendar, Favorites Vault & Streak Guard

package me.toidicakhia.patches.locket.misc

import org.w3c.dom.Element

import app.morphe.patcher.patch.resourcePatch

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.booleanOption
import app.morphe.patcher.patch.intOption
import app.morphe.patcher.patch.bytecodePatch
import me.toidicakhia.patches.locket.network.locketSpoofFirebaseCertPatch
import me.toidicakhia.patches.locket.settings.locketSettingsMenuPatch
import me.toidicakhia.patches.locket.share.bulkSaveMomentsPatch
import me.toidicakhia.patches.locket.shared.Constants.CATEGORY_SYSTEM_TOOLS
import me.toidicakhia.patches.locket.shared.Constants.COMPATIBILITY_LOCKET
import me.toidicakhia.patches.locket.shared.PatchFeatureId
import me.toidicakhia.patches.locket.shared.PatchOptionId
import me.toidicakhia.patches.locket.shared.applyPatchDefaultInMainApplication
import me.toidicakhia.patches.locket.shared.ensureReceiver
import me.toidicakhia.patches.locket.shared.markFeatureAppliedInMainApplication

private const val LOCKET_STREAK_ALARM_RECEIVER_NAME = "me.toidicakhia.extension.patchesui.LocketStreakAlarmReceiver"

/**
 * Attachment: Reuses `LocketBulkSaveManager` moment index (via `bulkSaveMomentsPatch`) and
 * registers `LocketMemoriesDialog` (Calendar Heatmap, Offline Favorites ★ Vault & Local Streak Guard).
 * Mechanism: 100% offline/non-root calendar visualization, permanent local favorites pinning, and
 * evening Streak Guard local notifications when today has no posted moment.
 */
@Suppress("unused")
internal val memoriesCalendarAndFavoritesPatchManifestPatch = resourcePatch {
    compatibleWith(COMPATIBILITY_LOCKET)
    execute {
        document("AndroidManifest.xml").use { document ->
            val application = document.getElementsByTagName("application").item(0) as? Element
                ?: throw PatchException("AndroidManifest.xml does not contain an <application> element.")
            application.ensureReceiver(LOCKET_STREAK_ALARM_RECEIVER_NAME, exported = false)
        }
    }
}

val memoriesCalendarAndFavoritesPatch = bytecodePatch(
    name = "Memories calendar, Favorites & Streak Guard",
    description = "Adds a monthly photo heatmap calendar, offline pinned Favorites album (immune to remote deletes) and local evening Streak Guard reminders. [Toggle in Settings: Live]",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_SYSTEM_TOOLS)

    dependsOn(memoriesCalendarAndFavoritesPatchManifestPatch, locketSpoofFirebaseCertPatch, locketSettingsMenuPatch, bulkSaveMomentsPatch)

    val streakGuardEnabled by booleanOption(
        key = "streakGuardEnabled",
        default = false,
        title = "Enable local daily Streak Guard reminder",
        description = "Sends a local evening notification if no Locket has been posted today.",
        required = false,
    )

    val streakGuardHour by intOption(
        key = "streakGuardHour",
        default = 22,
        title = "Streak Guard reminder hour (24h)",
        description = "Evening hour (18..23) to check and notify if today's streak is still open.",
        required = false,
    ) { value -> value != null && value in 18..23 }

    execute {
        markFeatureAppliedInMainApplication(PatchFeatureId.MEMORIES_CALENDAR_FAVORITES)
        val resolvedHour = (streakGuardHour ?: 22).coerceIn(18, 23)
        applyPatchDefaultInMainApplication(PatchOptionId.STREAK_GUARD_ENABLED, (streakGuardEnabled ?: false).toString())
        applyPatchDefaultInMainApplication(PatchOptionId.STREAK_GUARD_HOUR, resolvedHour.toString())

    }
}
