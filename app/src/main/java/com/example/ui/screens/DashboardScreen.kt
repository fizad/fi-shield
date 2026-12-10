package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DataSaverOn
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.ChartRange
import com.example.ui.DashboardUiState
import com.example.ui.components.ChartLegendDot
import com.example.ui.components.ShieldPulseIndicator
import com.example.ui.components.TrafficTelemetryChart
import com.example.ui.components.formatBytes
import com.example.ui.components.formatNumber
import com.example.ui.theme.LocalShieldColors
import java.util.Locale

@Composable
fun DashboardScreen(
    state: DashboardUiState,
    onToggleVpn: (Boolean) -> Unit,
    onToggleAdFiltering: (Boolean) -> Unit,
    onSelectChartRange: (ChartRange) -> Unit,
    onOpenDnsList: () -> Unit,
    onOpenLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shieldColors = LocalShieldColors.current
    val isVpnRunning = state.vpnState.isVpnRunning
    val isFilteringActive = state.prefs.isAdFilteringEnabled

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 700.dp

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 980.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Hero Shield Card with Master VPN Switch + Ad Filtering Switch
            item {
                HeroProtectionCard(
                    state = state,
                    onToggleVpn = onToggleVpn,
                    onToggleAdFiltering = onToggleAdFiltering,
                    onOpenDnsList = onOpenDnsList
                )
            }

            // 2. Real-time KPI Bento Grid
            item {
                val blockedRateFormatted = String.format(Locale.US, "%.1f%%", state.blockRatePercent)
                val protocolLabel = if (state.prefs.useDoh) "DoH Encrypted" else "UDP Port 53"

                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        KpiMetricCard(
                            title = "Blocked Requests",
                            value = formatNumber(state.blockedQueries),
                            badge = "$blockedRateFormatted rate",
                            icon = Icons.Rounded.GppBad,
                            accentColor = shieldColors.crimsonBlocked,
                            containerColor = shieldColors.crimsonContainer,
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricCard(
                            title = "Bandwidth Saved",
                            value = formatBytes(state.totalBytesSaved),
                            badge = if (isVpnRunning) "+${formatBytes(state.vpnState.sessionBytesSaved)} live" else "Lifetime",
                            icon = Icons.Rounded.DataSaverOn,
                            accentColor = shieldColors.emeraldActive,
                            containerColor = shieldColors.emeraldContainer,
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricCard(
                            title = "Total DNS Queries",
                            value = formatNumber(state.totalQueries),
                            badge = "${formatNumber(state.activeRuleCount.toLong())} rules",
                            icon = Icons.Rounded.GraphicEq,
                            accentColor = shieldColors.cyanTelemetry,
                            containerColor = shieldColors.cyanContainer,
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricCard(
                            title = "Avg DNS Latency",
                            value = if (state.avgLatencyMs > 0) "${state.avgLatencyMs} ms" else "—",
                            badge = protocolLabel,
                            icon = Icons.Rounded.Speed,
                            accentColor = shieldColors.cyanTelemetry,
                            containerColor = shieldColors.cyanContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            KpiMetricCard(
                                title = "Blocked Requests",
                                value = formatNumber(state.blockedQueries),
                                badge = "$blockedRateFormatted rate",
                                icon = Icons.Rounded.GppBad,
                                accentColor = shieldColors.crimsonBlocked,
                                containerColor = shieldColors.crimsonContainer,
                                modifier = Modifier.weight(1f)
                            )
                            KpiMetricCard(
                                title = "Bandwidth Saved",
                                value = formatBytes(state.totalBytesSaved),
                                badge = if (isVpnRunning) "+${formatBytes(state.vpnState.sessionBytesSaved)} live" else "Lifetime",
                                icon = Icons.Rounded.DataSaverOn,
                                accentColor = shieldColors.emeraldActive,
                                containerColor = shieldColors.emeraldContainer,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            KpiMetricCard(
                                title = "Total DNS Queries",
                                value = formatNumber(state.totalQueries),
                                badge = "${formatNumber(state.activeRuleCount.toLong())} rules",
                                icon = Icons.Rounded.GraphicEq,
                                accentColor = shieldColors.cyanTelemetry,
                                containerColor = shieldColors.cyanContainer,
                                modifier = Modifier.weight(1f)
                            )
                            KpiMetricCard(
                                title = "Avg DNS Latency",
                                value = if (state.avgLatencyMs > 0) "${state.avgLatencyMs} ms" else "—",
                                badge = protocolLabel,
                                icon = Icons.Rounded.Speed,
                                accentColor = shieldColors.cyanTelemetry,
                                containerColor = shieldColors.cyanContainer,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // 3. Live Traffic & Savings Telemetry Chart
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, shieldColors.cardBorder, MaterialTheme.shapes.large)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "DNS Traffic & Filtering",
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Text(
                                    text = "Real-time blocked vs allowed queries",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                ChartRange.entries.forEach { range ->
                                    val selected = state.chartRange == range
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onSelectChartRange(range) },
                                        label = {
                                            Text(
                                                text = range.label,
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        ),
                                        modifier = Modifier.testTag("chart_range_${range.label.lowercase()}")
                                    )
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            ChartLegendDot(color = shieldColors.crimsonBlocked, label = "Blocked")
                            ChartLegendDot(color = shieldColors.cyanTelemetry, label = "Allowed")
                        }

                        TrafficTelemetryChart(buckets = state.chartBuckets)
                    }
                }
            }

            // 4. Category Breakdown & Top Blocked Domains
            item {
                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CategoryBreakdownCard(
                            categories = state.categoryBreakdown,
                            modifier = Modifier.weight(1f)
                        )
                        TopBlockedDomainsCard(
                            domains = state.topBlockedDomains,
                            onOpenLogs = onOpenLogs,
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        CategoryBreakdownCard(categories = state.categoryBreakdown)
                        TopBlockedDomainsCard(
                            domains = state.topBlockedDomains,
                            onOpenLogs = onOpenLogs
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun HeroProtectionCard(
    state: DashboardUiState,
    onToggleVpn: (Boolean) -> Unit,
    onToggleAdFiltering: (Boolean) -> Unit,
    onOpenDnsList: () -> Unit
) {
    val shieldColors = LocalShieldColors.current
    val isVpnRunning = state.vpnState.isVpnRunning
    val isFilteringActive = state.prefs.isAdFilteringEnabled

    val statusText = when {
        isVpnRunning && isFilteringActive -> stringResource(R.string.shield_status_protected)
        isVpnRunning -> stringResource(R.string.shield_status_bypassed)
        else -> stringResource(R.string.shield_status_disconnected)
    }
    val statusAccent = when {
        isVpnRunning && isFilteringActive -> shieldColors.emeraldActive
        isVpnRunning -> shieldColors.amberPaused
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = if (isVpnRunning && isFilteringActive) {
                    shieldColors.emeraldActive.copy(alpha = 0.55f)
                } else {
                    shieldColors.cardBorder
                },
                shape = MaterialTheme.shapes.extraLarge
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
                // Header row with Pulse Indicator + Status + Master VPN Switch
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        ShieldPulseIndicator(
                            isVpnRunning = isVpnRunning,
                            isFilteringActive = isFilteringActive
                        )
                        Column {
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.headlineSmall,
                                color = statusAccent
                            )
                            Text(
                                text = if (isVpnRunning) {
                                    "Network-wide DNS tunnel active"
                                } else {
                                    "Enable Shield for device-wide filtering"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Switch(
                        checked = isVpnRunning,
                        onCheckedChange = onToggleVpn,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = shieldColors.emeraldActive,
                            uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("master_vpn_switch")
                    )
                }

                AnimatedVisibility(visible = state.vpnState.errorMessage != null) {
                    Text(
                        text = state.vpnState.errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                // Active Free DNS Blocker Selector Pill
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable(onClick = onOpenDnsList)
                        .testTag("active_dns_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(shieldColors.cyanContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Dns,
                                    contentDescription = null,
                                    tint = shieldColors.cyanTelemetry,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = state.activeProvider.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${state.activeProvider.primaryIp} • ${if (state.prefs.useDoh) "DoH" else "UDP"}${state.activeProvider.latencyMs?.let { " • ${it}ms" } ?: ""}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = "Change DNS blocker",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                HorizontalDivider(color = shieldColors.cardBorder.copy(alpha = 0.6f))

                // Independent Ad Filtering Toggle Switch
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FilterAlt,
                            contentDescription = null,
                            tint = if (isFilteringActive) shieldColors.emeraldActive else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = "Ad & Tracker Blocking",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = if (isFilteringActive) {
                                    "${formatNumber(state.activeRuleCount.toLong())} filter rules active"
                                } else {
                                    "Paused — encrypted DNS pass-through"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Switch(
                        checked = isFilteringActive,
                        onCheckedChange = onToggleAdFiltering,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = shieldColors.emeraldActive
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("ad_filtering_switch")
                    )
                }
            }
        }
}

@Composable
private fun KpiMetricCard(
    title: String,
    value: String,
    badge: String,
    icon: ImageVector,
    accentColor: Color,
    containerColor: Color,
    modifier: Modifier = Modifier
) {
    val shieldColors = LocalShieldColors.current
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier.border(1.dp, shieldColors.cardBorder, MaterialTheme.shapes.large)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(containerColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = containerColor.copy(alpha = 0.65f)
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CategoryBreakdownCard(
    categories: List<com.example.ui.CategoryStat>,
    modifier: Modifier = Modifier
) {
    val shieldColors = LocalShieldColors.current
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, shieldColors.cardBorder, MaterialTheme.shapes.large)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Blocked Categories",
                style = MaterialTheme.typography.titleLarge
            )

            if (categories.isEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "No blocked categories recorded yet in this window.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                categories.forEach { cat ->
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = cat.category,
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "${cat.count} • ${formatBytes(cat.bytesSaved)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        LinearProgressIndicator(
                            progress = { cat.ratio.coerceIn(0.05f, 1f) },
                            color = shieldColors.crimsonBlocked,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            strokeCap = StrokeCap.Round,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TopBlockedDomainsCard(
    domains: List<com.example.ui.TopDomainStat>,
    onOpenLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shieldColors = LocalShieldColors.current
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, shieldColors.cardBorder, MaterialTheme.shapes.large)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Top Blocked Domains",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "View Logs",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onOpenLogs)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .testTag("dashboard_view_logs")
                )
            }

            if (domains.isEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Blocked ad & tracker domains will appear here as traffic flows.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                domains.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.domain,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${item.category} • ${formatBytes(item.bytesSaved)} saved",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = shieldColors.crimsonContainer
                        ) {
                            Text(
                                text = "${item.count}x",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = shieldColors.crimsonBlocked,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
