package com.pureacoustic.app

import android.Manifest
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pureacoustic.app.data.AcousticEngine
import com.pureacoustic.app.ui.MainScreen
import com.pureacoustic.app.ui.PureAcousticTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.BLACK),
            navigationBarStyle = SystemBarStyle.dark(Color.BLACK)
        )

        setContent {
            PureAcousticTheme {
                val engine = remember { AcousticEngine(this@MainActivity) }
                val state by engine.state.collectAsState()
                val lifecycleOwner = LocalLifecycleOwner.current

                val permissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { granted ->
                    if (granted) engine.start()
                }

                LaunchedEffect(Unit) {
                    if (!engine.hasPermission()) {
                        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }

                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_RESUME -> engine.start()
                            Lifecycle.Event.ON_PAUSE -> engine.stop()
                            else -> Unit
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                        engine.stop()
                    }
                }

                MainScreen(
                    state = state,
                    onRequestPermission = {
                        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    onToggleFreeze = engine::toggleFreeze,
                    onResetPeak = engine::resetPeakHold,
                    onSelectMic = engine::selectMicrophone,
                    onRefreshMics = engine::refreshAvailableMics,
                    onSelectPreset = engine::applyBandPreset
                )
            }
        }
    }
}
