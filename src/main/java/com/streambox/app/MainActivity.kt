package com.streambox.app

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.viewmodel.compose.viewModel
import com.streambox.app.ui.Bg
import com.streambox.app.ui.DetailScreen
import com.streambox.app.ui.HomeScreen
import com.streambox.app.ui.PlayerScreen
import com.streambox.app.ui.SetupScreen
import com.streambox.app.ui.StreamBoxTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        setContent {
            StreamBoxTheme {
                Surface(Modifier.fillMaxSize(), color = Bg, contentColor = Color.White) {
                    val vm: MainViewModel = viewModel()
                    App(vm)
                }
            }
        }
    }
}

@Composable
private fun App(vm: MainViewModel) {
    BackHandler(enabled = vm.screen != Screen.Home || vm.searchOpen) { vm.back() }
    when (vm.screen) {
        Screen.Setup -> SetupScreen(vm)
        Screen.Home -> HomeScreen(vm)
        Screen.Detail -> DetailScreen(vm)
        Screen.Player -> {
            val req = vm.play
            if (req != null) PlayerScreen(req) { vm.back() }
        }
    }
}
