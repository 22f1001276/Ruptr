package com.ruptr.app

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.ruptr.app.ui.navigation.RuptrApp
import com.ruptr.app.ui.theme.RuptrTheme

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Dashboard settings can reveal recovery notes and trusted-contact information. Keep app
        // content out of task snapshots and screen capture by default.
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        setContent {
            RuptrTheme {
                RuptrApp(viewModel)
            }
        }
    }
}
