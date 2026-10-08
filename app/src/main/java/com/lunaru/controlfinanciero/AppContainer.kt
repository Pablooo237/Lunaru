package com.lunaru.controlfinanciero

import android.app.Application
import com.lunaru.controlfinanciero.data.SaaSRepository

class AppContainer(application: Application) {
    val repository: SaaSRepository = SaaSRepository()
}
