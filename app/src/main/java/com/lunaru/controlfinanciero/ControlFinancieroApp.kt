package com.lunaru.controlfinanciero

import android.app.Application

class ControlFinancieroApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
