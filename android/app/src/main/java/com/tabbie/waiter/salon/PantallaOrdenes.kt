package com.tabbie.waiter.salon

import androidx.compose.animation.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import com.tabbie.waiter.comun.ui.componentes.BloqueDeCategoria
import com.tabbie.waiter.comun.ui.componentes.Boton
import com.tabbie.waiter.comun.ui.componentes.DatoConIcono
import com.tabbie.waiter.comun.ui.componentes.EstadoDeCarga
import com.tabbie.waiter.comun.ui.componentes.EstadoDeError
import com.tabbie.waiter.comun.ui.componentes.EstadoVacio
import com.tabbie.waiter.comun.ui.componentes.FilaDePedido
import com.tabbie.waiter.comun.ui.componentes.FranjaDePestanas
import com.tabbie.waiter.comun.ui.componentes.LineaDePagado
import com.tabbie.waiter.comun.ui.componentes.NivelDeDemora
import com.tabbie.waiter.comun.ui.componentes.Pestana as PestanaDeLaFranja
import com.tabbie.waiter.comun.ui.componentes.PildoraDeAyuda
import com.tabbie.waiter.comun.ui.componentes.PildoraDeDemora
import com.tabbie.waiter.comun.ui.componentes.SeccionDePedidos
import com.tabbie.waiter.comun.ui.componentes.TarjetaDeMesa
import com.tabbie.waiter.comun.ui.formatearMonto
import com.tabbie.waiter.comun.ui.tema.Colores
import com.tabbie.waiter.comun.ui.tema.Medidas
import com.tabbie.waiter.comun.ui.tema.Tipografia
import java.math.BigDecimal
import java.time.Instant
import kotlinx.coroutines.flow.collectLatest

private const val SEPARADOR_DE_OPCIONES = " · "

/** Conecta la pantalla con su ViewModel. */
@Composable
fun OrdenesConectada(
    viewModel: SalonViewModel = hiltViewModel(),
    cocina: MandarACocinaViewModel = hiltViewModel()
) {
    val estado = viewModel.estado.collectAsStateWithLifecycle()
    val pestana = viewModel.pestana.collectAsStateWithLifecycle()
    val hora = viewModel.ahora.collectAsStateWithLifecycle()
    val envios = cocina.estados.collectAsStateWithLifecycle()
    val avisos = cocina.avisos.collectAsStateWithLifecycle()
    val avisoAlPie = cocina.avisoAlPie.collectAsStateWithLifecycle()
    PantallaOrdenes(
        estado = estado.value,
        pestana = pestana.value,
        alElegirPestana = viewModel::elegirPestana,
        alVolverACargar = viewModel::volverACargar,
        envios = envios.value,
        avisos = cocina.avisosVigentes(
            avisos.value,
            (estado.value as? EstadoSalon.ConMesas)?.mesas.orEmpty()
        ),
        avisoAlPie = avisoAlPie.value,
        alMandarACocina = cocina::mandar,
        // La hora se lee diferida: solo la cabecera de cada tarjeta se redibuja con el tic (DP-200).
        ahora = { hora.value }
    )
}

/** "Órdenes" (O-01 a O-07): las pestañas siempre a la vista y debajo, el estado del Salón. */
@Composable
fun PantallaOrdenes(
    estado: EstadoSalon,
    pestana: Pestana,
    alElegirPestana: (Pestana) -> Unit,
    alVolverACargar: () -> Unit,
    modifier: Modifier = Modifier,
    envios: Map<Int, EstadoDeAccion> = emptyMap(),
    avisos: Map<Int, Aviso.EnTarjeta> = emptyMap(),
    avisoAlPie: Aviso.AlPie? = null,
    alMandarACocina: (MesaActiva) -> Unit = {},
    ahora: () -> Instant? = { null }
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

                is EstadoSalon.ConMesas ->
                    MesasDeLaPestana(estado.mesas, pestana, envios, avisos, alMandarACocina, ahora)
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
}

@Composable
private fun MesasDeLaPestana(
    mesas: List<MesaActiva>,
    pestana: Pestana,
    envios: Map<Int, EstadoDeAccion>,
    avisos: Map<Int, Aviso.EnTarjeta>,
    alMandarACocina: (MesaActiva) -> Unit,
    ahora: () -> Instant?
) {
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
            val hayConfirmados = mesa.pedidos.any { it.estado == EstadoDePedido.CONFIRMADO }
            val aviso = avisos[mesa.numero]
            TarjetaDeOrdenes(mesa, grupos, ahora = ahora) {
                if (pestana == Pestana.PENDIENTES && (hayConfirmados || aviso != null)) {
                    PieDeMandarACocina(
                        mesa = mesa,
                        hayConfirmados = hayConfirmados,
                        envio = envios[mesa.numero],
                        aviso = aviso,
                        alMandarACocina = alMandarACocina
                    )
                }
            }
        }
    }
}

