package com.tabbie.waiter.salon

import com.tabbie.waiter.R
import com.tabbie.waiter.comun.acciones.Accion
import com.tabbie.waiter.comun.acciones.Aviso
import com.tabbie.waiter.comun.acciones.ClaveDeAccion
import com.tabbie.waiter.comun.acciones.Revision
import com.tabbie.waiter.comun.acciones.Texto
import com.tabbie.waiter.comun.acciones.TrasLosEnvios
import com.tabbie.waiter.comun.diagnostico.Origen
import com.tabbie.waiter.comun.diagnostico.RegistroDiagnostico
import com.tabbie.waiter.comun.red.AccionTerminada
import com.tabbie.waiter.comun.red.ApiTabbie
import com.tabbie.waiter.comun.red.Envios
import com.tabbie.waiter.comun.red.ResultadoDeAccion
import com.tabbie.waiter.comun.ui.componentes.TipoDeAviso
import javax.inject.Inject

data class EnvioDePedido(val pedidoId: Int, val resultado: ResultadoDeAccion<Unit>)

/**
 * "Mandar a cocina" (HU-04; design D4 y D5): para la mesa que el mozo veía al tocar, revisa con una
 * T05 qué sigue confirmado, manda esos pedidos con una T08 cada uno, en serie, y dice el resultado
 * con lo que encontró la actualización. Las reglas de la acción (bloqueo, actualización, avisos y
 * sus tiempos) son de `ReglasDeAcciones`.
 */
