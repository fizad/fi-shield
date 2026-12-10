package com.example

import com.example.dns.BlockResponseMode
import com.example.dns.DnsPacketCodec
import com.example.dns.FilterListEngine
import com.example.dns.MatchDecision
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DnsEngineTest {

    @Test
    fun `dns packet codec builds and parses query and blocked zero ip response`() {
        val query = DnsPacketCodec.buildDnsQueryBytes("doubleclick.net", qType = 1, transactionId = 0xABCD)
        val parsed = DnsPacketCodec.parseDnsQuery(query)
        assertNotNull(parsed)
        assertEquals("doubleclick.net", parsed?.domain)
        assertEquals(1, parsed?.qType)
        assertEquals(0xABCD, parsed?.transactionId)

        val blockedResp = DnsPacketCodec.buildBlockedDnsResponse(query, parsed!!, BlockResponseMode.ZERO_IP)
        assertTrue(DnsPacketCodec.isZeroIpOrNxdomainResponse(blockedResp))

        val nxdomainResp = DnsPacketCodec.buildBlockedDnsResponse(query, parsed, BlockResponseMode.NXDOMAIN)
        assertTrue(DnsPacketCodec.isZeroIpOrNxdomainResponse(nxdomainResp))
    }

    @Test
    fun `filter engine blocks subdomains and honors allowlist override`() {
        val engine = FilterListEngine()
        engine.updateSnapshot(
            listDomains = mapOf("doubleclick.net" to "Ads", "google-analytics.com" to "Trackers"),
            customBlocked = setOf("custom-ads.example"),
            customAllowed = setOf("allowed.doubleclick.net")
        )

        val subMatch = engine.evaluate("ad.g.doubleclick.net")
        assertEquals(MatchDecision.BLOCKED_LIST, subMatch.decision)
        assertEquals("Ads", subMatch.category)

        val allowMatch = engine.evaluate("allowed.doubleclick.net")
        assertEquals(MatchDecision.ALLOWED_CUSTOM, allowMatch.decision)

        val cleanMatch = engine.evaluate("wikipedia.org")
        assertEquals(MatchDecision.ALLOWED, cleanMatch.decision)
    }

    @Test
    fun `hosts file parser extracts domains and skips comments`() {
        val hosts = """
            # Sample hosts file
            0.0.0.0 ad.example.com
            127.0.0.1 localhost
            0.0.0.0 tracker.metrics.net # inline comment
            ||ads.cdn.org^
        """.trimIndent()

        val parsed = FilterListEngine.parseHostsText(hosts)
        assertEquals(listOf("ad.example.com", "tracker.metrics.net", "ads.cdn.org"), parsed)
    }
}
