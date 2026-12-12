// Change tk-09-ordenes (TK-09) · Punto de entrada de Hilt para las pruebas en el dispositivo (design
// D4, DP-143): OrdenesDispositivoTest lee el total de cada mesa en el estado del repositorio único del
// Salón, porque la pantalla lo muestra recién con TK-10. Está en app/src/debug/, así no llega al APK
// de las compilaciones que no son de depuración.
package com.tabbie.waiter.salon

import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface AccesoAlSalonDePrueba {
    fun repositorioDeSalon(): RepositorioDeSalon
}
