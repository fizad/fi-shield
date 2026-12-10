package com.example

import android.app.Application
import com.example.data.NetShieldRepository
import com.example.data.SettingsDataStore
import com.example.data.local.NetShieldDatabase

class NetShieldApp : Application() {
    val database: NetShieldDatabase by lazy { NetShieldDatabase.getInstance(this) }
    val settingsDataStore: SettingsDataStore by lazy { SettingsDataStore(this) }
    val repository: NetShieldRepository by lazy {
        NetShieldRepository(
            context = this,
            dao = database.netShieldDao(),
            settings = settingsDataStore
        )
    }
}
