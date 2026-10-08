package com.lunaru.controlfinanciero

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import com.lunaru.controlfinanciero.ui.screens.MainContainer
import com.lunaru.controlfinanciero.ui.theme.MyApplicationTheme
import com.lunaru.controlfinanciero.viewmodel.SaaSViewModel

class MainActivity : ComponentActivity() {
    
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { isGranted: Boolean ->
        if (isGranted) {
            android.util.Log.d("MainActivity", "Notification permission granted")
        } else {
            android.util.Log.d("MainActivity", "Notification permission denied")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Request Notification Permission for Android 13+
        askNotificationPermission()

        // Instantiate the core ViewModel coordinating the multi-tenant SaaS application
        val viewModel = ViewModelProvider(this)[SaaSViewModel::class.java]
        
        enableEdgeToEdge()
        setContent {
            val themeMode by viewModel.themeMode.collectAsState()
            
            MyApplicationTheme(themeMode = themeMode) {
                MainContainer(viewModel = viewModel)
            }
        }

        handleIntent(intent, viewModel)
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        // Handle notification click when app is already running
        val viewModel = ViewModelProvider(this)[SaaSViewModel::class.java]
        handleIntent(intent, viewModel)
    }

    private fun handleIntent(intent: android.content.Intent?, viewModel: SaaSViewModel) {
        val navigateTo = intent?.getStringExtra("navigate_to")
        if (navigateTo == "citas") {
            viewModel.setNavigateToTab(1) // Index 1 is Citas
        }
    }

    private fun askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
