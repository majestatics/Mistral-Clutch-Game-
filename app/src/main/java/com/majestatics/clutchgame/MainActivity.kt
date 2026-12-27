package com.majestatics.clutchgame

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.majestatics.clutchgame.ui.ClutchGameApp

class MainActivity : ComponentActivity() {

    private lateinit var controller: GameController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        controller = GameController()
        setContent { ClutchGameApp(controller) }
    }

    override fun onStart() {
        super.onStart()
        if (::controller.isInitialized) controller.audio.start()
    }

    override fun onStop() {
        // Screen locked / app backgrounded: stop engine audio immediately.
        if (::controller.isInitialized) controller.audio.stop()
        super.onStop()
    }

    override fun onDestroy() {
        if (::controller.isInitialized) controller.dispose()
        super.onDestroy()
    }
}
