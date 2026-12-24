package me.toidicakhia.patches.shopee

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.*
import app.morphe.patcher.util.matchSingle
import app.morphe.patcher.util.returnEarly
import me.toidicakhia.patches.shared.Constants.SHOPEE_COMPATIBILITY
import me.toidicakhia.patches.shared.Constants.SHOPEE_PH_COMPATIBILITY

@Suppress("unused")
val shopeeBypassAntiFraudPatch = patch(
    name = "Bypass anti-fraud checks",
    description = "Empties SHPSSDK risk assessments, risk/long tokens and install reports so daily check-in and coin claims are not rejected by server-side B05 device flags.",
    default = true,
) {
    compatibleWith(SHOPEE_COMPATIBILITY, SHOPEE_PH_COMPATIBILITY)

    execute {
        // Java-visible risk list shared by assessRisk/getRiskSync/getExtRiskSync
        // and every app/RN/web bridge. Native token generation is left alone here.
        ShopeeShpssdkRiskFingerprint.matchSingle().method.addInstructions(
            0,
            """
                new-instance v0, Ljava/util/ArrayList;
                invoke-direct {v0}, Ljava/util/ArrayList;-><init>()V
                return-object v0
            """.trimIndent(),
        )

        // ShpssInstall report channel (/mini/rp, types 1-6 incl. report()):
        // early return stops the retries and the runtime_recollect counter updates.
        ShopeeShpssInstallReportFingerprint.matchSingle().method.returnEarly()

        // Tracker security data (miniUuid/miniToken via getCustomData()):
        // empty map makes ShopeeTrackerConfig stop attaching the mini token.
        ShopeeShpssInstallCustomDataFingerprint.matchSingle().method.addInstructions(
            0,
            """
                new-instance v0, Ljava/util/HashMap;
                invoke-direct {v0}, Ljava/util/HashMap;-><init>()V
                return-object v0
            """.trimIndent(),
        )

        // Sync risk token (SHPSSDK.getRiskToken -> NativeUtil.getRiskToken)
        // and its async fallback builder.
        ShopeeRiskTokenFingerprint.matchSingle().method.addInstructions(
            0,
            """
                const-string v0, ""
                return-object v0
            """.trimIndent(),
        )
        ShopeeRiskTokenFallbackFingerprint.matchSingle().method.addInstructions(
            0,
            """
                const-string v0, ""
                return-object v0
            """.trimIndent(),
        )

        // Long token (SHPSSDK.getLongToken, native op 65535).
        ShopeeLongTokenFingerprint.matchSingle().method.addInstructions(
            0,
            """
                const-string v0, ""
                return-object v0
            """.trimIndent(),
        )

        // Async delivery choke point: replace the native-supplied token with
        // empty before SPSRiskTokenCallback/delegate handling. The fallback
        // inside this method now also resolves to "" via the builder above.
        ShopeeRiskTokenCallbackFingerprint.matchSingle().method.addInstructions(
            0,
            """
                const-string p2, ""
            """.trimIndent(),
        )
    }
}
