package me.toidicakhia.patches.locket.camera

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.resourcePatch
import java.security.MessageDigest
import me.toidicakhia.patches.locket.HERMES_BUNDLE_PATH
import me.toidicakhia.patches.locket.hermesStringId
import me.toidicakhia.patches.locket.replaceHermesFunctionBodyWithAppendedCopy
import me.toidicakhia.patches.locket.replaceHermesString
import me.toidicakhia.patches.locket.requireHermes96
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY
import me.toidicakhia.patches.util.HermesBytecodeBuilder
import me.toidicakhia.patches.util.Label

/**
 * `boom-gate-outline` in the untouched 1.247.3 bundle. It is only stored as
 * an unused icon name and owns its own storage range, so it can be rewritten
 * without changing any visible icon or touching a neighbouring string.
 */
private const val MODULE_NAME_SOURCE = "boom-gate-outline"
private const val MODULE_NAME = "LocketMic"

/**
 * The React Native module registered by [LocketMicModule]. Module 2099 of the
 * untouched 1.247.3 bundle exports the same `IonIconButton` used by the camera
 * UI.
 */
private const val ICON_BUTTON_MODULE_ID = 2099

/** `Home` in the untouched Locket 1.247.3 bundle. */
private const val HOME_OFFSET = 9_758_565
private const val HOME_SIZE = 7_313

/**
 * SHA-256 of the original 7,313-byte `Home` body. The render tree has to match
 * this exact body; fail loudly instead of adding a button to a different screen.
 */
private const val HOME_SHA256 =
    "03b5942f6e0d217b8f89726c4a24e66069ac2d8cc93b13d7989e02273c5436c8"

/**
 * The same body after "Default to back camera" rewrites the initial facing
 * lookup. Patch order is not guaranteed when only a subset is selected, so
 * accept either version of the untouched render tree.
 */
private const val HOME_SHA256_AFTER_BACK_CAMERA =
    "61eb8e2b9345b6650f02bb24cd6665a278e198b0a283b35d490358bb6aae8319"

/**
 * Adds a React mic toggle to the camera screen's top-right corner, level with
 * the flash button. The button state is kept in React and mirrored to the
 * native Locket Extra preference, so no Activity-level overlay is involved.
 */
