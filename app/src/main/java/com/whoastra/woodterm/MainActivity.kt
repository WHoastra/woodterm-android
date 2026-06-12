package com.whoastra.woodterm

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.whoastra.woodterm.model.SessionManager
import com.whoastra.woodterm.ui.WoodTermApp
import com.whoastra.woodterm.ui.theme.WoodTermTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SessionManager.init(applicationContext)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(0xFF16213E.toInt()),
            navigationBarStyle = SystemBarStyle.dark(0xFF1A1A2E.toInt()),
        )
        setContent {
            WoodTermTheme {
                WoodTermApp()
            }
        }
    }

    override fun onDestroy() {
        if (isFinishing) SessionManager.shutdownAll()
        super.onDestroy()
    }
}
