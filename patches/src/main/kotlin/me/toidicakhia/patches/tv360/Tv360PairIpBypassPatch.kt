package me.toidicakhia.patches.tv360

import app.morphe.patcher.patch.*

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.util.matchSingle
import app.morphe.patcher.util.proxy.mutableTypes.encodedValue.MutableStringEncodedValue
import com.android.tools.smali.dexlib2.immutable.value.ImmutableStringEncodedValue
import java.util.Base64
import me.toidicakhia.patches.shared.Constants.TV360_COMPATIBILITY
import me.toidicakhia.patches.shared.bypassPairIpLicenseClient

private const val HELPER = "Lme/toidicakhia/extension/tv360/Tv360Helper;"
private const val VM_STRINGS_RESOURCE = "tv360/vm-strings.tsv"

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
            VmString(type = parts[0], name = parts[1],
                value = String(Base64.getDecoder().decode(parts[2]), Charsets.UTF_8))
        }.toList()
    }
}

/** Bakes the VM-populated strings into their dex fields as initial values. */
private fun bakeVmStrings() {
    readVmStrings().groupBy { it.type }.forEach { (type, entries) ->
        val mutableClass = mutableClassDefByOrNull(type)
            ?: error("VM string holder not found: $type")
        entries.forEach { vmString ->
            val field = mutableClass.fields.firstOrNull { it.name == vmString.name }
                ?: error("VM string field not found: $type->${vmString.name}")
            field.initialValue = MutableStringEncodedValue(
                ImmutableStringEncodedValue(vmString.value),
            )
        }
    }
}

/**
 * TV360 6.7.4 ships PairIP 2.x: a modified `Application` wrapper, a native
 * interpreter (`libpairipcore.so`), a Play licensing client, signature
 * verification and 20 VM-extracted lifecycle methods whose bodies live in the
 * encrypted startup asset. A re-signed APK aborts with SIGSEGV inside
 * libpairipcore.so as soon as the startup program runs, and Play licensing
 * shows its "Get this app from Play" dialog.
 *
 * This patch stubs the licensing client and signature check, makes
 * `VMRunner.invoke` return null without loading libpairipcore.so, bakes the
 * 1,553 VM-populated static strings into the dex, and ships the VM-generated
 * bridge classes as an extra dex so `Tv360Helper.initVmState()` can bind the
 * 20 reflective lifecycle handles before `App` starts.
 */
@Suppress("unused")
val tv360PairIpBypassPatch = patch(
    name = "Bypass PairIP",
    description = "Removes the PairIP VM and Play licensing checks so the re-signed app starts without its signature, installer and \"Get this app from Play\" checks.",
    default = true,
) {
    compatibleWith(TV360_COMPATIBILITY)

    extendWith("extensions/extension.mpe")
    // Synthesized by the PairIP VM at runtime and loaded through
    // InMemoryDexClassLoader. The app's reflective lifecycle handles point at
    // these 20 bridge classes, so they must exist in the APK.
    extendWith("tv360/vm-bridge.dex")

    execute {
        // The VM used to decrypt and populate the app's static string fields
        // during startup. Bake those values into the dex instead.
        bakeVmStrings()

        // Stub the Play licensing client / dialog entry points and make the
        // local installer checks pass.
        bypassPairIpLicenseClient(includeLocalChecks = true, minRequired = 8)

        // The native interpreter aborts with SIGSEGV on a re-signed APK, so
        // the VM entry point returns null instead of executing. The startup
        // state is restored by the helper calls below.
        PairIpVmInvokeFingerprint.matchSingle().method.addInstructions(
            0,
            "const/4 v0, 0x0\nreturn-object v0",
        )

        // Skip loading libpairipcore.so: executeVM() above is its only user.
        PairIpVmStaticInitFingerprint.matchSingle().method.addInstructions(0, "return-void")

        // StartupLauncher.launch runs in App's static initializer and in the
        // PairIP ApplicationComponentFactory hooks. Bind the reflective
        // lifecycle handles there instead of running the VM program.
        PairIpStartupLaunchFingerprint.matchSingle().method.addInstructions(
            0,
            "invoke-static {}, $HELPER->initVmState()V",
        )

        // SignatureCheck.verifyIntegrity is called from PairIP's
        // Application.attachBaseContext before the original Application runs.
        // It would throw SignatureTamperedException on our re-signed APK, so
        // use it as the runtime fallback that installs the VM state.
        PairIpSignatureCheckFingerprint.matchSingle().method.addInstructions(
            0,
            "invoke-static {}, $HELPER->initVmState()V\nreturn-void",
        )
    }
}
