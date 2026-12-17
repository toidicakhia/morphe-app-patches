package me.toidicakhia.patches.locket.fixes

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.resourcePatch
import app.morphe.patcher.patch.stringOption
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.Instruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference
import me.toidicakhia.patches.locket.LocketCategories
import me.toidicakhia.patches.locket.network.locketSpoofFirebaseCertPatch
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY
import me.toidicakhia.patches.shared.Constants.LOCKET_PACKAGE_NAME
import org.w3c.dom.Document
import org.w3c.dom.Element

private val packagePattern = Regex("[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+")
private const val RECEIVER_PERMISSION_SUFFIX = ".DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"
private const val ANDROID_PACKAGE_HEADER = "X-Android-Package"
private const val FIREBASE_AUTH_API_PREFIX = "Lcom/google/android/gms/internal/firebase-auth-api/"
private val URL_CONNECTION_TYPES = setOf("Ljava/net/URLConnection;", "Ljava/net/HttpURLConnection;")
private val HEADER_SETTER_METHODS = setOf("setRequestProperty", "addRequestProperty")
private const val HEADER_SEARCH_WINDOW = 12

internal fun findFirebaseAndroidPackageHeaderSites(instructions: List<Instruction>): List<Pair<Int, Int>> {
    val sites = mutableListOf<Pair<Int, Int>>()
    for (index in instructions.indices) {
        val instruction = instructions[index]
        if (instruction.opcode != Opcode.CONST_STRING && instruction.opcode != Opcode.CONST_STRING_JUMBO) {
            continue
        }
        val literal = ((instruction as? ReferenceInstruction)?.reference as? StringReference)?.string
        if (literal != ANDROID_PACKAGE_HEADER) continue
        val keyReg = (instruction as? OneRegisterInstruction)?.registerA ?: continue

        val end = minOf(instructions.lastIndex, index + HEADER_SEARCH_WINDOW)
        for (candidateIndex in (index + 1)..end) {
            val candidate = instructions[candidateIndex]
            if (candidate.opcode == Opcode.INVOKE_VIRTUAL || candidate.opcode == Opcode.INVOKE_VIRTUAL_RANGE) {
                val methodRef = (candidate as? ReferenceInstruction)?.reference as? MethodReference
                if (methodRef != null &&
                    methodRef.definingClass in URL_CONNECTION_TYPES &&
                    methodRef.name in HEADER_SETTER_METHODS &&
                    methodRef.parameterTypes == listOf("Ljava/lang/String;", "Ljava/lang/String;") &&
                    methodRef.returnType == "V"
                ) {
                    val regs = when (candidate) {
                        is FiveRegisterInstruction if candidate.registerCount == 3 ->
                            Triple(candidate.registerC, candidate.registerD, candidate.registerE)
                        is RegisterRangeInstruction if candidate.registerCount == 3 ->
                            Triple(candidate.startRegister, candidate.startRegister + 1, candidate.startRegister + 2)
                        else -> null
                    }
                    if (regs != null && regs.second == keyReg) {
                        val (connReg, _, valReg) = regs
                        if (valReg != connReg && valReg != keyReg && valReg <= 255) {
                            sites.add(candidateIndex to valReg)
                        }
                        break
                    }
                }
            }
            if (candidate.opcode.setsRegister() && (candidate as? OneRegisterInstruction)?.registerA == keyReg) {
                break
            }
        }
    }
    return sites
}

private val locketSpoofFirebasePackagePatch = bytecodePatch(
    description = "Spoofs X-Android-Package to the original Locket package for Firebase requests on cloned builds."
) {
    execute {
        val targetTypes = mutableListOf<String>()
        classDefForEach { classDef ->
            val hasHeader = classDef.methods.any { method ->
                method.implementation?.instructions?.any { instruction ->
                    ((instruction as? ReferenceInstruction)?.reference as? StringReference)?.string ==
                        ANDROID_PACKAGE_HEADER
                } == true
            }
            if (hasHeader) {
                targetTypes.add(classDef.type)
            }
        }

        var patchedSites = 0
        var patchedFirebaseAuth = false
        for (type in targetTypes) {
            val mutableClass = mutableClassDefBy(type)
            for (method in mutableClass.methods) {
                val instructions = method.implementation?.instructions?.toList() ?: continue
                val sites = findFirebaseAndroidPackageHeaderSites(instructions)
                if (sites.isEmpty()) continue
                for ((invokeIndex, valReg) in sites.sortedByDescending { it.first }) {
                    method.addInstruction(invokeIndex, "const-string v$valReg, \"$LOCKET_PACKAGE_NAME\"")
                    patchedSites++
                }
                if (type.startsWith(FIREBASE_AUTH_API_PREFIX)) {
                    patchedFirebaseAuth = true
                }
            }
        }

        if (patchedSites == 0 || !patchedFirebaseAuth) {
            throw PatchException(
                "Expected Firebase Auth X-Android-Package header sites to spoof, patched=$patchedSites " +
                    "(firebaseAuth=$patchedFirebaseAuth)."
            )
        }
    }
}

