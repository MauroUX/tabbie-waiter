// Change tk-15-confirmar-o-eliminar (TK-15) · Los @Preview de "Confirmar pago" y "Eliminar" en
// "Pagos", dentro de la navegación principal con "Pagos" activa, uno por estado del design (D5, D7 y
// D9; DP-106): a 960 × 600 dp y, con el sufijo Referencia, a 1280 × 800 dp. La insignia es el conteo
// de lo que se ve (cantidadDeSolicitudes).
// Imágenes de docs/design/: P-05 (sin comensal), P-06 (eliminando), P-06b (eliminada), P-07 (el
// diálogo), P-08 (confirmando), P-08b (actualizando), P-09 (confirmado), P-10 (falló, con el aviso
// en la solicitud), P-10b (ya no está tras el fallo) y P-11 (ya no está, sin confirmar).
// Los datos son los del salón de ejemplo de docs/design/README.md, mesas 1 a 6, como en
// PagosPreviews: Gonzalo en la 1 ($ 1.500,00 por POS, propina $ 150,00), Carla en la 2
// ($ 1.000,00 en efectivo), Ana en la 4 ($ 1.500,00 en efectivo); en P-05, la mesa 3 suma una sin
// comensal de $ 500,00 en efectivo. Con "N comensales" de cada mesa como
// en las maquetas, y sin el pie de cada mesa (TK-16).
// Los avisos llevan el recurso de la app con el texto de la guía (6.3 y design D6): el nombre del
// recurso no lo fija el contrato, así que se busca por su texto.
package com.tabbie.waiter.cobros

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import com.tabbie.waiter.NavegacionPrincipal
import com.tabbie.waiter.R
import com.tabbie.waiter.Seccion
import com.tabbie.waiter.comun.acciones.Aviso
import com.tabbie.waiter.comun.acciones.EstadoDeAccion
import com.tabbie.waiter.comun.acciones.Texto
import com.tabbie.waiter.comun.ui.componentes.TipoDeAviso
import com.tabbie.waiter.comun.ui.tema.TabbieTheme
import java.math.BigDecimal

private fun solicitudDeMuestra(
    id: String,
    mesa: Int,
    userId: String?,
    nombre: String?,
    monto: String,
    montoSinPropina: String,
    metodo: String
) = SolicitudDeCobro(
    id = id,
    mesa = mesa,
    sesionDeMesaId = 100 + mesa,
    userId = userId,
    monto = BigDecimal(monto),
    montoSinPropina = BigDecimal(montoSinPropina),
    metodo = metodo,
    nombre = nombre
)

private val gonzalo = solicitudDeMuestra("sol-gonzalo", 1, "12", "Gonzalo", "1650", "1500", "POS")
private val carla = solicitudDeMuestra("sol-carla", 2, "14", "Carla", "1000", "1000", "Cash")
private val ana = solicitudDeMuestra("sol-ana", 4, "17", "Ana", "1500", "1500", "Cash")
private val sinComensal = solicitudDeMuestra("sol-mesa-3", 3, null, null, "500", "500", "Cash")

/** Los comensales de cada mesa, como en las maquetas P-04 a P-12 (DP-191). */
private val comensalesDeMuestra = mapOf(1 to 2, 2 to 1, 3 to 3, 4 to 2, 5 to 4, 6 to 1)

private fun mesa(numero: Int, vararg solicitudes: SolicitudDeCobro) = MesaDePagos(
    numero = numero,
    sesionDeMesaId = 100 + numero,
    solicitudes = solicitudes.toList(),
    comensales = comensalesDeMuestra[numero] ?: 0
)

/** P-04: las mesas 1 a 6, con Gonzalo, Carla y Ana (insignia en 3). */
private val conDatos = EstadoPagos.ConMesas(
    listOf(mesa(1, gonzalo), mesa(2, carla), mesa(3), mesa(4, ana), mesa(5), mesa(6))
)

/** P-05: la mesa 3 suma la solicitud sin comensal (insignia en 4). */
private val conSinComensal = EstadoPagos.ConMesas(
    listOf(mesa(1, gonzalo), mesa(2, carla), mesa(3, sinComensal), mesa(4, ana), mesa(5), mesa(6))
)

/** Sin la solicitud de Gonzalo en la mesa 1 (insignia en 2). */
private val sinGonzalo = EstadoPagos.ConMesas(
    listOf(mesa(1), mesa(2, carla), mesa(3), mesa(4, ana), mesa(5), mesa(6))
)

