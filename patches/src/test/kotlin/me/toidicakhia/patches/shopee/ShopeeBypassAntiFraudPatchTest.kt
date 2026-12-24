package me.toidicakhia.patches.shopee

import app.morphe.patcher.Fingerprint
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ShopeeBypassAntiFraudPatchTest {
    @Test
    fun `patch metadata targets Shopee VN and PH and is enabled by default`() {
        assertEquals("Bypass anti-fraud checks", shopeeBypassAntiFraudPatch.name)
        assertTrue(shopeeBypassAntiFraudPatch.default)
        assertNotNull(shopeeBypassAntiFraudPatch.description)
        val packages = shopeeBypassAntiFraudPatch.compatibility.orEmpty().map { it.packageName }.toSet()
        assertEquals(setOf("com.shopee.vn", "com.shopee.ph"), packages)
    }

    @Test
    fun `ShopeeShpssdkRiskFingerprint targets SHPSSDK risk aggregation`() {
        val fpClass = Fingerprint::class.java
        assertEquals(
            "Lcom/shopee/shpssdk/utils/uuwuuwuuu/vvvvwvvvu;",
            fpClass.getMethod("getDefiningClass").invoke(ShopeeShpssdkRiskFingerprint),
        )
        assertEquals(
            "vwvvvwuwv",
            fpClass.getMethod("getName").invoke(ShopeeShpssdkRiskFingerprint),
        )
        assertEquals(
            "Ljava/util/List;",
            fpClass.getMethod("getReturnType").invoke(ShopeeShpssdkRiskFingerprint),
        )
        assertEquals(
            listOf("I"),
            fpClass.getMethod("getParameters").invoke(ShopeeShpssdkRiskFingerprint),
        )
    }
    @Test
    fun `v2 fingerprints target install report, custom data and token builders`() {
        val fpClass = Fingerprint::class.java
        fun assertFp(
            fingerprint: Any,
            definingClass: String,
            name: String,
            returnType: String,
            parameters: List<String>,
        ) {
            assertEquals(definingClass, fpClass.getMethod("getDefiningClass").invoke(fingerprint), name)
            assertEquals(name, fpClass.getMethod("getName").invoke(fingerprint), name)
            assertEquals(returnType, fpClass.getMethod("getReturnType").invoke(fingerprint), name)
            assertEquals(parameters, fpClass.getMethod("getParameters").invoke(fingerprint), name)
        }
        assertFp(
            ShopeeShpssInstallReportFingerprint,
            "Lcom/shopee/shpssdk/ShpssInstall;",
            "wwvvuvvuv",
            "V",
            listOf("Ljava/lang/String;", "I"),
        )
        assertFp(
            ShopeeShpssInstallCustomDataFingerprint,
            "Lcom/shopee/shpssdk/ShpssInstall;",
            "getCustomData",
            "Ljava/util/Map;",
            emptyList(),
        )
        assertFp(
            ShopeeRiskTokenFingerprint,
            "Lcom/shopee/shpssdk/utils/wwwvwvwwu;",
            "vuvvwvwwu",
            "Ljava/lang/String;",
            emptyList(),
        )
        assertFp(
            ShopeeRiskTokenFallbackFingerprint,
            "Lcom/shopee/shpssdk/utils/wwwvwvwwu;",
            "vvwvwvwwu",
            "Ljava/lang/String;",
            emptyList(),
        )
        assertFp(
            ShopeeLongTokenFingerprint,
            "Lcom/shopee/shpssdk/utils/wwwvwvwwu;",
            "wwvwwuwvv",
            "Ljava/lang/String;",
            emptyList(),
        )
        assertFp(
            ShopeeRiskTokenCallbackFingerprint,
            "Lcom/shopee/shpssdk/utils/wwwvwvwwu;",
            "vvwuvuwuu",
            "V",
            listOf("Ljava/lang/String;", "Ljava/lang/String;"),
        )
    }
}
