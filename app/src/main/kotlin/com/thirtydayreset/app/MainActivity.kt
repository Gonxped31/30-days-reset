package com.thirtydayreset.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.thirtydayreset.app.navigation.OnboardingFlow
import com.thirtydayreset.app.navigation.ResetNavHost
import com.thirtydayreset.core.designsystem.ResetTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge() // Edge-to-edge is mandatory when targeting API 36.
        setContent {
            ResetTheme {
                // TODO(M1): start at HOME once onboarding is complete (read from the reset repository).
                ResetNavHost(startDestination = OnboardingFlow.start)
            }
        }
    }
}
