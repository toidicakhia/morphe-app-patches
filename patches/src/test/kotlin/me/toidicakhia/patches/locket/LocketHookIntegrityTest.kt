package me.toidicakhia.patches.locket

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

class LocketHookIntegrityTest {
    private val patchesRoot = File("src/main/kotlin/me/toidicakhia/patches")

    @Test
    fun `no patch passes multi-line smali to singular addInstruction`() {
        val multiLineSingleAdd = Regex("""\baddInstruction\(\s*[^)]*(\"\"\"|\\n)""", RegexOption.DOT_MATCHES_ALL)
        val offenders = patchesRoot.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .filter { multiLineSingleAdd.containsMatchIn(it.readText()) }
            .map { it.relativeTo(patchesRoot).path }
            .toList()
        assertTrue(offenders.isEmpty(), "Multi-line smali passed to singular addInstruction in: $offenders")
    }

    @Test
    fun `concrete object returns in Locket camera patches emit check-cast`() {
        val camSettings = File(patchesRoot, "locket/camera/LocketCameraSettingsPatch.kt").readText()
        val recordVideo = File(patchesRoot, "locket/camera/LocketRecordVideoPatch.kt").readText()
        val filmStyle = File(patchesRoot, "locket/camera/LocketCameraFilmStylePatch.kt").readText()
        val locationSpoof = File(patchesRoot, "locket/privacy/LocketLocationSpoofPatch.kt").readText()
        assertTrue(camSettings.contains("check-cast v\$register, Lmb4;"))
        assertTrue(recordVideo.contains("check-cast v\$register, Ljava/util/LinkedHashMap;"))
        assertTrue(recordVideo.contains("check-cast v\$register, Ljr6;"))
        assertTrue(filmStyle.contains("check-cast v\$providerRegister, \$providerType"))
        assertTrue(locationSpoof.contains("check-cast p4, \$consumerType"))
    }

    @Test
    fun `microphone toggle restores reused pending-recording register`() {
        // Issue #125: the audio flag register is reused as the byte
        // selector for the pending-recording runnable, so the patch must
        // restore its false constant right after the flag write.
        val microphoneToggle = File(
            patchesRoot,
            "locket/camera/LocketMicrophoneTogglePatch.kt"
        ).readText().replace("\r\n", "\n")
        assertTrue(
            microphoneToggle.contains("addInstruction(setIndex + 1, \"const/4 v\$audioRegister, 0x0\")"),
            "Expected microphone toggle to restore the audio flag register after the write"
        )
        assertTrue(
            microphoneToggle.contains("Opcode.CONST_4"),
            "Expected microphone toggle to verify the audio flag register constant"
        )
        val restoreIndex = microphoneToggle.indexOf("addInstruction(setIndex + 1")
        val invokeIndex = microphoneToggle.indexOf("addInstructions(\n            setIndex,")
        assertTrue(
            restoreIndex >= 0 && invokeIndex > restoreIndex,
            "Expected the restore insertion to be emitted before the invoke insertion"
        )
    }

    @Test
    fun `mirror front window accommodates two-instruction photo quality insertion`() {
        val mirror = File(patchesRoot, "locket/camera/LocketMirrorFrontPatch.kt").readText()
        assertTrue(mirror.contains("index + 8"), "Expected widened window (index + 8) in LocketMirrorFrontPatch")
    }
}
