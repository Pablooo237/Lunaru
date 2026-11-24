package com.lunaru.controlfinanciero

import android.app.Application
import android.util.Log
import com.google.firebase.appcheck.FirebaseAppCheck

class ControlFinancieroApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        // Must run before any Firebase service (Auth/Firestore) is first used.
        installAppCheck()
        container = AppContainer(this)
    }

    private fun installAppCheck() {
        val tag = "ControlFinancieroApp"
        try {
            // Resolved per build type: debug builds use the debug provider (works on
            // emulators/test devices and prints a token to Logcat to register in the
            // Firebase console); release builds attest via Play Integrity (works for
            // apps distributed outside Google Play too).
            val factory = appCheckProviderFactory()
            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(factory)
            Log.d(tag, "App Check provider installed: ${factory.javaClass.simpleName}")
        } catch (e: Exception) {
            // Never crash on startup: without a token the app simply cannot reach
            // App Check-protected backends once enforcement is enabled.
            Log.e(tag, "App Check provider installation failed", e)
        }
    }
}
