package com.rozetka.displaytester

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.rozetka.displaytester.ui.theme.DisplayTesterTheme
import com.yourpackage.name.SnakeImageScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DisplayTesterTheme {
                SnakeImageScreen(fileName = "images.json")
            }
        }
    }
}

