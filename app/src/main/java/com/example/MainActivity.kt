package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import com.example.ui.GrandCityScreen
import com.example.ui.GrandCityViewModel
import com.example.ui.theme.GrandCityTheme

class MainActivity : ComponentActivity() {
  private val viewModel: GrandCityViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
    )
    setContent {
      GrandCityTheme(darkTheme = true) {
        GrandCityScreen(viewModel = viewModel, modifier = Modifier.fillMaxSize())
      }
    }
  }
}
