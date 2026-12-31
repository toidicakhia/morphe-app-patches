package me.toidicakhia.patches.proxyman

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.*
import me.toidicakhia.patches.shared.Constants.PROXYMAN_COMPATIBILITY
import org.w3c.dom.Document
import org.w3c.dom.Element

private const val ANDROID_MANIFEST = "AndroidManifest.xml"
private const val ANDROID_NS = "http://schemas.android.com/apk/res/android"
private const val EXTRA_ACTIVITY_CLASS = "me.toidicakhia.extension.proxyman.ProxymanExtraActivity"

private fun addExtraActivity(document: Document) {
    val application = document.getElementsByTagName("application").item(0) as? Element
        ?: return
    for (index in 0 until application.childNodes.length) {
        val child = application.childNodes.item(index) as? Element ?: continue
        if (child.tagName == "activity" &&
            (child.getAttribute("android:name") == EXTRA_ACTIVITY_CLASS ||
                child.getAttributeNS(ANDROID_NS, "name") == EXTRA_ACTIVITY_CLASS)) {
            return
        }
    }
    val activity = document.createElement("activity").apply {
        setAttributeNS(ANDROID_NS, "android:name", EXTRA_ACTIVITY_CLASS)
        setAttributeNS(ANDROID_NS, "android:exported", "false")
        setAttributeNS(ANDROID_NS, "android:theme", "@android:style/Theme.Material.Light.NoActionBar")
    }
    application.appendChild(activity)
}

@Suppress("unused")
val proxymanExtraPatch = patch(
    name = "Proxyman Extra",
    description = "Adds a Proxyman Extra entry to the More tab that opens an App Settings-style screen with runtime switches for telemetry, onboarding, Pro upsell, billing dialogs, auto paywall and rating prompt.",
    default = true,
) {
    compatibleWith(PROXYMAN_COMPATIBILITY)
    dependsOn(proxymanBypassPairIpPatch)
    extendWith("extensions/extension.mpe")

    execute {
        // Register the full-screen Extra settings activity (App Settings styling).
        document(ANDROID_MANIFEST).use(::addExtraActivity)

        // Register the current Activity and initialize the Extra preferences.
        val onCreate = MainActivityOnCreateFingerprint.match().method
        onCreate.addInstructions(
            0,
            "invoke-static {p0}, $PROXYMAN_RUNTIME->install(Landroid/app/Activity;)V",
        )

        // Append the Proxyman Extra row to the More tab main list.
        val moreRows = ProxymanMoreRowsFingerprint.match().method
        val listBuilderIndex = moreRows.requireMethodCall("Ld7/d;", "A")
        val moveResultIndex = moreRows.requireMoveResultAfter(listBuilderIndex)
        moreRows.addInstructions(
            moveResultIndex + 1,
            """
                invoke-static {v14}, $PROXYMAN_RUNTIME->appendExtraRow(Ljava/util/List;)Ljava/util/List;
                move-result-object v14
            """.trimIndent(),
        )

        // Intercept the row click before the action switch opens another route.
        val rowClick = ProxymanMoreRowClickFingerprint.match().method
        rowClick.addInstructions(
            0,
            """
                invoke-static {p0}, $PROXYMAN_RUNTIME->maybeOpenExtra(Ljava/lang/Object;)Z
                move-result v0
                if-eqz v0, :proxyman_continue_row_click
                sget-object v0, Lqc/y;->a:Lqc/y;
                return-object v0
                :proxyman_continue_row_click
            """.trimIndent(),
        )
    }
}
