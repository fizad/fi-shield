package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.VpnService
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.NetShieldApp
import com.example.data.NetShieldRepository
import com.example.data.ThemeMode
import com.example.data.UserPreferences
import com.example.data.local.CustomRuleEntity
import com.example.data.local.DnsQueryEntity
import com.example.data.local.FilterListEntity
import com.example.dns.BlockResponseMode
import com.example.dns.DnsCategory
import com.example.dns.DnsProvider
import com.example.dns.FreeDnsCatalog
import com.example.vpn.NetShieldVpnService
import com.example.vpn.VpnRuntimeState
import com.example.vpn.VpnStateHolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ChartRange(val label: String, val durationMs: Long, val bucketCount: Int) {
    LAST_HOUR("1H", 3_600_000L, 12),
    HOURS_24("24H", 86_400_000L, 12),
    DAYS_7("7D", 7 * 86_400_000L, 7)
}

enum class LogFilterMode(val label: String) {
    ALL("All"),
    BLOCKED("Blocked"),
    ALLOWED("Allowed")
}

@Immutable
data class TrafficBucket(
    val label: String,
    val blockedCount: Int,
    val allowedCount: Int,
    val bytesSaved: Long
)

@Immutable
data class CategoryStat(
    val category: String,
    val count: Int,
    val bytesSaved: Long,
    val ratio: Float
)

@Immutable
data class TopDomainStat(
    val domain: String,
    val count: Int,
    val bytesSaved: Long,
    val category: String
)

@Immutable
data class DashboardUiState(
    val vpnState: VpnRuntimeState = VpnRuntimeState(),
    val prefs: UserPreferences = UserPreferences(),
    val activeProvider: DnsProvider = FreeDnsCatalog.defaultProviders.first(),
    val totalQueries: Long = 0L,
    val blockedQueries: Long = 0L,
    val blockRatePercent: Float = 0f,
    val totalBytesSaved: Long = 0L,
    val avgLatencyMs: Int = 0,
    val activeRuleCount: Int = 0,
    val chartRange: ChartRange = ChartRange.HOURS_24,
    val chartBuckets: List<TrafficBucket> = emptyList(),
    val categoryBreakdown: List<CategoryStat> = emptyList(),
    val topBlockedDomains: List<TopDomainStat> = emptyList()
)

@Immutable
data class DnsDirectoryUiState(
    val providers: List<DnsProvider> = FreeDnsCatalog.defaultProviders,
    val selectedProviderId: String = "adguard_dns",
    val selectedCategory: DnsCategory = DnsCategory.ALL,
    val searchQuery: String = "",
    val isTestingLatencies: Boolean = false
)

@Immutable
data class LogsUiState(
    val queries: List<DnsQueryEntity> = emptyList(),
    val filterMode: LogFilterMode = LogFilterMode.ALL,
    val searchQuery: String = "",
    val isProbing: Boolean = false,
    val lastProbeResult: DnsQueryEntity? = null
)

