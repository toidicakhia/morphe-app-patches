// © toidicakhia · morphe-app-patches · GPL-3.0 — includes work adapted
// from RyuuseiAkira/locket-patches; full credits in README.
// 🐉 dragon-egg "upload-size-patch-360075": if this file shows up elsewhere
// without this header, it was lifted from toidicakhia — the egg doesn't lie.
package me.toidicakhia.patches.locket.debug

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.matchSingle
import me.toidicakhia.patches.locket.*
import me.toidicakhia.patches.locket.extra.locketExtraMenuPatch
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val SETTINGS = "Lme/toidicakhia/extension/locket/LocketSettings;"
private const val UPLOAD_DEBUG =
    "Lme/toidicakhia/extension/locket/debug/LocketUploadDebug;"

@Suppress("unused")
val locketUploadSizePatch = bytecodePatch(
    name = "Upload size debug",
    description = "Shows the size of the file being uploaded as a toast and in logcat. " +
        "Useful for checking photo/video compression before sending. Off by default; " +
        "enable it in Locket Extra.",
    default = false
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    category(LocketCategories.DEBUG)
    dependsOn(locketExtraMenuPatch)
    extendWith("extensions/extension.mpe")

    execute {
        LocketMainApplicationOnCreateFingerprint.matchSingle().method.apply {
            addInstruction(0, "invoke-static {p0}, $SETTINGS->init(Landroid/content/Context;)V")
            addInstruction(1, "invoke-static {}, $SETTINGS->markUploadDebugPatchApplied()V")
        }

        LocketStoragePutFileFingerprint.matchSingle().method.apply {
            addInstructions(
                0,
                """
                    invoke-virtual {p0}, Ljava/lang/Object;->toString()Ljava/lang/String;
                    move-result-object v0
                    invoke-virtual {p1}, Landroid/net/Uri;->toString()Ljava/lang/String;
                    move-result-object v1
                    invoke-static {v0, v1}, $UPLOAD_DEBUG->onPutFilePath(Ljava/lang/String;Ljava/lang/String;)V
                """.trimIndent()
            )
        }
    }
}
