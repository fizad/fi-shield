package com.example.dns

data class BundledListSeed(
    val id: String,
    val name: String,
    val description: String,
    val category: String,
    val sourceUrl: String,
    val enabledByDefault: Boolean,
    val domains: List<String>
)

object BundledBlocklists {
    val defaultLists: List<BundledListSeed> = listOf(
        BundledListSeed(
            id = "fi_shield_ads_core",
            name = "FI-Shield Mobile Ads Core",
            description = "High-impact mobile ad networks, video ad exchanges, and banner SDKs",
            category = "Ads",
            sourceUrl = "https://adaway.org/hosts.txt",
            enabledByDefault = true,
            domains = listOf(
                "doubleclick.net", "g.doubleclick.net", "googleads.g.doubleclick.net",
                "pagead2.googlesyndication.com", "adservice.google.com", "tpc.googlesyndication.com",
                "ads.pubmatic.com", "adnxs.com", "ib.adnxs.com", "ads.mopub.com",
                "applovin.com", "d.applovin.com", "rt.applovin.com", "ms.applovin.com",
                "unityads.unity3d.com", "adserver.unityads.unity3d.com", "config.unityads.unity3d.com",
                "vungle.com", "api.vungle.com", "ads.inmobi.com", "api.w.inmobi.com",
                "ads.chartboost.com", "live.chartboost.com", "mediation.adnxs.com",
                "criteo.com", "bidder.criteo.com", "taboola.com", "trc.taboola.com",
                "outbrain.com", "widgets.outbrain.com", "rubiconproject.com", "fastlane.rubiconproject.com",
                "openx.net", "us-u.openx.net", "casalemedia.com", "as-sec.casalemedia.com",
                "amazon-adsystem.com", "aax.amazon-adsystem.com", "mads.amazon-adsystem.com",
                "ads.yahoo.com", "gemini.yahoo.com", "adcolony.com", "adc3-launch.adcolony.com",
                "ironsrc.com", "outcome-ssp.supersonicads.com", "tapjoy.com", "ws.tapjoyads.com",
                "smaato.net", "soma.smaato.net", "fyber.com", "engine.fyber.com",
                "bidswitch.net", "sharethrough.com", "33across.com", "yieldmo.com",
                "smartadserver.com", "ww251.smartadserver.com", "media.net", "contextual.media.net"
            )
        ),
        BundledListSeed(
            id = "stevenblack_unified",
            name = "StevenBlack Unified Hosts",
            description = "Consolidates reputable adware and tracking host lists",
            category = "Trackers",
            sourceUrl = "https://raw.githubusercontent.com/StevenBlack/hosts/master/hosts",
            enabledByDefault = true,
            domains = listOf(
                "google-analytics.com", "ssl.google-analytics.com", "www.google-analytics.com",
                "app-measurement.com", "firebase-settings.crashlytics.com", "e.crashlytics.com",
                "analytics.tiktok.com", "log.tiktokv.com", "mon.tiktokv.com",
                "pixel.facebook.com", "an.facebook.com", "graph.facebook.com",
                "analytics.twitter.com", "ads-api.twitter.com", "ads-twitter.com",
                "tr.snapchat.com", "sc-analytics.appspot.com", "ct.pinterest.com",
                "trk.pinterest.com", "px.ads.linkedin.com", "snap.licdn.com",
                "branch.io", "api2.branch.io", "app.adjust.com", "view.adjust.com",
                "app.appsflyer.com", "launches.appsflyer.com", "t.appsflyer.com",
                "api.amplitude.com", "api2.amplitude.com", "api.mixpanel.com",
                "api-js.mixpanel.com", "api.segment.io", "cdn.segment.com",
                "bat.bing.com", "clarity.ms", "c.clarity.ms", "hotjar.com", "script.hotjar.com",
                "scorecardresearch.com", "sb.scorecardresearch.com", "quantserve.com",
                "pixel.quantserve.com", "moatads.com", "z.moatads.com", "doubleverify.com"
            )
        ),
        BundledListSeed(
            id = "peter_lowe_ads",
            name = "Peter Lowe's Ad & Tracker List",
            description = "Curated lightweight list of ad servers and tracking beacons",
            category = "Ads",
            sourceUrl = "https://pgl.yoyo.org/adservers/serverlist.php?hostformat=hosts&showintro=0&mimetype=plaintext",
            enabledByDefault = true,
            domains = listOf(
                "2mdn.net", "s0.2mdn.net", "adbrite.com", "adform.net", "track.adform.net",
                "adroll.com", "d.adroll.com", "serving-sys.com", "bs.serving-sys.com",
                "advertising.com", "pixel.advertising.com", "buysellads.com", "s3.buysellads.com",
                "chitika.net", "clicktale.net", "conviva.com", "cpxinteractive.com",
                "exponential.com", "flurry.com", "data.flurry.com", "imrworldwide.com",
                "intellitxt.com", "kontera.com", "lijit.com", "marinsm.com",
                "mathtag.com", "pixel.mathtag.com", "revcontent.com", "trends.revcontent.com",
                "skimresources.com", "viglink.com", "yieldlab.net", "zemanta.com"
            )
        ),
        BundledListSeed(
            id = "device_telemetry",
            name = "OEM & App Telemetry Shield",
            description = "Blocks background diagnostics, behavioral profiling, and beacon pings",
            category = "Telemetry",
            sourceUrl = "https://raw.githubusercontent.com/hagezi/dns-blocklists/main/hosts/native.xiaomi.txt",
            enabledByDefault = true,
            domains = listOf(
                "metrics.icloud.com", "iadsdk.apple.com", "iad.apple.com",
                "telemetry.sdk.inmobi.com", "vortex.data.microsoft.com", "settings-win.data.microsoft.com",
                "watson.telemetry.microsoft.com", "telemetry.mozilla.org", "incoming.telemetry.mozilla.org",
                "tracking.miui.com", "data.mistat.xiaomi.com", "ad.xiaomi.com",
                "samsungads.com", "config.samsungads.com", "smetrics.samsung.com",
                "metrics.mzstatic.com", "bugsnag.com", "notify.bugsnag.com",
                "sentry.io", "o1.ingest.sentry.io", "heapanalytics.com", "fullstory.com"
            )
        ),
        BundledListSeed(
            id = "malware_phishing",
            name = "Threat & Phishing Guard",
            description = "Blocks known malware distribution, crypto-jackers, and phishing traps",
            category = "Malware",
            sourceUrl = "https://urlhaus.abuse.ch/downloads/hostfile/",
            enabledByDefault = true,
            domains = listOf(
                "coinhive.com", "authedmine.com", "coin-hive.com", "crypto-loot.com",
                "jsecoin.com", "minero.cc", "webminepool.com", "monerominer.rocks",
                "malware-check.disconnect.me", "phishing.testing.example", "evil-tracker.invalid",
                "click.malware-dropper.test", "c2.botnet-beacon.invalid"
            )
        )
    )
}
