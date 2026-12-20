package me.toidicakhia.patches.azota

import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod.Companion.toMutable
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OffsetInstruction
import com.android.tools.smali.dexlib2.immutable.ImmutableMethod
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodImplementation
import com.android.tools.smali.dexlib2.immutable.ImmutableMethodParameter
import com.android.tools.smali.dexlib2.immutable.instruction.ImmutableInstruction10x
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class RemoveAppLeaveWatcherPatchTest {
    @Test
    fun `patch metadata targets Azota Student 9_7_2`() {
        assertEquals("Remove app-leave watcher", removeAppLeaveWatcherPatch.name)
        assertTrue(removeAppLeaveWatcherPatch.default)

        val compat = assertNotNull(removeAppLeaveWatcherPatch.compatibility)
            .single { it.packageName == AzotaConstants.PACKAGE_NAME }
        assertTrue(compat.targets.any { it.version == "9.7.2" })
    }

    @Test
    fun `ANTI_WATCHER_JS is single-line ASCII smali safe`() {
        assertTrue(ANTI_WATCHER_JS.all { it.code in 0x20..0x7E }, "must be printable single-line ASCII")
        assertFalse(ANTI_WATCHER_JS.contains('"'), "must not contain double quotes")
        assertFalse(ANTI_WATCHER_JS.contains('\\'), "must not contain backslashes")
        assertFalse(ANTI_WATCHER_JS.contains('\n'), "must not contain LF")
        assertFalse(ANTI_WATCHER_JS.contains('\r'), "must not contain CR")
        assertFalse(ANTI_WATCHER_JS.contains("onWindowBlur"), "must replace onWindowBlur handler")
    }

    @Test
    fun `ANTI_WATCHER_JS locks visibility and event handlers on document and window`() {
        val evHandlers = listOf(
            "onvisibilitychange",
            "onwebkitvisibilitychange",
            "onblur",
            "onfocusout",
            "onpagehide",
            "onfreeze"
        )
        for (prop in listOf("hidden", "visibilityState", "webkitHidden", "webkitVisibilityState", "hasFocus")) {
            assertTrue(ANTI_WATCHER_JS.contains("dp,'$prop'") || ANTI_WATCHER_JS.contains("dp.$prop="), "missing $prop on Document.prototype")
            assertTrue(ANTI_WATCHER_JS.contains("document,'$prop'") || ANTI_WATCHER_JS.contains("document.$prop="), "missing $prop on document")
        }
        for (handler in evHandlers) {
            assertTrue(ANTI_WATCHER_JS.contains("'$handler'"), "missing handler $handler")
        }
        assertTrue(ANTI_WATCHER_JS.contains("lockNull(dp,evHandlers)"), "must lock evHandlers on Document.prototype")
        assertTrue(ANTI_WATCHER_JS.contains("lockNull(document,evHandlers)"), "must lock evHandlers on document")
        assertTrue(ANTI_WATCHER_JS.contains("lockNull(window,evHandlers)"), "must lock evHandlers on window")
    }

    @Test
    fun `ANTI_WATCHER_JS registers capture stoppers on both document and window`() {
        for (target in listOf("document", "window")) {
            for (event in listOf("visibilitychange", "webkitvisibilitychange", "pagehide", "freeze")) {
                assertTrue(
                    ANTI_WATCHER_JS.contains("origAdd.call($target,'$event',stop,true)"),
                    "missing capture stopper for $event on $target"
                )
            }
            for (event in listOf("blur", "focusout")) {
                assertTrue(
                    ANTI_WATCHER_JS.contains("origAdd.call($target,'$event',stopWinBlur,true)"),
                    "missing guarded capture stopper for $event on $target"
                )
            }
        }
        assertTrue(
            ANTI_WATCHER_JS.contains("if(!e||e.target===window||e.target===document)stop(e)"),
            "blur/focusout stopper must guard target to preserve in-page inputs"
        )
    }

    @Test
    fun `NOOP_WINDOW_FOCUS_JS is minimal smali-safe noop`() {
        assertEquals("(function(){})();", NOOP_WINDOW_FOCUS_JS)
        assertFalse(NOOP_WINDOW_FOCUS_JS.contains("onWindowFocus"))
        assertFalse(NOOP_WINDOW_FOCUS_JS.contains('"'))
        assertFalse(NOOP_WINDOW_FOCUS_JS.contains('\\'))
        assertFalse(NOOP_WINDOW_FOCUS_JS.contains('\r'))
        assertFalse(NOOP_WINDOW_FOCUS_JS.contains('\n'))
    }

    @Test
    fun `exam prefs prefix matches only exam keys and preserves user settings`() {
        assertEquals("flutter.exam_", EXAM_PREFS_PREFIX)

        val examKeys = listOf(
            "flutter.exam_active",
            "flutter.exam_alive_at",
            "flutter.exam_detail",
            "flutter.exam_start_1",
            "flutter.exam_session_1",
            "flutter.exam_log_seq_1"
        )
        for (key in examKeys) {
            assertTrue(key.startsWith(EXAM_PREFS_PREFIX), "expected $key to match $EXAM_PREFS_PREFIX")
        }

        val preservedKeys = listOf(
            "flutter.APP_CURRENT_USER",
            "flutter.DOMAIN_CONFIG_AZT_STUDENT",
            "flutter.LANG_CODE_AZT_STUDENT",
            "flutter.EXPENSE_SPLITTER_DATA"
        )
        for (key in preservedKeys) {
            assertFalse(key.startsWith(EXAM_PREFS_PREFIX), "must preserve non-exam key $key")
        }
    }

    @Test
    fun `EXTRA_EXAM_PREFS_KEYS contains pending and dead test logs`() {
        assertTrue("flutter.pending_test_logs" in EXTRA_EXAM_PREFS_KEYS)
        assertTrue("flutter.dead_test_logs" in EXTRA_EXAM_PREFS_KEYS)
    }

    @Test
    fun `injectIgnoreWindowFocusLoss prepends guarded return before nop and original body`() {
        val method = ImmutableMethod(
            "LTestWebView;",
            "onWindowFocusChanged",
            listOf(ImmutableMethodParameter("Z", null, null)),
            "V",
            AccessFlags.PUBLIC.value,
            null,
            null,
            ImmutableMethodImplementation(
                2,
                listOf(ImmutableInstruction10x(Opcode.RETURN_VOID)),
                null,
                null,
            ),
        ).toMutable()

        injectIgnoreWindowFocusLoss(method)

        val insns = method.implementation!!.instructions
        assertEquals(4, insns.size)
        assertEquals(Opcode.IF_NEZ, insns[0].opcode)
        assertEquals(Opcode.RETURN_VOID, insns[1].opcode)
        assertEquals(Opcode.NOP, insns[2].opcode)
        assertEquals(Opcode.RETURN_VOID, insns[3].opcode)

        val branchOffset = (insns[0] as OffsetInstruction).codeOffset
        var address = 0
        val insnByAddress = insns.associateBy { insn ->
            val current = address
            address += insn.codeUnits
            current
        }
        val targetInsn = insnByAddress[branchOffset]
        assertNotNull(targetInsn)
        assertEquals(Opcode.NOP, targetInsn.opcode)
        assertTrue(targetInsn === insns[2])
    }
}
