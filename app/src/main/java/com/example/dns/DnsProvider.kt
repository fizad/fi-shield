package com.example.dns

enum class DnsCategory(val label: String) {
    ALL("All"),
    AD_BLOCK("Ad Block"),
    PRIVACY("Privacy"),
    SECURITY("Security"),
    FAMILY("Family"),
    CUSTOM("Custom")
}

enum class BlockResponseMode(val label: String, val description: String) {
    ZERO_IP("Zero IP (0.0.0.0 / ::)", "Fastest app fallback for blocked ad requests"),
    NXDOMAIN("NXDOMAIN", "Signals domain does not exist per RFC 1035")
}

data class DnsProvider(
    val id: String,
    val name: String,
    val tagline: String,
    val primaryIp: String,
    val secondaryIp: String,
    val ipv6Primary: String = "",
    val dohUrl: String,
    val category: DnsCategory,
    val features: List<String>,
    val noLogs: Boolean,
    val jurisdiction: String,
    val isCustom: Boolean = false,
    val latencyMs: Int? = null
)

object FreeDnsCatalog {
    val defaultProviders: List<DnsProvider> = listOf(
        DnsProvider(
            id = "adguard_dns",
            name = "AdGuard DNS",
            tagline = "Blocks ads, trackers, and phishing domains network-wide",
            primaryIp = "94.140.14.14",
            secondaryIp = "94.140.15.15",
            ipv6Primary = "2a10:50c0::ad1:ff",
            dohUrl = "https://dns.adguard-dns.com/dns-query",
            category = DnsCategory.AD_BLOCK,
            features = listOf("Ads", "Trackers", "DoH", "Anycast"),
            noLogs = true,
            jurisdiction = "Cyprus"
        ),
        DnsProvider(
            id = "adguard_family",
            name = "AdGuard Family",
            tagline = "AdGuard blocking plus adult content filter & SafeSearch",
            primaryIp = "94.140.14.15",
            secondaryIp = "94.140.15.16",
            ipv6Primary = "2a10:50c0::bad1:ff",
            dohUrl = "https://family.adguard-dns.com/dns-query",
            category = DnsCategory.FAMILY,
            features = listOf("Ads", "Trackers", "SafeSearch", "DoH"),
            noLogs = true,
            jurisdiction = "Cyprus"
        ),
        DnsProvider(
            id = "controld_ads",
            name = "Control D Free (Ads)",
            tagline = "Blocks malware, ads, and cross-site tracking beacons",
            primaryIp = "76.76.2.2",
            secondaryIp = "76.76.10.2",
            ipv6Primary = "2606:1a40::2",
            dohUrl = "https://freedns.controld.com/p2",
            category = DnsCategory.AD_BLOCK,
            features = listOf("Ads", "Trackers", "Malware", "DoH"),
            noLogs = true,
            jurisdiction = "Canada"
        ),
        DnsProvider(
            id = "mullvad_adblock",
            name = "Mullvad Adblock DNS",
            tagline = "Strict zero-log encrypted DNS filtering ads & trackers",
            primaryIp = "194.242.2.3",
            secondaryIp = "194.242.2.3",
            ipv6Primary = "2a07:e340::3",
            dohUrl = "https://adblock.dns.mullvad.net/dns-query",
            category = DnsCategory.PRIVACY,
            features = listOf("No Logs", "Ads", "Trackers", "DoH"),
            noLogs = true,
            jurisdiction = "Sweden"
        ),
        DnsProvider(
            id = "rethink_sky",
            name = "RethinkDNS Sky",
            tagline = "Zero-log community resolver with built-in ad & spyware lists",
            primaryIp = "104.21.83.62",
            secondaryIp = "172.67.214.246",
            dohUrl = "https://sky.rethinkdns.com/dns-query",
            category = DnsCategory.PRIVACY,
            features = listOf("No Logs", "Ads", "Open Source", "DoH"),
            noLogs = true,
            jurisdiction = "Global Edge"
        ),
        DnsProvider(
            id = "nextdns_public",
            name = "NextDNS Public",
            tagline = "Low-latency encrypted resolver paired with local filter lists",
            primaryIp = "45.90.28.190",
            secondaryIp = "45.90.30.190",
            ipv6Primary = "2a07:a8c0::",
            dohUrl = "https://dns.nextdns.io",
            category = DnsCategory.PRIVACY,
            features = listOf("DoH", "DNSSEC", "Ultra-Fast"),
            noLogs = true,
            jurisdiction = "USA / EU"
        ),
        DnsProvider(
            id = "quad9_security",
            name = "Quad9 Security",
            tagline = "Threat-intelligence DNS blocking malware, phishing & C2",
            primaryIp = "9.9.9.9",
            secondaryIp = "149.112.112.112",
            ipv6Primary = "2620:fe::fe",
            dohUrl = "https://dns.quad9.net/dns-query",
            category = DnsCategory.SECURITY,
            features = listOf("Malware", "Phishing", "DNSSEC", "No Logs"),
            noLogs = true,
            jurisdiction = "Switzerland"
        ),
        DnsProvider(
            id = "cloudflare_security",
            name = "Cloudflare 1.1.1.2",
            tagline = "Ultra-fast global anycast DNS with automatic malware blocking",
            primaryIp = "1.1.1.2",
            secondaryIp = "1.0.0.2",
            ipv6Primary = "2606:4700:4700::1112",
            dohUrl = "https://security.cloudflare-dns.com/dns-query",
            category = DnsCategory.SECURITY,
            features = listOf("Malware", "Ultra-Fast", "DoH", "DNSSEC"),
            noLogs = true,
            jurisdiction = "USA"
        ),
        DnsProvider(
            id = "cloudflare_family",
            name = "Cloudflare Family 1.1.1.3",
            tagline = "Blocks malware threats and adult domains at edge speed",
            primaryIp = "1.1.1.3",
            secondaryIp = "1.0.0.3",
            ipv6Primary = "2606:4700:4700::1113",
            dohUrl = "https://family.cloudflare-dns.com/dns-query",
            category = DnsCategory.FAMILY,
            features = listOf("Malware", "Family Safe", "DoH"),
            noLogs = true,
            jurisdiction = "USA"
        ),
        DnsProvider(
            id = "controld_malware",
            name = "Control D Free (Malware)",
            tagline = "Lightweight security-focused resolver blocking malicious hosts",
            primaryIp = "76.76.2.1",
            secondaryIp = "76.76.10.1",
            ipv6Primary = "2606:1a40::1",
            dohUrl = "https://freedns.controld.com/p1",
            category = DnsCategory.SECURITY,
            features = listOf("Malware", "Phishing", "DoH"),
            noLogs = true,
            jurisdiction = "Canada"
        ),
        DnsProvider(
            id = "dns0_zero",
            name = "DNS0.eu Zero",
            tagline = "European Union threat-shielded resolver with GDPR compliance",
            primaryIp = "193.110.81.9",
            secondaryIp = "185.253.5.9",
            ipv6Primary = "2a0f:fc80::9",
            dohUrl = "https://zero.dns0.eu/",
            category = DnsCategory.SECURITY,
            features = listOf("GDPR", "Zero-Day", "No Logs", "DoH"),
            noLogs = true,
            jurisdiction = "EU"
        ),
        DnsProvider(
            id = "cleanbrowsing_security",
            name = "CleanBrowsing Security",
            tagline = "Blocks phishing, spyware, and malicious domains via DoH",
            primaryIp = "185.228.168.9",
            secondaryIp = "185.228.169.9",
            ipv6Primary = "2a0d:2a00:1::2",
            dohUrl = "https://doh.cleanbrowsing.org/doh/security-filter/",
            category = DnsCategory.SECURITY,
            features = listOf("Malware", "Phishing", "DoH"),
            noLogs = true,
            jurisdiction = "USA"
        )
    )
}
