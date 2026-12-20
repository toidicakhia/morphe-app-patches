package me.toidicakhia.patches.htnct

import me.toidicakhia.patches.util.addUserTrustAnchors
import org.w3c.dom.Document
import org.w3c.dom.Element
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.*

class HtNctTrustUserCertificatesPatchTest {
    private fun parseXml(xml: String): Document =
        DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(xml.byteInputStream())

    // Stock 8.5.04 config: system anchors for release traffic, user anchors
    // only behind debug-overrides, so a proxy CA is ignored on release builds.
    private val stockConfig = """
        <network-security-config>
            <base-config cleartextTrafficPermitted="true">
                <trust-anchors>
                    <certificates src="system"/>
                </trust-anchors>
            </base-config>
            <debug-overrides>
                <trust-anchors>
                    <certificates src="user"/>
                </trust-anchors>
            </debug-overrides>
        </network-security-config>
    """.trimIndent()

    private fun certificatesBySrc(block: Element): Map<String, Element> {
        val anchors = block.getElementsByTagName("trust-anchors")
        assertEquals(1, anchors.length, "expected exactly one trust-anchors element")
        val set = anchors.item(0) as Element
        val certs = set.getElementsByTagName("certificates")
        return (0 until certs.length)
            .map { certs.item(it) as Element }
            .associateBy { it.getAttribute("src") }
    }

    @Test
    fun `patch metadata targets NCT and is opt-in`() {
        assertEquals("Trust user certificates", htNctTrustUserCertificatesPatch.name)
        assertFalse(htNctTrustUserCertificatesPatch.default)
        assertNotNull(htNctTrustUserCertificatesPatch.description)
        val compat = htNctTrustUserCertificatesPatch.compatibility
        assertNotNull(compat)
        assertTrue(compat.any { it.packageName == "ht.nct" })
    }

    @Test
    fun `stock config keeps user anchors out of release traffic`() {
        val config = parseXml(stockConfig)
        val base = config.documentElement.getElementsByTagName("base-config").item(0) as Element
        assertEquals(setOf("system"), certificatesBySrc(base).keys)
    }

    @Test
    fun `adds user anchors next to stock system anchors`() {
        val config = parseXml(stockConfig)
        config.addUserTrustAnchors(createIfMissing = true)

        val base = config.documentElement.getElementsByTagName("base-config").item(0) as Element
        val bySrc = certificatesBySrc(base)
        assertEquals(setOf("system", "user"), bySrc.keys)
        assertEquals("true", bySrc.getValue("user").getAttribute("overridePins"))
    }

    @Test
    fun `leaves debug-overrides alone`() {
        val config = parseXml(stockConfig)
        config.addUserTrustAnchors(createIfMissing = true)

        val debug = config.documentElement.getElementsByTagName("debug-overrides").item(0) as Element
        assertEquals(setOf("user"), certificatesBySrc(debug).keys)
    }

    @Test
    fun `is idempotent`() {
        val config = parseXml(stockConfig)
        config.addUserTrustAnchors(createIfMissing = true)
        config.addUserTrustAnchors(createIfMissing = true)

        val base = config.documentElement.getElementsByTagName("base-config").item(0) as Element
        val anchors = base.getElementsByTagName("trust-anchors").item(0) as Element
        val certs = anchors.getElementsByTagName("certificates")
        val srcs = (0 until certs.length).map { (certs.item(it) as Element).getAttribute("src") }
        assertEquals(listOf("system", "user"), srcs)
    }
}
