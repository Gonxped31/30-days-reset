package com.thirtydayreset.app.feature.block

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.Text
import com.thirtydayreset.core.designsystem.ResetTheme

/**
 * Shown when a blocked app comes to the foreground. Shows a line from the user's day-1 letter,
 * offers "Tap your sticker" (NFC reader mode / QR fallback) and the emergency-unlock path.
 * Back/home must always work: never trap the user here.
 */
class BlockActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ResetTheme {
                // TODO(M1): BlockScreen per docs/design/. Copy must be encouraging, never shaming.
                Text("Take a breath. You chose this for a reason.")
            }
        }
    }

    companion object {
        const val EXTRA_BLOCKED_PACKAGE = "blocked_package"
    }
}
