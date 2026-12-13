package com.tabbie.waiter

import android.app.Application
import com.tabbie.waiter.sesion.RepositorioDeSesion
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** La aplicación de Hilt (TK-04); desde TK-05 también arranca la sincronización con la sesión. */
@HiltAndroidApp
class TabbieWaiterApp : Application() {
    @Inject
    lateinit var sincronizacion: Sincronizacion

    @Inject
    lateinit var repositorioDeSesion: RepositorioDeSesion

    override fun onCreate() {
        super.onCreate()
        val alcance = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        // Lee la sesión guardada: hasta que termina, la pantalla es solo el fondo (design D3).
        alcance.launch { repositorioDeSesion.recuperar() }
        // Sin sesión no hace nada: espera a que la haya.
        alcance.launch { sincronizacion.correr() }
    }
}
