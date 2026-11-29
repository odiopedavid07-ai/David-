package com.example

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.example.ui.MainViewModel
import com.example.ui.components.OdiopeSplashScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.OdiopeTheme

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        val launchedFromNotification = intent?.getBooleanExtra("open_downloads", false) == true
        if (launchedFromNotification) {
            viewModel.setShowDownloadManagerSheet(true)
        }
        setContent {
            OdiopeTheme {
                var showSplash by rememberSaveable { mutableStateOf(!launchedFromNotification) }
                Crossfade(
                    targetState = showSplash,
                    animationSpec = tween(350),
                    label = "splash_transition"
                ) { isSplash ->
                    if (isSplash) {
                        OdiopeSplashScreen(onFinished = { showSplash = false })
                    } else {
                        HomeScreen(viewModel = viewModel)
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra("open_downloads", false)) {
            viewModel.setShowDownloadManagerSheet(true)
        }
    }
}
