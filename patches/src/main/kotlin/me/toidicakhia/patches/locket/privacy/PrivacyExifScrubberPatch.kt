// patches/src/main/kotlin/me/toidicakhia/patches/locket/privacy/PrivacyExifScrubberPatch.kt
// Kotlin / Morphe Patcher (JVM 11, Android API 26) / Lossless Privacy EXIF & GPS Metadata Scrubber on Upload

package me.toidicakhia.patches.locket.privacy
import me.toidicakhia.patches.locket.shared.method

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.booleanOption
import app.morphe.patcher.patch.bytecodePatch
import me.toidicakhia.patches.locket.network.locketSpoofFirebaseCertPatch
import me.toidicakhia.patches.locket.settings.locketSettingsMenuPatch
import me.toidicakhia.patches.locket.shared.Constants.CATEGORY_FEED_PRIVACY
import me.toidicakhia.patches.locket.shared.Constants.COMPATIBILITY_LOCKET
import me.toidicakhia.patches.locket.shared.LOCKET_EXIF_SCRUBBER_CLASS
import me.toidicakhia.patches.locket.shared.PatchFeatureId
import me.toidicakhia.patches.locket.shared.PatchOptionId
import me.toidicakhia.patches.locket.shared.applyPatchDefaultInMainApplication
import me.toidicakhia.patches.locket.shared.markFeatureAppliedInMainApplication
import com.android.tools.smali.dexlib2.AccessFlags

private val storagePutFileForScrubFingerprint = Fingerprint(
    definingClass = "Lio/invertase/firebase/storage/ReactNativeFirebaseStorageModule;",
    name = "putFile",
    parameters = listOf(
        "Ljava/lang/String;",
        "Ljava/lang/String;",
        "Ljava/lang/String;",
        "Lcom/facebook/react/bridge/ReadableMap;",
        "I",
        "Lcom/facebook/react/bridge/Promise;",
    ),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC),
)

/**
 * Attachment: `ReactNativeFirebaseStorageModule.putFile(appName, path, localFilePath, ...)`.
 * Mechanism: Invokes `LocketExifScrubber.scrubBeforeUpload(p3)` right before Firebase Storage reads
 * a local JPEG file so GPS coordinates, device serial numbers, and user comments never leak to
 * remote servers while orientation stays intact.
 */
@Suppress("unused")
val privacyExifScrubberPatch = bytecodePatch(
    name = "Privacy EXIF & GPS scrubber",
    description = "Losslessly strips GPS location coordinates, serial numbers & private EXIF comments from JPEG uploads before sending while keeping orientation. [Toggle in Settings: Live]",
    default = true,
) {
    compatibleWith(COMPATIBILITY_LOCKET)
    category(CATEGORY_FEED_PRIVACY)

    dependsOn(locketSpoofFirebaseCertPatch, locketSettingsMenuPatch)

    val stripCameraModel by booleanOption(
        key = "stripCameraModel",
        default = false,
        title = "Also strip phone make & model",
        description = "Removes camera brand, phone model & software EXIF tags in addition to always scrubbing GPS coordinates.",
        required = false,
    )

    execute {
        markFeatureAppliedInMainApplication(PatchFeatureId.PRIVACY_EXIF_SCRUBBER)
        applyPatchDefaultInMainApplication(
            PatchOptionId.SCRUB_EXIF_CAMERA_MODEL,
            (stripCameraModel ?: false).toString(),
        )

        // putFile(p1=appName, p2=remotePath, p3=localFilePath, p4=metadata, p5=taskId, p6=promise)
        storagePutFileForScrubFingerprint.method.addInstructions(
            0,
            """
                invoke-static/range { p3 .. p3 }, $LOCKET_EXIF_SCRUBBER_CLASS->resolveScrubbedUploadPath(Ljava/lang/String;)Ljava/lang/String;
                move-result-object p3
            """.trimIndent(),
        )
    }
}
