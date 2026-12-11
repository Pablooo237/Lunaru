package com.lunaru.controlfinanciero

import android.app.Application
import com.lunaru.controlfinanciero.data.SaaSRepository
import com.lunaru.controlfinanciero.data.StartupCache

class AppContainer(application: Application) {
    val startupCache: StartupCache = StartupCache(application)
    val repository: SaaSRepository = SaaSRepository(startupCache)
}
