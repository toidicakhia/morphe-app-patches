package me.toidicakhia.patches.netmonster

import app.morphe.patcher.Fingerprint
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

/**
 * SubscriptionRepository flow collector (ebgn in 5.5.0) that maps
 * List<AdaptyProfile.Subscription> to the isPremium StateFlow.
 *
 * The class name is obfuscated and changes between builds, so match it by
 * structure: a FlowCollector whose emit() checks Adapty subscriptions and
 * pushes the result into the premium StateFlow held by its repository field.
 */
val SubscriptionActiveFlowFingerprint = Fingerprint(
    name = "emit",
    parameters = listOf("Ljava/lang/Object;", "Lnbytxp;"),
    returnType = "Ljava/lang/Object;",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL),
    custom = { method, classDef ->
        "Lauesq;" in classDef.interfaces &&
            classDef.fields.any { it.type == "Lsfiuyiy;" } &&
            method.implementation?.instructions?.any { instruction ->
                instruction is ReferenceInstruction &&
                    (instruction.reference as? MethodReference)?.let { reference ->
                        reference.definingClass == "Lcom/adapty/models/AdaptyProfile\$Subscription;" &&
                            (reference.name == "isActive" || reference.name == "isInGracePeriod")
                    } == true
            } == true
    },
)

/**
 * More screen subscription section, which shows the purchase button when the
 * subscription expiration is null and "Active till ..." otherwise.
 */
val SubscriptionExpiryDisplayFingerprint = Fingerprint(
    definingClass = "Ldakgon;",
    name = "qqeskjsx",
    parameters = listOf(
        "Ljava/time/OffsetDateTime;",
        "Ldrcwvgn;",
        "Ltziy;",
        "Z",
        "Lzdxrbjhk;",
        "I",
    ),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC, AccessFlags.FINAL),
)

/**
 * Google Play services availability check in NetMonster 5.5.0 (`GooglePlayServicesUtilLight.isGooglePlayServicesAvailable(Context, int)`).
 * R8 renamed the class and method to `Lasko;->jtmfsm`; the method keeps the
 * `GooglePlayServicesUtil` log tag and the GMS package/meta-data strings, so
 * the defining class is pinned and the signature narrows the match.
 */
internal val NetMonsterPlayServicesAvailableFingerprint = Fingerprint(
    definingClass = "Lasko;",
    name = "jtmfsm",
    parameters = listOf("Landroid/content/Context;", "I"),
    returnType = "I",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC),
)

/**
 * Google Signature Verifier (`GoogleSignatureVerifier.zza(PackageInfo, boolean)`)
 * in NetMonster 5.5.0, R8-renamed to `Lgusrzhoxu;->onjfe`. The static method
 * checks the caller's package signature against the stock GMS/vending
 * certificates; the MicroG patch accepts the configured vendor package before
 * the original check runs.
 */
internal val NetMonsterSignatureVerifierFingerprint = Fingerprint(
    definingClass = "Lgusrzhoxu;",
    name = "onjfe",
    parameters = listOf("Landroid/content/pm/PackageInfo;", "Z"),
    returnType = "Z",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.STATIC, AccessFlags.FINAL),
)
