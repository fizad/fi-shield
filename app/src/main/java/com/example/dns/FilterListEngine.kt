package com.example.dns

import java.util.Locale
import java.util.concurrent.atomic.AtomicReference

enum class MatchDecision {
    BLOCKED_LIST,
    BLOCKED_CUSTOM,
    ALLOWED_CUSTOM,
    ALLOWED
}

data class FilterMatchResult(
    val decision: MatchDecision,
    val category: String,
    val matchedRule: String? = null
) {
    val isBlocked: Boolean
        get() = decision == MatchDecision.BLOCKED_LIST || decision == MatchDecision.BLOCKED_CUSTOM
}

class FilterListEngine {

    private class Snapshot(
        val blockedDomains: Map<String, String> = emptyMap(),
        val customBlocked: Set<String> = emptySet(),
        val customAllowed: Set<String> = emptySet()
    )

    private val snapshotRef = AtomicReference(Snapshot())

    val activeRuleCount: Int
        get() {
            val snap = snapshotRef.get()
            return snap.blockedDomains.size + snap.customBlocked.size
        }

    fun updateSnapshot(
        listDomains: Map<String, String>,
        customBlocked: Set<String>,
        customAllowed: Set<String>
    ) {
        snapshotRef.set(
            Snapshot(
                blockedDomains = listDomains,
                customBlocked = customBlocked.mapTo(HashSet(customBlocked.size)) {
                    it.lowercase(Locale.US).trimEnd('.')
                },
                customAllowed = customAllowed.mapTo(HashSet(customAllowed.size)) {
                    it.lowercase(Locale.US).trimEnd('.')
                }
            )
        )
    }

    fun evaluate(domain: String): FilterMatchResult {
        val cleanDomain = domain.lowercase(Locale.US).trim().trimEnd('.')
        if (cleanDomain.isEmpty()) return FilterMatchResult(MatchDecision.ALLOWED, "Clean")

        val snap = snapshotRef.get()

        findMatchingDomain(cleanDomain, snap.customAllowed)?.let { matched ->
            return FilterMatchResult(MatchDecision.ALLOWED_CUSTOM, "Allowlisted", matched)
        }

        findMatchingDomain(cleanDomain, snap.customBlocked)?.let { matched ->
            return FilterMatchResult(MatchDecision.BLOCKED_CUSTOM, "Custom Rule", matched)
        }

        var candidate = cleanDomain
        while (candidate.isNotEmpty()) {
            val category = snap.blockedDomains[candidate]
            if (category != null) {
                return FilterMatchResult(MatchDecision.BLOCKED_LIST, category, candidate)
            }
            val dotIndex = candidate.indexOf('.')
            if (dotIndex == -1) break
            candidate = candidate.substring(dotIndex + 1)
        }

        return FilterMatchResult(MatchDecision.ALLOWED, "Clean")
    }

    private fun findMatchingDomain(domain: String, ruleSet: Set<String>): String? {
        if (ruleSet.isEmpty()) return null
        var candidate = domain
        while (candidate.isNotEmpty()) {
            if (ruleSet.contains(candidate)) return candidate
            val dotIndex = candidate.indexOf('.')
            if (dotIndex == -1) break
            candidate = candidate.substring(dotIndex + 1)
        }
        return null
    }

    companion object {
        fun estimateBytesSaved(category: String, qTypeName: String): Long {
            val baseBytes = when (category) {
                "Ads" -> 148_000L
                "Trackers" -> 52_000L
                "Telemetry" -> 28_500L
                "Malware" -> 96_000L
                "Custom Rule" -> 84_000L
                else -> 64_000L
            }
            return when (qTypeName) {
                "HTTPS", "SVCB" -> (baseBytes * 1.15).toLong()
                "AAAA" -> (baseBytes * 0.85).toLong()
                else -> baseBytes
            }
        }

        /**
         * Zero-regex fast hosts parser supporting standard hosts (`0.0.0.0 domain`, `127.0.0.1 domain`)
         * and AdBlock-style (`||domain^`) lines with minimal temporary allocations.
         */
        fun parseHostsText(rawText: String): List<String> {
            val domains = ArrayList<String>(4096)
            var lineStart = 0
            val len = rawText.length

            while (lineStart < len) {
                val nl = rawText.indexOf('\n', lineStart)
                val lineEnd = if (nl == -1) len else nl
                var end = lineEnd

                // Strip inline comment '#'
                val hashIdx = rawText.indexOf('#', lineStart)
                if (hashIdx != -1 && hashIdx < end) end = hashIdx

                // Trim leading whitespace
                var s = lineStart
                while (s < end && rawText[s] <= ' ') s++
                // Trim trailing whitespace
                while (end > s && rawText[end - 1] <= ' ') end--

                if (s < end) {
                    // Find end of first token
                    var tok1End = s
                    while (tok1End < end && rawText[tok1End] > ' ') tok1End++

                    var domStart = -1
                    var domEnd = -1

                    if (tok1End < end) {
                        val tok1 = rawText.substring(s, tok1End)
                        if (tok1 == "0.0.0.0" || tok1 == "127.0.0.1" || tok1 == "::" || tok1 == "::1") {
                            var tok2Start = tok1End
                            while (tok2Start < end && rawText[tok2Start] <= ' ') tok2Start++
                            var tok2End = tok2Start
                            while (tok2End < end && rawText[tok2End] > ' ') tok2End++
                            if (tok2Start < tok2End) {
                                domStart = tok2Start
                                domEnd = tok2End
                            }
                        }
                    } else {
                        val firstChar = rawText[s]
                        if (firstChar != '!' && firstChar != '[') {
                            domStart = s
                            domEnd = end
                            if (domEnd - domStart >= 2 && rawText[domStart] == '|' && rawText[domStart + 1] == '|') {
                                domStart += 2
                            }
                            if (domEnd > domStart && rawText[domEnd - 1] == '^') {
                                domEnd -= 1
                            }
                        }
                    }

                    if (domStart in 0 until domEnd) {
                        val candidate = rawText.substring(domStart, domEnd)
                            .lowercase(Locale.US)
                            .trimEnd('.')
                        if (candidate.isNotEmpty() &&
                            candidate != "localhost" &&
                            candidate != "localhost.localdomain" &&
                            candidate != "broadcasthost" &&
                            candidate.indexOf('.') != -1 &&
                            candidate.indexOf('/') == -1
                        ) {
                            domains.add(candidate)
                        }
                    }
                }

                lineStart = lineEnd + 1
            }
            return domains
        }
    }
}
