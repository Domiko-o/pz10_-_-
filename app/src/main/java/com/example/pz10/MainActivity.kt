package com.example.pz10

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import com.example.pz10.ui.GalleryScreen
import com.example.pz10.ui.theme.PZ10Theme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            PZ10Theme {
                Surface(color = MaterialTheme.colorScheme.background) {
                    GalleryScreen()
                }
            }
        }
    }
}
