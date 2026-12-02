package me.toidicakhia.patches.vtvgo

import app.morphe.patcher.Fingerprint
import com.android.tools.smali.dexlib2.AccessFlags

/**
 * DartMessenger.send, the single point every platform-channel reply from the
 * engine to Dart passes through. The class name is obfuscated for this version
 * only; a version bump needs the new name.
 */
internal object DartMessengerSendFingerprint : Fingerprint(
    definingClass = "La01;",
    name = "c",
    parameters = listOf(
        "Ljava/lang/String;",
        "Ljava/nio/ByteBuffer;",
        "Ll00;"
    ),
    returnType = "V",
    accessFlags = listOf(AccessFlags.PUBLIC, AccessFlags.FINAL)
)
