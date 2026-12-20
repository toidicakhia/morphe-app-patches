package me.toidicakhia.patches.azota

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.util.indexOfFirstInstructionOrThrow
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.TwoRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference

/**
 * Single-line ASCII JavaScript shim injected at `AT_DOCUMENT_START` across all
 * origins (`*`) via `OnWindowBlurEventJS`. Contains no double quotes, newlines,
 * or backslashes so it embeds safely into a smali `const-string` instruction.
 */
internal const val ANTI_WATCHER_JS =
    "(function(){if(window.__aztNoLeaveWatch)return;window.__aztNoLeaveWatch=true;" +
        "var d=function(o,p,g){try{Object.defineProperty(o,p,{get:g,set:function(){},configurable:true});}catch(_){}};" +
        "var dp=typeof Document!=='undefined'&&Document.prototype;" +
        "if(dp){d(dp,'hidden',function(){return false;});d(dp,'visibilityState',function(){return 'visible';});" +
        "d(dp,'webkitHidden',function(){return false;});d(dp,'webkitVisibilityState',function(){return 'visible';});" +
        "try{dp.hasFocus=function(){return true;};}catch(_){}" +
        "d(dp,'onvisibilitychange',function(){return null;});d(dp,'onwebkitvisibilitychange',function(){return null;});}" +
        "d(document,'hidden',function(){return false;});d(document,'visibilityState',function(){return 'visible';});" +
        "d(document,'webkitHidden',function(){return false;});d(document,'webkitVisibilityState',function(){return 'visible';});" +
        "try{document.hasFocus=function(){return true;};}catch(_){}" +
        "d(document,'onvisibilitychange',function(){return null;});d(document,'onwebkitvisibilitychange',function(){return null;});" +
        "d(window,'onblur',function(){return null;});d(window,'onpagehide',function(){return null;});" +
        "var stop=function(e){if(e&&typeof e.stopImmediatePropagation==='function')e.stopImmediatePropagation();};" +
        "var stopWinBlur=function(e){if(!e||e.target===window||e.target===document)stop(e);};" +
        "var origAdd=EventTarget.prototype.addEventListener;" +
        "var blocked={visibilitychange:1,webkitvisibilitychange:1,pagehide:1,freeze:1};" +
        "try{origAdd.call(document,'visibilitychange',stop,true);origAdd.call(document,'webkitvisibilitychange',stop,true);" +
        "origAdd.call(document,'freeze',stop,true);origAdd.call(window,'visibilitychange',stop,true);" +
        "origAdd.call(window,'webkitvisibilitychange',stop,true);origAdd.call(window,'pagehide',stop,true);" +
        "origAdd.call(window,'blur',stopWinBlur,true);}catch(_){}" +
        "EventTarget.prototype.addEventListener=function(t,l,o){var k=typeof t==='string'?t.toLowerCase():'';" +
        "if(blocked[k])return;if((k==='blur'||k==='focusout')&&(this===window||this===document))return;" +
        "return origAdd.call(this,t,l,o);};})();"

@Suppress("unused")
val removeAppLeaveWatcherPatch = bytecodePatch(
    name = "Remove app-leave watcher",
    description = "Prevents Azota Student from detecting when you leave the app, switch apps, lose window focus, or reopen after background termination.",
    default = true
) {
    compatibleWith(AzotaConstants.COMPATIBILITY)
    dependsOn(azotaPairIpBypassPatch)

    execute {
        // 1. Neutralize Flutter LifecycleChannel.sendState(AppLifecycleState, boolean):
        //    only deliver RESUMED (with hasFocus forced true).
        val sendStateMethod = LifecycleChannelSendStateFingerprint.match().method
        val stateEnum = sendStateMethod.parameterTypes[0]
        sendStateMethod.addInstructions(
            0,
            """
                sget-object v0, $stateEnum->RESUMED:$stateEnum
                if-eq p1, v0, :azota_keep_resumed
                return-void
                :azota_keep_resumed
                const/4 p2, 0x1
            """.trimIndent()
        )

        // 2. Keep InAppWebView window visibility reported as VISIBLE (0) and skip GONE (8).
        InAppWebViewOnWindowVisibilityChangedFingerprint.match().method.addInstructions(
            0,
            """
                const/16 v0, 0x8
                if-eq p1, v0, :azota_skip_gone
                const/4 p1, 0x0
                invoke-super {p0, p1}, Landroid/webkit/WebView;->onWindowVisibilityChanged(I)V
                :azota_skip_gone
                return-void
            """.trimIndent()
        )

        // 3. Replace OnWindowBlurEventJS plugin script with AT_DOCUMENT_START anti-watcher JS shim.
        val blurClinit = OnWindowBlurEventJsClinitFingerprint.match().method
        val blurStringIdx = blurClinit.indexOfFirstInstructionOrThrow {
            opcode == Opcode.CONST_STRING &&
                ((this as? ReferenceInstruction)?.reference as? StringReference)
                    ?.string?.contains("onWindowBlur") == true
        }
        val blurReg = (blurClinit.implementation!!.instructions.elementAt(blurStringIdx) as OneRegisterInstruction).registerA
        blurClinit.replaceInstruction(
            blurStringIdx,
            "const-string v$blurReg, \"$ANTI_WATCHER_JS\""
        )

        // 4. Clear stale crash-recovery exam keys on cold start in LegacySharedPreferencesPlugin.onAttachedToEngine.
        val prefsAttach = SharedPreferencesPluginOnAttachedFingerprint.match().method
        val iputIdx = prefsAttach.indexOfFirstInstructionOrThrow {
            opcode == Opcode.IPUT_OBJECT &&
                ((this as? ReferenceInstruction)?.reference as? FieldReference)
                    ?.type == "Landroid/content/SharedPreferences;"
        }
        val prefsReg = (prefsAttach.implementation!!.instructions.elementAt(iputIdx) as TwoRegisterInstruction).registerA
        val localCount = prefsAttach.implementation!!.registerCount -
            (if (prefsAttach.accessFlags and com.android.tools.smali.dexlib2.AccessFlags.STATIC.value != 0) 0 else 1) -
            prefsAttach.parameterTypes.sumOf { if (it == "J" || it == "D") 2 else 1 }
        val prefsRegRef = if (prefsReg >= localCount) "p${prefsReg - localCount}" else "v$prefsReg"
        prefsAttach.addInstructions(
            iputIdx + 1,
            """
                invoke-interface {$prefsRegRef}, Landroid/content/SharedPreferences;->edit()Landroid/content/SharedPreferences${'$'}Editor;
                move-result-object v1
                const-string v2, "flutter.exam_active"
                invoke-interface {v1, v2}, Landroid/content/SharedPreferences${'$'}Editor;->remove(Ljava/lang/String;)Landroid/content/SharedPreferences${'$'}Editor;
                const-string v2, "flutter.exam_alive_at"
                invoke-interface {v1, v2}, Landroid/content/SharedPreferences${'$'}Editor;->remove(Ljava/lang/String;)Landroid/content/SharedPreferences${'$'}Editor;
                invoke-interface {v1}, Landroid/content/SharedPreferences${'$'}Editor;->apply()V
            """.trimIndent()
        )
    }
}
