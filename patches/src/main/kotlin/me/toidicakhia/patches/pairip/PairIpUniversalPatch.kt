package me.toidicakhia.patches.pairip

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.*
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod.Companion.toMutable
import app.morphe.patcher.util.proxy.mutableTypes.encodedValue.MutableStringEncodedValue
import app.morphe.patcher.util.returnEarly
import com.android.tools.smali.dexlib2.iface.ClassDef
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodImplementation
import com.android.tools.smali.dexlib2.immutable.value.ImmutableStringEncodedValue
import me.toidicakhia.patches.shared.bypassPairIpLicenseClient

private const val PATCH_NAME = "Bypass PairIP (universal)"

private fun readPairIpAsset(entry: String): ByteArray? = try {
    val file = resourceFile(entry, copy = true)
    if (file.isFile) file.readBytes() else null
} catch (_: Throwable) {
    null
}

/**
 * Finds the PairIP 2.x startup asset and reads its embedded bridge dex.
 *
 * [pairIpStartupProgramName] (from `StartupLauncher.startupProgramName`)
 * points at the exact asset; PairIP also stores other VM programs under
 * random-named top-level assets, so those are scanned as a fallback.
 */
private fun findPairIpBridgeClasses(): List<ClassDef> {
    val candidates = LinkedHashSet<String>()
    pairIpStartupProgramName()?.let { candidates.add("assets/$it") }
    listApkEntries("assets/").forEach { entry ->
        val name = entry.removePrefix("assets/")
        if (!name.contains('/') && PAIRIP_RANDOM_ASSET_NAME.matches(name)) {
            candidates.add(entry)
        }
    }
    for (entry in candidates) {
        val bytes = readPairIpAsset(entry) ?: continue
        val classes = extractPairIpBridgeClasses(bytes)
        if (classes.isNotEmpty()) return classes
    }
    return emptyList()
}

/**
 * Replaces the reflective PairIP stubs of the app lifecycle methods with the
 * real method bodies from the VM bridge classes. The bridge method is static
 * with the original instance as its first parameter, so its registers map
 * 1:1 onto the original instance method (`p0` is `this`).
 */
private fun restorePairIpBridgeMethods(bridgeClasses: List<ClassDef>) {
    val failures = mutableListOf<String>()
    var restored = 0

    for (bridgeClass in bridgeClasses) {
        val targetType = pairIpBridgeTargetType(bridgeClass.type) ?: continue
        val targetClass = mutableClassDefByOrNull(targetType)
        if (targetClass == null) {
            failures.add("${bridgeClass.type} (target class $targetType not found)")
            continue
        }
        for (bridgeMethod in bridgeClass.methods) {
            if (bridgeMethod.name.startsWith("<")) continue
            val bridgeParams = bridgeMethod.parameterTypes.map { it.toString() }
            if (bridgeParams.isEmpty() || bridgeParams.first() != targetType) continue
            val bridgeImpl = bridgeMethod.implementation ?: continue
            val originalParams = bridgeParams.drop(1)

            val original = targetClass.methods.firstOrNull { method ->
                method.name == bridgeMethod.name &&
                    method.returnType == bridgeMethod.returnType &&
                    method.parameterTypes.map { it.toString() } == originalParams
            }
            if (original == null) {
                failures.add("$targetType->${bridgeMethod.name}(${originalParams.joinToString("")})${bridgeMethod.returnType}")
                continue
            }

            val replacement = ImmutableMethod(
                original.definingClass,
                original.name,
                original.parameters,
                original.returnType,
                original.accessFlags,
                original.annotations,
                original.hiddenApiRestrictions,
                ImmutableMethodImplementation.of(bridgeImpl),
            ).toMutable()
            targetClass.methods.remove(original)
            targetClass.methods.add(replacement)
            restored++
        }
    }

    if (failures.isNotEmpty()) {
        throw PatchException(
            "$PATCH_NAME: could not restore ${failures.size} PairIP VM bridge method(s): " +
                failures.joinToString(),
        )
    }
    if (restored == 0) {
        throw PatchException(
            "$PATCH_NAME: PairIP VM bridge classes were found but no bridge method matched the app dex.",
        )
    }
}

