package com.thirtydayreset.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import com.thirtydayreset.app.navigation.OnboardingFlow
import com.thirtydayreset.app.navigation.ResetNavHost
import com.thirtydayreset.app.navigation.Routes
import com.thirtydayreset.core.designsystem.ResetTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge() // Edge-to-edge is mandatory when targeting API 36.
        setContent {
            ResetTheme {
                // A plan exists from the moment the letter is sealed; before that, onboarding starts over.
                val start by produceState<String?>(null) {
                    value =
                        if ((application as ResetApp)
                                .graph.data.reset
                                .getPlan() != null
                        ) {
                            Routes.HOME
                        } else {
                            OnboardingFlow.start
                        }
                }
                start?.let { ResetNavHost(startDestination = it) }
            }
        }
    }
}
