package com.jasagambar.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.jasagambar.app.ui.AppRoot
import com.jasagambar.app.ui.AppTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Push.ensureChannel(this)
        if (savedInstanceState == null) Push.routeFrom(intent)?.let { Push.pendingRoute.value = it }
        setContent { AppTheme { AppRoot() } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        Push.routeFrom(intent)?.let { Push.pendingRoute.value = it }
    }
}
