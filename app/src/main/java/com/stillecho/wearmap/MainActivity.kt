package com.stillecho.wearmap

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.lifecycleScope
import androidx.wear.ambient.AmbientLifecycleObserver
import com.stillecho.wearmap.app.JourneyViewModel
import com.stillecho.wearmap.ui.WearMapApp
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
    private val ambientMode = MutableStateFlow(false)
    private val journeyViewModel: JourneyViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!BuildConfig.EMULATOR_UI_MODE) {
            lifecycle.addObserver(
                AmbientLifecycleObserver(
                    activity = this,
                    callbacks = object : AmbientLifecycleObserver.AmbientLifecycleCallback {
                        override fun onEnterAmbient(ambientDetails: AmbientLifecycleObserver.AmbientDetails) {
                            ambientMode.value = true
                        }

                        override fun onExitAmbient() {
                            ambientMode.value = false
                        }
                    },
                ),
            )
        }
        setContent {
            val isAmbient by ambientMode.collectAsState()
            WearMapApp(
                isAmbientMode = isAmbient,
                journeyViewModel = journeyViewModel,
                onCloseApp = ::finish,
            )
        }
    }

    override fun onStart() {
        super.onStart()
        journeyViewModel.onAppForegroundChanged(true)
    }

    override fun onStop() {
        journeyViewModel.onAppForegroundChanged(false)
        super.onStop()
    }
}
