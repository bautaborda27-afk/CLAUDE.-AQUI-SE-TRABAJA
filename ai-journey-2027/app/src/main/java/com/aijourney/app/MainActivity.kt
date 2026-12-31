package com.aijourney.app

import android.graphics.Color.TRANSPARENT
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.aijourney.app.ui.JourneyApp
import com.aijourney.app.ui.JourneyViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val viewModel: JourneyViewModel by viewModels {
        viewModelFactory { initializer { JourneyViewModel(application) } }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        setContent { JourneyApp(viewModel) }
    }

    override fun onResume() {
        super.onResume()
        // Con el alcance de la app: termina aunque se cierre la pantalla y no ocupa el hilo principal.
        journey.scope.launch { journey.refreshDay() }
    }
}
