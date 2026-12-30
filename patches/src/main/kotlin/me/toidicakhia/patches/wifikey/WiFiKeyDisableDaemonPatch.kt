package me.toidicakhia.patches.wifikey

import app.morphe.patcher.patch.*

import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.util.matchSingle
import app.morphe.patcher.util.returnEarly
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction10x
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import me.toidicakhia.patches.shared.Constants.WIFIMASTER_COMPATIBILITY

private val NO_OP_SYNC_CALLS = setOf(
    "addPeriodicSync",
    "setSyncAutomatically",
)

@Suppress("unused")
val wifiKeyDisableDaemonPatch = patch(
    name = "Disable background daemon",
    description = "Stops the native keep-alive daemon, the persistent foreground service process, JobScheduler content jobs, Firebase job registration and the background account sync that keep the app process alive.",
    default = true,
) {
    compatibleWith(WIFIMASTER_COMPATIBILITY)
    dependsOn(wifiKeySignatureCheckPatch)

    execute {
        WiFiKeyDaemonConfEnableFingerprint.matchSingle().method.returnEarly(false)
        WiFiKeyDaemonStartFingerprint.matchSingle().method.returnEarly()
        WiFiKeyDaemonJobsFingerprint.matchSingle().method.returnEarly()

        // MsgService.onCreate starts PERSISTENT_SERVICE (and so the separate
        // :persistent process hosting PersistentService) when DaemonPConf
        // reports persistent=true source config.
        WiFiKeyDaemonPersistentConfFingerprint.matchSingle().method.returnEarly(false)

        // Content-observer jobs (media/contacts/blocked-number) scheduled from
        // WifiApp init and the service entry point.
        WiFiKeyContentJobSchedulerFingerprint.matchSingle().method.returnEarly()
        WiFiKeyContentJobScheduleFingerprint.matchSingle().method.returnEarly()

        // MainActivityICS.onCreate adds a sync account and registers a 6-hour
        // periodic SyncManager job. Remove the two ContentResolver calls while
        // leaving account setup untouched.
        val onCreate = WiFiKeyMainActivityOnCreateFingerprint.matchSingle().method
        val instructions = onCreate.implementation?.instructions?.toList()
            ?: throw PatchException("MainActivityICS.onCreate has no implementation")
        var replaced = 0
        for (index in instructions.indices) {
            val method = ((instructions[index] as? ReferenceInstruction)?.reference as? MethodReference)
            if (method?.definingClass == "Landroid/content/ContentResolver;" && method.name in NO_OP_SYNC_CALLS) {
                onCreate.replaceInstruction(index, BuilderInstruction10x(Opcode.NOP))
                replaced++
            }
        }
        if (replaced < NO_OP_SYNC_CALLS.size) {
            throw PatchException("Could not find both ContentResolver sync calls in MainActivityICS.onCreate")
        }
    }
}
