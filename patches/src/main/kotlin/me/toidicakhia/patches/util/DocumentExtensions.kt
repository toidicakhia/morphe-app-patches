package me.toidicakhia.patches.util

import app.morphe.patcher.patch.PatchException
import org.w3c.dom.Document
import org.w3c.dom.Element

private const val ANDROID_MANIFEST = "AndroidManifest.xml"
private const val NETWORK_SECURITY_CONFIG = "network_security_config.xml"

private fun Element.directChildElements(tagName: String): List<Element> =
    (0 until childNodes.length)
        .mapNotNull { childNodes.item(it) as? Element }
        .filter { it.tagName == tagName }

/** Adds or updates a `<meta-data>` value under the manifest's application element. */
internal fun Document.addMetaData(name: String, value: String) {
    val application = getElementsByTagName("application").item(0) as? Element
        ?: throw PatchException("$ANDROID_MANIFEST has no application element")

    for (node in application.directChildElements("meta-data")) {
        if (node.attributes?.getNamedItem("android:name")?.nodeValue == name) {
            node.removeAttribute("android:resource")
            node.setAttribute("android:value", value)
            return
        }
    }

    val metaData = createElement("meta-data")
    metaData.setAttribute("android:name", name)
    metaData.setAttribute("android:value", value)
    application.appendChild(metaData)
}

/**
 * Ensures `<base-config>` and `<domain-config>` blocks trust user-added CAs with `overridePins="true"`.
 * When [createIfMissing] is `true`, creates missing direct `<trust-anchors>` children with
 * `<certificates src="system"/>` before `<certificates src="user" overridePins="true"/>`.
 */
internal fun Document.addUserTrustAnchors(createIfMissing: Boolean = true) {
    val root = documentElement
        ?: throw PatchException("$NETWORK_SECURITY_CONFIG has no root element")

    val configBlocks = buildList {
        for (tag in listOf("base-config", "domain-config")) {
            val nodes = root.getElementsByTagName(tag)
            for (index in 0 until nodes.length) {
                (nodes.item(index) as? Element)?.let(::add)
            }
        }
    }
    if (configBlocks.isEmpty()) {
        throw PatchException("$NETWORK_SECURITY_CONFIG has no base-config or domain-config element")
    }

    var anchorCount = 0
    for (block in configBlocks) {
        val existingAnchors = block.directChildElements("trust-anchors")
        val targetAnchors = if (existingAnchors.isNotEmpty()) {
            existingAnchors
        } else if (createIfMissing) {
            val created = createElement("trust-anchors")
            val systemCert = createElement("certificates").apply {
                setAttribute("src", "system")
            }
            created.appendChild(systemCert)
            block.appendChild(created)
            listOf(created)
        } else {
            emptyList()
        }

        for (anchors in targetAnchors) {
            anchorCount++
            val userCert = anchors.directChildElements("certificates")
                .firstOrNull { it.getAttribute("src") == "user" }
                ?: createElement("certificates").also {
                    it.setAttribute("src", "user")
                    anchors.appendChild(it)
                }
            userCert.setAttribute("overridePins", "true")
        }
    }

    if (!createIfMissing && anchorCount == 0) {
        throw PatchException("$NETWORK_SECURITY_CONFIG has no trust-anchors element")
    }
}

/** Adds a `uses-permission` entry unless one with [name] already exists. */
internal fun Document.addPermission(name: String) {
    val permissions = getElementsByTagName("uses-permission")
    for (index in 0 until permissions.length) {
        val permission = permissions.item(index)
        if (permission.attributes?.getNamedItem("android:name")?.nodeValue == name) {
            return
        }
    }

    val rooted = documentElement ?: throw PatchException("$ANDROID_MANIFEST has no root element")
    val usesPermission = createElement("uses-permission")
    usesPermission.setAttribute("android:name", name)
    val application = getElementsByTagName("application").item(0)
    if (application != null) {
        rooted.insertBefore(usesPermission, application)
    } else {
        rooted.appendChild(usesPermission)
    }
}

/** Removes the `uses-permission` entries named in [names]. */
internal fun Document.removePermissions(names: Set<String>) {
    val permissions = getElementsByTagName("uses-permission")
    for (index in permissions.length - 1 downTo 0) {
        val permission = permissions.item(index)
        if (permission.attributes?.getNamedItem("android:name")?.nodeValue in names) {
            permission.parentNode.removeChild(permission)
        }
    }
}
