package com.tabbie.waiter.cobros

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tabbie.waiter.R
import com.tabbie.waiter.comun.acciones.Aviso
import com.tabbie.waiter.comun.acciones.EstadoDeAccion
import com.tabbie.waiter.comun.acciones.resolver
import com.tabbie.waiter.comun.ui.componentes.AvisoAlPie
import com.tabbie.waiter.comun.ui.componentes.AvisoEnTarjeta
import com.tabbie.waiter.comun.ui.componentes.EstadoDeCarga
import com.tabbie.waiter.comun.ui.componentes.EstadoDeError
import com.tabbie.waiter.comun.ui.componentes.EstadoVacio
import com.tabbie.waiter.comun.ui.componentes.TarjetaDeMesa
import com.tabbie.waiter.comun.ui.componentes.TarjetaDeSolicitud
import com.tabbie.waiter.comun.ui.formatearMonto
import com.tabbie.waiter.comun.ui.tema.Colores
import com.tabbie.waiter.comun.ui.tema.Medidas
import com.tabbie.waiter.comun.ui.tema.Tipografia
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay

/**
 * Conecta la pantalla con sus ViewModels: el estado de "Pagos" y, de [acciones], el diálogo, las
 * acciones, los avisos y los toques de "Confirmar pago" y "Eliminar" (TK-15). Sin [acciones] (pruebas
 * de solo lectura) los botones no hacen nada.
 */
@Composable
fun PagosConectada(
    viewModel: PagosViewModel = hiltViewModel(),
    acciones: AccionesDePagosViewModel? = null
) {
    val estado = viewModel.estado.collectAsStateWithLifecycle()
    if (acciones == null) {
        PantallaPagos(
            estado = estado.value,
            alVolverACargar = viewModel::volverACargar,
            alConfirmar = {},
            alEliminar = {}
        )
        return
    }
    val dialogo = acciones.dialogo.collectAsStateWithLifecycle()
    val enSolicitudes = acciones.acciones.collectAsStateWithLifecycle()
    val avisos = acciones.avisos.collectAsStateWithLifecycle()
    val avisoAlPie = acciones.avisoAlPie.collectAsStateWithLifecycle()
    PantallaPagos(
        estado = estado.value,
        alVolverACargar = viewModel::volverACargar,
        alConfirmar = { id -> estado.value.solicitud(id)?.let(acciones::abrirConfirmacion) },
        alEliminar = { id -> estado.value.solicitud(id)?.let(acciones::eliminar) },
        acciones = enSolicitudes.value,
        avisos = avisos.value,
        avisoAlPie = avisoAlPie.value,
        dialogo = dialogo.value,
        alConfirmarEnDialogo = acciones::confirmar,
        alVolverDelDialogo = acciones::cerrarConfirmacion
    )
}

private fun EstadoPagos.solicitud(id: String): SolicitudDeCobro? =
    (this as? EstadoPagos.ConMesas)?.mesas?.flatMap { it.solicitudes }?.firstOrNull { it.id == id }

/** "Pagos" (P-01 a P-11): una tarjeta por mesa activa, con sus solicitudes de cobro presenciales. */
@Composable
fun PantallaPagos(
    estado: EstadoPagos,
    alVolverACargar: () -> Unit,
    alConfirmar: (String) -> Unit,
    alEliminar: (String) -> Unit,
    modifier: Modifier = Modifier,
    acciones: Map<String, AccionEnSolicitud> = emptyMap(),
    avisos: Map<String, Aviso.EnTarjeta> = emptyMap(),
    avisoAlPie: Aviso.AlPie? = null,
    dialogo: DialogoDePago? = null,
    alConfirmarEnDialogo: () -> Unit = {},
    alVolverDelDialogo: () -> Unit = {}
) {
    Column(modifier.fillMaxSize().testTag("pantalla-pagos")) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (estado) {
                EstadoPagos.Cargando -> EstadoDeCarga(
                    texto = stringResource(R.string.pagos_cargando),
                    modifier = Modifier.fillMaxSize()
                )

                EstadoPagos.Error -> EstadoDeError(
                    titulo = stringResource(R.string.pagos_error_titulo),
                    linea = stringResource(R.string.pagos_error_linea),
                    alVolverACargar = alVolverACargar,
                    modifier = Modifier.fillMaxSize()
                )

                EstadoPagos.SinMesas -> EstadoVacio(
                    icono = R.drawable.ic_payments,
                    titulo = stringResource(R.string.pagos_vacio_titulo),
                    linea = stringResource(R.string.pagos_vacio_linea),
                    modifier = Modifier.fillMaxSize()
                )

                is EstadoPagos.ConMesas -> GrillaDePagos(
                    mesas = estado.mesas,
                    acciones = acciones,
                    avisos = avisos,
                    alConfirmar = alConfirmar,
                    alEliminar = alEliminar
                )
            }
        }
        // Debajo de la grilla, que se achica por arriba: nada queda tapado (DS-29).
        if (avisoAlPie != null) {
            AvisoAlPie(
                texto = avisoAlPie.texto.resolver(),
                modifier = Modifier.testTag("aviso-al-pie")
            )
        }
    }
    if (dialogo != null) {
        DialogoConfirmarPago(
            dialogo = dialogo,
            mesa = dialogo.solicitud.mesa,
            alConfirmar = alConfirmarEnDialogo,
            alVolver = alVolverDelDialogo
        )
    }
}

