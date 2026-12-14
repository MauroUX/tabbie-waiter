package com.tabbie.waiter.comun.acciones

import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.tabbie.waiter.comun.red.AccionTerminada
import com.tabbie.waiter.comun.red.Envios
import com.tabbie.waiter.comun.ui.componentes.TipoDeAviso

/** Qué acción y sobre qué: el bloqueo y el aviso en la tarjeta van por clave. */
data class ClaveDeAccion(val accion: String, val objetivo: String)

/** Ausente del mapa = disponible. */
sealed interface EstadoDeAccion {
    data object EnCurso : EstadoDeAccion

    data object Actualizando : EstadoDeAccion
}

/** Un texto de la interfaz, que la pantalla resuelve. */
sealed interface Texto {
    data class Simple(@StringRes val id: Int, val argumentos: List<Any> = emptyList()) : Texto

    data class Plural(
        @PluralsRes val id: Int,
        val cantidad: Int,
        val argumentos: List<Any> = emptyList()
    ) : Texto
}

@Composable
fun Texto.resolver(): String = when (this) {
    is Texto.Simple -> stringResource(id, *argumentos.toTypedArray())
    is Texto.Plural -> pluralStringResource(id, cantidad, *argumentos.toTypedArray())
}

sealed interface Aviso {
    data class EnTarjeta(val tipo: TipoDeAviso, val texto: Texto) : Aviso

    data class AlPie(val texto: Texto) : Aviso
}

sealed interface Revision<out P> {
    data class Actuar<P>(val datos: P) : Revision<P>

    data class NoActuar(val aviso: Aviso?) : Revision<Nothing>
}

sealed interface TrasLosEnvios {
    data object SigueEnCurso : TrasLosEnvios

    data class Actualizando(val aviso: Aviso.EnTarjeta?) : TrasLosEnvios
}

interface Accion<P, R> {
    val clave: ClaveDeAccion

    suspend fun revisar(): Revision<P>

    suspend fun enviar(envios: Envios, datos: P): R

    fun trasLosEnvios(envio: R): TrasLosEnvios

    fun desenlace(datos: P, terminada: AccionTerminada<R>): Aviso?
}

interface PuntoDeEsperaDePrueba {
    suspend fun trasLaRevision(clave: ClaveDeAccion)
}