internal fun cloneLocketManifest(manifest: Document, packageName: String, label: String) {
    val root = manifest.documentElement
    if (root.getAttribute("package") != LOCKET_PACKAGE_NAME) throw PatchException("Expected the original Locket package.")
    val app = root.getElementsByTagName("application").item(0) as? Element
        ?: throw PatchException("Missing Locket application in AndroidManifest.xml.")

    // ponytail: 2.5.2 uses one literal, package-prefixed authority per provider.
    // Recheck the manifest and the DEX authority lookups when adding another target.
    val providers = app.getElementsByTagName("provider")
    val renamedProviders = (0 until providers.length).map { i ->
        val provider = providers.item(i) as Element
        val authority = provider.getAttribute("android:authorities")
        if (!authority.startsWith("$LOCKET_PACKAGE_NAME.") || ';' in authority) {
            throw PatchException("Unexpected Locket provider: $authority")
        }
        provider to (packageName + authority.removePrefix(LOCKET_PACKAGE_NAME))
    }

    root.setAttribute("package", packageName)
    app.setAttribute("android:label", label)
    for ((provider, authority) in renamedProviders) provider.setAttribute("android:authorities", authority)

    for (tag in listOf("permission", "uses-permission")) {
        val permissions = root.getElementsByTagName(tag)
        for (i in 0 until permissions.length) {
            val permission = permissions.item(i) as Element
            if (permission.getAttribute("android:name") == LOCKET_PACKAGE_NAME + RECEIVER_PERMISSION_SUFFIX) {
                permission.setAttribute("android:name", packageName + RECEIVER_PERMISSION_SUFFIX)
            }
        }
    }

    val aliases = app.getElementsByTagName("activity-alias")
    val originalLauncher = "$LOCKET_PACKAGE_NAME.MainActivity"
    for (i in 0 until aliases.length) {
        val alias = aliases.item(i) as Element
        val name = alias.getAttribute("android:name")
        if (!name.startsWith(originalLauncher)) continue
        alias.setAttribute("android:label", label)
        // Locket 2.5.2's icon picker hardcodes the initial alias and builds the rest from getPackageName().
        if (name != originalLauncher) {
            alias.setAttribute("android:name", packageName + name.removePrefix(LOCKET_PACKAGE_NAME))
        }
    }
}

@Suppress("unused")
val locketCloneAppPatch = resourcePatch(
    name = "Clone app",
    description = "Install Locket alongside the original with separate app data. Use a unique package name " +
            "for each clone. Some sign-in methods and app links may not work.",
    default = false,
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    category(LocketCategories.SYSTEM)
    dependsOn(locketSpoofFirebasePackagePatch, locketSpoofFirebaseCertPatch)

    val clonePackage by stringOption(
        key = "packageName",
        title = "Package name",
        description = "Use a unique Android package name. Keep it unchanged to update an existing clone.",
        default = "$LOCKET_PACKAGE_NAME.morphe",
        required = true,
        validator = { it != null && it != LOCKET_PACKAGE_NAME && it.length <= 223 && packagePattern.matches(it) },
    )
    val appName by stringOption(
        key = "appName",
        title = "App name",
        description = "Name shown in the launcher for every Locket icon.",
        default = "Locket Clone",
        required = true,
        validator = { name ->
            !name.isNullOrBlank() && name == name.trim() && name.first() !in "@?" && name.none { it.isISOControl() }
        },
    )

    execute {
        document("AndroidManifest.xml").use { manifest ->
            cloneLocketManifest(manifest, clonePackage!!, appName!!)
        }
    }
}
