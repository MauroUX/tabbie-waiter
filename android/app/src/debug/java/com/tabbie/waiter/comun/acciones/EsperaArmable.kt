// Change tk-12-mandar-a-cocina (TK-12) · El punto de espera de la variante de depuración (design
// D8, DP-172). Lo arma una prueba del dispositivo (MandarACocinaDispositivoTest) por el @EntryPoint
// AccesoAlPuntoDeEspera: la primera acción que pasa después de armarlo queda frenada entre su
// revisión previa y su primer envío, hasta que la prueba la suelta o hasta 30 s, y después se
// desarma sola. Sin armar, no hace nada. Anota "punto de espera" en el registro de diagnóstico, con
// la acción y su objetivo.
// La prueba lo llama desde el hilo de la instrumentación y la acción, desde el hilo principal: todo
// el estado va en referencias atómicas.
// Está en app/src/debug/, así no llega al APK de las compilaciones que no son de depuración: main
// declara @BindsOptionalOf PuntoDeEsperaDePrueba, y este módulo lo liga.
package com.tabbie.waiter.comun.acciones

import com.tabbie.waiter.comun.diagnostico.RegistroDiagnostico
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull

@Singleton
class EsperaArmable @Inject constructor(private val registro: RegistroDiagnostico) :
    PuntoDeEsperaDePrueba {
    /** La espera que toma la próxima acción; null, desarmada. */
    private val armada = AtomicReference<CompletableDeferred<Unit>?>(null)

    /** La espera en la que está frenada una acción, para poder soltarla. */
    private val frenada = AtomicReference<CompletableDeferred<Unit>?>(null)

    private val llegada = AtomicBoolean(false)

    /** La próxima acción que pase por el punto se queda esperando. */
    fun armar() {
        llegada.set(false)
        armada.set(CompletableDeferred())
    }

    /** Si una acción llegó al punto desde el último [armar]. */
    fun llego(): Boolean = llegada.get()

    /** Suelta la acción frenada, y desarma el punto si ninguna llegó todavía. */
    fun soltar() {
        armada.getAndSet(null)?.complete(Unit)
        frenada.get()?.complete(Unit)
    }

    override suspend fun trasLaRevision(clave: ClaveDeAccion) {
        // Solo la primera que pasa: la toma y lo desarma en el mismo paso.
        val espera = armada.getAndSet(null) ?: return
        frenada.set(espera)
        registro.anotar(
            "punto de espera",
            "accion",
            "accion" to clave.accion,
            "objetivo" to clave.objetivo
        )
        llegada.set(true)
        try {
            withTimeoutOrNull(TOPE) { espera.await() }
        } finally {
            frenada.compareAndSet(espera, null)
        }
    }

    companion object {
        /** Lo más que se frena una acción: una prueba rota no la deja colgada. */
        val TOPE = 30.seconds
    }
}

/** Liga el punto de espera de la variante de depuración al opcional que declara main. */
@Module
@InstallIn(SingletonComponent::class)
abstract class ModuloDeLaEsperaArmable {
    @Binds
    abstract fun puntoDeEspera(espera: EsperaArmable): PuntoDeEsperaDePrueba
}
