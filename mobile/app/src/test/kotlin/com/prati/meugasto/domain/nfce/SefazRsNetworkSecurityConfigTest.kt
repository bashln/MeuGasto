package com.prati.meugasto.domain.nfce

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.security.MessageDigest
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import javax.xml.parsers.DocumentBuilderFactory

class SefazRsNetworkSecurityConfigTest {

    private fun mainDir(): File {
        val candidates = listOf(
            File("src/main"),
            File("app/src/main"),
            File("mobile/app/src/main")
        )
        return candidates.firstOrNull { File(it, "AndroidManifest.xml").exists() }
            ?: error("AndroidManifest.xml not found from ${File(".").absolutePath}")
    }

    @Test
    fun `manifest enables scoped network security config for SVRS`() {
        val manifestFile = File(mainDir(), "AndroidManifest.xml")
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(manifestFile)
        val appNode = doc.getElementsByTagName("application").item(0)
        assertEquals(
            "@xml/network_security_config",
            appNode.attributes.getNamedItem("android:networkSecurityConfig")?.nodeValue
        )
    }

    @Test
    fun `network security config scopes GlobalSign Root R46 strictly to svrs rs gov br`() {
        val configFile = File(mainDir(), "res/xml/network_security_config.xml")
        assertTrue("Expected ${configFile.path} to exist", configFile.exists())

        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(configFile)
        assertEquals("Expected no debug-overrides", 0, doc.getElementsByTagName("debug-overrides").length)
        val baseConfigs = doc.getElementsByTagName("base-config")
        assertEquals("Expected exactly one base-config", 1, baseConfigs.length)
        val baseConfig = baseConfigs.item(0)
        assertEquals("false", baseConfig.attributes.getNamedItem("cleartextTrafficPermitted")?.nodeValue)
        val baseCerts = certSources(baseConfig)
        assertEquals(listOf("system"), baseCerts)

        val domainConfigs = doc.getElementsByTagName("domain-config")
        assertEquals("Expected exactly one domain-config", 1, domainConfigs.length)
        val domainConfig = domainConfigs.item(0)
        assertEquals("false", domainConfig.attributes.getNamedItem("cleartextTrafficPermitted")?.nodeValue)

        val domains = childElements(domainConfig, "domain")
        assertEquals(listOf("svrs.rs.gov.br"), domains.map { it.textContent.trim() })
        assertEquals("true", domains.single().attributes.getNamedItem("includeSubdomains")?.nodeValue)

        val domainCerts = certSources(domainConfig)
        assertEquals(listOf("system", "@raw/globalsign_root_r46"), domainCerts)
    }

    @Test
    fun `bundled GlobalSign Root R46 certificate matches official root fingerprint`() {
        val certFile = File(mainDir(), "res/raw/globalsign_root_r46.crt")
        assertTrue("Expected ${certFile.path} to exist", certFile.exists())

        val cert = certFile.inputStream().use { input ->
            CertificateFactory.getInstance("X.509").generateCertificate(input) as X509Certificate
        }

        assertTrue("Bundled cert must be a CA root", cert.basicConstraints >= 0)
        assertEquals(cert.subjectX500Principal, cert.issuerX500Principal)
        assertTrue("Root CA subject must name GlobalSign Root R46", cert.subjectX500Principal.name.contains("GlobalSign Root R46"))

        val sha256 = MessageDigest.getInstance("SHA-256")
            .digest(cert.encoded)
            .joinToString(":") { "%02X".format(it) }
        assertEquals(
            "4F:A3:12:6D:8D:3A:11:D1:C4:85:5A:4F:80:7C:BA:D6:CF:91:9D:3A:5A:88:B0:3B:EA:2C:63:72:D9:3C:40:C9",
            sha256
        )
    }

    private fun childElements(parent: org.w3c.dom.Node, tagName: String): List<org.w3c.dom.Node> {
        val result = mutableListOf<org.w3c.dom.Node>()
        val children = parent.childNodes
        for (i in 0 until children.length) {
            val child = children.item(i)
            if (child.nodeType == org.w3c.dom.Node.ELEMENT_NODE && child.nodeName == tagName) {
                result.add(child)
            }
        }
        return result
    }

    private fun certSources(configNode: org.w3c.dom.Node): List<String> {
        val trustAnchors = childElements(configNode, "trust-anchors").single()
        return childElements(trustAnchors, "certificates")
            .map { it.attributes.getNamedItem("src").nodeValue }
    }
}
