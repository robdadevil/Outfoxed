package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.game.multiplayer.PlayGamesNameProvider
import com.example.game.ui.OutfoxedApp
import com.example.ui.theme.OutfoxedTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        PlayGamesNameProvider.initializeIfConfigured(this)
        enableEdgeToEdge()
        setContent {
            OutfoxedTheme {
                OutfoxedApp()
            }
        }
    }
}
