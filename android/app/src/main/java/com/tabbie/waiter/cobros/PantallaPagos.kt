package com.tabbie.waiter.cobros

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tabbie.waiter.R
import com.tabbie.waiter.comun.ui.componentes.EstadoDeCarga
import com.tabbie.waiter.comun.ui.componentes.EstadoDeError
import com.tabbie.waiter.comun.ui.componentes.EstadoVacio
import com.tabbie.waiter.comun.ui.componentes.TarjetaDeMesa
import com.tabbie.waiter.comun.ui.componentes.TarjetaDeSolicitud
import com.tabbie.waiter.comun.ui.formatearMonto
import com.tabbie.waiter.comun.ui.tema.Colores
import com.tabbie.waiter.comun.ui.tema.Medidas
import com.tabbie.waiter.comun.ui.tema.Tipografia

/**
 * Conecta la pantalla con su ViewModel. "Confirmar pago" y "Eliminar" no hacen nada hasta TK-15: la
 * pantalla ya recibe sus acciones, y acá no se les pasa ninguna.
 */
@Composable
fun PagosConectada(viewModel: PagosViewModel = hiltViewModel()) {
    val estado = viewModel.estado.collectAsStateWithLifecycle()
    PantallaPagos(
        estado = estado.value,
        alVolverACargar = viewModel::volverACargar,
        alConfirmar = {},
        alEliminar = {}
    )
}

/** "Pagos" (P-01 a P-05): una tarjeta por mesa activa, con sus solicitudes de cobro presenciales. */
@Composable
fun PantallaPagos(
    estado: EstadoPagos,
    alVolverACargar: () -> Unit,
    alConfirmar: (String) -> Unit,
    alEliminar: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier.fillMaxSize().testTag("pantalla-pagos")) {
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

            is EstadoPagos.ConMesas -> LazyVerticalGrid(
                columns = GridCells.Adaptive(Medidas.anchoMinimoTarjeta),
                modifier = Modifier.fillMaxSize().testTag("grilla-pagos"),
                contentPadding = PaddingValues(Medidas.espacio4),
                horizontalArrangement = Arrangement.spacedBy(Medidas.espacio3),
                verticalArrangement = Arrangement.spacedBy(Medidas.espacio3)
            ) {
                items(estado.mesas, key = { it.numero }) { mesa ->
                    TarjetaDePagos(mesa, alConfirmar, alEliminar)
                }
            }
        }
    }
}

/** La tarjeta de "Pagos": "Mesa N" y sus solicitudes, de la más antigua a la más nueva (guía, 5.4). */
@Composable
fun TarjetaDePagos(
    mesa: MesaDePagos,
    alConfirmar: (String) -> Unit,
    alEliminar: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    TarjetaDeMesa(numero = mesa.numero, modifier = modifier.testTag("pagos-mesa-${mesa.numero}")) {
        if (mesa.solicitudes.isEmpty()) {
            Text(
                text = stringResource(R.string.pagos_sin_solicitudes),
                color = Colores.textoSecundario,
                style = Tipografia.chico,
                modifier = Modifier.testTag("sin-solicitudes")
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(Medidas.espacio2)) {
                mesa.solicitudes.forEach { solicitud ->
                    val comensal = when (val quien = solicitud.comensal()) {
                        Comensal.SinIdentificar -> null

                        is Comensal.Identificado -> quien.nombre?.takeIf { it.isNotBlank() }
                            ?: stringResource(R.string.solicitud_sin_nombre)
                    }
                    TarjetaDeSolicitud(
                        comensal = comensal,
                        monto = formatearMonto(solicitud.montoAMostrar()),
                        medioDePago = when (val medio = solicitud.medioDePago()) {
                            MedioDePago.Efectivo -> stringResource(R.string.medio_efectivo)
                            MedioDePago.Pos -> stringResource(R.string.medio_pos)
                            is MedioDePago.Otro -> medio.texto
                        },
                        propina = solicitud.propina()?.let { formatearMonto(it) },
                        alConfirmar = { alConfirmar(solicitud.id) },
                        alEliminar = { alEliminar(solicitud.id) },
                        modifier = Modifier.testTag("solicitud-${solicitud.id}"),
                        modificadorDeConfirmar = Modifier.testTag("confirmar-${solicitud.id}"),
                        modificadorDeEliminar = Modifier.testTag("eliminar-${solicitud.id}")
                    )
                }
            }
        }
    }
}
