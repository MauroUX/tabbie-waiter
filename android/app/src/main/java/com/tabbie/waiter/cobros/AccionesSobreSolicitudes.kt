package com.tabbie.waiter.cobros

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
import java.math.BigDecimal
import javax.inject.Inject

/** Confirmar y eliminar una solicitud comparten el bloqueo (D1 de TK-15). */
const val BLOQUEO_DE_SOLICITUD = "solicitud-de-cobro"

fun claveDeSolicitud(requestId: String): ClaveDeAccion =
    ClaveDeAccion(BLOQUEO_DE_SOLICITUD, requestId)

private val ORIGEN = Origen.ACCION.texto

/** Cómo se nombra al comensal en un aviso: su nombre, "Comensal sin nombre" o sin identificar. */
private fun SolicitudDeCobro.comensalParaElAviso(): Any = when (val quien = comensal()) {
    Comensal.SinIdentificar -> Texto.Simple(R.string.solicitud_sin_identificar)

    is Comensal.Identificado ->
        quien.nombre?.takeIf { it.isNotBlank() } ?: Texto.Simple(R.string.solicitud_sin_nombre)
}

private fun SolicitudDeCobro.yaNoEstaRevisa() = Aviso.AlPie(
    Texto.Simple(
        R.string.pagos_aviso_ya_no_esta_revisa,
        listOf(comensalParaElAviso(), mesa)
    )
)

private fun ResultadoDeSolicitudes.sinLa(solicitud: SolicitudDeCobro): Boolean =
    this is ResultadoDeSolicitudes.Solicitudes && solicitudes.none { it.id == solicitud.id }

private fun ResultadoDeSolicitudes.conLa(solicitud: SolicitudDeCobro): Boolean =
    this is ResultadoDeSolicitudes.Solicitudes && solicitudes.any { it.id == solicitud.id }

private fun ResultadoDeAccion<Unit>.salioHecha() = this is ResultadoDeAccion.Hecha

private fun trasElEnvio(envio: ResultadoDeAccion<Unit>): TrasLosEnvios =
    if (envio.salioHecha()) TrasLosEnvios.SigueEnCurso else TrasLosEnvios.Actualizando(null)

private fun enLaSolicitud(tipo: TipoDeAviso, texto: Int) =
    Aviso.EnTarjeta(tipo, Texto.Simple(texto))

