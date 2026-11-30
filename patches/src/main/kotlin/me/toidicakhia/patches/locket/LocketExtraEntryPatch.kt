package me.toidicakhia.patches.locket

import app.morphe.patcher.patch.resourcePatch
import me.toidicakhia.patches.shared.Constants.LOCKET_COMPATIBILITY

/**
 * Locket's settings are rendered by React Native/Hermes, so a native row cannot
 * be inserted directly. 1.247.3 has a hidden "Try new features early" row,
 * gated by the `beta_features_enabled` Remote Config flag, that only opens a
 * beta signup page. This patch:
 *
 * - stubs `betaFeaturesEnabled()` to true so the row is always rendered;
 * - points its handler at Locket's existing `com.locket.locket` deep-link
 *   scheme, which `MainActivity.onNewIntent` can intercept;
 * - relabels the row to "Locket Extra" in the locales present in the string
 *   table.
 *
 * The row keeps its existing gift icon and position in the profile menu, so no
 * new Activity, permission or network access is introduced.
 *
 * The bundle edit runs in `finalize` rather than `execute`. `LocketGoldBadgePatch`
 * checks the SHA-1 of the untouched 1.247.3 bundle, and this unnamed dependency
 * would otherwise run before it. Finalize runs after every patch, so the Gold
 * badge and Gold unlock patches still see the bundle they expect.
 */
internal val locketExtraEntryPatch = resourcePatch(
    description = "Turns Locket's hidden beta-features row into a Locket Extra entry."
) {
    compatibleWith(LOCKET_COMPATIBILITY)

    finalize {
        val bundle = get(HERMES_BUNDLE_PATH)
        val bytecode = bundle.readBytes()
        bytecode.requireHermes96(HERMES_BUNDLE_PATH)

        // betaFeaturesEnabled() reads the beta_features_enabled Remote Config
        // flag. The row is the only caller, so forcing it true only makes the
        // entry visible; it does not enable other beta features.
        bytecode.stubHermesBoolGetter(
            BETA_FEATURES_ENABLED_METHOD,
            value = true,
            label = "betaFeaturesEnabled"
        )

        // The row's handler calls Linking.openURL with this exact string.
        // com.locket.locket already has a VIEW intent filter on AppEntry, so
        // the URL reaches MainActivity without a manifest change.
        bytecode.replaceHermesString(
            oldValue = BETA_FEATURES_URL,
            newValue = EXTRA_ENTRY_URL,
            label = "the beta-features URL"
        )

        // The Korean translation is not present in the 1.247.3 string table.
        // Missing values are ignored so a future bundle layout can be handled
        // without changing this list.
        LOCALE_LABELS.forEach { label ->
            bytecode.replaceHermesString(
                oldValue = label,
                newValue = ENTRY_LABEL,
                label = "the \"$label\" beta-features label",
                required = false
            )
        }

        bytecode.rehashHermes()
        bundle.writeBytes(bytecode)
    }
}

private const val ENTRY_LABEL = "Locket Extra"
private const val BETA_FEATURES_URL = "https://locket.camera/secret"
private const val EXTRA_ENTRY_URL = "com.locket.locket://x/extras"

/** betaFeaturesEnabled() in the Locket 1.247.3 Hermes bundle. */
private val BETA_FEATURES_ENABLED_METHOD =
    "2900002e000002360100015c76005102010037010202c56d7300472d53000102005c00".hexToByteArray()

private val LOCALE_LABELS = listOf(
    "Try new features early",
    "Thử trước các tính năng mới",
    "Prueba las nuevas funciones primero",
    "Experimente novos recursos antes",
    "Essayer les nouvelles fonctionnalités en accès anticipé",
    "Coba fitur baru lebih dulu",
    "ลองใช้คุณสมบัติใหม่ตั้งแต่ต้น"
)

private fun String.hexToByteArray(): ByteArray =
    chunked(2).map { it.toInt(16).toByte() }.toByteArray()
