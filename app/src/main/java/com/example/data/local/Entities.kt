package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "dns_queries",
    indices = [Index(value = ["timestamp"]), Index(value = ["decision"])]
)
data class DnsQueryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val domain: String,
    val queryType: String,
    val decision: String, // "BLOCKED", "UPSTREAM_BLOCKED", "ALLOWED"
    val category: String,
    val providerName: String,
    val protocol: String,
    val latencyMs: Int,
    val bytesSaved: Long,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "filter_lists")
data class FilterListEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val category: String,
    val sourceUrl: String,
    val isEnabled: Boolean,
    val ruleCount: Int,
    val lastSyncedAt: Long
)

@Entity(tableName = "custom_rules")
data class CustomRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val domain: String,
    val isBlockRule: Boolean,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "custom_dns_providers")
data class CustomDnsEntity(
    @PrimaryKey val id: String,
    val name: String,
    val primaryIp: String,
    val secondaryIp: String,
    val dohUrl: String,
    val tagline: String,
    val createdAt: Long = System.currentTimeMillis()
)
