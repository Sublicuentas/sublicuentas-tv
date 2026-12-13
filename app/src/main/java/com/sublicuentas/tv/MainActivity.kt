package com.sublicuentas.tv

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.sublicuentas.tv.data.AppState
import com.sublicuentas.tv.ui.Images
import com.sublicuentas.tv.ui.SubliApp
import com.sublicuentas.tv.ui.SubliTheme

class MainActivity : ComponentActivity() {
    private var state: AppState? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        Images.init(this)
        val s = AppState(this)
        state = s
        setContent {
            SubliTheme { SubliApp(s) }
        }
    }

    override fun onDestroy() {
        state?.dispose()
        super.onDestroy()
    }
}