/** Sin la solicitud de Carla en la mesa 2 (insignia en 2). */
private val sinCarla = EstadoPagos.ConMesas(
    listOf(mesa(1, gonzalo), mesa(2), mesa(3), mesa(4, ana), mesa(5), mesa(6))
)

/** El recurso de la app cuyo texto cumple [esElDeLaGuia], con [argumentos]. */
@Composable
private fun textoDeLaGuia(esElDeLaGuia: (String) -> Boolean, vararg argumentos: Any): Texto {
    val recursos = LocalContext.current.resources
    val id = R.string::class.java.fields
        .mapNotNull { campo -> runCatching { campo.getInt(null) }.getOrNull() }
        .firstOrNull { esElDeLaGuia(recursos.getText(it).toString()) }
    checkNotNull(id) { "Ningún recurso de la app tiene el texto de la guía" }
    return Texto.Simple(id, argumentos.toList())
}

@Composable
private fun PagosConAccionesDeMuestra(
    estado: EstadoPagos,
    acciones: Map<String, AccionEnSolicitud> = emptyMap(),
    avisos: Map<String, Aviso.EnTarjeta> = emptyMap(),
    avisoAlPie: Aviso.AlPie? = null,
    dialogo: DialogoDePago? = null
) {
    TabbieTheme {
        NavegacionPrincipal(
            seccion = Seccion.PAGOS,
            sinConexion = false,
            alElegirSeccion = {},
            solicitudesEnPagos = estado.cantidadDeSolicitudes
        ) {
            PantallaPagos(
                estado = estado,
                alVolverACargar = {},
                alConfirmar = {},
                alEliminar = {},
                acciones = acciones,
                avisos = avisos,
                avisoAlPie = avisoAlPie,
                dialogo = dialogo
            )
        }
    }
}

// ---------- Cada estado ----------

/** P-05: la solicitud sin comensal, con "Confirmar pago" deshabilitado (insignia en 4). */
@Composable
private fun SinComensal() {
    PagosConAccionesDeMuestra(conSinComensal)
}

/** P-06: "Eliminando…" en la de Carla, con "Confirmar pago" deshabilitado (insignia en 3). */
@Composable
private fun Eliminando() {
    PagosConAccionesDeMuestra(
        conDatos,
        acciones = mapOf(
            carla.id to AccionEnSolicitud("eliminar-solicitud", EstadoDeAccion.EnCurso)
        )
    )
}

/** P-06b: la de Carla ya no está, y el aviso al pie lo dice (insignia en 2). */
@Composable
private fun Eliminada() {
    PagosConAccionesDeMuestra(
        sinCarla,
        avisoAlPie = Aviso.AlPie(
            textoDeLaGuia(
                { it.startsWith("Solicitud de ") && it.contains("eliminada en la mesa") },
                "Carla",
                2
            )
        )
    )
}

/** P-07: el diálogo de la mesa 1 con la solicitud de Gonzalo (insignia en 3). */
@Composable
private fun DialogoAbierto() {
    PagosConAccionesDeMuestra(conDatos, dialogo = DialogoDePago(gonzalo, confirmando = false))
}

/** P-08: el diálogo confirmando, y la solicitud detrás con la acción en curso. */
@Composable
private fun Confirmando() {
    PagosConAccionesDeMuestra(
        conDatos,
        acciones = mapOf(gonzalo.id to AccionEnSolicitud("confirmar-pago", EstadoDeAccion.EnCurso)),
        dialogo = DialogoDePago(gonzalo, confirmando = true)
    )
}

/** P-08b: el T12 falló y la app actualiza: "Actualizando…" en la de Gonzalo, sin diálogo. */
@Composable
private fun ActualizandoLaConfirmacion() {
    PagosConAccionesDeMuestra(
        conDatos,
        acciones = mapOf(
            gonzalo.id to AccionEnSolicitud("confirmar-pago", EstadoDeAccion.Actualizando)
        )
    )
}

/** P-09: la de Gonzalo ya no está, y el aviso al pie dice que se confirmó (insignia en 2). */
@Composable
private fun Confirmado() {
    PagosConAccionesDeMuestra(
        sinGonzalo,
        avisoAlPie = Aviso.AlPie(
            textoDeLaGuia(
                { it.startsWith("Pago de ") && it.contains("confirmado en la mesa") },
                "Gonzalo",
                1
            )
        )
    )
}

/** P-10: falló y la solicitud sigue: el aviso de error dentro de la de Gonzalo (insignia en 3). */
@Composable
private fun Fallo() {
    PagosConAccionesDeMuestra(
        conDatos,
        avisos = mapOf(
            gonzalo.id to Aviso.EnTarjeta(
                TipoDeAviso.Error,
                textoDeLaGuia({
                    it == "No se pudo confirmar el pago, y la solicitud sigue pendiente. " +
                        "Puedes volver a intentar."
                })
            )
        )
    )
}

