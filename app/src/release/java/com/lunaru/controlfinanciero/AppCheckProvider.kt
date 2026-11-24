package com.lunaru.controlfinanciero

import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory

// Release builds: attest with Play Integrity (also valid for apps distributed
// outside Google Play; the SDK sends the Firebase project number automatically).
internal fun appCheckProviderFactory(): AppCheckProviderFactory =
    PlayIntegrityAppCheckProviderFactory.getInstance()
