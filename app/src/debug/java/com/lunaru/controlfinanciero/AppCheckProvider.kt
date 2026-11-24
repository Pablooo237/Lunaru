package com.lunaru.controlfinanciero

import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory

// Debug/emulator builds: Play Integrity is unavailable, so use the debug provider.
// The token is printed in Logcat and must be registered in the Firebase console
// (App Check > Apps > Manage debug tokens).
internal fun appCheckProviderFactory(): AppCheckProviderFactory =
    DebugAppCheckProviderFactory.getInstance()
