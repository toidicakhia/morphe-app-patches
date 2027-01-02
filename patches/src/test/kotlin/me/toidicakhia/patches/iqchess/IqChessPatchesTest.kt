package me.toidicakhia.patches.iqchess

import app.morphe.patcher.patch.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import me.toidicakhia.patches.shared.Constants.IQCHESS_COMPATIBILITY
import me.toidicakhia.patches.shared.gms.microGResourcePatch

class IqChessPatchesTest {

    private val allPatches: List<Patch> = listOf(
        iqChessBypassPairIpPatch,
        iqChessDisableAnalyticsPatch,
        iqChessMicroGSupportPatch,
        iqChessRemoveAdIdPermissionsPatch,
        iqChessTrustUserCertificatesPatch,
    )

    @Test
    fun `compatibility targets IQChess 2_5_5 for APKS bundles`() {
        assertEquals("IQChess", IQCHESS_COMPATIBILITY.name)
        assertEquals("org.iqchess.iqchess", IQCHESS_COMPATIBILITY.packageName)
        assertEquals(ApkFileType.APKS, IQCHESS_COMPATIBILITY.apkFileType)
        assertEquals(
            setOf("4e4d7480b31283774977c8acb033c4f07918fe81707fdbc1c0150ecd5dbf5a70"),
            IQCHESS_COMPATIBILITY.signatures,
        )
        val target = IQCHESS_COMPATIBILITY.targets.single()
        assertEquals("2.5.5", target.version)
        assertTrue(assertNotNull(target.versionCodes).values.all { it == 283 })
        assertEquals(24, target.minSdk)
    }

    @Test
    fun `IQChess patches have unique names and target the package`() {
        assertEquals(
            listOf(
                "Bypass PairIP",
                "Disable analytics / telemetry",
                "MicroG-RE support",
                "Remove ad ID permissions",
                "Trust user certificates",
            ),
            allPatches.mapNotNull { it.name },
        )
        allPatches.forEach { patch ->
            assertNotNull(patch.description)
            val compat = assertNotNull(patch.compatibility)
            assertTrue(
                compat.all { it.packageName == "org.iqchess.iqchess" },
                "Expected ${patch.name} to target IQChess",
            )
        }
    }

    @Test
    fun `default-on patches match the published selection`() {
        assertTrue(iqChessBypassPairIpPatch.default)
        assertTrue(iqChessDisableAnalyticsPatch.default)
        assertFalse(iqChessMicroGSupportPatch.default)
        assertTrue(iqChessRemoveAdIdPermissionsPatch.default)
        assertFalse(iqChessTrustUserCertificatesPatch.default)
    }

    @Test
    fun `all feature patches depend on the PairIP bypass`() {
        for (patch in allPatches) {
            if (patch === iqChessBypassPairIpPatch) continue
            assertTrue(
                iqChessBypassPairIpPatch in patch.dependencies,
                "Expected ${patch.name} to depend on iqChessBypassPairIpPatch",
            )
        }
        assertTrue(microGResourcePatch in iqChessMicroGSupportPatch.dependencies)
    }

    @Test
    fun `analytics metadata disables Firebase, Crashlytics, Sessions and Facebook collection`() {
        assertEquals("false", IQCHESS_TELEMETRY_META_DATA["firebase_data_collection_default_enabled"])
        assertEquals("false", IQCHESS_TELEMETRY_META_DATA["firebase_analytics_collection_enabled"])
        assertEquals("false", IQCHESS_TELEMETRY_META_DATA["google_analytics_adid_collection_enabled"])
        assertEquals("false", IQCHESS_TELEMETRY_META_DATA["google_analytics_ssaid_collection_enabled"])
        assertEquals("false", IQCHESS_TELEMETRY_META_DATA["google_analytics_automatic_screen_reporting_enabled"])
        assertEquals("false", IQCHESS_TELEMETRY_META_DATA["firebase_crashlytics_collection_enabled"])
        assertEquals("false", IQCHESS_TELEMETRY_META_DATA["firebase_sessions_enabled"])
        assertEquals("false", IQCHESS_TELEMETRY_META_DATA["com.facebook.sdk.AutoLogAppEventsEnabled"])
        assertEquals("false", IQCHESS_TELEMETRY_META_DATA["com.facebook.sdk.AdvertiserIDCollectionEnabled"])
        val description = iqChessDisableAnalyticsPatch.description.orEmpty()
        assertTrue(description.contains("Firebase Analytics"))
        assertTrue(description.contains("Crashlytics"))
        assertTrue(description.contains("Sessions"))
        assertTrue(description.contains("FCM"))
        assertTrue(description.contains("Facebook"))
        assertTrue(description.contains("rewarded ad"))
    }

    @Test
    fun `ad ID permissions cover the manifest entries present in IQChess`() {
        assertTrue("com.google.android.gms.permission.AD_ID" in IQCHESS_AD_ID_PERMISSIONS)
        assertTrue("android.permission.ACCESS_ADSERVICES_AD_ID" in IQCHESS_AD_ID_PERMISSIONS)
        assertTrue("android.permission.ACCESS_ADSERVICES_ATTRIBUTION" in IQCHESS_AD_ID_PERMISSIONS)
        assertTrue("android.permission.ACCESS_ADSERVICES_TOPICS" in IQCHESS_AD_ID_PERMISSIONS)
        assertTrue("android.permission.ACCESS_ADSERVICES_CUSTOM_AUDIENCE" in IQCHESS_AD_ID_PERMISSIONS)
        assertTrue(
            "com.google.android.finsky.permission.BIND_GET_INSTALL_REFERRER_SERVICE" in
                IQCHESS_AD_ID_PERMISSIONS,
        )
    }
}