/** La animación de la salida de una solicitud o una mesa (DS-30). */
private val TRANSICION = 200.milliseconds

/** Lo que dura sin toques, desde que termina la animación (DS-30). */
private val PAUSA_DE_TOQUES = 300.milliseconds

/** Si la grilla acepta toques: la lee el que consume, en el momento del toque. */
private class PausaDeToques {
    @Volatile
    var activa = false
}

/** Qué se veía en la grilla, y cuántas veces salió algo (D8). */
private class Salidas(var anteriores: Set<String>, var cuenta: Int)

/**
 * La grilla anima la salida de una solicitud o una mesa y no entrega toques durante la animación ni
 * la pausa siguiente: [TRANSICION] más [PAUSA_DE_TOQUES] desde el cuadro que la dibuja con una menos.
 * Otra que sale lo reinicia; una que llega no pausa (D8, DS-30).
 */
@Composable
private fun GrillaDePagos(
    mesas: List<MesaDePagos>,
    acciones: Map<String, AccionEnSolicitud>,
    avisos: Map<String, Aviso.EnTarjeta>,
    alConfirmar: (String) -> Unit,
    alEliminar: (String) -> Unit
) {
    val claves = remember(mesas) {
        mesas.flatMap { mesa -> listOf("m${mesa.numero}") + mesa.solicitudes.map { "s${it.id}" } }
            .toSet()
    }
    val salidas = remember { Salidas(claves, 0) }
    val pausa = remember { PausaDeToques() }
    val numero = remember(claves) {
        if ((salidas.anteriores - claves).isNotEmpty()) salidas.cuenta + 1 else salidas.cuenta
    }
    SideEffect {
        if (numero != salidas.cuenta) pausa.activa = true
        salidas.anteriores = claves
        salidas.cuenta = numero
    }
    LaunchedEffect(numero) {
        if (numero > 0) {
            delay(TRANSICION + PAUSA_DE_TOQUES)
            pausa.activa = false
        }
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(Medidas.anchoMinimoTarjeta),
        modifier = Modifier
            .fillMaxSize()
            .testTag("grilla-pagos")
            .pointerInput(pausa) {
                // En la pasada inicial, antes que las tarjetas: lo consumido no llega a los botones.
                awaitPointerEventScope {
                    while (true) {
                        val evento = awaitPointerEvent(PointerEventPass.Initial)
                        if (pausa.activa) evento.changes.forEach { it.consume() }
                    }
                }
            },
        contentPadding = PaddingValues(Medidas.espacio4),
        horizontalArrangement = Arrangement.spacedBy(Medidas.espacio3),
        verticalArrangement = Arrangement.spacedBy(Medidas.espacio3)
    ) {
        items(mesas, key = { it.numero }) { mesa ->
            TarjetaDePagos(
                mesa = mesa,
                alConfirmar = alConfirmar,
                alEliminar = alEliminar,
                modifier = Modifier.animateItem(
                    fadeInSpec = null,
                    placementSpec = tween(TRANSICION.inWholeMilliseconds.toInt()),
                    fadeOutSpec = tween(TRANSICION.inWholeMilliseconds.toInt())
                ),
                acciones = acciones,
                avisos = avisos
            )
        }
    }
}

/** El nombre del comensal para mostrar: "Comensal sin nombre" si está identificado y no tiene. */
@Composable
internal fun SolicitudDeCobro.nombreParaMostrar(): String = when (val quien = comensal()) {
    Comensal.SinIdentificar -> stringResource(R.string.solicitud_sin_identificar)

    is Comensal.Identificado ->
        quien.nombre?.takeIf { it.isNotBlank() } ?: stringResource(R.string.solicitud_sin_nombre)
}

