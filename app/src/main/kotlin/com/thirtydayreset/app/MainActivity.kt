package com.thirtydayreset.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.Text
import com.thirtydayreset.core.designsystem.ResetTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge() // Edge-to-edge is mandatory when targeting API 36.
        setContent {
            ResetTheme {
                // TODO(M1): ResetNavHost (navigation/). Screens: docs/design/ + docs/product-spec.md.
                Text("30-Day Reset")
            }
        }
    }
}
