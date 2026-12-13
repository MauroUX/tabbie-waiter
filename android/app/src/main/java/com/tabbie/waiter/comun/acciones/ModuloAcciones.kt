package com.tabbie.waiter.comun.acciones

import com.tabbie.waiter.comun.diagnostico.RegistroDiagnostico
import com.tabbie.waiter.comun.red.ClienteDeAcciones
import com.tabbie.waiter.sesion.SesionEnMemoria
import dagger.BindsOptionalOf
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.util.Optional
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** El alcance de la app, donde corren las acciones (D2). */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class AlcanceDeLaApp

/** Las reglas de las acciones, únicas en la app, y el punto de espera opcional (D8). */
@Module
@InstallIn(SingletonComponent::class)
abstract class ModuloAcciones {
    /** Sin implementación fuera de la variante de depuración: llega vacío. */
    @BindsOptionalOf
    abstract fun puntoDeEspera(): PuntoDeEsperaDePrueba

    companion object {
        @Provides
        @Singleton
        @AlcanceDeLaApp
        fun alcance(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

        @Provides
        @Singleton
        fun reglas(
            cliente: ClienteDeAcciones,
            @AlcanceDeLaApp alcance: CoroutineScope,
            sesionEnMemoria: SesionEnMemoria,
            registro: RegistroDiagnostico,
            puntoDeEspera: Optional<PuntoDeEsperaDePrueba>
        ): ReglasDeAcciones = ReglasDeAcciones(
            cliente,
            alcance,
            sesionEnMemoria.sesion,
            registro,
            puntoDeEspera.orElse(null)
        )
    }
}
