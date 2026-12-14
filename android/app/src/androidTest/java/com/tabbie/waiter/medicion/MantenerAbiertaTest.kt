// Change tk-05-eventos-y-consulta-periodica (TK-05) · Deja la app abierta mientras la máquina mide
// WS-c2 y WS-c3 (DP-113). No prueba nada: los 2 s y el origen los comprueba el script, que cruza el
// registro de diagnóstico con el del simulador.
// Corre en el emulador, en la variante local, contra la réplica con Firebase (perfil local.env), y
// lo lanza android/scripts/medir-eventos.sh. Termina cuando la máquina crea el archivo ARCHIVO_FIN.
// Change tk-11-inicio-de-sesion (TK-11): arranca sin sesión guardada, con la regla
// SinSesionGuardada antes que la de Compose (design D1, DP-175). Nada más cambia en la prueba.
package com.tabbie.waiter.medicion

import android.os.SystemClock
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.tabbie.waiter.BuildConfig
import com.tabbie.waiter.Dispositivo
import com.tabbie.waiter.MainActivity
import com.tabbie.waiter.SinSesionGuardada
import com.tabbie.waiter.esperarHasta
import com.tabbie.waiter.iniciarSesionPorLaPantalla
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MantenerAbiertaTest {
    @get:Rule(order = 0)
    val sinSesion = SinSesionGuardada()

    @get:Rule(order = 1)
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun medicion_dejaLaAppAbiertaConLaSesionIniciadaHastaQueLaMaquinaTermine() {
        assumeTrue("Solo en la variante local", BuildConfig.FLAVOR == "local")
        Dispositivo.limpiarLogcat()

        compose.iniciarSesionPorLaPantalla(Dispositivo.emailMozo(), Dispositivo.contrasenaMozo())
        compose.esperarHasta("el registro anota la conexión de eventos abierta") {
            Dispositivo.lineasDelRegistro().any { it.contains("conexion de eventos abierta") }
        }

        val limite = SystemClock.elapsedRealtime() + MAXIMO_MS
        while (!Dispositivo.existeArchivo(ARCHIVO_FIN)) {
            assertTrue(
                "Pasaron 40 minutos y la máquina no avisó que terminó de medir",
                SystemClock.elapsedRealtime() < limite
            )
            SystemClock.sleep(UN_SEGUNDO_MS)
        }
    }

    private companion object {
        /** El archivo que crea la máquina cuando termina de medir. */
        const val ARCHIVO_FIN = "/data/local/tmp/tabbie-medicion.fin"
        const val MAXIMO_MS = 40 * 60 * 1_000L
        const val UN_SEGUNDO_MS = 1_000L
    }
}
