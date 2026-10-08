package com.example

import android.app.Application
import com.example.data.SaaSRepository

class AppContainer(application: Application) {
    val repository: SaaSRepository = SaaSRepository()
}
