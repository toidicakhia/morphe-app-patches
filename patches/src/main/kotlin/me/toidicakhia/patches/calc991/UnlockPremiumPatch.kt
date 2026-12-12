package me.toidicakhia.patches.calc991

import me.toidicakhia.patches.shared.Constants.CALC991_APKS_COMPATIBILITY
import me.toidicakhia.patches.shared.Constants.CALC991_COMPATIBILITY
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.matchSingle
import app.morphe.patcher.util.proxy.mutableTypes.encodedValue.MutableStringEncodedValue
import com.android.tools.smali.dexlib2.immutable.value.ImmutableStringEncodedValue
import java.util.Base64

private const val HELPER = "Lme/toidicakhia/extension/calc991/Calc991Helper;"
private const val VM_STRINGS_RESOURCE = "calc991/strings.tsv"

/**
 * String fields that PairIP's startup VM used to populate at runtime. The
 * values were dumped from a working install and are baked into the dex as
 * static field initial values, so the app works without the VM.
 */
private data class VmString(val type: String, val name: String, val value: String)

private fun readVmStrings(): List<VmString> {
    val stream = object {}.javaClass.classLoader.getResourceAsStream(VM_STRINGS_RESOURCE)
        ?: error("Missing patch resource $VM_STRINGS_RESOURCE")
    return stream.bufferedReader(Charsets.UTF_8).useLines { lines ->
        lines.mapNotNull { line ->
            if (line.isBlank()) return@mapNotNull null
            val parts = line.split('\t')
            require(parts.size == 3) { "Malformed VM string row: $line" }
            VmString(
                type = parts[0],
                name = parts[1],
                value = String(Base64.getDecoder().decode(parts[2]), Charsets.UTF_8)
            )
        }.toList()
    }
}

@Suppress("unused")
val unlockPremiumPatch = bytecodePatch(
    name = "Unlock Premium",
    description = "Unlocks all premium features, removes ads, and bypasses PairIP (signature, installer and Play redirect checks).",
    default = true
) {
    compatibleWith(CALC991_COMPATIBILITY, CALC991_APKS_COMPATIBILITY)

    extendWith("extensions/extension.mpe")
    // Synthesized by the PairIP VM at runtime and loaded through
    // InMemoryDexClassLoader. The app's reflective lifecycle handles point at
    // these 16 bridge classes, so they must exist in the APK.
    extendWith("calc991/calc991-bridge.dex")

    execute {
        // ── Restore PairIP VM state ──────────────────────────────────────────
        // The VM used to decrypt and populate the app's static string fields
        // during startup. Bake those values into the dex instead.
        val vmStrings = readVmStrings()
        vmStrings.groupBy { it.type }.forEach { (type, fields) ->
            val mutableClass = mutableClassDefByOrNull(type)
                ?: error("VM string holder not found: $type")
            fields.forEach { entry ->
                val field = mutableClass.fields.firstOrNull { it.name == entry.name }
                    ?: error("VM string field not found: $type->${entry.name}")
                field.initialValue = MutableStringEncodedValue(
                    ImmutableStringEncodedValue(entry.value)
                )
            }
        }

        // PairIP's native VM aborts whenever executeVM() runs from a re-signed
        // APK (SIGSEGV at the end of the VM asset buffer). The startup program
        // is the only one that matters for the calculator UI; the remaining
        // 21 call sites are background/ad-SDK receivers. Neuter the entry
        // point so none of them can reach the native interpreter, and restore
        // the VM-built reflective Method handles instead.
        PairIpVmInvokeFingerprint.matchSingle().method.addInstructions(
            0,
            """
                const/4 v0, 0x0
                return-object v0
            """.trimIndent()
        )

        PairIpStartupLaunchFingerprint.matchSingle().method.addInstructions(
            0,
            "invoke-static {}, $HELPER->initVmState()V"
        )

        // ── PairIP ────────────────────────────────────────────────────────────
        // The generated Application verifies the signing certificate in
        // attachBaseContext(). A repacked APK is signed with a different key,
        // so disable the Java check. initVmState() is idempotent and makes
        // sure the reflective handles exist even if the factory class never
        // triggered StartupLauncher in this process.
        PairIpSignatureCheckFingerprint.matchSingle().method.addInstructions(
            0,
            """
                invoke-static {}, $HELPER->initVmState()V
                return-void
            """.trimIndent()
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