internal val locketMicrophoneViewCodePatch = resourcePatch(
    description = "Adds the React microphone button to Locket's camera controls."
) {
    compatibleWith(LOCKET_COMPATIBILITY)

    finalize {
        val bundle = get(HERMES_BUNDLE_PATH)
        var bytecode = bundle.readBytes()
        bytecode.requireHermes96(HERMES_BUNDLE_PATH)

        bytecode.replaceHermesString(
            oldValue = MODULE_NAME_SOURCE,
            newValue = MODULE_NAME,
            label = "the unused camera module-name icon string"
        )

        val original = bytecode.copyOfRange(HOME_OFFSET, HOME_OFFSET + HOME_SIZE)
        val originalSha256 = MessageDigest.getInstance("SHA-256")
            .digest(original)
            .joinToString("") { "%02x".format(it) }
        if (originalSha256 != HOME_SHA256 &&
            originalSha256 != HOME_SHA256_AFTER_BACK_CAMERA
        ) {
            throw PatchException(
                "Home does not match Locket 1.247.3 (sha256=$originalSha256)."
            )
        }

        val jsxId = bytecode.hermesStringId("jsx")
        val propsId = bytecode.hermesStringId("props")
        val childrenId = bytecode.hermesStringId("children")
        val useStateId = bytecode.hermesStringId("useState")
        val useEffectId = bytecode.hermesStringId("useEffect")
        val nativeModulesId = bytecode.hermesStringId("NativeModules")
        val moduleNameId = bytecode.hermesStringId(MODULE_NAME)
        val isEnabledId = bytecode.hermesStringId("isEnabled")
        val setEnabledId = bytecode.hermesStringId("setEnabled")
        val bindId = bytecode.hermesStringId("bind")
        val requireId = bytecode.hermesStringId("__r")
        val iconButtonId = bytecode.hermesStringId("IonIconButton")
        val viewId = bytecode.hermesStringId("View")
        val iconNameId = bytecode.hermesStringId("iconName")
        val sizeId = bytecode.hermesStringId("size")
        val onPressId = bytecode.hermesStringId("onPress")
        val styleId = bytecode.hermesStringId("style")
        val positionId = bytecode.hermesStringId("position")
        val absoluteId = bytecode.hermesStringId("absolute")
        val topId = bytecode.hermesStringId("top")
        val rightId = bytecode.hermesStringId("right")
        val widthId = bytecode.hermesStringId("width")
        val heightId = bytecode.hermesStringId("height")
        val borderRadiusId = bytecode.hermesStringId("borderRadius")
        val backgroundColorId = bytecode.hermesStringId("backgroundColor")
        val alignItemsId = bytecode.hermesStringId("alignItems")
        val justifyContentId = bytecode.hermesStringId("justifyContent")
        val micId = bytecode.hermesStringId("mic")
        val micOffId = bytecode.hermesStringId("mic-off")
        val centerId = bytecode.hermesStringId("center")
        val scrimId = bytecode.hermesStringId("rgba(0, 0, 0, 0.5)")

        val bodyWithoutReturn = original.copyOfRange(0, original.size - 2)
        val offLabel = Label()
        val iconReady = Label()
        val zoomPresent = Label()
        val rightReady = Label()

        val button = HermesBytecodeBuilder().apply {
            getEnvironment(100)
            loadFromEnvironment(101, 100, 4) // react
            loadFromEnvironment(102, 100, 5) // react-native exports

            // const [enabled, setEnabled] = useState(
            //     NativeModules.LocketMic.isEnabled.bind(undefined)
            // )
            getById(93, 101, 168, useStateId)
            getById(95, 102, 170, nativeModulesId)
            getById(96, 95, 171, moduleNameId)
            getById(97, 96, 172, isEnabledId)
            getById(103, 97, 174, bindId)
            loadConstUndefined(99)
            call2(90, 103, 97, 99)
            loadConstUndefined(99)
            call2(92, 93, 99, 90)
            loadConstZero(117)
            getByVal(90, 92, 117)
            loadConstInt(117, 1)
            getByVal(91, 92, 117)

            // const onPress = setEnabled.bind(undefined, !enabled)
            getById(103, 91, 174, bindId)
            loadConstUndefined(99)
            not(107, 90)
            call3(108, 103, 91, 99, 107)

            // useEffect(NativeModules.LocketMic.setEnabled.bind(undefined, enabled),
            //     [enabled])
            getById(94, 101, 169, useEffectId)
            getById(98, 96, 173, setEnabledId)
            getById(103, 98, 174, bindId)
            loadConstUndefined(99)
            mov(107, 90)
            call3(104, 103, 98, 99, 107)
            newArray(105, 1)
            putOwnByIndex(105, 90, 0)
            loadConstUndefined(99)
            call3(106, 94, 99, 104, 105)

            // enabled ? 'mic' : 'mic-off'
            jmpFalse(offLabel, 90)
            loadConstString(109, micId)
            jmp(iconReady)
            mark(offLabel)
            loadConstString(109, micOffId)
            mark(iconReady)

            newObject(115)
            mov(117, 109)
            putNewOwnById(115, 117, iconNameId)
            loadConstInt(117, 18)
            putNewOwnById(115, 117, sizeId)
            mov(117, 108)
            putNewOwnById(115, 117, onPressId)

            // const IonIconButton = global.__r(2099).IonIconButton
            getGlobalObject(110)
            getById(111, 110, 175, requireId)
            loadConstInt(112, ICON_BUTTON_MODULE_ID)
            loadConstUndefined(99)
            call2(110, 111, 99, 112)
            getById(112, 110, 176, iconButtonId)

            loadFromEnvironment(114, 100, 78)
            getById(114, 114, 165, jsxId)
            loadConstUndefined(99)
            call3(113, 114, 99, 112, 115)

            // Wrap the icon button so the absolute style applies to the camera
            // overlay, not to the button's padded inner container. The overlay
            // also holds the flash button (top 24, left 24) and the zoom button
            // (top 24, right 24).
            getById(120, 0, 166, propsId)
            getById(121, 120, 167, childrenId)
            loadConstZero(117)
            getByVal(122, 121, 117)
            getById(120, 122, 166, propsId)
            getById(121, 120, 167, childrenId)
            loadConstInt(117, 1)
            getByVal(122, 121, 117)
            getById(120, 122, 166, propsId)
            getById(121, 120, 167, childrenId)
            loadConstInt(117, 3)
            getByVal(122, 121, 117)
            getById(120, 122, 166, propsId)
            getById(121, 120, 167, childrenId)

            // Leave the top-right corner to the zoom button when it exists.
            loadConstInt(117, 3)
            getByVal(123, 121, 117)
            loadConstUndefined(99)
            strictEq(118, 123, 99)
            jmpFalse(zoomPresent, 118)
            loadConstInt(119, 24)
            jmp(rightReady)
            mark(zoomPresent)
            loadConstInt(119, 70)
            mark(rightReady)

            newObject(114)
            loadConstString(117, absoluteId)
            putNewOwnById(114, 117, positionId)
            loadConstInt(117, 24)
            putNewOwnById(114, 117, topId)
            putNewOwnById(114, 119, rightId)
            loadConstInt(117, 34)
            putNewOwnById(114, 117, widthId)
            putNewOwnById(114, 117, heightId)
            loadConstInt(117, 17)
            putNewOwnById(114, 117, borderRadiusId)
            loadConstString(117, scrimId)
            putNewOwnById(114, 117, backgroundColorId)
            loadConstString(117, centerId)
            putNewOwnById(114, 117, alignItemsId)
            putNewOwnById(114, 117, justifyContentId)

            newObject(115)
            putNewOwnById(115, 114, styleId)
            putNewOwnById(115, 113, childrenId)

            getById(116, 102, 177, viewId)
            loadFromEnvironment(114, 100, 78)
            getById(114, 114, 165, jsxId)
            loadConstUndefined(99)
            call3(113, 114, 99, 116, 115)

            putOwnByIndex(121, 113, 4)

            ret(0)
        }.build()

        val replacement = bodyWithoutReturn + button
        bytecode = bytecode.replaceHermesFunctionBodyWithAppendedCopy(
            pattern = original,
            replacement = replacement,
            highestReadCacheIndex = 177,
            label = "Home"
        )

        bundle.writeBytes(bytecode)
    }
}
