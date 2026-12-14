/*
 * Copyright (C) 2026 hxreborn
 * SPDX-License-Identifier: GPL-3.0-only
 */
package me.toidicakhia.patches.claude.network

import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.resourcePatch
import me.toidicakhia.patches.shared.Constants.CLAUDE_COMPATIBILITY
import org.w3c.dom.Element

private const val PATCH = "Trust user certificates"
private const val NETWORK_SECURITY_CONFIG = "res/xml/network_security_config.xml"

/**
 * Adds user-added CAs to every config block of Claude's network security
 * config, which lets the platform trust manager (and therefore OkHttp and
 * WebView) accept a debugging proxy. Android ignores those certificates
 * since API 24 unless the config says otherwise; this build ships a config
 * without any trust-anchors element.
 *
 * This build does not pin certificates (no CertificatePinner use outside
 * the OkHttp library itself), so no bytecode change is needed for OkHttp or
 * WebView traffic. The default Cronet engine may or may not honour the
 * config; pair this with "Force OkHttp engine" if proxy traffic is missing.
 */
@Suppress("unused")
val claudeTrustUserCertificatesPatch = resourcePatch(
    name = PATCH,
    description = "Trusts user-added certificates for TLS inspection. If app traffic " +
        "still bypasses the proxy, enable the Force OkHttp engine patch as well.",
    default = false
) {
    compatibleWith(CLAUDE_COMPATIBILITY)

    execute {
        document(NETWORK_SECURITY_CONFIG).use { config ->
            val root = config.documentElement
                ?: throw PatchException("$PATCH: $NETWORK_SECURITY_CONFIG has no root element")

            val blocks = root.getElementsByTagName("base-config")
            val domainBlocks = root.getElementsByTagName("domain-config")
            if (blocks.length == 0 && domainBlocks.length == 0) {
                throw PatchException("$PATCH: $NETWORK_SECURITY_CONFIG has no base-config element")
            }

            fun addUserCertificates(block: Element) {
                val anchors = block.getElementsByTagName("trust-anchors")
                val set = if (anchors.length == 0) {
                    config.createElement("trust-anchors").also { block.appendChild(it) }
                } else {
                    anchors.item(0) as Element
                }

                val certificates = set.getElementsByTagName("certificates")
                val user = (0 until certificates.length)
                    .mapNotNull { certificates.item(it) as? Element }
                    .firstOrNull { it.getAttribute("src") == "user" }
                    ?: config.createElement("certificates").also {
                        it.setAttribute("src", "user")
                        set.appendChild(it)
                    }
                user.setAttribute("overridePins", "true")
            }

            for (index in 0 until blocks.length) {
                (blocks.item(index) as? Element)?.let { addUserCertificates(it) }
            }
            for (index in 0 until domainBlocks.length) {
                (domainBlocks.item(index) as? Element)?.let { addUserCertificates(it) }
            }
        }
    }
}