class MandarACocina @Inject constructor(
    private val api: ApiTabbie,
    private val salon: RepositorioDeSalon,
    private val registro: RegistroDiagnostico
) {
    fun para(mesa: MesaActiva): Accion<List<Int>, List<EnvioDePedido>> = Mandar(mesa)

    private inner class Mandar(private val mesa: MesaActiva) :
        Accion<List<Int>, List<EnvioDePedido>> {
        override val clave = ClaveDeAccion(ACCION, "${mesa.numero}")

        /** Lo que el mozo veía: los pedidos confirmados de la tarjeta, por id. */
        private val vistos: List<Int> = mesa.pedidos
            .filter { it.estado == EstadoDePedido.CONFIRMADO }
            .map { it.id }
            .sorted()

        override suspend fun revisar(): Revision<List<Int>> =
            when (val respuesta = salon.consultarMesas(Origen.ACCION)) {
                ResultadoMesas.SinSesion -> sinActuar("sin-sesion", null)

                ResultadoMesas.SinConexion, ResultadoMesas.Fallida ->
                    sinActuar("revision-fallida", fallido)

                is ResultadoMesas.Mesas -> {
                    val actual = respuesta.mesas.firstOrNull { it.coincideCon(mesa) }
                    val aMandar = actual?.pedidos.orEmpty()
                        .filter { it.estado == EstadoDePedido.CONFIRMADO && it.id in vistos }
                        .map { it.id }
                        // Un pedido que T05 trae repetido sale en un solo PUT (C5, RNF-6).
                        .distinct()
                        .sorted()
                    if (aMandar.isEmpty()) {
                        sinActuar(
                            "nada-para-mandar",
                            Aviso.AlPie(
                                Texto.Simple(R.string.cocina_nada_para_mandar, listOf(mesa.numero))
                            )
                        )
                    } else {
                        registro.anotar(
                            "revision previa",
                            ORIGEN,
                            "accion" to ACCION,
                            "mesa" to mesa.numero,
                            "vistos" to vistos.paraElRegistro(),
                            "a-mandar" to aMandar.paraElRegistro()
                        )
                        Revision.Actuar(aMandar)
                    }
                }
            }

        private fun sinActuar(motivo: String, aviso: Aviso?): Revision.NoActuar {
            registro.anotar(
                "accion sin actuar",
                ORIGEN,
                "accion" to ACCION,
                "mesa" to mesa.numero,
                "motivo" to motivo
            )
            return Revision.NoActuar(aviso)
        }

        override suspend fun enviar(envios: Envios, datos: List<Int>): List<EnvioDePedido> =
            datos.map { id ->
                registro.anotar("envio a cocina", ORIGEN, "mesa" to mesa.numero, "pedido" to id)
                val resultado = envios.enviar { api.mandarACocina(id) }
                anotarResultado(id, resultado)
                EnvioDePedido(id, resultado)
            }

        private fun anotarResultado(id: Int, resultado: ResultadoDeAccion<Unit>) {
            val detalle: Array<Pair<String, Any>> = when (resultado) {
                is ResultadoDeAccion.Hecha -> arrayOf("resultado" to "hecha")

                is ResultadoDeAccion.Rechazada ->
                    arrayOf("resultado" to "rechazada", "codigo" to resultado.codigo)

                ResultadoDeAccion.SinRespuesta -> arrayOf("resultado" to "sin-respuesta")

                is ResultadoDeAccion.Fallida ->
                    arrayOf("resultado" to "fallida", "motivo" to resultado.motivo)
            }
            registro.anotar(
                "resultado del envio a cocina",
                ORIGEN,
                "mesa" to mesa.numero,
                "pedido" to id,
                *detalle
            )
        }

        override fun trasLosEnvios(envio: List<EnvioDePedido>): TrasLosEnvios = when {
            envio.all { it.resultado is ResultadoDeAccion.Hecha } -> TrasLosEnvios.SigueEnCurso

            envio.none { it.resultado is ResultadoDeAccion.Hecha } ->
                TrasLosEnvios.Actualizando(fallido)

            else -> TrasLosEnvios.Actualizando(null)
        }

        override fun desenlace(
            datos: List<Int>,
            terminada: AccionTerminada<List<EnvioDePedido>>
        ): Aviso? {
            val deLaActualizacion = (terminada.actualizacion.mesas as? ResultadoMesas.Mesas)
            val actual = deLaActualizacion?.mesas?.firstOrNull { it.coincideCon(mesa) }
            val salieronHechos = terminada.envio
                .filter { it.resultado is ResultadoDeAccion.Hecha }
                .map { it.pedidoId }
            val noSalieronHechos = datos.filter { it !in salieronHechos }
            // Sin la mesa en la actualización (falló o no la trajo), se cuenta lo que no salió hecho.
            val fallidos = if (actual != null) {
                datos.filter { id ->
                    actual.pedidos.firstOrNull { it.id == id }?.estado != EstadoDePedido.EN_COCINA
                }
            } else {
                noSalieronHechos
            }
            val sigue = deLaActualizacion == null ||
                actual?.pedidos.orEmpty().any { it.estado == EstadoDePedido.CONFIRMADO }
            if (!sigue) return alPie(fallidos)

            val nuevos = actual?.pedidos.orEmpty()
                .filter { it.estado == EstadoDePedido.CONFIRMADO && it.id !in vistos }
            return when {
                fallidos.size == datos.size -> fallido

                fallidos.isNotEmpty() -> Aviso.EnTarjeta(
                    TipoDeAviso.Error,
                    Texto.Plural(R.plurals.cocina_a_medias, fallidos.size, listOf(fallidos.size))
                )

                nuevos.isNotEmpty() -> Aviso.EnTarjeta(
                    TipoDeAviso.Informacion,
                    Texto.Simple(R.string.cocina_llego_pedido)
                )

                else -> null
            }
        }

        /** La mesa salió de "Pendientes": el aviso al pie, con la mesa (DS-29). */
        private fun alPie(fallidos: List<Int>): Aviso.AlPie = if (fallidos.isEmpty()) {
            Aviso.AlPie(Texto.Simple(R.string.cocina_terminado, listOf(mesa.numero)))
        } else {
            Aviso.AlPie(
                Texto.Plural(
                    R.plurals.cocina_a_medias_al_pie,
                    fallidos.size,
                    listOf(fallidos.size, mesa.numero)
                )
            )
        }
    }

    private fun MesaActiva.coincideCon(otra: MesaActiva) =
        numero == otra.numero && sesionDeMesaId == otra.sesionDeMesaId

    private fun List<Int>.paraElRegistro() =
        joinToString(separator = ",", prefix = "[", postfix = "]")

    private val fallido =
        Aviso.EnTarjeta(TipoDeAviso.Error, Texto.Simple(R.string.cocina_fallido))

    companion object {
        const val ACCION = "mandar-a-cocina"
        private val ORIGEN = Origen.ACCION.texto
    }
}
