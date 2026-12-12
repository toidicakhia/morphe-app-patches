package me.toidicakhia.patches.calc991

import me.toidicakhia.patches.shared.Constants.CALC991_APKS_COMPATIBILITY
import me.toidicakhia.patches.shared.Constants.CALC991_COMPATIBILITY
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.BytecodePatchContext
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.matchSingle
import app.morphe.patcher.util.proxy.mutableTypes.encodedValue.MutableStringEncodedValue
import com.android.tools.smali.dexlib2.immutable.value.ImmutableStringEncodedValue
import java.util.Base64

private const val HELPER = "Lme/toidicakhia/extension/calc991/Calc991Helper;"
private const val VM_STRINGS_RESOURCE = "calc991/vm-strings.tsv"

/**
 * A static String field that PairIP's startup VM populated at runtime.
 *
 * [value] is stored base64-encoded because the original values contain tabs,
 * newlines, quotes and non-ASCII text. The resource format is one row per
 * field: `class descriptor<TAB>field name<TAB>base64(value)`.
 */
private data class VmString(val type: String, val name: String, val value: String)

private fun readVmStrings(): List<VmString> {
    val stream = VmString::class.java.getResourceAsStream("/$VM_STRINGS_RESOURCE")
        ?: error("Missing patch resource $VM_STRINGS_RESOURCE")
    return stream.bufferedReader(Charsets.UTF_8).useLines { lines ->
        lines.filter { it.isNotBlank() }.map { line ->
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

/**
 * Bakes the VM-populated strings into their dex fields as initial values.
 * This is what lets the app run without the PairIP startup VM.
 */
private fun BytecodePatchContext.bakeVmStrings() {
    readVmStrings().groupBy { it.type }.forEach { (type, fields) ->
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
    extendWith("calc991/vm-bridge.dex")

    execute {
        // The VM used to decrypt and populate the app's static string fields
        // during startup. Bake those values into the dex instead.
        bakeVmStrings()

        // The native interpreter aborts with SIGSEGV whenever executeVM()
        // runs from a re-signed APK. The startup program is the one that
        // mattered; the other 21 call sites are background/ad-SDK receivers.
        // Make the entry point a no-op so none of them can crash the process.
        PairIpVmInvokeFingerprint.matchSingle().method.addInstructions(
            0,
            """
                const/4 v0, 0x0
                return-object v0
            """.trimIndent()
        )

        // libpairipcore.so is only used by executeVM(), which is stubbed
        // above. VMRunner is still initialized from
        // Application.attachBaseContext(), so skip the library load: its
        // 32-bit JNI_OnLoad is a second crash surface on arm32.
        PairIpVmStaticInitFingerprint.matchSingle().method.addInstructions(
            0,
            "return-void"
        )

        // The AppLovin crash reporter is only reachable while the ad SDK
        // initializes, which the premium gate already prevents. Report a
        // load failure anyway so its native library is never loaded and
        // its signal handlers are never installed; the caller treats this
        // exactly like a missing library.
        ApplovinNativeLoadFingerprint.matchSingle().method.addInstructions(
            0,
            """
                const/4 v0, 0x0
                return v0
            """.trimIndent()
        )

        PairIpStartupLaunchFingerprint.matchSingle().method.addInstructions(
            0,
            "invoke-static {}, $HELPER->initVmState()V"
        )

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
