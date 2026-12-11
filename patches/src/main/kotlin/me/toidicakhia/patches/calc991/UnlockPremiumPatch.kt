package me.toidicakhia.patches.calc991

import me.toidicakhia.patches.shared.Constants.CALC991_APKS_COMPATIBILITY
import me.toidicakhia.patches.shared.Constants.CALC991_COMPATIBILITY
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.matchSingle

private const val HELPER = "Lme/toidicakhia/extension/calc991/Calc991Helper;"

@Suppress("unused")
val unlockPremiumPatch = bytecodePatch(
    name = "Unlock Premium",
    description = "Unlocks all premium features, removes ads, and bypasses PairIP.",
    default = true
) {
    compatibleWith(CALC991_COMPATIBILITY, CALC991_APKS_COMPATIBILITY)

    extendWith("extensions/extension.mpe")

    execute {
        // ── PairIP ────────────────────────────────────────────────────────────
        // 7.7.8.345 ships the VM-based PairIP variant (no LicenseClient). The
        // generated Application verifies the signing certificate in
        // attachBaseContext(), and the encrypted startup VM program runs from
        // static initializers: it populates the app's encrypted string
        // constants (the app crashes without them) and then verifies the
        // signing certificate and installer. So the startup program must
        // keep running, but it has to see the original values: run it via
        // Calc991Helper.launchStartup(), which installs the PackageManager
        // proxy first (original certificate and Play installer for this
        // package) and swallows any exception the license check throws, so
        // a failure can no longer abort startup. The plain Java signature
        // check is disabled as well.
        PairIpSignatureCheckFingerprint.matchSingle().method.addInstructions(0, "return-void")
        PairIpStartupLaunchFingerprint.matchSingle().method.addInstructions(
            0,
            "invoke-static {}, $HELPER->launchStartup()V"
        )

        // ── Unlock Premium ────────────────────────────────────────────────────
        // Every premium gate (paid formulas/graphs, premium fonts, history
        // and OCR entry points, calculation limits) and every ad loader
        // (banner, native, interstitial and rewarded) asks the same check,
        // so forcing it to true unlocks the features and suppresses ads.
        // The inverse check is derived from it, so it follows automatically.
        PremiumCheckFingerprint.matchSingle().method.addInstructions(
            0,
            """
                const/4 v0, 0x1
                return v0
            """.trimIndent()
        )

        // The settings version line reads the license file directly to show
        // "Purchased"/"Free"; report a valid license there as well.
        LicenseFileCheckFingerprint.matchSingle().method.addInstructions(
            0,
            """
                const/4 v0, 0x1
                return v0
            """.trimIndent()
        )
    }
}
