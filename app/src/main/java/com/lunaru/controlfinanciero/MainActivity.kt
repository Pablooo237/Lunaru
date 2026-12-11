package com.lunaru.controlfinanciero

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import com.lunaru.controlfinanciero.ui.components.ForceUpdateDialog
import com.lunaru.controlfinanciero.ui.screens.MainContainer
import com.lunaru.controlfinanciero.ui.theme.MyApplicationTheme
import com.lunaru.controlfinanciero.update.UpdateViewModel
import com.lunaru.controlfinanciero.viewmodel.SaaSViewModel

class MainActivity : ComponentActivity() {

    private val updateViewModel: UpdateViewModel by lazy {
        ViewModelProvider(this)[UpdateViewModel::class.java]
    }

    // Launched when we send the user to grant "install unknown apps".
    private val installPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        updateViewModel.onPermissionResult()
    }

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
            val accentKey by viewModel.accentKey.collectAsState()
            val updateState by updateViewModel.state.collectAsState()

            LaunchedEffect(Unit) { updateViewModel.checkForUpdate() }

            MyApplicationTheme(themeMode = themeMode, accentKey = accentKey) {
                MainContainer(viewModel = viewModel)

                if (updateState.shouldBlock) {
                    ForceUpdateDialog(
                        state = updateState,
                        onUpdateClick = { updateViewModel.startUpdate() },
                        onPermissionClick = {
                            installPermissionLauncher.launch(
                                Intent(
                                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                    Uri.parse("package:$packageName"),
                                ),
                            )
                        },
                        onRetryClick = { updateViewModel.retry() },
                    )
                }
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
