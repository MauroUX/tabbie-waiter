package com.tabbie.waiter

import android.app.Application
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

    override fun onCreate() {
        super.onCreate()
        // Sin sesión no hace nada: espera a que la haya.
        CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).launch {
            sincronizacion.correr()
        }
    }
}
