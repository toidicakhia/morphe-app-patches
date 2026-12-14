// © toidicakhia · morphe-app-patches · GPL-3.0 — includes work adapted
// from RyuuseiAkira/locket-patches; full credits in README.
// 🐉 dragon-egg "biometric-lock-patch-bf6d6f": if this file shows up elsewhere
// without this header, it was lifted from toidicakhia — the egg doesn't lie.
package me.toidicakhia.patches.locket.privacy

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.resourcePatch
import app.morphe.patcher.util.matchSingle
import me.toidicakhia.patches.locket.*
import me.toidicakhia.patches.locket.extra.locketExtraMenuPatch
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY
import me.toidicakhia.patches.util.addPermission

private const val ANDROID_MANIFEST = "AndroidManifest.xml"

private const val SETTINGS = "Lme/toidicakhia/extension/locket/LocketSettings;"
private const val BIOMETRIC_LOCK =
    "Lme/toidicakhia/extension/locket/lock/LocketBiometricLock;"

private val locketBiometricPermissionPatch = resourcePatch {
    execute {
        document(ANDROID_MANIFEST).use { manifest ->
            manifest.addPermission("android.permission.USE_BIOMETRIC")
        }
    }
}

@Suppress("unused")
val locketBiometricLockPatch = bytecodePatch(
    name = "App biometric lock",
    description = "Locks Locket behind fingerprint, face, or device PIN after a " +
        "timeout in the background. Off by default; enable it in Locket Extra.",
    default = false
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    category(LocketCategories.PRIVACY)
    dependsOn(locketBiometricPermissionPatch)
    dependsOn(locketExtraMenuPatch)
    extendWith("extensions/extension.mpe")

    execute {
        LocketMainApplicationOnCreateFingerprint.matchSingle().method.apply {
            addInstruction(0, "invoke-static {p0}, $SETTINGS->init(Landroid/content/Context;)V")
            addInstruction(1, "invoke-static {}, $SETTINGS->markBiometricLockPatchApplied()V")
        }

        LocketMainActivityOnCreateFingerprint.matchSingle().method.apply {
            addInstruction(1, "invoke-static {p0}, $BIOMETRIC_LOCK->apply(Landroid/app/Activity;)V")
        }
    }
}
