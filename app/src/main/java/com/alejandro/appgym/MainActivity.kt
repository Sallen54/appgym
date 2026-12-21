package com.alejandro.appgym

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.alejandro.appgym.ui.AppRoot
import com.alejandro.appgym.ui.theme.AppGymTheme
import com.alejandro.appgym.ui.theme.Ink

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            AppGymTheme {
                Surface(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Ink),
                    color = Ink
                ) {
                    AppRoot()
                }
            }
        }
    }

    // Con la app a la vista, el fin del descanso lo avisa la barra; si no (pantalla
    // apagada, otra app delante), la alarma de AvisoDescanso.
    override fun onStart() {
        super.onStart()
        AvisoDescanso.enPantalla = true
    }

    override fun onStop() {
        AvisoDescanso.enPantalla = false
        super.onStop()
    }
}
