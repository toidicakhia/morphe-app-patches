// patches/src/main/kotlin/me/toidicakhia/patches/locket/misc/ScheduledLocketQueuePatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / Scheduled Locket Queue & 1-Tap AlarmManager Reminder Receiver

package me.toidicakhia.patches.locket.misc

import org.w3c.dom.Element

import app.morphe.patcher.patch.resourcePatch

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import me.toidicakhia.patches.locket.camera.liveCameraFiltersPatch
import me.toidicakhia.patches.locket.network.locketSpoofFirebaseCertPatch
import me.toidicakhia.patches.locket.settings.locketSettingsMenuPatch
import me.toidicakhia.patches.locket.shared.Constants.CATEGORY_SYSTEM_TOOLS
import me.toidicakhia.patches.locket.shared.Constants.COMPATIBILITY_LOCKET
import me.toidicakhia.patches.locket.shared.LOCKET_SCHEDULE_RECEIVER_NAME
import me.toidicakhia.patches.locket.shared.PatchFeatureId
import me.toidicakhia.patches.locket.shared.PatchOptionId
import me.toidicakhia.patches.locket.shared.applyPatchDefaultInMainApplication
import me.toidicakhia.patches.locket.shared.ensureReceiverWithAction
import me.toidicakhia.patches.locket.shared.markFeatureAppliedInMainApplication

/**
 * Registers `LocketScheduleReceiver` in `AndroidManifest.xml` and unlocks Studio #28
 * (`LocketScheduleDialog` + `LocketScheduleStore`) for scheduling photos & captions with rich
 * `BigPictureStyle` reminders and 1-tap camera staging + caption clipboard copy.
 */
@Suppress("unused")
internal val scheduledLocketQueuePatchManifestPatch = resourcePatch {
    compatibleWith(COMPATIBILITY_LOCKET)
    execute {
        document("AndroidManifest.xml").use { document ->
            val application = document.getElementsByTagName("application").item(0) as? Element
                ?: throw PatchException("AndroidManifest.xml does not contain an <application> element.")
            application.ensureReceiverWithAction(
                receiverName = LOCKET_SCHEDULE_RECEIVER_NAME,
                actionName = "me.toidicakhia.extension.patchesui.ACTION_SCHEDULE_FIRE",
                exported = false,
            )
        }
    }
}

val scheduledLocketQueuePatch = bytecodePatch(
    name = "Scheduled Locket Queue & 1-Tap Reminders",
    description = "Schedule photos & captions for exact times (00:00, 23:00, or daily streak guard) with BigPicture notifications that auto-copy captions and stage the photo in 1 tap (Studio #28). [Toggle in Settings: Live]",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_SYSTEM_TOOLS)

    dependsOn(scheduledLocketQueuePatchManifestPatch, locketSpoofFirebaseCertPatch, locketSettingsMenuPatch, liveCameraFiltersPatch)

    execute {
        markFeatureAppliedInMainApplication(PatchFeatureId.SCHEDULED_LOCKET_QUEUE)
        applyPatchDefaultInMainApplication(PatchOptionId.SCHEDULE_AUTO_COPY_CAPTION, "true")

    }
}