/** "Confirmar pago" (HU-07.c2, D2, D4, D6 de TK-15). */
class ConfirmarPago @Inject constructor(
    private val api: ApiTabbie,
    private val cobros: RepositorioDeCobros,
    private val registro: RegistroDiagnostico
) {
    fun para(solicitud: SolicitudDeCobro): Accion<SolicitudDeCobro, ResultadoDeAccion<Unit>> =
        Confirmar(solicitud)

    private inner class Confirmar(private val solicitud: SolicitudDeCobro) :
        Accion<SolicitudDeCobro, ResultadoDeAccion<Unit>> {
        override val clave = claveDeSolicitud(solicitud.id)
        override val nombre = ACCION

        override suspend fun revisar(): Revision<SolicitudDeCobro> {
            // Sin comensal no sale ninguna petición, ni la T06 (HU-07.h5, C11).
            if (solicitud.comensal() == Comensal.SinIdentificar) {
                return sinActuar("sin-comensal", null)
            }
            return when (val revision = cobros.revisarSolicitudes()) {
                ResultadoDeSolicitudes.SinSesion -> sinActuar("sin-sesion", null)

                ResultadoDeSolicitudes.SinConexion, ResultadoDeSolicitudes.Fallida -> sinActuar(
                    "revision-fallida",
                    enLaSolicitud(TipoDeAviso.Error, R.string.pagos_aviso_revision_fallida)
                )

                is ResultadoDeSolicitudes.Solicitudes -> {
                    val actual = revision.solicitudes.firstOrNull { it.id == solicitud.id }
                    when {
                        actual == null -> sinActuar(
                            "ya-no-esta",
                            Aviso.AlPie(
                                Texto.Simple(
                                    R.string.pagos_aviso_ya_no_esta_sin_confirmar,
                                    listOf(solicitud.comensalParaElAviso(), solicitud.mesa)
                                )
                            )
                        )

                        !actual.esLaMismaQue(solicitud) -> sinActuar(
                            "cambio",
                            enLaSolicitud(TipoDeAviso.Error, R.string.pagos_aviso_cambio)
                        )

                        else -> Revision.Actuar(solicitud)
                    }
                }
            }
        }

        /** Lo que el diálogo mostró, contra lo que trajo la T06 de la revisión (D2). */
        private fun SolicitudDeCobro.esLaMismaQue(mostrada: SolicitudDeCobro) =
            userId == mostrada.userId &&
                sesionDeMesaId == mostrada.sesionDeMesaId &&
                metodo == mostrada.metodo &&
                monto.compareTo(mostrada.monto) == 0 &&
                mismoMontoSinPropina(montoSinPropina, mostrada.montoSinPropina)

        private fun mismoMontoSinPropina(a: BigDecimal?, b: BigDecimal?): Boolean =
            if (a == null || b == null) a == b else a.compareTo(b) == 0

        private fun sinActuar(motivo: String, aviso: Aviso?): Revision.NoActuar {
            registro.anotar(
                "accion sin actuar",
                ORIGEN,
                "accion" to ACCION,
                "solicitud" to solicitud.id,
                "mesa" to solicitud.mesa,
                "motivo" to motivo
            )
            return Revision.NoActuar(aviso)
        }

        override suspend fun enviar(
            envios: Envios,
            datos: SolicitudDeCobro
        ): ResultadoDeAccion<Unit> {
            val userId = datos.userId?.toLongOrNull()
                ?: return ResultadoDeAccion.Fallida("sin-comensal")
            val cuerpo = CuerpoDeConfirmacion(
                paymentRequestId = datos.id,
                userId = userId,
                amount = datos.monto,
                noTipAmount = datos.montoSinPropina,
                method = datos.metodo,
                prepaid = false
            )
            return envios.enviar { api.confirmarPago(datos.sesionDeMesaId, cuerpo) }
        }

        override fun trasLosEnvios(envio: ResultadoDeAccion<Unit>): TrasLosEnvios =
            trasElEnvio(envio)

        override fun desenlace(
            datos: SolicitudDeCobro,
            terminada: AccionTerminada<ResultadoDeAccion<Unit>>
        ): Aviso? {
            // Confirmar hecha siempre es éxito: decir que falló invitaría a cobrar otra vez (M-2).
            if (terminada.envio.salioHecha()) {
                return Aviso.AlPie(
                    Texto.Simple(
                        R.string.pagos_aviso_confirmado,
                        listOf(datos.comensalParaElAviso(), datos.mesa)
                    )
                )
            }
            val encontrada = terminada.actualizacion.solicitudes
            return when {
                encontrada.sinLa(datos) -> datos.yaNoEstaRevisa()

                encontrada.conLa(datos) ->
                    enLaSolicitud(TipoDeAviso.Error, R.string.pagos_aviso_confirmar_fallo_sigue)

                // No se sabe si se registró: no se dice que sigue pendiente.
                else -> enLaSolicitud(
                    TipoDeAviso.Error,
                    R.string.pagos_aviso_confirmar_fallo_sin_revisar
                )
            }
        }
    }

    companion object {
        const val ACCION = "confirmar-pago"
    }
}

/** "Eliminar" (HU-07.c3, D6 de TK-15): sin revisión previa, T13 no cobra. */
class EliminarSolicitud @Inject constructor(
    private val api: ApiTabbie,
    private val registro: RegistroDiagnostico
) {
    fun para(solicitud: SolicitudDeCobro): Accion<SolicitudDeCobro, ResultadoDeAccion<Unit>> =
        Eliminar(solicitud)

    private inner class Eliminar(private val solicitud: SolicitudDeCobro) :
        Accion<SolicitudDeCobro, ResultadoDeAccion<Unit>> {
        override val clave = claveDeSolicitud(solicitud.id)
        override val nombre = ACCION

        override suspend fun revisar(): Revision<SolicitudDeCobro> = Revision.Actuar(solicitud)

        override suspend fun enviar(
            envios: Envios,
            datos: SolicitudDeCobro
        ): ResultadoDeAccion<Unit> = envios.enviar { api.eliminarSolicitud(datos.id) }

        override fun trasLosEnvios(envio: ResultadoDeAccion<Unit>): TrasLosEnvios =
            trasElEnvio(envio)

        override fun desenlace(
            datos: SolicitudDeCobro,
            terminada: AccionTerminada<ResultadoDeAccion<Unit>>
        ): Aviso? {
            if (terminada.envio.salioHecha()) {
                return Aviso.AlPie(
                    when (datos.comensal()) {
                        Comensal.SinIdentificar -> Texto.Simple(
                            R.string.pagos_aviso_eliminada_sin_comensal,
                            listOf(datos.mesa)
                        )

                        is Comensal.Identificado -> Texto.Simple(
                            R.string.pagos_aviso_eliminada,
                            listOf(datos.comensalParaElAviso(), datos.mesa)
                        )
                    }
                )
            }
            // Un 404 es un rechazo: se dice con lo que encontró la actualización (DP-159).
            return if (terminada.actualizacion.solicitudes.sinLa(datos)) {
                datos.yaNoEstaRevisa()
            } else {
                enLaSolicitud(TipoDeAviso.Error, R.string.pagos_aviso_eliminar_fallo)
            }
        }
    }

    companion object {
        const val ACCION = "eliminar-solicitud"
    }
}