/**
 * La tarjeta de "Órdenes" (O-05 a O-10): la cabecera con "Mesa N", el cronómetro, los comensales y la
 * ocupación; los montos, la ayuda y los pedidos por categoría, con [pie] debajo (TK-10, TK-12).
 * [ahora] se lee diferida: el color de la cabecera, la píldora y la ocupación son lo único que la lee,
 * así el tic no recompone el resto (DP-200).
 */
@Composable
fun TarjetaDeOrdenes(
    mesa: MesaActiva,
    grupos: List<GrupoDeCategoria>,
    modifier: Modifier = Modifier,
    ahora: () -> Instant? = { null },
    pie: @Composable ColumnScope.() -> Unit = {}
) {
    val enRojoParpadeante by remember(mesa, ahora) {
        derivedStateOf {
            ahora()?.let { mesa.demora(it)?.nivel } == NivelDeDemora.ROJO_PARPADEANTE
        }
    }
    val colorDeTexto = if (enRojoParpadeante) Colores.textoSobreColor else Colores.texto
    val fondo = rememberFondoDeCabecera(mesa, ahora)
    TarjetaDeMesa(
        numero = mesa.numero,
        modifier = modifier.testTag("mesa-${mesa.numero}"),
        colorTextoCabecera = colorDeTexto,
        accesorioDeCabecera = { PildoraDeLaMesa(mesa, ahora) },
        datosDeCabecera = {
            if (mesa.comensales.cantidad > 0) {
                DatoConIcono(
                    icono = R.drawable.ic_group,
                    texto = textoDeComensales(mesa.comensales),
                    color = colorDeTexto,
                    modifier = Modifier.testTag("comensales-mesa-${mesa.numero}")
                )
            }
            OcupacionDeLaMesa(mesa, ahora, colorDeTexto)
        },
        fondoDeCabecera = fondo,
        modificadorDeCabecera = Modifier.testTag("cabecera-mesa-${mesa.numero}")
    ) {
        MontosDeLaMesa(mesa)
        if (mesa.pideAyuda) {
            PildoraDeAyuda(Modifier.testTag("ayuda-mesa-${mesa.numero}"))
        }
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

private const val MS_DE_LA_TRANSICION = 300

private fun MesaActiva.colorDeCabecera(ahora: Instant?): Color {
    if (ahora == null) return Colores.demora0Cabecera
    return when (demora(ahora)?.nivel) {
        null, NivelDeDemora.EN_TIEMPO -> Colores.demora0Cabecera

        NivelDeDemora.AMARILLO -> Colores.demora1Cabecera

        NivelDeDemora.ROJO -> Colores.demora2Cabecera

        NivelDeDemora.ROJO_PARPADEANTE ->
            if (esFaseAlterna(ahora)) Colores.demora3CabeceraAlterna else Colores.demora3Cabecera
    }
}

/**
 * El color de la cabecera, animado 300 ms entre niveles y entre fases (guía, 5.2). Devuelve una
 * lectura para el dibujo: ni el tic ni la transición recomponen la tarjeta.
 */
@Composable
private fun rememberFondoDeCabecera(mesa: MesaActiva, ahora: () -> Instant?): () -> Color {
    val objetivo = remember(mesa, ahora) { derivedStateOf { mesa.colorDeCabecera(ahora()) } }
    val animado = remember {
        Animatable(Snapshot.withoutReadObservation { objetivo.value })
    }
    LaunchedEffect(objetivo) {
        snapshotFlow { objetivo.value }.collectLatest {
            animado.animateTo(it, tween(MS_DE_LA_TRANSICION))
        }
    }
    return { animado.value }
}

@Composable
private fun PildoraDeLaMesa(mesa: MesaActiva, ahora: () -> Instant?) {
    val demora = ahora()?.let { mesa.demora(it) } ?: return
    PildoraDeDemora(
        tiempo = formatearCronometro(demora.segundos),
        nivel = demora.nivel,
        descripcion = descripcionDeLaDemora(demora),
        modifier = Modifier.testTag("cronometro-mesa-${mesa.numero}")
    )
}

@Composable
private fun descripcionDeLaDemora(demora: Demora): String {
    val horas = (demora.segundos / SEGUNDOS_POR_HORA).toInt()
    val minutos = (demora.segundos % SEGUNDOS_POR_HORA / SEGUNDOS_POR_MINUTO).toInt()
    val segundos = (demora.segundos % SEGUNDOS_POR_MINUTO).toInt()
    val textoDeMinutos = pluralStringResource(R.plurals.tarjeta_tiempo_minutos, minutos, minutos)
    val textoDeSegundos =
        pluralStringResource(R.plurals.tarjeta_tiempo_segundos, segundos, segundos)
    val tiempo = if (horas > 0) {
        stringResource(
            R.string.tarjeta_tiempo_con_horas,
            pluralStringResource(R.plurals.tarjeta_tiempo_horas, horas, horas),
            textoDeMinutos,
            textoDeSegundos
        )
    } else {
        stringResource(R.string.tarjeta_tiempo_sin_horas, textoDeMinutos, textoDeSegundos)
    }
    val plantilla = when (demora.nivel) {
        NivelDeDemora.EN_TIEMPO -> R.string.tarjeta_demora_en_tiempo
        NivelDeDemora.AMARILLO -> R.string.tarjeta_demora_primer_umbral
        NivelDeDemora.ROJO -> R.string.tarjeta_demora_segundo_umbral
        NivelDeDemora.ROJO_PARPADEANTE -> R.string.tarjeta_demora_tercer_umbral
    }
    return stringResource(plantilla, tiempo)
}

@Composable
private fun textoDeComensales(comensales: Comensales): String {
    val cantidad = pluralStringResource(
        R.plurals.tarjeta_comensales,
        comensales.cantidad,
        comensales.cantidad
    )
    return if (comensales.nombres.isEmpty()) {
        cantidad
    } else {
        stringResource(
            R.string.tarjeta_comensales_con_nombres,
            cantidad,
            comensales.nombres.joinToString(", ")
        )
    }
}

@Composable
private fun OcupacionDeLaMesa(mesa: MesaActiva, ahora: () -> Instant?, color: Color) {
    val desde = mesa.ocupadaDesde ?: return
    // Solo cambia con cada minuto: el tic de cada segundo no recompone esta fila.
    val minutos by remember(desde, ahora) {
        derivedStateOf { ahora()?.let { minutosDeOcupacion(desde, it) } }
    }
    val cuantos = minutos ?: return
    val texto = when {
        cuantos < 1 -> stringResource(R.string.tarjeta_ocupada_menos_de_un_minuto)

        cuantos < MINUTOS_POR_HORA ->
            stringResource(R.string.tarjeta_ocupada_minutos, cuantos.toInt())

        else -> stringResource(
            R.string.tarjeta_ocupada_horas,
            (cuantos / MINUTOS_POR_HORA).toInt(),
            (cuantos % MINUTOS_POR_HORA).toInt()
        )
    }
    DatoConIcono(
        icono = R.drawable.ic_schedule,
        texto = texto,
        color = color,
        modifier = Modifier.testTag("ocupacion-mesa-${mesa.numero}")
    )
}

@Composable
private fun MontosDeLaMesa(mesa: MesaActiva) {
    val total = mesa.total
    val modificador = Modifier.testTag("montos-mesa-${mesa.numero}")
    // Con total $ 0,00 y algo pagado (un pedido pagado y después cancelado: el back no revierte
    // amountPaid, contexto C6), se muestra lo pagado y no "Sin consumo" (DP-201).
    val hayPagado = (mesa.pagado?.signum() ?: 0) > 0
    if (total == null || (total.signum() == 0 && !hayPagado)) {
        Text(
            text = stringResource(R.string.tarjeta_sin_consumo),
            color = Colores.textoSecundario,
            style = Tipografia.chico,
            modifier = modificador
        )
    } else {
        LineaDePagado(
            pagado = formatearMonto(mesa.pagado ?: BigDecimal.ZERO),
            total = formatearMonto(total),
            modifier = modificador
        )
    }
}

private const val SEGUNDOS_POR_MINUTO = 60L
private const val SEGUNDOS_POR_HORA = 3600L
private const val MINUTOS_POR_HORA = 60L

/**
 * El pie de la tarjeta en "Pendientes" (O-04, O-13 a O-16): el aviso de la mesa arriba y "Mandar a
 * cocina" de lado a lado. En curso dice "Mandando…" y mientras actualiza, "Actualizando…".
 */
@Composable
private fun PieDeMandarACocina(
    mesa: MesaActiva,
    hayConfirmados: Boolean,
    envio: EstadoDeAccion?,
    aviso: Aviso.EnTarjeta?,
    alMandarACocina: (MesaActiva) -> Unit
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Medidas.espacio2)) {
        if (aviso != null) {
            AvisoEnTarjeta(
                tipo = aviso.tipo,
                texto = aviso.texto.resolver(),
                modifier = Modifier.testTag("aviso-mesa-${mesa.numero}")
            )
        }
        if (hayConfirmados) {
            Boton(
                texto = stringResource(R.string.cocina_mandar),
                alTocar = { alMandarACocina(mesa) },
                modifier = Modifier.fillMaxWidth().testTag("mandar-a-cocina-${mesa.numero}"),
                enCurso = when (envio) {
                    null -> null
                    EstadoDeAccion.EnCurso -> stringResource(R.string.cocina_mandando)
                    EstadoDeAccion.Actualizando -> stringResource(R.string.accion_actualizando)
                }
            )
        }
    }
}
