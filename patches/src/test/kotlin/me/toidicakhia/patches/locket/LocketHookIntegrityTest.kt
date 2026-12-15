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
        assertTrue(camSettings.contains("check-cast v\$register, Lva4;"))
        assertTrue(recordVideo.contains("check-cast v\$register, Ljava/util/LinkedHashMap;"))
        assertTrue(recordVideo.contains("check-cast v\$register, Lep6;"))
    }

    @Test
    fun `mirror front window accommodates two-instruction photo quality insertion`() {
        val mirror = File(patchesRoot, "locket/camera/LocketMirrorFrontPatch.kt").readText()
        assertTrue(mirror.contains("index + 8"), "Expected widened window (index + 8) in LocketMirrorFrontPatch")
    }
}