/** P-10b: falló, pero la actualización no la trae: aviso al pie (insignia en 2). */
@Composable
private fun YaNoEstaTrasFallo() {
    PagosConAccionesDeMuestra(
        sinGonzalo,
        avisoAlPie = Aviso.AlPie(
            textoDeLaGuia(
                { it.endsWith("ya no está. Revisa lo pagado de la mesa.") },
                "Gonzalo",
                1
            )
        )
    )
}

/** P-11: la revisión no la encontró, y no se confirmó nada (insignia en 2). */
@Composable
private fun YaNoEsta() {
    PagosConAccionesDeMuestra(
        sinGonzalo,
        avisoAlPie = Aviso.AlPie(
            textoDeLaGuia(
                { it.endsWith("ya no está. No se confirmó ningún pago.") },
                "Gonzalo",
                1
            )
        )
    )
}

// ---------- P-05 · Sin comensal identificado ----------

@Preview(widthDp = 960, heightDp = 600)
@Composable
fun PagosP05SinComensal() {
    SinComensal()
}

@Preview(widthDp = 1280, heightDp = 800)
@Composable
fun PagosP05SinComensalReferencia() {
    SinComensal()
}

// ---------- P-06 · Eliminando ----------

@Preview(widthDp = 960, heightDp = 600)
@Composable
fun PagosP06Eliminando() {
    Eliminando()
}

@Preview(widthDp = 1280, heightDp = 800)
@Composable
fun PagosP06EliminandoReferencia() {
    Eliminando()
}

// ---------- P-06b · Eliminada ----------

@Preview(widthDp = 960, heightDp = 600)
@Composable
fun PagosP06bEliminada() {
    Eliminada()
}

@Preview(widthDp = 1280, heightDp = 800)
@Composable
fun PagosP06bEliminadaReferencia() {
    Eliminada()
}

// ---------- P-07 · El diálogo ----------

@Preview(widthDp = 960, heightDp = 600)
@Composable
fun PagosP07DialogoConfirmarPago() {
    DialogoAbierto()
}

@Preview(widthDp = 1280, heightDp = 800)
@Composable
fun PagosP07DialogoConfirmarPagoReferencia() {
    DialogoAbierto()
}

// ---------- P-08 · Confirmando ----------

@Preview(widthDp = 960, heightDp = 600)
@Composable
fun PagosP08Confirmando() {
    Confirmando()
}

@Preview(widthDp = 1280, heightDp = 800)
@Composable
fun PagosP08ConfirmandoReferencia() {
    Confirmando()
}

// ---------- P-08b · Actualizando ----------

@Preview(widthDp = 960, heightDp = 600)
@Composable
fun PagosP08bActualizando() {
    ActualizandoLaConfirmacion()
}

@Preview(widthDp = 1280, heightDp = 800)
@Composable
fun PagosP08bActualizandoReferencia() {
    ActualizandoLaConfirmacion()
}

// ---------- P-09 · Confirmado ----------

@Preview(widthDp = 960, heightDp = 600)
@Composable
fun PagosP09Confirmado() {
    Confirmado()
}

@Preview(widthDp = 1280, heightDp = 800)
@Composable
fun PagosP09ConfirmadoReferencia() {
    Confirmado()
}

// ---------- P-10 · Falló ----------

@Preview(widthDp = 960, heightDp = 600)
@Composable
fun PagosP10Fallo() {
    Fallo()
}

@Preview(widthDp = 1280, heightDp = 800)
@Composable
fun PagosP10FalloReferencia() {
    Fallo()
}

// ---------- P-10b · Ya no está tras el fallo ----------

@Preview(widthDp = 960, heightDp = 600)
@Composable
fun PagosP10bYaNoEstaTrasFallo() {
    YaNoEstaTrasFallo()
}

@Preview(widthDp = 1280, heightDp = 800)
@Composable
fun PagosP10bYaNoEstaTrasFalloReferencia() {
    YaNoEstaTrasFallo()
}

// ---------- P-11 · Ya no está ----------

@Preview(widthDp = 960, heightDp = 600)
@Composable
fun PagosP11YaNoEsta() {
    YaNoEsta()
}

@Preview(widthDp = 1280, heightDp = 800)
@Composable
fun PagosP11YaNoEstaReferencia() {
    YaNoEsta()
}
