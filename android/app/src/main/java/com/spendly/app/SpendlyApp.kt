package com.spendly.app

import android.app.Application
import com.spendly.app.di.AppContainer

class SpendlyApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
