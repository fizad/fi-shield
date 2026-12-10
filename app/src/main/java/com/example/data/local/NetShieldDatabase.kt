package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        DnsQueryEntity::class,
        FilterListEntity::class,
        CustomRuleEntity::class,
        CustomDnsEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class NetShieldDatabase : RoomDatabase() {
    abstract fun netShieldDao(): NetShieldDao

    companion object {
        @Volatile
        private var INSTANCE: NetShieldDatabase? = null

        fun getInstance(context: Context): NetShieldDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NetShieldDatabase::class.java,
                    "netshield_db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
