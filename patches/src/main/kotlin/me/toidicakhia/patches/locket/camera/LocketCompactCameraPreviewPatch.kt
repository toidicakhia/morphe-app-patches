package me.toidicakhia.patches.locket.camera

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.matchSingle
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction11x
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction12x
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction22x
import com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction23x
import com.android.tools.smali.dexlib2.iface.instruction.NarrowLiteralInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import me.toidicakhia.patches.locket.LocketActivityResultFingerprint
import me.toidicakhia.patches.locket.LocketCameraLayoutFingerprint
import me.toidicakhia.patches.locket.LocketCaptureFooterFingerprint
import me.toidicakhia.patches.locket.LocketCategories
import me.toidicakhia.patches.locket.LocketDockLg2Fingerprint
import me.toidicakhia.patches.locket.LocketDockOq7Fingerprint
import me.toidicakhia.patches.locket.LocketFlashButtonFingerprint
import me.toidicakhia.patches.locket.LocketFloatingHeaderFingerprint
import me.toidicakhia.patches.locket.LocketFlipButtonInitFingerprint
import me.toidicakhia.patches.locket.LocketGmObjectInitFingerprint
import me.toidicakhia.patches.locket.LocketGmZuInitFingerprint
import me.toidicakhia.patches.locket.LocketLibraryPickResultFingerprint
import me.toidicakhia.patches.locket.LocketMainActivityOnCreateFingerprint
import me.toidicakhia.patches.locket.LocketPreviewControlsInitFingerprint
import me.toidicakhia.patches.locket.LocketPreviewShapeFingerprint
import me.toidicakhia.patches.locket.LocketRightControlsContentFingerprint
import me.toidicakhia.patches.locket.LocketPreparedMediaReadFingerprint
import me.toidicakhia.patches.locket.LocketSendReactorInitFingerprint
import me.toidicakhia.patches.locket.LocketVideoModeEffectInitFingerprint
import me.toidicakhia.patches.locket.LocketSendActionInitFingerprint
import me.toidicakhia.patches.locket.LocketSendFooterInitFingerprint
import me.toidicakhia.patches.locket.LocketMainApplicationOnCreateFingerprint
import me.toidicakhia.patches.locket.LocketShutterRowFingerprint
import me.toidicakhia.patches.locket.extra.locketExtraMenuPatch
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val SETTINGS = "Lme/toidicakhia/extension/locket/LocketSettings;"
private const val COMPACT_SCALE = "Lme/toidicakhia/extension/locket/camera/LocketCompactPreviewScale;"
private const val COVER_RAIL = "Lme/toidicakhia/extension/locket/camera/LocketCoverRail;"

/**
 * Adapts the camera screen to short cover displays (e.g. Galaxy Z Flip
 * outer screen, where the stock portrait column pushes the shutter,
 * gallery and flip controls off the bottom).
 *
 * <p>On tall screens nothing changes. When the stock short-screen flag
 * (maxHeight/maxWidth below 1.8, computed by `bj2` and carried into
 * `fj2.a` in register v45) is set, the layout becomes a side-rail
 * design:
 *
 * <ul>
 *   <li>the preview aligns to the start edge and takes 75% of the
 *       width instead of the full width (upstream Split Studio
 *       cameraWidth at cover sizes);</li>
 *   <li>the floating top bar (`jy7.q`) is skipped and the 45dp header
 *       slot in `fj2.a` collapses to zero, so the viewfinder starts
 *       directly under the status bar (upstream headerHeight = 0);</li>
 *   <li>the stock square viewfinder clip drops from a 60% corner
 *       radius (a circle on the square cover preview) to 15%, giving
 *       the rounded-rectangle viewfinder of the Split Studio design
 *       (upstream borderRadius = cameraWidth / 6.9);</li>
 *   <li>the bottom navigation dock pill collapses to zero width and
 *       height (upstream FloatingNavBar auto-hide, 6dp reserved);</li>
 *   <li>the capture footer column aligns its content to the end edge,
 *       moving the controls under the right side of the preview;</li>
 *   <li>the capture footer row in `lj2.f` switches from its Row policy
 *       to a Column policy, stacking gallery, shutter and flip
 *       vertically (the shutter button's own box in `cl2.a` likewise
 *       switches from Box to Column policy), and the stock
 *       flash/retake footer button (`rhg.a`) is silenced so it does
 *       not peek out at the bottom-right corner (the rail overlay
 *       provides its own flash toggle);</li>
 *   <li>the layout budget shrink keeps preview + controls inside the
 *       available height: when the remaining budget goes negative the
 *       preview side loses the deficit plus a 48dp allowance (floored
 *       at 48dp), the leftover spacing becomes a fixed 16dp above and
 *       below the preview (shrinking it by the same amount so the
 *       History row sits 16dp lower instead of touching the preview),
 *       the footer horizontal padding is zeroed, and the shutter
 *       button size is clamped to at least 56dp like upstream.</li>
 * </ul>
 *
 * <p>The companion extension hook lowers the resource density to 80%
 * on short viewports so every dp-sized control (dock, Friends pill)
 * shrinks as well, and publishes the short-screen state (from the
 * window aspect) for the shutter row and footer alignment hooks.
 * Disabling the patch restores the stock layout.
 */
