package com.tabbie.waiter.salon

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tabbie.waiter.R
import com.tabbie.waiter.comun.ui.componentes.BloqueDeCategoria
import com.tabbie.waiter.comun.ui.componentes.EstadoDeCarga
import com.tabbie.waiter.comun.ui.componentes.EstadoDeError
import com.tabbie.waiter.comun.ui.componentes.EstadoVacio
import com.tabbie.waiter.comun.ui.componentes.FilaDePedido
import com.tabbie.waiter.comun.ui.componentes.FranjaDePestanas
import com.tabbie.waiter.comun.ui.componentes.Pestana as PestanaDeLaFranja
import com.tabbie.waiter.comun.ui.componentes.SeccionDePedidos
import com.tabbie.waiter.comun.ui.componentes.TarjetaDeMesa
import com.tabbie.waiter.comun.ui.tema.Medidas

private const val SEPARADOR_DE_OPCIONES = " · "

/** Conecta la pantalla con su ViewModel. */
@Composable
fun OrdenesConectada(viewModel: SalonViewModel = hiltViewModel()) {
    val estado = viewModel.estado.collectAsStateWithLifecycle()
    val pestana = viewModel.pestana.collectAsStateWithLifecycle()
    PantallaOrdenes(
        estado = estado.value,
        pestana = pestana.value,
        alElegirPestana = viewModel::elegirPestana,
        alVolverACargar = viewModel::volverACargar
    )
}

/** "Órdenes" (O-01 a O-07): las pestañas siempre a la vista y debajo, el estado del Salón. */
@Composable
fun PantallaOrdenes(
    estado: EstadoSalon,
    pestana: Pestana,
    alElegirPestana: (Pestana) -> Unit,
    alVolverACargar: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier.fillMaxSize()) {
        FranjaDePestanas {
            PestanaDeLaFranja(
                texto = stringResource(R.string.pestana_pendientes),
                activa = pestana == Pestana.PENDIENTES,
                alTocar = { alElegirPestana(Pestana.PENDIENTES) },
                modifier = Modifier.testTag("pestana-pendientes")
            )
            PestanaDeLaFranja(
                texto = stringResource(R.string.pestana_ingresadas),
                activa = pestana == Pestana.INGRESADAS,
                alTocar = { alElegirPestana(Pestana.INGRESADAS) },
                modifier = Modifier.testTag("pestana-ingresadas")
            )
        }
        Box(Modifier.weight(1f).fillMaxSize()) {
            when (estado) {
                EstadoSalon.Cargando -> EstadoDeCarga(
                    texto = stringResource(R.string.salon_cargando),
                    modifier = Modifier.fillMaxSize()
                )

                EstadoSalon.Error -> EstadoDeError(
                    titulo = stringResource(R.string.salon_error_titulo),
                    linea = stringResource(R.string.salon_error_linea),
                    alVolverACargar = alVolverACargar,
                    modifier = Modifier.fillMaxSize()
                )

                EstadoSalon.SinMesas -> EstadoVacio(
                    icono = R.drawable.ic_receipt_long,
                    titulo = stringResource(R.string.salon_vacio_titulo),
                    linea = stringResource(R.string.salon_vacio_linea),
                    modifier = Modifier.fillMaxSize()
                )

                is EstadoSalon.ConMesas -> MesasDeLaPestana(estado.mesas, pestana)
            }
        }
    }
}

@Composable
private fun MesasDeLaPestana(mesas: List<MesaActiva>, pestana: Pestana) {
    val tarjetas = remember(mesas, pestana) {
        mesas.mesasEn(pestana).map { it to it.gruposEn(pestana) }
    }
    if (tarjetas.isEmpty()) {
        val (titulo, linea) = when (pestana) {
            Pestana.PENDIENTES ->
                R.string.salon_pendientes_vacia_titulo to R.string.salon_pendientes_vacia_linea

            Pestana.INGRESADAS ->
                R.string.salon_ingresadas_vacia_titulo to R.string.salon_ingresadas_vacia_linea
        }
        EstadoVacio(
            icono = R.drawable.ic_receipt_long,
            titulo = stringResource(titulo),
            linea = stringResource(linea),
            modifier = Modifier.fillMaxSize()
        )
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(Medidas.anchoMinimoTarjeta),
        modifier = Modifier.fillMaxSize().testTag("grilla-mesas"),
        contentPadding = PaddingValues(Medidas.espacio4),
        horizontalArrangement = Arrangement.spacedBy(Medidas.espacio3),
        verticalArrangement = Arrangement.spacedBy(Medidas.espacio3)
    ) {
        items(tarjetas, key = { it.first.numero }) { (mesa, grupos) ->
            TarjetaDeOrdenes(mesa, grupos)
        }
    }
}

/** La tarjeta de "Órdenes": "Mesa N" y sus pedidos por categoría, con [pie] debajo (TK-12). */
@Composable
fun TarjetaDeOrdenes(
    mesa: MesaActiva,
    grupos: List<GrupoDeCategoria>,
    modifier: Modifier = Modifier,
    pie: @Composable ColumnScope.() -> Unit = {}
) {
    TarjetaDeMesa(numero = mesa.numero, modifier = modifier.testTag("mesa-${mesa.numero}")) {
        SeccionDePedidos(sinPedidos = grupos.isEmpty()) {
            grupos.forEach { grupo ->
                BloqueDeCategoria(grupo.categoria ?: stringResource(R.string.tarjeta_otros)) {
                    grupo.filas.forEach { fila ->
                        val sinDetalle = fila.itemId == null
                        FilaDePedido(
                            cantidad = if (sinDetalle) null else fila.cantidad,
                            nombre = if (sinDetalle) {
                                stringResource(R.string.tarjeta_pedido_sin_detalle)
                            } else {
                                fila.producto
                                    ?: stringResource(R.string.tarjeta_producto_sin_nombre)
                            },
                            opciones = fila.opciones.joinToString(SEPARADOR_DE_OPCIONES)
                                .ifEmpty { null }
                        )
                    }
                }
            }
        }
        pie()
    }
}
