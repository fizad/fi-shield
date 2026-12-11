# FI-Shield — Network-Wide DNS Ad & Tracker Blocker

**FI-Shield** is a lean, modern Android application built with **Kotlin**, **Jetpack Compose**, and **Material Design 3** that provides network-wide DNS ad, tracker, telemetry, and malware filtering without requiring root access.

> Built with **Gemini**.

---

## Requirements

- **Minimum Android Version**: Android 7.0 (Nougat, API level 24)
- **Target Android Version**: Android 16 (API level 36)
- **Root Access**: Not required (uses Android's built-in `VpnService`)

---

## Key Features

- **Network-Wide DNS Filtering (`VpnService`)**: Creates a lightweight local DNS-only VPN tunnel (`10.111.222.1/30` & `fd00:1111:2222::1/126`) so all device DNS queries are inspected locally at full network speed while normal app traffic routes directly over Wi-Fi/cellular.
- **Fast In-Memory DNS Cache**: Built-in 512-entry TTL LRU response cache with HTTP/2 connection pooling (DoH) and cached socket endpoints (UDP) for instant repeat lookups and minimal battery usage.
- **Independent Blocking Toggle**: Start/stop the DNS protection tunnel and toggle ad & tracker filtering on or off in real time (from the Dashboard or persistent VPN notification) without dropping encrypted DNS routing.
- **Curated Directory of Free DNS Blockers**: Connect with one tap to 12+ free, privacy-first DNS & DNS-over-HTTPS (DoH) resolvers, measure live round-trip latency across all providers, or add your own custom DNS/DoH server.
- **Real-Time Telemetry Dashboard**:
  - Live **Blocked Requests** counter and block-rate percentage
  - Estimated **Bandwidth Saved** (`KB` / `MB` / `GB`)
  - Total DNS queries, active filter rule count, and average upstream latency (`ms`)
  - Interactive stacked bar chart (`1H`, `24H`, `7D`) comparing blocked vs. allowed traffic
  - Breakdown of top blocked categories and top blocked domains
- **Live DNS Logs & Instant Domain Probe**: Stream real-time DNS queries with category/status badges, one-tap block or allowlist actions, and an instant domain lookup tool to test any domain against active filter lists and the selected upstream resolver.
- **Open-Source Filter Lists & Custom Rules**: Ships with bundled mobile ad, tracker, OEM telemetry, and threat lists, supports syncing open-source `hosts` lists over HTTPS using a fast zero-regex parser, and lets you manage custom block/allow domain rules.
- **Clean Minimal UI & Dark/Light Mode**: Clean Material 3 interface with bundled typography (`Space Grotesk`, `Plus Jakarta Sans`, `JetBrains Mono`) and support for System, Dark, and Light themes.

---

## Included Free DNS Blockers

| Provider | Category | Primary IPv4 | DNS-over-HTTPS (DoH) |
| :--- | :--- | :--- | :--- |
| **AdGuard DNS** | Ad Block | `94.140.14.14` | `https://dns.adguard-dns.com/dns-query` |
| **AdGuard Family** | Family | `94.140.14.15` | `https://family.adguard-dns.com/dns-query` |
| **Control D Free (Ads)** | Ad Block | `76.76.2.2` | `https://freedns.controld.com/p2` |
| **Control D Free (Malware)** | Security | `76.76.2.1` | `https://freedns.controld.com/p1` |
| **Mullvad Adblock DNS** | Privacy | `194.242.2.3` | `https://adblock.dns.mullvad.net/dns-query` |
| **RethinkDNS Sky** | Privacy | `104.21.83.62` | `https://sky.rethinkdns.com/dns-query` |
| **NextDNS Public** | Privacy | `45.90.28.190` | `https://dns.nextdns.io` |
| **Quad9 Security** | Security | `9.9.9.9` | `https://dns.quad9.net/dns-query` |
| **Cloudflare 1.1.1.2** | Security | `1.1.1.2` | `https://security.cloudflare-dns.com/dns-query` |
| **Cloudflare Family 1.1.1.3** | Family | `1.1.1.3` | `https://family.cloudflare-dns.com/dns-query` |
| **DNS0.eu Zero** | Security | `193.110.81.9` | `https://zero.dns0.eu/` |
| **CleanBrowsing Security** | Security | `185.228.168.9` | `https://doh.cleanbrowsing.org/doh/security-filter/` |

---

## Tech Stack & Architecture

- **Language**: Kotlin
- **UI**: Jetpack Compose, Material 3, Navigation Compose, adaptive `NavigationBar` / `NavigationRail`
- **Typography**: Bundled local Google Fonts (`Space Grotesk`, `Plus Jakarta Sans`, `JetBrains Mono`)
- **Networking & DNS Engine**:
  - `DnsPacketCodec`: Low-allocation RFC 1035 DNS wire-format parser/synthesizer (`0.0.0.0`/`::` & `NXDOMAIN`) and IPv4/IPv6 + UDP checksum builder
  - `DnsUpstreamClient`: Protected-socket OkHttp DoH (`application/dns-message`) and UDP port 53 resolver with 512-entry TTL LRU cache & connection pooling
  - `FilterListEngine`: Lock-free atomic snapshot suffix matcher & zero-regex hosts file parser
  - `NetShieldVpnService`: Foreground `VpnService` with notification quick actions
- **Persistence**: Room (`dns_queries`, `filter_lists`, `custom_rules`, `custom_dns_providers`) & DataStore Preferences
- **Release Optimization**: R8 code minification and resource shrinking enabled (`fi-shield-1.0.0.apk`)

---

## Building, Testing & Releases

### Build Debug APK
```bash
./gradlew assembleDebug
```

### Build Signed Release APK
```bash
./gradlew assembleRelease
```

### Run DNS Engine Unit Tests
```bash
./gradlew :app:testDebugUnitTest --tests "com.example.DnsEngineTest"
```

### GitHub Actions Releases
Pushing a `v*` tag (for example `v1.0.0`) runs unit tests, builds the minified release APK, renames it to `fi-shield-{version}.apk` (e.g. `fi-shield-1.0.0.apk`), and publishes a GitHub Release automatically.

---

## Permissions

- `INTERNET` & `ACCESS_NETWORK_STATE`: Forward allowed DNS queries via DoH/UDP and sync open-source blocklists.
- `FOREGROUND_SERVICE` & `FOREGROUND_SERVICE_SPECIAL_USE`: Keep the local DNS filtering `VpnService` active reliably.
- `POST_NOTIFICATIONS` *(Android 13+, optional)*: Display active protection status and quick Pause/Disconnect notification controls.
- **Android VPN Consent (`VpnService.prepare`)**: Requested via the system dialog when enabling network-wide DNS protection.
