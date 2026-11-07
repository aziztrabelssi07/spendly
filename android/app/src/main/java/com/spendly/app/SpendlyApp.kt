package com.spendly.app

import android.app.Application
import com.spendly.app.data.api.ApiClient
import com.spendly.app.data.local.SessionStore

class SpendlyApp : Application() {
    override fun onCreate() {
        super.onCreate()
        ApiClient.init(SessionStore(this))
    }
}