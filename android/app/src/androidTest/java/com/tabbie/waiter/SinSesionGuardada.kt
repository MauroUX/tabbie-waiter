// Change tk-11-inicio-de-sesion (TK-11) · Las pruebas del dispositivo que inician sesión por la
// pantalla arrancan sin sesión guardada (design D1, DP-175). Antes del test, y antes de que la
// regla de Compose abra la actividad (va con un order menor), descarta la sesión con
// RepositorioDeSesion.descartar(), por el punto de entrada de Hilt de app/src/debug/
// (AccesoALaSesionDePrueba): el mismo camino que el rechazo y el vencimiento, con el DataStore ya
// abierto, en lugar de borrar el archivo por debajo.
package com.tabbie.waiter

import androidx.test.platform.app.InstrumentationRegistry
import com.tabbie.waiter.sesion.AccesoALaSesionDePrueba
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.runBlocking
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement

class SinSesionGuardada : TestRule {
    override fun apply(base: Statement, description: Description): Statement =
        object : Statement() {
            override fun evaluate() {
                val aplicacion =
                    InstrumentationRegistry.getInstrumentation().targetContext.applicationContext
                runBlocking {
                    EntryPointAccessors
                        .fromApplication(aplicacion, AccesoALaSesionDePrueba::class.java)
                        .repositorioDeSesion()
                        .descartar()
                }
                base.evaluate()
            }
        }
}
