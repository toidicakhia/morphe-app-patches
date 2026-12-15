package me.toidicakhia.patches.util

import app.morphe.patcher.patch.PatchException
import org.w3c.dom.Document
import org.w3c.dom.Element
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DocumentExtensionsTest {
    private fun parse(xml: String): Document =
        DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(xml.byteInputStream())

    @Test
    fun `addMetaData does not overwrite nested activity meta-data`() {
        val doc = parse(
            """<manifest xmlns:android="http://schemas.android.com/apk/res/android">
                <application>
                    <activity android:name=".Main">
                        <meta-data android:name="shared_key" android:value="activity_val"/>
                    </activity>
                </application>
            </manifest>""".trimIndent(),
        )
        doc.addMetaData("shared_key", "app_val")

        val activityMeta = (doc.getElementsByTagName("activity").item(0) as Element)
            .getElementsByTagName("meta-data").item(0) as Element
        assertEquals("activity_val", activityMeta.getAttribute("android:value"))

        val app = doc.getElementsByTagName("application").item(0) as Element
        val directAppMetas = (0 until app.childNodes.length)
            .mapNotNull { app.childNodes.item(it) as? Element }
            .filter { it.tagName == "meta-data" }
        assertEquals(1, directAppMetas.size)
        assertEquals("app_val", directAppMetas[0].getAttribute("android:value"))
    }

    @Test
    fun `addMetaData updates direct application meta-data and removes android resource`() {
        val doc = parse(
            """<manifest xmlns:android="http://schemas.android.com/apk/res/android">
                <application>
                    <meta-data android:name="shared_key" android:resource="@xml/old_res"/>
                </application>
            </manifest>""".trimIndent(),
        )
        doc.addMetaData("shared_key", "new_val")

        val app = doc.getElementsByTagName("application").item(0) as Element
        val directAppMetas = (0 until app.childNodes.length)
            .mapNotNull { app.childNodes.item(it) as? Element }
            .filter { it.tagName == "meta-data" }
        assertEquals(1, directAppMetas.size)
        assertEquals("new_val", directAppMetas[0].getAttribute("android:value"))
        assertFalse(directAppMetas[0].hasAttribute("android:resource"))
    }

    @Test
    fun `addMetaData throws when application element is missing`() {
        val doc = parse("""<manifest xmlns:android="http://schemas.android.com/apk/res/android"/>""")
        assertFailsWith<PatchException> {
            doc.addMetaData("shared_key", "app_val")
        }
    }

    @Test
    fun `addUserTrustAnchors preserves system CAs when creating trust-anchors`() {
        val doc = parse(
            """<network-security-config>
                <base-config cleartextTrafficPermitted="false"/>
            </network-security-config>""".trimIndent(),
        )
        doc.addUserTrustAnchors(createIfMissing = true)

        val certs = (0 until doc.getElementsByTagName("certificates").length)
            .map { doc.getElementsByTagName("certificates").item(it) as Element }
        assertTrue(certs.any { it.getAttribute("src") == "system" }, "System CA store must be kept")
        val user = certs.single { it.getAttribute("src") == "user" }
        assertEquals("true", user.getAttribute("overridePins"))
        assertEquals(listOf("system", "user"), certs.map { it.getAttribute("src") })
    }

    @Test
    fun `addUserTrustAnchors handles nested domain-config and existing trust-anchors`() {
        val doc = parse(
            """<network-security-config>
                <base-config>
                    <trust-anchors>
                        <certificates src="system"/>
                        <certificates src="user"/>
                    </trust-anchors>
                </base-config>
                <domain-config>
                    <domain includeSubdomains="true">example.com</domain>
                    <domain-config>
                        <domain includeSubdomains="true">sub.example.com</domain>
                        <trust-anchors>
                            <certificates src="system"/>
                        </trust-anchors>
                    </domain-config>
                </domain-config>
            </network-security-config>""".trimIndent(),
        )
        doc.addUserTrustAnchors(createIfMissing = true)

        val baseAnchors = (doc.getElementsByTagName("base-config").item(0) as Element)
            .let { block -> (0 until block.childNodes.length).mapNotNull { block.childNodes.item(it) as? Element } }
            .filter { it.tagName == "trust-anchors" }
        assertEquals(1, baseAnchors.size)
        val baseCerts = (0 until baseAnchors[0].childNodes.length)
            .mapNotNull { baseAnchors[0].childNodes.item(it) as? Element }
            .filter { it.tagName == "certificates" }
        assertEquals(2, baseCerts.size)
        assertEquals("true", baseCerts.single { it.getAttribute("src") == "user" }.getAttribute("overridePins"))

        // Outer domain-config had no direct trust-anchors; nested domain-config's trust-anchors must not mask it.
        val outerDomain = doc.getElementsByTagName("domain-config").item(0) as Element
        val outerDirectAnchors = (0 until outerDomain.childNodes.length)
            .mapNotNull { outerDomain.childNodes.item(it) as? Element }
            .filter { it.tagName == "trust-anchors" }
        assertEquals(1, outerDirectAnchors.size)
        val outerCerts = (0 until outerDirectAnchors[0].childNodes.length)
            .mapNotNull { outerDirectAnchors[0].childNodes.item(it) as? Element }
            .filter { it.tagName == "certificates" }
        assertEquals(listOf("system", "user"), outerCerts.map { it.getAttribute("src") })

        val innerDomain = doc.getElementsByTagName("domain-config").item(1) as Element
        val innerDirectAnchors = (0 until innerDomain.childNodes.length)
            .mapNotNull { innerDomain.childNodes.item(it) as? Element }
            .filter { it.tagName == "trust-anchors" }
        assertEquals(1, innerDirectAnchors.size)
        val innerCerts = (0 until innerDirectAnchors[0].childNodes.length)
            .mapNotNull { innerDirectAnchors[0].childNodes.item(it) as? Element }
            .filter { it.tagName == "certificates" }
        assertEquals(listOf("system", "user"), innerCerts.map { it.getAttribute("src") })
    }

    @Test
    fun `addUserTrustAnchors throws when root or config blocks are missing`() {
        val emptyDoc = DocumentBuilderFactory.newInstance().newDocumentBuilder().newDocument()
        assertFailsWith<PatchException> {
            emptyDoc.addUserTrustAnchors()
        }

        val noConfigsDoc = parse("""<network-security-config><debug-overrides/></network-security-config>""")
        assertFailsWith<PatchException> {
            noConfigsDoc.addUserTrustAnchors()
        }
    }

    @Test
    fun `addUserTrustAnchors with createIfMissing false requires existing trust-anchors`() {
        val missingAnchorsDoc = parse("""<network-security-config><base-config/></network-security-config>""")
        assertFailsWith<PatchException> {
            missingAnchorsDoc.addUserTrustAnchors(createIfMissing = false)
        }

        val partialDoc = parse(
            """<network-security-config>
                <base-config/>
                <domain-config>
                    <domain>example.com</domain>
                    <trust-anchors>
                        <certificates src="system"/>
                    </trust-anchors>
                </domain-config>
            </network-security-config>""".trimIndent(),
        )
        partialDoc.addUserTrustAnchors(createIfMissing = false)

        val base = partialDoc.getElementsByTagName("base-config").item(0) as Element
        assertEquals(0, base.getElementsByTagName("trust-anchors").length)
        val domainUser = (partialDoc.getElementsByTagName("domain-config").item(0) as Element)
            .getElementsByTagName("certificates")
        val srcs = (0 until domainUser.length).map { (domainUser.item(it) as Element).getAttribute("src") }
        assertEquals(listOf("system", "user"), srcs)
    }
}
