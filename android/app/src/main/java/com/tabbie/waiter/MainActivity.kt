package com.tabbie.waiter

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import com.tabbie.waiter.comun.ui.tema.Colores
import com.tabbie.waiter.comun.ui.tema.TabbieTheme
import com.tabbie.waiter.sesion.InicioDeSesionConectado
import com.tabbie.waiter.sesion.SesionEnMemoria
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/** La única actividad: muestra el inicio de sesión o el Salón según la sesión (TK-04, design D8). */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject
    lateinit var sesionEnMemoria: SesionEnMemoria

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            TabbieTheme {
                // El fondo va detrás de las barras del sistema y el contenido, adentro de ellas.
                Surface(color = Colores.fondo) {
                    Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                        val sesion = sesionEnMemoria.sesion.collectAsState()
                        if (sesion.value == null) {
                            InicioDeSesionConectado()
                        } else {
                            NavegacionConectada()
                        }
                    }
                }
            }
        }
    }
}
