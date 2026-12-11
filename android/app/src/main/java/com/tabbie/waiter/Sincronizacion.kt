package com.tabbie.waiter

import com.tabbie.waiter.cobros.RepositorioDeCobros
import com.tabbie.waiter.comun.eventos.Eventos
import com.tabbie.waiter.salon.RepositorioDeSalon
import com.tabbie.waiter.sesion.SesionActiva
import com.tabbie.waiter.sesion.SesionEnMemoria
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Con sesión, arranca las consultas y la conexión de eventos, y le pasa cada evento a los dos
 * repositorios (DP-109). Al cambiar o irse la sesión, corta todo y después vacía. Si la conexión de
 * eventos termina, las consultas siguen (DP-111).
 */
class Sincronizacion(
    private val sesiones: StateFlow<SesionActiva?>,
    private val eventos: Eventos,
    private val salon: RepositorioDeSalon,
    private val cobros: RepositorioDeCobros
) {
    /** No vuelve: se cancela. */
    suspend fun correr() {
        // collectLatest corta el bloque anterior antes de empezar el siguiente.
        sesiones.collectLatest { sesion ->
            salon.vaciar()
            cobros.vaciar()
            if (sesion == null) return@collectLatest
            coroutineScope {
                launch { salon.mantenerAlDia() }
                launch { cobros.mantenerAlDia(salon.estado) }
                launch {
                    eventos.escuchar(sesion).collect {
                        salon.alLlegar(it)
                        cobros.alLlegar(it)
                    }
                }
            }
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
object ModuloSincronizacion {
    @Provides
    @Singleton
    fun sincronizacion(
        sesionEnMemoria: SesionEnMemoria,
        eventos: Eventos,
        salon: RepositorioDeSalon,
        cobros: RepositorioDeCobros
    ): Sincronizacion = Sincronizacion(sesionEnMemoria.sesion, eventos, salon, cobros)
}
