package com.thirtydayreset.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.thirtydayreset.app.navigation.OnboardingFlow
import com.thirtydayreset.app.navigation.ResetNavHost
import com.thirtydayreset.app.navigation.Routes
import com.thirtydayreset.core.designsystem.ResetTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge() // Edge-to-edge is mandatory when targeting API 36.
        val graph = (application as ResetApp).graph
        setContent {
            val themeMode by graph.themeSettings.mode.collectAsStateWithLifecycle()
            ResetTheme(themeMode) {
                // A plan exists from the moment the letter is sealed; before that, onboarding starts over.
                val start by produceState<String?>(null) {
                    value =
                        withContext(Dispatchers.IO) {
                            if (graph.data.reset.getPlan() != null) Routes.HOME else OnboardingFlow.start
                        }
                }
                start?.let { ResetNavHost(startDestination = it) }
            }
        }
    }
}
