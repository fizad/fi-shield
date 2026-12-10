package com.example.data

import android.content.Context
import com.example.data.local.CustomDnsEntity
import com.example.data.local.CustomRuleEntity
import com.example.data.local.DnsQueryEntity
import com.example.data.local.FilterListEntity
import com.example.data.local.NetShieldDao
import com.example.dns.BlockResponseMode
import com.example.dns.BundledBlocklists
import com.example.dns.DnsCategory
import com.example.dns.DnsPacketCodec
import com.example.dns.DnsProvider
import com.example.dns.DnsUpstreamClient
import com.example.dns.FilterListEngine
import com.example.dns.FreeDnsCatalog
import com.example.vpn.VpnStateHolder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class NetShieldRepository(
    private val context: Context,
    private val dao: NetShieldDao,
    val settings: SettingsDataStore
) {
    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val filterEngine = FilterListEngine()
    val upstreamClient = DnsUpstreamClient()

    private val blocklistCacheDir: File by lazy {
        File(context.filesDir, "blocklists").apply { mkdirs() }
    }

    private val latencyMapFlow = MutableStateFlow<Map<String, Int>>(emptyMap())
    private val currentPrefs = MutableStateFlow(UserPreferences())
    private val currentProviders = MutableStateFlow(FreeDnsCatalog.defaultProviders)

    val preferencesFlow: Flow<UserPreferences> = settings.preferencesFlow

    val allProvidersFlow: Flow<List<DnsProvider>> = combine(
        dao.observeCustomDns(),
        latencyMapFlow
    ) { customEntities, latencies ->
        val customProviders = customEntities.map { entity ->
            DnsProvider(
                id = entity.id,
                name = entity.name,
                tagline = entity.tagline.ifBlank { "Custom user DNS resolver" },
                primaryIp = entity.primaryIp,
                secondaryIp = entity.secondaryIp,
                dohUrl = entity.dohUrl,
                category = DnsCategory.CUSTOM,
                features = buildList {
                    add("Custom")
                    if (entity.dohUrl.isNotBlank()) add("DoH")
                    add("IPv4")
                },
                noLogs = false,
                jurisdiction = "User Defined",
                isCustom = true,
                latencyMs = latencies[entity.id]
            )
        }
        (customProviders + FreeDnsCatalog.defaultProviders).map { provider ->
            provider.copy(latencyMs = latencies[provider.id])
        }
    }

    val activeProviderFlow: Flow<DnsProvider> = combine(
        allProvidersFlow,
        preferencesFlow
    ) { providers, prefs ->
        providers.find { it.id == prefs.selectedProviderId } ?: providers.first()
    }

    val recentQueriesFlow: Flow<List<DnsQueryEntity>> = dao.observeRecentQueries(150)
    val totalQueryCountFlow: Flow<Long> = dao.observeTotalQueryCount()
    val blockedQueryCountFlow: Flow<Long> = dao.observeBlockedQueryCount()
    val totalBytesSavedFlow: Flow<Long> = dao.observeTotalBytesSaved()
    val avgLatencyMsFlow: Flow<Int> = dao.observeAvgLatencyMs().map { (it ?: 0.0).toInt() }
    val filterListsFlow: Flow<List<FilterListEntity>> = dao.observeFilterLists()
    val customRulesFlow: Flow<List<CustomRuleEntity>> = dao.observeCustomRules()

    fun observeQueriesSince(sinceMs: Long): Flow<List<DnsQueryEntity>> =
        dao.observeQueriesSince(sinceMs)

    init {
        repoScope.launch {
            seedDefaultFilterListsIfNeeded()
            rebuildFilterSnapshot()
        }
        repoScope.launch {
            preferencesFlow.collect { currentPrefs.value = it }
        }
        repoScope.launch {
            allProvidersFlow.collect { currentProviders.value = it }
        }
        repoScope.launch {
            combine(dao.observeFilterLists(), dao.observeCustomRules()) { _, _ -> Unit }
                .collect { rebuildFilterSnapshot() }
        }
    }

    fun getCurrentPreferences(): UserPreferences = currentPrefs.value

    fun getActiveProviderSnapshot(): DnsProvider {
        val id = currentPrefs.value.selectedProviderId
        return currentProviders.value.find { it.id == id } ?: FreeDnsCatalog.defaultProviders.first()
    }

    private suspend fun seedDefaultFilterListsIfNeeded() {
        val existing = dao.getFilterListsOnce()
        if (existing.isEmpty()) {
            val entities = BundledBlocklists.defaultLists.map { seed ->
                FilterListEntity(
                    id = seed.id,
                    name = seed.name,
                    description = seed.description,
                    category = seed.category,
                    sourceUrl = seed.sourceUrl,
                    isEnabled = seed.enabledByDefault,
                    ruleCount = seed.domains.size,
                    lastSyncedAt = 0L
                )
            }
            dao.upsertFilterLists(entities)
        }
    }

    private suspend fun rebuildFilterSnapshot() = withContext(Dispatchers.IO) {
        val lists = dao.getFilterListsOnce()
        val rules = dao.getCustomRulesOnce()

        val domainMap = HashMap<String, String>(4096)
        for (list in lists) {
            if (!list.isEnabled) continue
            val seed = BundledBlocklists.defaultLists.find { it.id == list.id }
            seed?.domains?.forEach { domain ->
                domainMap[domain] = list.category
            }
            val cachedFile = File(blocklistCacheDir, "${list.id}.txt")
            if (cachedFile.exists()) {
                cachedFile.useLines { lines ->
                    lines.forEach { line ->
                        val domain = line.trim()
                        if (domain.isNotEmpty()) {
                            domainMap[domain] = list.category
                        }
                    }
                }
            }
        }

        val customBlocked = rules.filter { it.isBlockRule }.map { it.domain }.toSet()
        val customAllowed = rules.filter { !it.isBlockRule }.map { it.domain }.toSet()

        filterEngine.updateSnapshot(
            listDomains = domainMap,
            customBlocked = customBlocked,
            customAllowed = customAllowed
        )
    }

    suspend fun logQuery(entry: DnsQueryEntity) {
        val insertedId = dao.insertQuery(entry)
        if (insertedId % 250L == 0L) {
            dao.trimOldQueries()
        }
    }

    suspend fun selectProvider(providerId: String) {
        upstreamClient.clearCache()
        settings.setSelectedProvider(providerId)
    }

    suspend fun setAdFilteringEnabled(enabled: Boolean) {
        settings.setAdFilteringEnabled(enabled)
    }

    suspend fun setUseDoh(useDoh: Boolean) {
        settings.setUseDoh(useDoh)
    }

    suspend fun setBlockResponseMode(mode: BlockResponseMode) {
        settings.setBlockResponseMode(mode)
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        settings.setThemeMode(mode)
    }

    suspend fun toggleFilterList(id: String, enabled: Boolean) {
        dao.setFilterListEnabled(id, enabled)
    }

    suspend fun addCustomRule(domain: String, isBlockRule: Boolean) {
        val normalized = domain.trim()
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore('/')
            .lowercase()
            .trimEnd('.')
        if (normalized.isBlank() || !normalized.contains('.')) return
        dao.deleteCustomRuleByDomain(normalized)
        dao.insertCustomRule(CustomRuleEntity(domain = normalized, isBlockRule = isBlockRule))
    }

    suspend fun deleteCustomRule(id: Long) {
        dao.deleteCustomRule(id)
    }

    suspend fun addCustomDnsProvider(
        name: String,
        primaryIp: String,
        secondaryIp: String,
        dohUrl: String,
        tagline: String
    ): String {
        val id = "custom_${UUID.randomUUID().toString().take(8)}"
        dao.insertCustomDns(
            CustomDnsEntity(
                id = id,
                name = name.trim(),
                primaryIp = primaryIp.trim(),
                secondaryIp = secondaryIp.trim(),
                dohUrl = dohUrl.trim(),
                tagline = tagline.trim()
            )
        )
        settings.setSelectedProvider(id)
        return id
    }

    suspend fun deleteCustomDnsProvider(id: String) {
        if (currentPrefs.value.selectedProviderId == id) {
            settings.setSelectedProvider(FreeDnsCatalog.defaultProviders.first().id)
        }
        dao.deleteCustomDns(id)
    }

    suspend fun clearAllStatsAndLogs() {
        upstreamClient.clearCache()
        dao.clearAllQueries()
    }

    suspend fun measureAllProviderLatencies() = coroutineScope {
        val providers = allProvidersFlow.first()
        val results = providers.map { provider ->
            async(Dispatchers.IO) {
                val ms = upstreamClient.measureLatencyMs(provider)
                if (ms != null) provider.id to ms else null
            }
        }.awaitAll().filterNotNull().toMap()

        if (results.isNotEmpty()) {
            latencyMapFlow.value = latencyMapFlow.value + results
        }
    }

    suspend fun syncAllFilterLists(): Int = withContext(Dispatchers.IO) {
        val lists = dao.getFilterListsOnce()
        var syncedCount = 0
        for (list in lists) {
            if (list.sourceUrl.isBlank()) continue
            val rawText = upstreamClient.downloadHostsFile(list.sourceUrl)
            if (rawText != null) {
                val parsedDomains = FilterListEngine.parseHostsText(rawText)
                    .distinct()
                    .take(65_000)
                if (parsedDomains.isNotEmpty()) {
                    val cacheFile = File(blocklistCacheDir, "${list.id}.txt")
                    cacheFile.writeText(parsedDomains.joinToString("\n"))
                    val bundledSize = BundledBlocklists.defaultLists.find { it.id == list.id }?.domains?.size ?: 0
                    val totalRules = maxOf(parsedDomains.size, bundledSize)
                    dao.updateFilterListSync(list.id, totalRules, System.currentTimeMillis())
                    syncedCount++
                }
            }
        }
        rebuildFilterSnapshot()
        syncedCount
    }

    /**
     * Performs a real DNS resolution check for a user-entered domain against the local
     * FilterListEngine + active Free DNS Blocker upstream, logging the real result to Room.
     */
    suspend fun probeDomain(rawDomain: String): DnsQueryEntity = withContext(Dispatchers.IO) {
        val cleanDomain = rawDomain.trim()
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore('/')
            .lowercase()
            .trimEnd('.')
        val prefs = currentPrefs.value
        val provider = getActiveProviderSnapshot()
        val match = if (prefs.isAdFilteringEnabled) {
            filterEngine.evaluate(cleanDomain)
        } else {
            null
        }

        val entry = if (match != null && match.isBlocked) {
            val saved = FilterListEngine.estimateBytesSaved(match.category, "A")
            VpnStateHolder.recordQuery(blocked = true, bytesSaved = saved, domain = cleanDomain)
            DnsQueryEntity(
                domain = cleanDomain,
                queryType = "A",
                decision = "BLOCKED",
                category = match.category,
                providerName = "Local Filter",
                protocol = if (prefs.useDoh) "DoH" else "UDP",
                latencyMs = 1,
                bytesSaved = saved
            )
        } else {
            val queryBytes = DnsPacketCodec.buildDnsQueryBytes(cleanDomain, qType = 1)
            val upstream = upstreamClient.resolveSync(
                dnsQueryBytes = queryBytes,
                provider = provider,
                useDoh = prefs.useDoh,
                domain = cleanDomain,
                qType = 1
            )
            val upstreamBlocked = upstream.responseBytes != null &&
                DnsPacketCodec.isZeroIpOrNxdomainResponse(upstream.responseBytes)
            val saved = if (upstreamBlocked) FilterListEngine.estimateBytesSaved("Ads", "A") else 0L
            VpnStateHolder.recordQuery(blocked = upstreamBlocked, bytesSaved = saved, domain = cleanDomain)
            DnsQueryEntity(
                domain = cleanDomain,
                queryType = "A",
                decision = if (upstreamBlocked) "UPSTREAM_BLOCKED" else "ALLOWED",
                category = if (upstreamBlocked) "DNS Blocker" else "Clean",
                providerName = provider.name,
                protocol = upstream.protocolUsed,
                latencyMs = upstream.latencyMs,
                bytesSaved = saved
            )
        }
        dao.insertQuery(entry)
        entry
    }
}