/** La etiqueta del medio de pago: "Efectivo", "POS" o el valor tal cual. */
@Composable
internal fun MedioDePago.texto(): String = when (this) {
    MedioDePago.Efectivo -> stringResource(R.string.medio_efectivo)
    MedioDePago.Pos -> stringResource(R.string.medio_pos)
    is MedioDePago.Otro -> texto
}

/** El rótulo de un botón cuya acción corre: "Confirmando…"/"Eliminando…" o "Actualizando…". */
@Composable
private fun EstadoDeAccion.rotulo(enCurso: Int): String = when (this) {
    EstadoDeAccion.EnCurso -> stringResource(enCurso)
    EstadoDeAccion.Actualizando -> stringResource(R.string.accion_actualizando)
}

/** La tarjeta de "Pagos": "Mesa N" y sus solicitudes, de la más antigua a la más nueva (guía, 5.4). */
@Composable
fun TarjetaDePagos(
    mesa: MesaDePagos,
    alConfirmar: (String) -> Unit,
    alEliminar: (String) -> Unit,
    modifier: Modifier = Modifier,
    acciones: Map<String, AccionEnSolicitud> = emptyMap(),
    avisos: Map<String, Aviso.EnTarjeta> = emptyMap()
) {
    TarjetaDeMesa(
        numero = mesa.numero,
        modifier = modifier.testTag("pagos-mesa-${mesa.numero}"),
        accesorioDeCabecera = {
            if (mesa.comensales > 0) {
                Text(
                    text = pluralStringResource(
                        R.plurals.tarjeta_comensales,
                        mesa.comensales,
                        mesa.comensales
                    ),
                    color = Colores.texto,
                    style = Tipografia.chico,
                    modifier = Modifier.testTag("comensales-pagos-mesa-${mesa.numero}")
                )
            }
        }
    ) {
        if (mesa.solicitudes.isEmpty()) {
            Text(
                text = stringResource(R.string.pagos_sin_solicitudes),
                color = Colores.textoSecundario,
                style = Tipografia.chico,
                modifier = Modifier.testTag("sin-solicitudes")
            )
        } else {
            Column(
                modifier = Modifier.animateContentSize(
                    tween(TRANSICION.inWholeMilliseconds.toInt())
                ),
                verticalArrangement = Arrangement.spacedBy(Medidas.espacio2)
            ) {
                mesa.solicitudes.forEach { solicitud ->
                    val comensal = when (solicitud.comensal()) {
                        Comensal.SinIdentificar -> null
                        is Comensal.Identificado -> solicitud.nombreParaMostrar()
                    }
                    val accion = acciones[solicitud.id]
                    val aviso = avisos[solicitud.id]
                    TarjetaDeSolicitud(
                        comensal = comensal,
                        monto = formatearMonto(solicitud.montoAMostrar()),
                        medioDePago = solicitud.medioDePago().texto(),
                        propina = solicitud.propina()?.let { formatearMonto(it) },
                        alConfirmar = { alConfirmar(solicitud.id) },
                        alEliminar = { alEliminar(solicitud.id) },
                        modifier = Modifier.testTag("solicitud-${solicitud.id}"),
                        modificadorDeConfirmar = Modifier.testTag("confirmar-${solicitud.id}"),
                        modificadorDeEliminar = Modifier.testTag("eliminar-${solicitud.id}"),
                        // Una sola acción por solicitud a la vez (D1): mientras corre, el otro
                        // botón queda deshabilitado (D7).
                        confirmarEnCurso = accion
                            ?.takeIf { it.accion == ConfirmarPago.ACCION }
                            ?.estado?.rotulo(R.string.pagos_confirmando),
                        eliminarEnCurso = accion
                            ?.takeIf { it.accion == EliminarSolicitud.ACCION }
                            ?.estado?.rotulo(R.string.pagos_eliminando),
                        confirmarHabilitado = accion == null,
                        eliminarHabilitado = accion == null,
                        aviso = aviso?.let {
                            {
                                AvisoEnTarjeta(
                                    tipo = it.tipo,
                                    texto = it.texto.resolver(),
                                    modifier = Modifier.testTag("aviso-${solicitud.id}")
                                )
                            }
                        }
                    )
                }
            }
        }
    }
}
