package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface NetShieldDao {
    @Insert
    suspend fun insertQuery(query: DnsQueryEntity): Long

    @Query("SELECT * FROM dns_queries ORDER BY timestamp DESC LIMIT :limit")
    fun observeRecentQueries(limit: Int = 150): Flow<List<DnsQueryEntity>>

    @Query("SELECT * FROM dns_queries WHERE timestamp >= :sinceMs ORDER BY timestamp DESC LIMIT 2500")
    fun observeQueriesSince(sinceMs: Long): Flow<List<DnsQueryEntity>>

    @Query("SELECT COUNT(*) FROM dns_queries")
    fun observeTotalQueryCount(): Flow<Long>

    @Query("SELECT COUNT(*) FROM dns_queries WHERE decision IN ('BLOCKED', 'UPSTREAM_BLOCKED')")
    fun observeBlockedQueryCount(): Flow<Long>

    @Query("SELECT COALESCE(SUM(bytesSaved), 0) FROM dns_queries WHERE decision IN ('BLOCKED', 'UPSTREAM_BLOCKED')")
    fun observeTotalBytesSaved(): Flow<Long>

    @Query("SELECT AVG(latencyMs) FROM dns_queries WHERE latencyMs > 0")
    fun observeAvgLatencyMs(): Flow<Double?>

    @Query("DELETE FROM dns_queries WHERE id NOT IN (SELECT id FROM dns_queries ORDER BY timestamp DESC LIMIT 5000)")
    suspend fun trimOldQueries()

    @Query("DELETE FROM dns_queries")
    suspend fun clearAllQueries()

    // Filter Lists
    @Query("SELECT * FROM filter_lists ORDER BY name ASC")
    fun observeFilterLists(): Flow<List<FilterListEntity>>

    @Query("SELECT * FROM filter_lists")
    suspend fun getFilterListsOnce(): List<FilterListEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFilterLists(lists: List<FilterListEntity>)

    @Query("UPDATE filter_lists SET isEnabled = :enabled WHERE id = :id")
    suspend fun setFilterListEnabled(id: String, enabled: Boolean)

    @Query("UPDATE filter_lists SET ruleCount = :ruleCount, lastSyncedAt = :syncedAt WHERE id = :id")
    suspend fun updateFilterListSync(id: String, ruleCount: Int, syncedAt: Long)

    // Custom Rules
    @Query("SELECT * FROM custom_rules ORDER BY createdAt DESC")
    fun observeCustomRules(): Flow<List<CustomRuleEntity>>

    @Query("SELECT * FROM custom_rules")
    suspend fun getCustomRulesOnce(): List<CustomRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomRule(rule: CustomRuleEntity)

    @Query("DELETE FROM custom_rules WHERE id = :id")
    suspend fun deleteCustomRule(id: Long)

    @Query("DELETE FROM custom_rules WHERE domain = :domain")
    suspend fun deleteCustomRuleByDomain(domain: String)

    // Custom DNS Providers
    @Query("SELECT * FROM custom_dns_providers ORDER BY createdAt DESC")
    fun observeCustomDns(): Flow<List<CustomDnsEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomDns(provider: CustomDnsEntity)

    @Query("DELETE FROM custom_dns_providers WHERE id = :id")
    suspend fun deleteCustomDns(id: String)
}