@Immutable
data class RulesUiState(
    val filterLists: List<FilterListEntity> = emptyList(),
    val customRules: List<CustomRuleEntity> = emptyList(),
    val prefs: UserPreferences = UserPreferences(),
    val isSyncingLists: Boolean = false,
    val syncStatusMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class NetShieldViewModel(application: Application) : AndroidViewModel(application) {

    private val repo: NetShieldRepository = (application as NetShieldApp).repository

    private val chartRangeFlow = MutableStateFlow(ChartRange.HOURS_24)
    private val dnsCategoryFlow = MutableStateFlow(DnsCategory.ALL)
    private val dnsSearchFlow = MutableStateFlow("")
    private val isTestingLatenciesFlow = MutableStateFlow(false)
    private val logFilterFlow = MutableStateFlow(LogFilterMode.ALL)
    private val logSearchFlow = MutableStateFlow("")
    private val isProbingFlow = MutableStateFlow(false)
    private val lastProbeResultFlow = MutableStateFlow<DnsQueryEntity?>(null)
    private val isSyncingListsFlow = MutableStateFlow(false)
    private val syncStatusMessageFlow = MutableStateFlow<String?>(null)

    val preferencesFlow: StateFlow<UserPreferences> = repo.preferencesFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        UserPreferences()
    )

    private val windowQueriesFlow = chartRangeFlow.flatMapLatest { range ->
        val since = System.currentTimeMillis() - range.durationMs
        repo.observeQueriesSince(since).debounce(120)
    }

    private val statsAggregateFlow = combine(
        repo.totalQueryCountFlow,
        repo.blockedQueryCountFlow,
        repo.totalBytesSavedFlow,
        repo.avgLatencyMsFlow
    ) { total, blocked, bytesSaved, avgLatency ->
        QuadStats(total, blocked, bytesSaved, avgLatency)
    }

    val dashboardState: StateFlow<DashboardUiState> = combine(
        VpnStateHolder.state,
        repo.preferencesFlow,
        repo.activeProviderFlow,
        statsAggregateFlow,
        chartRangeFlow,
        windowQueriesFlow
    ) { args ->
        val vpnState = args[0] as VpnRuntimeState
        val prefs = args[1] as UserPreferences
        val activeProvider = args[2] as DnsProvider
        val stats = args[3] as QuadStats
        val range = args[4] as ChartRange
        @Suppress("UNCHECKED_CAST")
        val windowQueries = args[5] as List<DnsQueryEntity>

        val blockRate = if (stats.total > 0L) {
            (stats.blocked.toFloat() / stats.total.toFloat()) * 100f
        } else {
            0f
        }

        val buckets = computeBuckets(windowQueries, range)
        val blockedWindow = windowQueries.filter { it.decision != "ALLOWED" }

        val maxCatCount = blockedWindow.groupBy { it.category }.maxOfOrNull { it.value.size } ?: 1
        val categories = blockedWindow
            .groupBy { it.category }
            .map { (cat, list) ->
                CategoryStat(
                    category = cat,
                    count = list.size,
                    bytesSaved = list.sumOf { it.bytesSaved },
                    ratio = list.size.toFloat() / maxCatCount.coerceAtLeast(1).toFloat()
                )
            }
            .sortedByDescending { it.count }
            .take(5)

        val topDomains = blockedWindow
            .groupBy { it.domain }
            .map { (domain, list) ->
                TopDomainStat(
                    domain = domain,
                    count = list.size,
                    bytesSaved = list.sumOf { it.bytesSaved },
                    category = list.first().category
                )
            }
            .sortedByDescending { it.count }
            .take(6)

        DashboardUiState(
            vpnState = vpnState,
            prefs = prefs,
            activeProvider = activeProvider,
            totalQueries = stats.total,
            blockedQueries = stats.blocked,
            blockRatePercent = blockRate,
            totalBytesSaved = stats.bytesSaved,
            avgLatencyMs = stats.avgLatency,
            activeRuleCount = repo.filterEngine.activeRuleCount,
            chartRange = range,
            chartBuckets = buckets,
            categoryBreakdown = categories,
            topBlockedDomains = topDomains
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardUiState())

    val dnsDirectoryState: StateFlow<DnsDirectoryUiState> = combine(
        repo.allProvidersFlow,
        repo.preferencesFlow,
        dnsCategoryFlow,
        dnsSearchFlow,
        isTestingLatenciesFlow
    ) { providers, prefs, category, search, testing ->
        val filtered = providers.filter { provider ->
            val matchesCategory = category == DnsCategory.ALL || provider.category == category
            val q = search.trim().lowercase()
            val matchesSearch = q.isEmpty() ||
                provider.name.lowercase().contains(q) ||
                provider.tagline.lowercase().contains(q) ||
                provider.primaryIp.contains(q) ||
                provider.features.any { it.lowercase().contains(q) }
            matchesCategory && matchesSearch
        }
        DnsDirectoryUiState(
            providers = filtered,
            selectedProviderId = prefs.selectedProviderId,
            selectedCategory = category,
            searchQuery = search,
            isTestingLatencies = testing
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DnsDirectoryUiState())

    val logsState: StateFlow<LogsUiState> = combine(
        repo.recentQueriesFlow,
        logFilterFlow,
        logSearchFlow,
        isProbingFlow,
        lastProbeResultFlow
    ) { queries, mode, search, probing, probeResult ->
        val q = search.trim().lowercase()
        val filtered = queries.filter { item ->
            val matchesMode = when (mode) {
                LogFilterMode.ALL -> true
                LogFilterMode.BLOCKED -> item.decision != "ALLOWED"
                LogFilterMode.ALLOWED -> item.decision == "ALLOWED"
            }
            val matchesSearch = q.isEmpty() ||
                item.domain.lowercase().contains(q) ||
                item.category.lowercase().contains(q) ||
                item.providerName.lowercase().contains(q)
            matchesMode && matchesSearch
        }
        LogsUiState(
            queries = filtered,
            filterMode = mode,
            searchQuery = search,
            isProbing = probing,
            lastProbeResult = probeResult
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LogsUiState())

    val rulesState: StateFlow<RulesUiState> = combine(
        repo.filterListsFlow,
        repo.customRulesFlow,
        repo.preferencesFlow,
        isSyncingListsFlow,
        syncStatusMessageFlow
    ) { lists, rules, prefs, syncing, message ->
        RulesUiState(
            filterLists = lists,
            customRules = rules,
            prefs = prefs,
            isSyncingLists = syncing,
            syncStatusMessage = message
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), RulesUiState())

    fun prepareVpnIntent(): Intent? = VpnService.prepare(getApplication())

    fun startVpn() {
        NetShieldVpnService.start(getApplication())
    }

    fun stopVpn() {
        NetShieldVpnService.stop(getApplication())
    }

    fun toggleAdFiltering(enabled: Boolean) {
        viewModelScope.launch {
            repo.setAdFilteringEnabled(enabled)
        }
    }

    fun selectChartRange(range: ChartRange) {
        chartRangeFlow.value = range
    }

    fun selectDnsCategory(category: DnsCategory) {
        dnsCategoryFlow.value = category
    }

    fun updateDnsSearch(query: String) {
        dnsSearchFlow.value = query
    }

    fun selectDnsProvider(providerId: String) {
        viewModelScope.launch {
            repo.selectProvider(providerId)
        }
    }

    fun testAllLatencies() {
        if (isTestingLatenciesFlow.value) return
        viewModelScope.launch {
            isTestingLatenciesFlow.value = true
            try {
                repo.measureAllProviderLatencies()
            } finally {
                isTestingLatenciesFlow.value = false
            }
        }
    }

    fun addCustomDns(
        name: String,
        primaryIp: String,
        secondaryIp: String,
        dohUrl: String,
        tagline: String
    ) {
        if (name.isBlank() || (primaryIp.isBlank() && dohUrl.isBlank())) return
        viewModelScope.launch {
            repo.addCustomDnsProvider(name, primaryIp, secondaryIp, dohUrl, tagline)
        }
    }

    fun deleteCustomDns(id: String) {
        viewModelScope.launch {
            repo.deleteCustomDnsProvider(id)
        }
    }

    fun setLogFilter(mode: LogFilterMode) {
        logFilterFlow.value = mode
    }

    fun updateLogSearch(query: String) {
        logSearchFlow.value = query
    }

    fun probeDomain(domain: String) {
        val clean = domain.trim()
        if (clean.isEmpty() || isProbingFlow.value) return
        viewModelScope.launch {
            isProbingFlow.value = true
            try {
                lastProbeResultFlow.value = repo.probeDomain(clean)
            } finally {
                isProbingFlow.value = false
            }
        }
    }

    fun toggleFilterList(id: String, enabled: Boolean) {
        viewModelScope.launch {
            repo.toggleFilterList(id, enabled)
        }
    }

    fun addCustomRule(domain: String, isBlockRule: Boolean) {
        viewModelScope.launch {
            repo.addCustomRule(domain, isBlockRule)
        }
    }

    fun deleteCustomRule(id: Long) {
        viewModelScope.launch {
            repo.deleteCustomRule(id)
        }
    }

    fun syncFilterLists() {
        if (isSyncingListsFlow.value) return
        viewModelScope.launch {
            isSyncingListsFlow.value = true
            syncStatusMessageFlow.value = null
            try {
                val synced = repo.syncAllFilterLists()
                syncStatusMessageFlow.value = if (synced > 0) {
                    "Synced $synced open-source blocklists (${repo.filterEngine.activeRuleCount} active domains)"
                } else {
                    "Offline or unreachable — using ${repo.filterEngine.activeRuleCount} bundled filter rules"
                }
            } finally {
                isSyncingListsFlow.value = false
            }
        }
    }

    fun clearSyncStatus() {
        syncStatusMessageFlow.value = null
    }

    fun setUseDoh(useDoh: Boolean) {
        viewModelScope.launch {
            repo.setUseDoh(useDoh)
        }
    }

    fun setBlockResponseMode(mode: BlockResponseMode) {
        viewModelScope.launch {
            repo.setBlockResponseMode(mode)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            repo.setThemeMode(mode)
        }
    }

    fun cycleThemeMode() {
        val next = when (preferencesFlow.value.themeMode) {
            ThemeMode.SYSTEM -> ThemeMode.DARK
            ThemeMode.DARK -> ThemeMode.LIGHT
            ThemeMode.LIGHT -> ThemeMode.SYSTEM
        }
        setThemeMode(next)
    }

    fun clearLogsAndStats() {
        viewModelScope.launch {
            repo.clearAllStatsAndLogs()
        }
    }

    private fun computeBuckets(queries: List<DnsQueryEntity>, range: ChartRange): List<TrafficBucket> {
        val now = System.currentTimeMillis()
        val bucketCount = range.bucketCount
        val bucketDuration = range.durationMs / bucketCount
        val start = now - range.durationMs

        val blocked = IntArray(bucketCount)
        val allowed = IntArray(bucketCount)
        val saved = LongArray(bucketCount)

        for (q in queries) {
            val idx = ((q.timestamp - start) / bucketDuration).toInt()
            if (idx in 0 until bucketCount) {
                if (q.decision == "ALLOWED") {
                    allowed[idx]++
                } else {
                    blocked[idx]++
                    saved[idx] += q.bytesSaved
                }
            }
        }

        return List(bucketCount) { i ->
            val label = when (range) {
                ChartRange.LAST_HOUR -> "-${(bucketCount - i) * 5}m"
                ChartRange.HOURS_24 -> "-${(bucketCount - i) * 2}h"
                ChartRange.DAYS_7 -> if (i == bucketCount - 1) "Today" else "-${bucketCount - 1 - i}d"
            }
            TrafficBucket(
                label = label,
                blockedCount = blocked[i],
                allowedCount = allowed[i],
                bytesSaved = saved[i]
            )
        }
    }

    private data class QuadStats(
        val total: Long,
        val blocked: Long,
        val bytesSaved: Long,
        val avgLatency: Int
    )
}
