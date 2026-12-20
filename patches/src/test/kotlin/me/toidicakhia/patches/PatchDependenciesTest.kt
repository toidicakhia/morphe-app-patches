package me.toidicakhia.patches

import app.morphe.patcher.patch.Patch
import app.morphe.patcher.patch.ResourcePatch
import me.toidicakhia.patches.calc991.disableAppLovinCrashReporterPatch
import me.toidicakhia.patches.calc991.pairIpBypassPatch
import me.toidicakhia.patches.ezviz.ezvizRemoveAdsPatch
import me.toidicakhia.patches.ezviz.ezvizSignatureCheckPatch
import me.toidicakhia.patches.ezviz.ezvizSslUnpinningPatch
import me.toidicakhia.patches.gnav.account.gnavDisableForcedSignOutPatch
import me.toidicakhia.patches.gnav.integrity.gnavBypassIntegrityPatch
import me.toidicakhia.patches.gnav.misc.gnavDisableUpdatePromptsPatch
import me.toidicakhia.patches.gnav.misc.gnavNavigationUxTweaksPatch
import me.toidicakhia.patches.gnav.premium.gnavUnlockPremiumPatch
import me.toidicakhia.patches.gnav.privacy.gnavDisableTelemetryPatch
import me.toidicakhia.patches.gnav.system.gnavMicroGSupportPatch
import me.toidicakhia.patches.gnav.watch.gnavUnlockHuaweiHealthPatch
import me.toidicakhia.patches.gnav.watch.gnavUnlockMiFitnessPatch
import me.toidicakhia.patches.httpmock.httpMockPayloadWorkspacePatch
import me.toidicakhia.patches.locket.camera.*
import me.toidicakhia.patches.locket.debug.locketUploadSizePatch
import me.toidicakhia.patches.locket.extra.locketExtraMenuPatch
import me.toidicakhia.patches.locket.locketCameraControlsPatch
import me.toidicakhia.patches.locket.locketConfigConstantsPatch
import me.toidicakhia.patches.locket.locketSettingsInitPatch
import me.toidicakhia.patches.locket.privacy.locketHideFromRecentsPatch
import me.toidicakhia.patches.netmonster.netMonsterBypassPairIpPatch
import me.toidicakhia.patches.netmonster.netMonsterFixGoogleMapsPatch
import me.toidicakhia.patches.shared.Constants.TDTU_COMPATIBILITY
import me.toidicakhia.patches.shared.Constants.TDTU_PACKAGE_NAME
import me.toidicakhia.patches.shared.gms.microGResourcePatch
import me.toidicakhia.patches.tdtu.fixes.tdtuNotificationFixPatch
import me.toidicakhia.patches.tdtu.fixes.tdtuNotificationManifestPatch
import me.toidicakhia.patches.tdtu.privacy.tdtuDisableTelemetryPatch
import me.toidicakhia.patches.tdtu.privacy.tdtuPrivacyHardeningPatch
import me.toidicakhia.patches.tdtu.privacy.tdtuPrivacyManifestResourcePatch
import me.toidicakhia.patches.tdtu.privacy.tdtuUnusedAssetsCleanupPatch
import me.toidicakhia.patches.tdtu.system.tdtuDisableImpellerPatch
import me.toidicakhia.patches.tdtu.system.tdtuDisableInAppUpdatesPatch
import me.toidicakhia.patches.tdtu.system.tdtuDisablePlayStoreUpdatesPatch
import me.toidicakhia.patches.tdtu.tdtuNotificationHookPatch
import me.toidicakhia.patches.tdtu.tdtuPrefsHookPatch
import me.toidicakhia.patches.tdtu.tdtuPrefsSetStringHookPatch
import me.toidicakhia.patches.tdtu.tdtuRuntimeConfigPatch
import me.toidicakhia.patches.tdtu.tdtuWindowHookPatch
import me.toidicakhia.patches.tdtu.ui.tdtuKeepScreenAwakePatch
import me.toidicakhia.patches.tdtu.ui.tdtuMaterial3ExpressivePatch
import me.toidicakhia.patches.tdtu.ui.tdtuRotationManifestResourcePatch
import me.toidicakhia.patches.tdtu.ui.tdtuRotationPatch
import me.toidicakhia.patches.tdtu.ui.tdtuSettingsMenuPatch
import me.toidicakhia.patches.tdtu.ui.tdtuSettingsTileResourcePatch
import me.toidicakhia.patches.universalcopy.bypassPairIpPatch
import me.toidicakhia.patches.universalcopy.removeInternetPermissionPatch
import me.toidicakhia.patches.wifikey.wifiKeyBypassSslPinningPatch
import me.toidicakhia.patches.wifikey.wifiKeyDisableAnalyticsPatch
import me.toidicakhia.patches.wifikey.wifiKeyMicroGSupportPatch
import me.toidicakhia.patches.wifikey.wifiKeyRemoveAdsPatch
import me.toidicakhia.patches.wifikey.wifiKeySignatureCheckPatch
import me.toidicakhia.patches.wifikey.wifiKeySpoofFirebaseCertPatch
import me.toidicakhia.patches.wifikey.wifiKeySpoofPurchasePatch
import me.toidicakhia.patches.httpmock.bypassPairIpPatch as httpMockBypassPairIpPatch
import me.toidicakhia.patches.httpmock.unlockVipPatch as httpMockUnlockVipPatch
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PatchDependenciesTest {
    @Test
    fun `standalone patches declare required PairIP, permission, and config dependencies`() {
        assertTrue(pairIpBypassPatch in disableAppLovinCrashReporterPatch.dependencies)
        assertTrue(netMonsterBypassPairIpPatch in netMonsterFixGoogleMapsPatch.dependencies)
        assertTrue(bypassPairIpPatch in removeInternetPermissionPatch.dependencies)
        assertTrue(locketMicrophonePermissionPatch in locketRecordVideoPatch.dependencies)
        assertTrue(locketCameraZoomClampPatch in locketVolumeZoomPatch.dependencies)
        assertTrue(locketZoomPickerPatch in locketCustomZoomStopsPatch.dependencies)
        assertTrue(locketConfigConstantsPatch in locketFastCameraPatch.dependencies)
        assertTrue(locketConfigConstantsPatch in locketUploadSizePatch.dependencies)
    }

    @Test
    fun `locket patches share camera controls and settings init dependencies`() {
        assertTrue(locketCameraControlsPatch in locketMicrophoneTogglePatch.dependencies)
        assertTrue(locketCameraControlsPatch in locketZoomPickerPatch.dependencies)
        assertTrue(locketCameraControlsPatch in locketVolumeZoomPatch.dependencies)
        assertTrue(locketCameraControlsPatch in locketFlashlightPatch.dependencies)
        assertTrue(locketSettingsInitPatch in locketCustomZoomStopsPatch.dependencies)
        assertTrue(locketSettingsInitPatch in locketHideFromRecentsPatch.dependencies)
        assertTrue(locketSettingsInitPatch in locketExtraMenuPatch.dependencies)
        assertTrue(locketSettingsInitPatch in locketConfigConstantsPatch.dependencies)
    }

    @Test
    fun `wifikey user-facing patches depend on wifiKeySignatureCheckPatch and shared MicroG resource patch`() {
        listOf(
            wifiKeyBypassSslPinningPatch,
            wifiKeyDisableAnalyticsPatch,
            wifiKeyMicroGSupportPatch,
            wifiKeyRemoveAdsPatch,
            wifiKeySpoofFirebaseCertPatch,
            wifiKeySpoofPurchasePatch,
        ).forEach { patch ->
            assertTrue(
                wifiKeySignatureCheckPatch in patch.dependencies,
                "Expected ${patch.name} to depend on wifiKeySignatureCheckPatch",
            )
        }
        assertTrue(microGResourcePatch in wifiKeyMicroGSupportPatch.dependencies)
    }

    @Test
    fun `ezviz and httpmock patches declare required bypass and workspace dependencies`() {
        assertTrue(ezvizSignatureCheckPatch in ezvizRemoveAdsPatch.dependencies)
        assertTrue(ezvizSignatureCheckPatch in ezvizSslUnpinningPatch.dependencies)

        assertTrue(httpMockPayloadWorkspacePatch in httpMockBypassPairIpPatch.dependencies)
        assertTrue(httpMockBypassPairIpPatch in httpMockUnlockVipPatch.dependencies)
        assertTrue(httpMockPayloadWorkspacePatch in httpMockUnlockVipPatch.dependencies)
    }

    @Test
    fun `camera control visibility fingerprint is hooked only in LocketSharedPatches`() {
        val locketRoot = File("src/main/kotlin/me/toidicakhia/patches/locket")
        val hookFiles = locketRoot.walkTopDown()
            .filter { it.isFile && it.extension == "kt" && it.name != "LocketFingerprints.kt" }
            .filter { it.readText().contains("LocketCameraControlVisibilityFingerprint") }
            .map { it.relativeTo(locketRoot).path.replace('\\', '/') }
            .sorted()
            .toList()
        assertEquals(listOf("LocketSharedPatches.kt"), hookFiles)
    }

    @Test
    fun `gnav patches declare integrity bypass dependency`() {
        assertTrue(gnavBypassIntegrityPatch in gnavUnlockPremiumPatch.dependencies)
        assertTrue(gnavBypassIntegrityPatch in gnavMicroGSupportPatch.dependencies)
        assertTrue(gnavBypassIntegrityPatch in gnavUnlockMiFitnessPatch.dependencies)
        assertTrue(gnavBypassIntegrityPatch in gnavUnlockHuaweiHealthPatch.dependencies)
        assertTrue(gnavBypassIntegrityPatch in gnavDisableUpdatePromptsPatch.dependencies)
        assertTrue(gnavBypassIntegrityPatch in gnavDisableTelemetryPatch.dependencies)
        assertTrue(gnavBypassIntegrityPatch in gnavDisableForcedSignOutPatch.dependencies)
        assertTrue(gnavBypassIntegrityPatch in gnavNavigationUxTweaksPatch.dependencies)
    }

    @Test
    fun `tdtu student patches target TDTU_COMPATIBILITY and declare internal hook and resource dependencies`() {
        val allTdtuPatches: List<Patch<*>> = listOf(
            tdtuMaterial3ExpressivePatch,
            tdtuSettingsMenuPatch,
            tdtuRotationPatch,
            tdtuKeepScreenAwakePatch,
            tdtuNotificationFixPatch,
            tdtuPrivacyHardeningPatch,
            tdtuDisableTelemetryPatch,
            tdtuDisableInAppUpdatesPatch,
            tdtuDisablePlayStoreUpdatesPatch,
            tdtuDisableImpellerPatch,
        )

        assertEquals(10, allTdtuPatches.size)
        val names = allTdtuPatches.map { assertNotNull(it.name, "User-facing TDTU patch must have a name") }
        assertEquals(10, names.toSet().size, "All 10 TDTU patches must have unique names")

        for (patch in allTdtuPatches) {
            val compatibility = assertNotNull(patch.compatibility, "Missing compatibility on ${patch.name}")
            assertTrue(
                TDTU_COMPATIBILITY in compatibility,
                "Expected TDTU_COMPATIBILITY on ${patch.name}",
            )
            assertTrue(
                compatibility.all { it.packageName == TDTU_PACKAGE_NAME },
                "Unexpected packageName in compatibility of ${patch.name}",
            )
        }

        // Direct internal hook dependencies
        assertTrue(tdtuRuntimeConfigPatch in tdtuMaterial3ExpressivePatch.dependencies)
        assertTrue(tdtuWindowHookPatch in tdtuMaterial3ExpressivePatch.dependencies)
        assertTrue(tdtuPrefsHookPatch in tdtuMaterial3ExpressivePatch.dependencies)
        assertTrue(tdtuPrefsSetStringHookPatch in tdtuMaterial3ExpressivePatch.dependencies)

        assertTrue(tdtuWindowHookPatch in tdtuKeepScreenAwakePatch.dependencies)
        assertTrue(tdtuPrefsHookPatch in tdtuDisableInAppUpdatesPatch.dependencies)
        assertTrue(tdtuNotificationManifestPatch in tdtuNotificationFixPatch.dependencies)
        assertTrue(tdtuNotificationHookPatch in tdtuNotificationFixPatch.dependencies)

        assertTrue(tdtuSettingsTileResourcePatch in tdtuSettingsMenuPatch.dependencies)
        assertTrue(tdtuWindowHookPatch in tdtuSettingsMenuPatch.dependencies)
        assertTrue(tdtuPrefsHookPatch in tdtuSettingsMenuPatch.dependencies)
        assertTrue(tdtuPrefsSetStringHookPatch in tdtuSettingsMenuPatch.dependencies)
        assertTrue(tdtuNotificationHookPatch in tdtuSettingsMenuPatch.dependencies)

        // All shared-hook patches reach tdtuRuntimeConfigPatch transitively
        fun collectTransitiveDeps(root: Patch<*>): Set<Patch<*>> {
            val visited = linkedSetOf<Patch<*>>()
            val queue = ArrayDeque(root.dependencies)
            while (queue.isNotEmpty()) {
                val dep = queue.removeFirst()
                if (visited.add(dep)) {
                    queue.addAll(dep.dependencies)
                }
            }
            return visited
        }

        val sharedHookPatches = listOf(
            tdtuMaterial3ExpressivePatch,
            tdtuSettingsMenuPatch,
            tdtuKeepScreenAwakePatch,
            tdtuNotificationFixPatch,
            tdtuDisableInAppUpdatesPatch,
        )
        for (patch in sharedHookPatches) {
            assertTrue(
                tdtuRuntimeConfigPatch in collectTransitiveDeps(patch),
                "Expected transitive dependency on tdtuRuntimeConfigPatch for ${patch.name}",
            )
        }

        // Companion resource/manifest dependencies
        assertTrue(tdtuRotationManifestResourcePatch in tdtuRotationPatch.dependencies)
        assertTrue(tdtuPrivacyManifestResourcePatch in tdtuPrivacyHardeningPatch.dependencies)
        assertTrue(tdtuUnusedAssetsCleanupPatch in tdtuPrivacyHardeningPatch.dependencies)

        val playStoreResourceDep = tdtuDisablePlayStoreUpdatesPatch.dependencies.single()
        assertTrue(playStoreResourceDep is ResourcePatch)
        assertNull(playStoreResourceDep.name)
    }
}
