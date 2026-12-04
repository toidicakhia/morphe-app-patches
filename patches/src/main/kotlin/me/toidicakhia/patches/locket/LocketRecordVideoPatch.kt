package me.toidicakhia.patches.locket

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.resourcePatch
import app.morphe.patcher.util.matchSingle
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

private const val SETTINGS = "Lme/toidicakhia/extension/locket/LocketSettings;"
private const val RUNTIME = "Lme/toidicakhia/extension/locket/LocketRuntime;"

/**
 * Hermes bytecode of the feature-status getter. Locket's feature-gate provider
 * uses it for every gate, including `video` and `longer_video`.
 */
private val FEATURE_STATUS_PATTERN = (
    "2901002e0201016c000149000200900900730239005c022e010100920b0173013664bc0600015c007300" +
        "73005c00"
    ).hexToByteArray()

/**
 * An unused MaterialCommunityIcons glyph name. It is only stored as a value in
 * the icon map and has no bytecode references, so it can be rewritten as the
 * native constant name without changing any displayed text.
 */
private const val UNUSED_VIDEO_STRING = "clipboard-check-outline"

/**
 * Replaces the feature-status getter with a wrapper that returns `enabled` for
 * `video` and `longer_video` while the Extra switch publishes the native flag.
 *
 * <p>The stock getter maps a gate to `disabled`, `enabled`, or `subscriber`
 * (which becomes `enabled` only for Gold). The wrapper checks the two video
 * keys first, then falls back to the stock body so every other gate keeps its
 * Remote Config behavior.
 */
internal val locketRecordVideoCodePatch = resourcePatch(
    description = "Adds the video feature-gate wrapper to Locket's Hermes bundle."
) {
    compatibleWith(LOCKET_COMPATIBILITY)

    finalize {
        val bundle = get(HERMES_BUNDLE_PATH)
        val bytecode = bundle.readBytes()
        bytecode.requireHermes96(HERMES_BUNDLE_PATH)

        bytecode.replaceHermesString(
            oldValue = UNUSED_VIDEO_STRING,
            newValue = "android_video_recording",
            label = "the unused video icon string"
        )
        val videoFlagId = bytecode.hermesStringId("android_video_recording")
        val videoId = bytecode.hermesStringId("video")
        val longerVideoId = bytecode.hermesStringId("longer_video")
        val enabledId = bytecode.hermesStringId("enabled")
        val nativeModuleProxyId = bytecode.hermesStringId("nativeModuleProxy")
        val configModuleId = bytecode.hermesStringId("RNFBConfigModule")

        val match = Label()
        val stock = Label()
        val prefix = HermesBytecodeBuilder().apply {
            loadParam(0, 1)
            loadConstString(1, videoId)
            strictEq(2, 0, 1)
            jmpTrue(match, 2)
            loadConstString(1, longerVideoId)
            strictEq(2, 0, 1)
            jmpFalse(stock, 2)

            mark(match)
            getGlobalObject(2)
            getById(2, 2, 0, nativeModuleProxyId)
            getById(2, 2, 1, configModuleId)
            getById(2, 2, 2, videoFlagId)
            jmpFalse(stock, 2)
            loadConstString(0, enabledId)
            ret(0)

            mark(stock)
        }.build()

        val patched = bytecode.replaceHermesFunctionBodyWithAppendedCopy(
            pattern = FEATURE_STATUS_PATTERN,
            replacement = prefix + FEATURE_STATUS_PATTERN,
            highestReadCacheIndex = 2,
            label = "the feature-status getter"
        )
        bundle.writeBytes(patched)
    }
}

/**
 * Adds a "Record video" switch to Locket Extra. While it is on, Locket shows
 * the video camera mode and uses its 10-second Gold recording limit even when
 * the account is not a Gold subscriber. The choice is published as a native
 * constant, so a change applies after an app restart.
 */
@Suppress("unused")
val locketRecordVideoPatch = bytecodePatch(
    name = "Record video",
    description = "Shows Locket's video camera mode and allows 10-second clips without Locket " +
        "Gold. A Locket Extra switch can turn it off.",
    default = true
) {
    compatibleWith(LOCKET_COMPATIBILITY)
    dependsOn(locketExtraMenuPatch)
    dependsOn(locketRecordVideoCodePatch)
    extendWith("extensions/extension.mpe")

    execute {
        // Initialize settings before the React Native bridge reads constants,
        // and mark the video hooks as available to the Extra menu.
        LocketMainApplicationOnCreateFingerprint.matchSingle().method.apply {
            addInstruction(2, "invoke-static {p0}, $SETTINGS->init(Landroid/content/Context;)V")
            addInstruction(3, "invoke-static {}, $SETTINGS->markRecordVideoPatchApplied()V")
        }

        // Publish the switch value before the bridge copies the constants map.
        LocketRemoteConfigGetConstantsFingerprint.matchSingle().method.apply {
            addInstruction(
                instructions.count() - 1,
                "invoke-static {v0}, $RUNTIME->addRecordVideoConfigConstant(Ljava/util/Map;)V"
            )
        }
    }
}
