package me.toidicakhia.patches.wifikey

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.*
import app.morphe.patcher.util.matchSingle
import me.toidicakhia.patches.shared.Constants.WIFIMASTER_COMPATIBILITY
import org.w3c.dom.Document
import org.w3c.dom.Element

private const val ANDROID_NS = "http://schemas.android.com/apk/res/android"
private const val EXTRA_ACTIVITY_CLASS = "me.toidicakhia.extension.wifikey.WiFiKeyExtraActivity"
private const val SETTINGS_FRAGMENT_CLASS = "Lcom/lantern/settings/ui/SettingsFragment;"
private const val EXTRA_PREFERENCE_KEY = "wifikey_extra"

private fun addExtraActivity(document: Document) {
    val application = document.getElementsByTagName("application").item(0) as? Element
        ?: throw PatchException("WiFi Master Extra: AndroidManifest.xml has no application element")
    for (index in 0 until application.childNodes.length) {
        val child = application.childNodes.item(index) as? Element ?: continue
        if (child.tagName == "activity" &&
            (child.getAttribute("android:name") == EXTRA_ACTIVITY_CLASS ||
                child.getAttributeNS(ANDROID_NS, "name") == EXTRA_ACTIVITY_CLASS)) {
            return
        }
    }
    val activity = document.createElement("activity").apply {
        setAttribute("android:name", EXTRA_ACTIVITY_CLASS)
        setAttribute("android:exported", "false")
        setAttribute("android:theme", "@android:style/Theme.Material.Light.NoActionBar")
    }
    application.appendChild(activity)
}

private fun addExtraStrings(path: String) {
    resourceXml(path, copy = false).use { xml ->
        if (xml.resourceOrNull("wifikey_extra_title") == null) {
            xml.root.appendChild("string") {
                setAttribute("name", "wifikey_extra_title")
                text = "WiFi Master Extra"
            }
        }
        if (xml.resourceOrNull("wifikey_extra_summary") == null) {
            xml.root.appendChild("string") {
                setAttribute("name", "wifikey_extra_summary")
                text = "Runtime switches for patched features"
            }
        }
    }
}

private fun addExtraPreference() {
    resourceXml("res/xml/settings_main.xml", copy = true).use { xml ->
        if (xml.root.elementByAttributeOrNull("android:key", EXTRA_PREFERENCE_KEY) != null) {
            return
        }
        xml.root.appendChild("Preference") {
            setAttribute("android:key", EXTRA_PREFERENCE_KEY)
            setAttribute("android:title", "@string/wifikey_extra_title")
            setAttribute("android:summary", "@string/wifikey_extra_summary")
            setAttribute("app:iconSpaceReserved", "false")
        }
    }
}

/**
 * Hidden always-on patch: unnamed so Morphe does not list it, and pulled in as a
 * dependency by wifiKeySignatureCheckPatch (which every WiFi Master patch
 * depends on). It adds the Extra settings row and screen to App Settings.
 */
@Suppress("unused")
val wifiKeyExtraPatch = patch(
    default = true,
) {
    compatibleWith(WIFIMASTER_COMPATIBILITY)
    extendWith("extensions/extension.mpe")

    execute {
        // Register the full-screen Extra settings activity.
        document("AndroidManifest.xml").use(::addExtraActivity)

        // Bind the Extra preferences as early as possible in the main process.
        WiFiKeyAppOnCreateFingerprint.matchSingle().method.addInstructions(
            0,
            "invoke-static {p0}, Lme/toidicakhia/extension/wifikey/WiFiKeyExtraEntry;->install(Landroid/content/Context;)V",
        )

        // Add the row to the app's native App Settings preference screen.
        addExtraStrings("res/values/strings.xml")
        addExtraPreference()

        // Route the preference click to the Extra screen from SettingsFragment's
        // onPreferenceTreeClick override.
        val clickHandler = WiFiKeySettingsClickFingerprint.matchSingle().method
        clickHandler.requireLocalRegisters(2, "WiFi Master Extra")
        clickHandler.addInstructions(
            0,
            """
                const-string v0, "$EXTRA_PREFERENCE_KEY"
                invoke-virtual {p0, v0}, Landroidx/preference/PreferenceFragmentCompat;->l(Ljava/lang/String;)Landroidx/preference/Preference;
                move-result-object v0
                if-ne p1, v0, :wifikey_extra_continue
                invoke-virtual {p0}, Landroidx/fragment/app/Fragment;->getActivity()Landroidx/fragment/app/FragmentActivity;
                move-result-object v0
                invoke-static {v0}, Lme/toidicakhia/extension/wifikey/WiFiKeyExtraEntry;->open(Landroid/app/Activity;)V
                const/4 v0, 0x1
                return v0
                :wifikey_extra_continue
            """.trimIndent(),
        )
    }
}
