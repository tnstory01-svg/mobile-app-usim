package com.tnstory.mobileappusim.app

import android.app.Application
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore

private val Context.nonSensitiveProgressDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "non_sensitive_progress",
)

class MobileAppUsimApplication : Application() {
    lateinit var compositionRoot: AppCompositionRoot
        private set

    override fun onCreate() {
        super.onCreate()
        compositionRoot = AppCompositionRoot(
            applicationContext = applicationContext,
            dataStore = applicationContext.nonSensitiveProgressDataStore,
        )
    }
}