/** Writes the captured PairIP VM strings into their static dex fields. */
private fun bakePairIpVmStrings(strings: List<PairIpVmString>) {
    strings.groupBy { it.type }.forEach { (type, entries) ->
        val mutableClass = mutableClassDefByOrNull(type)
            ?: throw PatchException("$PATCH_NAME: PairIP VM string holder class not found: $type")
        entries.forEach { entry ->
            val field = mutableClass.fields.firstOrNull { it.name == entry.name }
                ?: throw PatchException("$PATCH_NAME: PairIP VM string field not found: $type->${entry.name}")
            field.initialValue = MutableStringEncodedValue(ImmutableStringEncodedValue(entry.value))
        }
    }
}

/**
 * Universal PairIP bypass that works on any PairIP-protected APK:
 *
 * - **PairIP 1.x (license-only)**: stubs the Play licensing client, license
 *   dialog entry points and local installer checks.
 * - **PairIP 2.x (VM + license)**: additionally replaces `StartupLauncher`,
 *   `VMRunner` and `SignatureCheck` so the native `libpairipcore.so`
 *   interpreter never runs on a re-signed APK. The 20-or-so lifecycle
 *   methods that PairIP extracted into `...$c<digits>` bridge classes (found
 *   inside the encrypted IAP startup asset) get their real bodies back in
 *   place of the reflective stubs, and the VM-populated static strings
 *   captured for the package (under `pairip/vm-strings/<package>.tsv`) are
 *   baked into the dex.
 *
 * The patch is opt-in (`default = false`) because app-specific `Bypass PairIP`
 * patches already cover the supported apps; use this one for new PairIP apps
 * or when an app has no dedicated patch yet. Apps with no PairIP classes are
 * left untouched.
 */
@Suppress("unused")
val pairIpUniversalPatch = patch(
    name = PATCH_NAME,
    description = "Universal PairIP bypass: stubs Play licensing, signature and VM checks, restores the VM-extracted " +
        "bridge methods from the embedded startup dex and bakes the captured VM strings. Opt-in; app-specific " +
        "Bypass PairIP patches are preferred for supported apps.",
    default = false,
) {
    execute {
        val hasPairIp = PAIRIP_CLASS_MARKERS.any { classDefByOrNull(it) != null }
        if (!hasPairIp) return@execute

        // 1. Play licensing client / dialog and local installer checks.
        bypassPairIpLicenseClient(requireAtLeastOne = false, includeLocalChecks = true)

        // 2. Signature verification, native VM loader and VM entry points.
        var stubbed = 0
        PairIpUniversalSignatureCheckFingerprint.methodOrNull?.let {
            it.returnEarly()
            stubbed++
        }
        PairIpUniversalVmStaticInitFingerprint.methodOrNull?.let {
            it.returnEarly()
            stubbed++
        }
        PairIpUniversalVmInvokeFingerprint.methodOrNull?.let {
            it.addInstructions(0, "const/4 v0, 0x0\nreturn-object v0")
            stubbed++
        }
        PairIpUniversalStartupLaunchFingerprint.methodOrNull?.let {
            it.returnEarly()
            stubbed++
        }

        // 3. PairIP 2.x: restore the lifecycle methods that the startup VM
        // pulled into its hidden bridge dex and bake the VM strings.
        val pairIpVm = classDefByOrNull("Lcom/pairip/StartupLauncher;") != null ||
            classDefByOrNull("Lcom/pairip/VMRunner;") != null
        val bridgeClasses = if (pairIpVm) findPairIpBridgeClasses() else emptyList()
        if (bridgeClasses.isNotEmpty()) {
            restorePairIpBridgeMethods(bridgeClasses)
        }

        val vmStrings = loadBundledPairIpVmStrings(packageMetadata.packageName)
        if (vmStrings != null) {
            bakePairIpVmStrings(vmStrings)
        } else if (pairIpVm) {
            if (hasPairIpStringHolders()) {
                throw PatchException(
                    "$PATCH_NAME: PairIP VM strings for ${packageMetadata.packageName} are not bundled. " +
                        "Capture them from a stock install into " +
                        "patches/src/main/resources/pairip/vm-strings/${packageMetadata.packageName}.tsv " +
                        "(see patches/src/main/resources/pairip/README.md).",
                )
            }
        }

        if (stubbed == 0 &&
            classDefByOrNull("Lcom/pairip/licensecheck/LicenseClient;") == null &&
            bridgeClasses.isEmpty() &&
            vmStrings == null
        ) {
            throw PatchException(
                "$PATCH_NAME: PairIP classes were found but none of the known PairIP entry points matched.",
            )
        }
    }
}