@Suppress("unused")
val locketCompactCameraPreviewPatch = bytecodePatch(
    name = "Compact camera layout for cover screens",
    description = "Adapts the camera screen to short cover-screen viewports: the preview " +
        "moves to the left and the capture buttons stack in a side rail so they stay " +
        "on-screen. Tall screens are unchanged.",
    default = false
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    category(LocketCategories.CAMERA)
    dependsOn(locketExtraMenuPatch)
    extendWith("extensions/extension.mpe")

    execute {
        LocketMainApplicationOnCreateFingerprint.matchSingle().method.apply {
            addInstruction(1, "invoke-static {}, $SETTINGS->markCompactPreviewPatchApplied()V")
        }
        LocketMainActivityOnCreateFingerprint.matchSingle().method.apply {
            addInstruction(1, "invoke-static {p0}, $COMPACT_SCALE->apply(Landroid/app/Activity;)V")
            addInstruction(1, "invoke-static {p0}, $COVER_RAIL->install(Landroid/app/Activity;)V")
        }

        fun findInvoke(
            instructions: List<com.android.tools.smali.dexlib2.iface.instruction.Instruction>,
            referencePart: String
        ): Int {
            val found = instructions.indices.filter { index ->
                val instruction = instructions[index]
                instruction.opcode == Opcode.INVOKE_STATIC &&
                    (instruction as? ReferenceInstruction)?.reference?.toString()
                        ?.contains(referencePart) == true
            }
            if (found.size != 1) {
                throw PatchException(
                    "Expected one $referencePart call, found ${found.size}."
                )
            }
            return found.single()
        }

        // Capture row: Box policy -> Column policy on cover screens so the
        // gallery/shutter/flip stack vertically in the side rail. The
        // row callbacks are also captured for the cover rail overlay,
        // whose gallery/flip buttons invoke the stock actions.
        val shutterMethod = LocketShutterRowFingerprint.matchSingle().method
        shutterMethod.addInstruction(
            0,
            "invoke-static/range {p0 .. p9}, $COVER_RAIL->captureShutterRow(FLjava/lang/Object;" +
                "Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;" +
                "Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;I)V"
        )
        // The native shutter row is silenced on cover screens; the rail
        // overlay provides gallery/shutter/flip beside the preview.
        shutterMethod.addInstructions(
            1,
            """
                invoke-static {}, $COMPACT_SCALE->isCoverLayout()Z
                move-result v0
                if-eqz v0, :cover_native_shutter_stock
                return-void
                :cover_native_shutter_stock
                nop
            """.trimIndent()
        )
        // The stock flash/retake footer button is silenced on cover
        // screens: the footer column alignment leaves it peeking
        // at the bottom-right corner, and the rail overlay already
        // provides the flash toggle inside the preview.
        val flashButtonMethod = LocketFlashButtonFingerprint.matchSingle().method
        flashButtonMethod.addInstructions(
            0,
            """
                invoke-static {}, $COMPACT_SCALE->isCoverLayout()Z
                move-result v0
                if-eqz v0, :cover_flash_stock
                sget-object v0, Lkotlin/Unit;->a:Lkotlin/Unit;
                return-object v0
                :cover_flash_stock
                nop
            """.trimIndent()
        )

        val flipInitMethod = LocketFlipButtonInitFingerprint.matchSingle().method
        val superCall = flipInitMethod.instructions.toList().indices.firstOrNull { index ->
            val instruction = flipInitMethod.instructions.toList()[index]
            instruction.opcode == Opcode.INVOKE_DIRECT &&
                (instruction as? ReferenceInstruction)?.reference?.toString()
                    ?.contains("Ljava/lang/Object;-><init>()V") == true
        } ?: throw PatchException("Could not find the super call in Loj2;-><init>.")
        flipInitMethod.addInstruction(
            superCall + 1,
            "invoke-static/range {p0 .. p8}, $COVER_RAIL->captureFlipRow(Ljava/lang/Object;Z" +
                "Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;ZLjava/lang/Object;" +
                "Ljava/lang/Object;Ljava/lang/Object;)V"
        )

        val previewInitMethod = LocketPreviewControlsInitFingerprint.matchSingle().method
        val previewSuperCall = previewInitMethod.instructions.toList().indices.firstOrNull { index ->
            val instruction = previewInitMethod.instructions.toList()[index]
            instruction.opcode == Opcode.INVOKE_DIRECT &&
                (instruction as? ReferenceInstruction)?.reference?.toString()
                    ?.contains("Ljava/lang/Object;-><init>()V") == true
        } ?: throw PatchException("Could not find the super call in Lrhg;-><init>.")
        previewInitMethod.addInstruction(
            previewSuperCall + 1,
            "invoke-static/range {p0 .. p9}, $COVER_RAIL->capturePreviewRow(Ljava/lang/Object;Z" +
                "Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Z" +
                "Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)V"
        )

        val sendInitMethod = LocketSendFooterInitFingerprint.matchSingle().method
        val sendSuperCall = sendInitMethod.instructions.toList().indices.firstOrNull { index ->
            val instruction = sendInitMethod.instructions.toList()[index]
            instruction.opcode == Opcode.INVOKE_DIRECT &&
                (instruction as? ReferenceInstruction)?.reference?.toString()
                    ?.contains("Ljava/lang/Object;-><init>()V") == true
        } ?: throw PatchException("Could not find the super call in Lpj2;-><init>.")
        sendInitMethod.addInstruction(
            sendSuperCall + 1,
            "invoke-static/range {p0 .. p10}, $COVER_RAIL->captureSendCandidates(Ljava/lang/Object;ZZ" +
                "Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;ZLjava/lang/Object;" +
                "Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)V"
        )

        // Capture the stock send-action lambda (`sy6` kind 22) at
        // construction so the cover rail Send button can invoke the
        // exact stock send handler.
        val sendActionInitMethod = LocketSendActionInitFingerprint.matchSingle().method
        val sendActionSuperCall = sendActionInitMethod.instructions.toList().indices.firstOrNull { index ->
            val instruction = sendActionInitMethod.instructions.toList()[index]
            instruction.opcode == Opcode.INVOKE_DIRECT &&
                (instruction as? ReferenceInstruction)?.reference?.toString()
                    ?.contains("Ljava/lang/Object;-><init>()V") == true
        } ?: throw PatchException("Could not find the super call in Lsy6;-><init>.")
        sendActionInitMethod.addInstruction(
            sendActionSuperCall + 1,
            "invoke-static/range {p0 .. p5}, $COVER_RAIL->captureSy6(Ljava/lang/Object;" +
                "Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;B)V"
        )

        // Capture the stock send reactor (`jf` kind 3) at
        // construction so the cover rail Send button can invoke the
        // exact stock send sequence.
        val sendReactorInitMethod = LocketSendReactorInitFingerprint.matchSingle().method
        val sendReactorSuperCall = sendReactorInitMethod.instructions.toList().indices.firstOrNull { index ->
            val instruction = sendReactorInitMethod.instructions.toList()[index]
            instruction.opcode == Opcode.INVOKE_DIRECT &&
                (instruction as? ReferenceInstruction)?.reference?.toString()
                    ?.contains("Ljava/lang/Object;-><init>()V") == true
        } ?: throw PatchException("Could not find the super call in Ljf;-><init>.")
        sendReactorInitMethod.addInstruction(
            sendReactorSuperCall + 1,
            "invoke-static/range {p0 .. p6}, $COVER_RAIL->captureSendReactor(Ljava/lang/Object;" +
                "Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;" +
                "Ljava/lang/Object;B)V"
        )

        // Capture the video-mode sync effect (`yh2`) at construction
        // so the cover rail long-press can set its mode holder.
        val videoModeEffectInitMethod =
            LocketVideoModeEffectInitFingerprint.matchSingle().method
        val videoModeSuperCall = videoModeEffectInitMethod.instructions.toList().indices.firstOrNull { index ->
            val instruction = videoModeEffectInitMethod.instructions.toList()[index]
            instruction.opcode == Opcode.INVOKE_DIRECT &&
                (instruction as? ReferenceInstruction)?.reference?.toString()
                    ?.contains("Ljava/lang/Object;-><init>()V") == true
        } ?: throw PatchException("Could not find the super call in Lyh2;-><init>.")
        videoModeEffectInitMethod.addInstruction(
            videoModeSuperCall + 1,
            "invoke-static/range {p0 .. p11}, $COVER_RAIL->captureVideoModeEffect(Ljava/lang/Object;ZZ" +
                "Ljava/lang/Object;Ljava/lang/Object;ZLjava/lang/Object;Ljava/lang/Object;" +
                "Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)V"
        )

        // Capture the prepared-media state holder (`oq7.i` argument)
        // so the cover rail can read the live `s79` media at send time.
        val preparedMediaReadMethod =
            LocketPreparedMediaReadFingerprint.matchSingle().method
        preparedMediaReadMethod.addInstruction(
            0,
            "invoke-static {p0}, $COVER_RAIL->captureS79Holder(Ljava/lang/Object;)V"
        )

        // Capture the mode 6 picker dispatcher at construction (the
        // stock gallery button is collapsed in the rail layout, so its
        // own picker may never run to trigger the entry hook).
        listOf(
            LocketGmObjectInitFingerprint,
            LocketGmZuInitFingerprint
        ).forEach { fingerprint ->
            val initMethod = fingerprint.matchSingle().method
            val superCall = initMethod.instructions.toList().indices.firstOrNull { index ->
                val instruction = initMethod.instructions.toList()[index]
                instruction.opcode == Opcode.INVOKE_DIRECT &&
                    (instruction as? ReferenceInstruction)?.reference?.toString()
                        ?.contains("Ljava/lang/Object;-><init>()V") == true
            } ?: throw PatchException("Could not find the super call in a Lgm;-><init>.")
            initMethod.addInstruction(
                superCall + 1,
                "invoke-static {p0}, $COVER_RAIL->captureDispatcher(Ljava/lang/Object;)V"
            )
        }

        // Capture the stock picker result dispatcher so the cover rail
        // picker can hand its Uri to the stock cropper flow.
        LocketLibraryPickResultFingerprint.matchSingle().method.addInstruction(
            0,
            "invoke-static {p0}, $COVER_RAIL->captureDispatcher(Ljava/lang/Object;)V"
        )

        // Route the cover rail picker's result (launched with the
        // deprecated startActivityForResult because the activity
        // result library classes are obfuscated) into the captured
        // stock pick callbacks.
        LocketActivityResultFingerprint.matchSingle().method.addInstructions(
            0,
            """
                const v0, 0xc0de
                if-ne p1, v0, :cover_picker_stock
                invoke-static {p1, p2, p3}, $COVER_RAIL->handlePickerResult(IILandroid/content/Intent;)Z
                move-result v0
                if-eqz v0, :cover_picker_stock
                return-void
                :cover_picker_stock
                nop
            """.trimIndent()
        )
        val shutterInstructions = shutterMethod.instructions.toList()
        val shutterInvoke = findInvoke(shutterInstructions, "Leo1;->c(Lch1;Z)Ljo9;")
        val shutterStart = shutterInvoke - 2
        if (shutterStart < 0 ||
            shutterInstructions.getOrNull(shutterStart + 3)?.opcode != Opcode.MOVE_RESULT_OBJECT
        ) {
            throw PatchException("Unexpected shutter row policy site shape in Lcl2;->a.")
        }
        val shutterImplementation = shutterMethod.implementation!!
        repeat(4) { shutterImplementation.removeInstruction(shutterStart) }
        shutterMethod.addInstructions(
            shutterStart,
            """
                invoke-static {}, $COMPACT_SCALE->isCoverLayout()Z
                move-result v6
                if-eqz v6, :shutter_stock_box
                sget-object v2, Lk53;->a:Lm53;
                goto :shutter_policy_ready
                :shutter_stock_box
                sget-object v2, Lws;->f:Lch1;
                const/4 v6, 0x0
                invoke-static {v2, v6}, Leo1;->c(Lch1;Z)Ljo9;
                move-result-object v2
                :shutter_policy_ready
                nop
            """.trimIndent()
        )

        // Capture footer alignment: start -> end on cover screens. The
        // sget loading the Start alignment sits right before the footer
        // Column policy call in lj2.f.
        val footerMethod = LocketCaptureFooterFingerprint.matchSingle().method
        val footerInstructions = footerMethod.instructions.toList()
        val footerPolicyInvoke = findInvoke(
            footerInstructions,
            "Lk53;->a(Lvq0;Lah1;Ltl6;I)Lm53;"
        )
        val footerAlignSget = (maxOf(0, footerPolicyInvoke - 6)..footerPolicyInvoke - 1).firstOrNull { index ->
            (footerInstructions[index] as? ReferenceInstruction)?.reference?.toString()
                ?.contains("Lws;->A0:Lah1;") == true
        } ?: throw PatchException("Could not find the footer alignment load in Llj2;->f.")
        val footerAlignRegister = (
            footerInstructions[footerAlignSget] as com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction21c
            ).registerA
        footerMethod.implementation!!.removeInstruction(footerAlignSget)
        footerMethod.addInstructions(
            footerAlignSget,
            """
                invoke-static {}, $COMPACT_SCALE->isCoverLayout()Z
                move-result v$footerAlignRegister
                if-eqz v$footerAlignRegister, :cover_footer_align_stock
                sget-object v$footerAlignRegister, Lws;->C0:Lah1;
                goto :cover_footer_align_ready
                :cover_footer_align_stock
                sget-object v$footerAlignRegister, Lws;->A0:Lah1;
                :cover_footer_align_ready
                nop
            """.trimIndent()
        )

        // Top bar: skip both header emits (`ck2.d`, the camera top bar
        // and its compose variant) on cover screens. The overlay already
        // hides them with an opaque strip, but the stock header still
        // occupies ~48dp in the root column; skipping the calls removes
        // that row entirely so the viewfinder can grow (upstream
        // headerHeight = 0).
        val headerLayoutMethod = LocketCameraLayoutFingerprint.matchSingle().method
        val headerInstructions = headerLayoutMethod.instructions.toList()
        val headerInvokes = headerInstructions.indices.filter { index ->
            val instruction = headerInstructions[index]
            instruction.opcode == Opcode.INVOKE_STATIC_RANGE &&
                (instruction as? ReferenceInstruction)?.reference?.toString()
                    ?.contains("Lck2;->d(") == true
        }
        if (headerInvokes.size != 2) {
            throw PatchException(
                "Expected two cover header emits in Lfj2;->a, found ${headerInvokes.size}."
            )
        }
        headerInvokes.reversed().forEach { index ->
            headerLayoutMethod.implementation!!.removeInstruction(index)
            headerLayoutMethod.addInstructions(
                index,
                """
                    invoke-static {}, $COMPACT_SCALE->isCoverLayout()Z
                    move-result v11
                    if-eqz v11, :cover_header_stock
                    invoke-static/range {v14 .. v29}, Lck2;->d(ZFLkotlin/jvm/functions/Function0;Lkotlin/jvm/functions/Function0;Lkotlin/jvm/functions/Function0;ZLwa3;Lwa3;ZZZLkotlin/jvm/functions/Function0;Lkotlin/jvm/functions/Function0;Ltl6;II)V
                    :cover_header_stock
                    nop
                """.trimIndent()
            )
        }

        // Capture footer row: Row policy -> Column policy on cover
        // screens so gallery, shutter and flip stack vertically. The
        // stock branch keeps the original Row factory call untouched.
        val footerRowInstructions = footerMethod.instructions.toList()
        val footerRowInvoke = findInvoke(
            footerRowInstructions,
            "Lshd;->a(Lsq0;Lbh1;Ltl6;I)Lthd;"
        )
        if (footerRowInstructions.getOrNull(footerRowInvoke + 1)?.opcode != Opcode.MOVE_RESULT_OBJECT) {
            throw PatchException("Unexpected footer row policy site shape in Llj2;->f.")
        }
        val footerRowImplementation = footerMethod.implementation!!
        footerRowImplementation.removeInstruction(footerRowInvoke + 1)
        footerRowImplementation.removeInstruction(footerRowInvoke)
        footerMethod.addInstructions(
            footerRowInvoke,
            """
                invoke-static {}, $COMPACT_SCALE->isCoverLayout()Z
                move-result v21
                if-eqz v21, :cover_footer_row_stock
                sget-object v14, Ley;->d:Lqq0;
                sget-object v15, Lws;->C0:Lah1;
                invoke-static {v14, v15, v12, v11}, Lk53;->a(Lvq0;Lah1;Ltl6;I)Lm53;
                move-result-object v11
                goto :cover_footer_row_ready
                :cover_footer_row_stock
                invoke-static {v14, v15, v12, v11}, Lshd;->a(Lsq0;Lbh1;Ltl6;I)Lthd;
                move-result-object v11
                :cover_footer_row_ready
                nop
            """.trimIndent()
        )

        // Footer top padding: 50dp -> 8dp on cover screens so the
        // vertically stacked rail fits above the bottom dock.
        val footerPadInstructions = footerMethod.instructions.toList()
        val footerPadInvoke = findInvoke(footerPadInstructions, "Lgla;->S(La0a;FFI)La0a;")
        val footerPadConstant = (maxOf(0, footerPadInvoke - 32)..footerPadInvoke - 1).singleOrNull { index ->
            val instruction = footerPadInstructions[index]
            instruction.opcode == Opcode.CONST_HIGH16 &&
                (instruction as? NarrowLiteralInstruction)?.narrowLiteral == 0x42480000
        } ?: throw PatchException("Could not find the footer top padding in Llj2;->f.")
        footerMethod.implementation!!.removeInstruction(footerPadConstant)
        footerMethod.addInstructions(
            footerPadConstant,
            """
                invoke-static {}, $COMPACT_SCALE->isCoverLayout()Z
                move-result v21
                if-eqz v21, :cover_footer_pad_stock
                const/high16 v14, 0x41000000
                goto :cover_footer_pad_ready
                :cover_footer_pad_stock
                const/high16 v14, 0x42480000
                :cover_footer_pad_ready
                nop
            """.trimIndent()
        )

        // Hide the bottom navigation dock on cover screens (upstream
        // FloatingNavBar auto-hide): its 203dp pill width constant in
        // the inlined dock copies becomes zero.
        listOf(LocketDockOq7Fingerprint, LocketDockLg2Fingerprint).forEach { fingerprint ->
            val dockMethod = fingerprint.matchSingle().method
            val dockInstructions = dockMethod.instructions.toList()
            val dockInvoke = dockInstructions.indices.singleOrNull { index ->
                val instruction = dockInstructions[index]
                instruction.opcode == Opcode.INVOKE_STATIC &&
                    (instruction as? ReferenceInstruction)?.reference?.toString()
                        ?.contains("Liee;->n(La0a;FF)La0a;") == true &&
                    (maxOf(0, index - 6)..index - 1).any { windowIndex ->
                        val windowInstruction = dockInstructions[windowIndex]
                        windowInstruction.opcode == Opcode.CONST_HIGH16 &&
                            (windowInstruction as? NarrowLiteralInstruction)?.narrowLiteral == 0x434b0000
                    }
            } ?: throw PatchException("Could not find the dock width constant in a dock copy.")
            val dockConstant = (maxOf(0, dockInvoke - 6)..dockInvoke - 1).singleOrNull { index ->
                val instruction = dockInstructions[index]
                instruction.opcode == Opcode.CONST_HIGH16 &&
                    (instruction as? NarrowLiteralInstruction)?.narrowLiteral == 0x434b0000
            } ?: throw PatchException("Could not find the dock width constant in a dock copy.")
            val dockRegister = dockInstructions[dockConstant].javaClass
                .getMethod("getRegisterA").invoke(dockInstructions[dockConstant]) as Int
            val dockHeightConstant = (dockConstant + 1..dockInvoke - 1).firstOrNull { index ->
                val instruction = dockInstructions[index]
                instruction.opcode == Opcode.CONST_HIGH16 &&
                    (instruction as? NarrowLiteralInstruction)?.narrowLiteral == 0x42580000
            } ?: throw PatchException("Could not find the dock height constant in a dock copy.")
            val dockHeightRegister = dockInstructions[dockHeightConstant].javaClass
                .getMethod("getRegisterA").invoke(dockInstructions[dockHeightConstant]) as Int
            // Multiply the width by zero on cover screens instead of
            // branching between two float constants: merging two
            // const/high16 assignments confuses the verifier, while a
            // computed float merges cleanly on both paths. The height is
            // folded to zero as well (upstream reserves only 6dp for the
            // hidden nav bar): a zero-width dock still occupies its 54dp
            // row in the root column, stealing height from the preview.
            dockMethod.addInstructions(
                dockInvoke,
                """
                    invoke-static {}, $COMPACT_SCALE->isCoverLayout()Z
                    move-result v$dockHeightRegister
                    if-eqz v$dockHeightRegister, :cover_dock203_stock
                    const/high16 v$dockHeightRegister, 0x0
                    mul-float v$dockRegister, v$dockRegister, v$dockHeightRegister
                    goto :cover_dock203_ready
                    :cover_dock203_stock
                    const/high16 v$dockHeightRegister, 0x42580000
                    :cover_dock203_ready
                    nop
                """.trimIndent()
            )
        }

        val layoutMethod = LocketCameraLayoutFingerprint.matchSingle().method

        fun layoutInstructions() = layoutMethod.instructions.toList()

        // Preview width: after the padding modifier, cap the preview box
        // at 72% of the width on cover screens. v45 still holds the
        // stock short-screen flag at this point (copied from the flag
        // register at the top of the lambda and never rewritten).
        val paddingInvoke = findInvoke(layoutInstructions(), "Liee;->m(La0a;F)La0a;")
        val paddingResult = layoutInstructions()[paddingInvoke + 1]
        val previewModifierRegister = (paddingResult as BuilderInstruction11x).registerA
        if (previewModifierRegister != 11) {
            throw PatchException("Unexpected preview modifier register v$previewModifierRegister in Lfj2;->a.")
        }
        // The fraction must sit in the register right after the modifier
        // for the range invoke; v12 is live across this point, so it is
        // parked in v14 (dead right after the padding invoke) and
        // restored afterwards.
        layoutMethod.addInstructions(
            paddingInvoke + 2,
            """
                if-eqz v45, :cover_preview_width_stock
                move-object v14, v12
                const v12, 0x3f400000
                invoke-static/range {v11 .. v12}, Liee;->c(La0a;F)La0a;
                move-result-object v11
                move-object v12, v14
                :cover_preview_width_stock
                nop
            """.trimIndent()
        )

        // Preview alignment: centre -> start on cover screens. The
        // CentreHorizontally sget sits right before the single
        // align-element construction in fj2.a.
        val alignSget = layoutInstructions().indices.firstOrNull { index ->
            (layoutInstructions()[index] as? ReferenceInstruction)?.reference?.toString()
                ?.contains("Lws;->B0:Lah1;") == true
        } ?: throw PatchException("Could not find the preview alignment load in Lfj2;->a.")
        val alignRegister = (
            layoutInstructions()[alignSget] as com.android.tools.smali.dexlib2.builder.instruction.BuilderInstruction21c
            ).registerA
        layoutMethod.implementation!!.removeInstruction(alignSget)
        layoutMethod.addInstructions(
            alignSget,
            """
                if-eqz v45, :cover_align_stock
                sget-object v$alignRegister, Lws;->A0:Lah1;
                goto :cover_align_ready
                :cover_align_stock
                sget-object v$alignRegister, Lws;->B0:Lah1;
                :cover_align_ready
                nop
            """.trimIndent()
        )

        // Layout budget shrink (see KDoc). The budget site divides the
        // remaining height by two in v4:
        //   v32 = maxHeight * 0.12f        (shutter button size)
        //   v4  = maxHeight - topPad - margin - v7 - 28f - 2*controlPad - 40f
        //   v4 /= 2                        (leftover spacing, v7 = preview side)
        val budgetInstructions = layoutInstructions()
        val sites = budgetInstructions.indices.filter { index ->
            val div = budgetInstructions[index] as? BuilderInstruction23x
            if (div?.opcode != Opcode.DIV_FLOAT ||
                div.registerA != 4 || div.registerB != 4 || div.registerC != 18
            ) {
                return@filter false
            }
            val window = (maxOf(0, index - 16)..index)
            val hasShutterFraction = window.any { windowIndex ->
                (budgetInstructions[windowIndex] as? NarrowLiteralInstruction)?.narrowLiteral == 0x3df5c28f
            }
            val hasPreviewSubtraction = window.any { windowIndex ->
                when (val instruction = budgetInstructions[windowIndex]) {
                    is BuilderInstruction12x ->
                        instruction.opcode == Opcode.SUB_FLOAT_2ADDR &&
                            instruction.registerA == 4 && instruction.registerB == 7
                    is BuilderInstruction23x ->
                        instruction.opcode == Opcode.SUB_FLOAT &&
                            instruction.registerA == 4 && instruction.registerC == 7
                    else -> false
                }
            }
            val hasShutterMultiplication = window.any { windowIndex ->
                val mul = budgetInstructions[windowIndex] as? BuilderInstruction23x
                mul?.opcode == Opcode.MUL_FLOAT &&
                    mul.registerA == 32 && mul.registerB == 4
            }
            val hasScreenFlagCopy = (maxOf(0, index - 60)..index).any { windowIndex ->
                budgetInstructions[windowIndex].opcode == Opcode.MOVE_FROM16
            }
            hasShutterFraction && hasPreviewSubtraction && hasShutterMultiplication && hasScreenFlagCopy
        }
        if (sites.size != 1) {
            throw PatchException(
                "Expected one camera layout budget site in Lfj2;->a, found ${sites.size}."
            )
        }

        layoutMethod.addInstructions(
            sites.single() + 1,
            """
                const/high16 v19, 0x0
                cmpg-float v19, v4, v19
                if-gez v19, :cover_budget_done
                add-float v7, v7, v4
                const/high16 v19, 0x42400000
                sub-float v7, v7, v19
                const/high16 v19, 0x42400000
                cmpg-float v4, v7, v19
                if-gez v4, :cover_preview_ready
                move/from16 v7, v19
                :cover_preview_ready
                const/high16 v19, 0x42700000
                cmpg-float v4, v32, v19
                if-gez v4, :cover_shutter_ready
                move/from16 v32, v19
                :cover_shutter_ready
                const/high16 v20, 0x0
                const/high16 v19, 0x41800000
                sub-float v7, v7, v19
                const/high16 v4, 0x41800000
                :cover_budget_done
            """.trimIndent()
        )

        // Header slot height: the root column's first child reserves
        // 45dp (cover) / 72dp (tall) for the top bar. With the header
        // emit skipped, that row would stay as empty space; zero it on
        // cover so the viewfinder moves up and the layout budget grows.
        val headerHeightMove = headerInstructions.indices.singleOrNull { index ->
            val instruction = headerInstructions[index]
            instruction.opcode == Opcode.MOVE_FROM16 &&
                (instruction as? BuilderInstruction22x)?.registerA == 15 &&
                (instruction as? BuilderInstruction22x)?.registerB == 18
        } ?: throw PatchException("Could not find the cover header height in Lfj2;->a.")
        headerLayoutMethod.addInstructions(
            headerHeightMove + 1,
            """
                invoke-static {}, $COMPACT_SCALE->isCoverLayout()Z
                move-result v18
                if-eqz v18, :cover_header_height_stock
                const/high16 v15, 0x0
                :cover_header_height_stock
                nop
            """.trimIndent()
        )

        // Floating top bar: return before the first compose group so
        // the Rollcall / Friends / Profile header is not emitted at all
        // on cover screens. The overlay strip already hides it, but
        // its 48dp slot in the root column still pushed the viewfinder
        // down; skipping the emit reclaims that row (upstream
        // headerHeight = 0).
        val floatingHeaderMethod = LocketFloatingHeaderFingerprint.matchSingle().method
        floatingHeaderMethod.addInstructions(
            0,
            """
                invoke-static {}, $COMPACT_SCALE->isCoverLayout()Z
                move-result v7
                if-eqz v7, :cover_header_visible
                return-void
                :cover_header_visible
                nop
            """.trimIndent()
        )

        // Stock right-controls content (`oj2.a`): the end-aligned
        // column renders a duplicated flip camera button at the
        // bottom-right (beside History). The rail overlay provides the
        // flip control, so skip the stock emit on cover. Its
        // constructor still runs, keeping the rail's callbacks bound.
        LocketRightControlsContentFingerprint.matchSingle().method.addInstructions(
            0,
            """
                invoke-static {}, $COMPACT_SCALE->isCoverLayout()Z
                move-result v0
                if-eqz v0, :cover_stock_right_controls_visible
                sget-object v0, Lkotlin/Unit;->a:Lkotlin/Unit;
                return-object v0
                :cover_stock_right_controls_visible
                nop
            """.trimIndent()
        )

        // Preview shape: stock clips the square viewfinder with a 60%
        // rounded-corner shape, which renders as a circle on cover
        // screens. Split Studio uses a rounded rectangle (upstream
        // borderRadius = cameraWidth / 6.9, about 15% of the viewfinder
        // side), so the corner percentage drops to 15% while folded.
        val previewShapeMethod = LocketPreviewShapeFingerprint.matchSingle().method
        val previewShapeInstructions = previewShapeMethod.instructions.toList()
        val previewShapeConstant = previewShapeInstructions.indices.singleOrNull { index ->
            val instruction = previewShapeInstructions[index]
            instruction.opcode == Opcode.CONST_HIGH16 &&
                (instruction as? NarrowLiteralInstruction)?.narrowLiteral == 0x42700000
        } ?: throw PatchException("Could not find the preview corner percentage in Lne7;->a.")
        previewShapeMethod.implementation!!.removeInstruction(previewShapeConstant)
        previewShapeMethod.addInstructions(
            previewShapeConstant,
            """
                invoke-static {}, $COMPACT_SCALE->isCoverLayout()Z
                move-result v22
                if-eqz v22, :cover_preview_shape_stock
                const/high16 v3, 0x41700000
                goto :cover_preview_shape_ready
                :cover_preview_shape_stock
                const/high16 v3, 0x42700000
                :cover_preview_shape_ready
                nop
            """.trimIndent()
        )
    }
}
