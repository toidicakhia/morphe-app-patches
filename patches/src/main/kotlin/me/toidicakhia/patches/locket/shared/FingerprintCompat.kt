// patches/src/main/kotlin/me/toidicakhia/patches/locket/shared/FingerprintCompat.kt
// Compatibility shims for kazexor-patches code ported from patcher 2.7:
// there, Fingerprint.method/.classDef resolve through the unified patch
// context; on patcher 2.0.1 they are matchSingle() results, which likewise
// require the BytecodePatchContext, passed here as a context parameter.

package me.toidicakhia.patches.locket.shared

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.patch.BytecodePatchContext
import app.morphe.patcher.util.matchSingle
import app.morphe.patcher.util.proxy.mutableTypes.MutableClass
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod

internal context(_: BytecodePatchContext)
val Fingerprint.method: MutableMethod
    get() = matchSingle().method

internal context(_: BytecodePatchContext)
val Fingerprint.classDef: MutableClass
    get() = matchSingle().classDef
