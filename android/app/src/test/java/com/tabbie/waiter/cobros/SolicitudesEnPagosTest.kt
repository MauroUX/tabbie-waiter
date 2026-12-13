// Change tk-14-pagos-solicitudes (TK-14) · Las reglas de lo que se ve en "Pagos", sin red ni tiempo
// (design D1 a D5, DP-185 a DP-189): esDeMercadoPago, comensal(), montoAMostrar, propina,
// medioDePago, estadoPagos y cantidadDeSolicitudes, y el toString() de la solicitud sin el nombre.
// Cubre: HU-06.c2 (MercadoPago por method, sin mayúsculas, o por el requestId mp-, con los dos lados;
// el monto sin propina y la propina con sus bordes 0,00 y 0,01; Efectivo, POS y otro tal cual);
// HU-06.h7 (el comensal identificado solo con un userId entero mayor que cero, con los bordes "0" y
// "1"); HU-06.c1 (una MesaDePagos por mesa de Salón, por número, cada una con las solicitudes de su
// sesión en el orden de Cobros; la de una sesión que no es de ninguna mesa no aparece ni cuenta);
// HU-06.h1 (el conteo, sin MercadoPago); HU-06.h6 (toString sin el nombre); y cada fila de la tabla
// de estados de D5.
// Revisión adversarial del PR #34 (hallazgo 3, HU-06.h6, DP-186): un nombre con "@" no se muestra;
// el comensal sigue identificado, con el nombre nulo, y el borde va con "Ana", "ana@" y "@ana".
package com.tabbie.waiter.cobros

import com.tabbie.waiter.cobros.SolicitudesDePrueba.solicitud
import com.tabbie.waiter.salon.EstadoSalon
import com.tabbie.waiter.salon.MesaActiva
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SolicitudesEnPagosTest {
    private fun conUsuario(userId: String?, nombre: String? = "Comensal Inventado") =
        solicitud("sol-1", mesa = 1, sesion = 11, userId = userId, nombre = nombre)

    private fun assertMonto(esperado: String, leido: BigDecimal?) {
        val monto = checkNotNull(leido) { "Se esperaba $esperado y no hay monto" }
        assertEquals("Se esperaba $esperado y es $monto", 0, BigDecimal(esperado).compareTo(monto))
    }

    // ---------- esDeMercadoPago (D1) ----------

    @Test
    fun `HU-06_c2 · con method Mercadopago, sin importar mayúsculas, es de MercadoPago`() {
        listOf("Mercadopago", "MERCADOPAGO", "mercadopago").forEach { metodo ->
            val mp = solicitud("sol-7", mesa = 1, sesion = 11, metodo = metodo)
            assertTrue("Con method $metodo", mp.esDeMercadoPago())
        }
    }

    @Test
    fun `HU-06_c2 · con requestId mp- y method POS es de MercadoPago`() {
        val mp = solicitud("mp-12-34-1700000000", mesa = 1, sesion = 11, metodo = "POS")

        assertTrue(mp.esDeMercadoPago())
    }

    @Test
    fun `HU-06_c2 · con method POS o Cash y un id que no empieza por mp- no es de MercadoPago`() {
        listOf("mpx-1" to "POS", "1-mp-" to "POS", "sol-1" to "Cash", "sol-2" to "POS")
            .forEach { (id, metodo) ->
                val presencial = solicitud(id, mesa = 1, sesion = 11, metodo = metodo)
                assertFalse("Con id $id y method $metodo", presencial.esDeMercadoPago())
            }
    }

    // ---------- comensal() (D2) ----------

    @Test
    fun `HU-06_h7 · con userId 1 o 12 el comensal está identificado, con su nombre`() {
        assertEquals(
            Comensal.Identificado("Comensal Inventado"),
            conUsuario("1").comensal()
        )
        assertEquals(
            Comensal.Identificado("Comensal Inventado"),
            conUsuario("12").comensal()
        )
    }

    @Test
    fun `HU-06_h7 · identificado sin nombre sigue identificado, con el nombre nulo`() {
        assertEquals(Comensal.Identificado(null), conUsuario("7", nombre = null).comensal())
    }

    @Test
    fun `HU-06_h7 · con un userId que no es un entero mayor que cero no está identificado`() {
        // guest, 0, negativo, con espacio, con signo, con decimales, vacío y ausente.
        listOf("guest", "0", "-1", " 12", "+1", "1.5", "", null).forEach { userId ->
            assertEquals(
                "Con userId \"$userId\"",
                Comensal.SinIdentificar,
                conUsuario(userId).comensal()
            )
        }
    }

    @Test
    fun `Borde del comensal · con userId 0 no está identificado y con 1 sí`() {
        assertEquals(Comensal.SinIdentificar, conUsuario("0").comensal())
        assertEquals(Comensal.Identificado("Comensal Inventado"), conUsuario("1").comensal())
    }

    @Test
    fun `HU-06_h6 · un nombre con forma de email no se muestra y el comensal sigue identificado`() {
        assertEquals(
            Comensal.Identificado(null),
            conUsuario("1", nombre = "ana@example.com").comensal()
        )
    }

    @Test
    fun `HU-06_h6 · borde de la arroba · Ana se ve, y ana@ o @ana no se ven`() {
        assertEquals(Comensal.Identificado("Ana"), conUsuario("1", nombre = "Ana").comensal())
        assertEquals(Comensal.Identificado(null), conUsuario("1", nombre = "ana@").comensal())
        assertEquals(Comensal.Identificado(null), conUsuario("1", nombre = "@ana").comensal())
    }

    // ---------- montoAMostrar y propina (D3) ----------

    @Test
    fun `HU-06_c2 · con 1650 y 1500 sin propina, se muestra 1500 y la propina es 150`() {
        val conPropina = solicitud(
            "sol-1",
            mesa = 1,
            sesion = 11,
            monto = "1650",
            montoSinPropina = "1500"
        )

        assertMonto("1500", conPropina.montoAMostrar())
        assertMonto("150", conPropina.propina())
    }

    @Test
    fun `Borde de la propina · con una diferencia de 0,00 no hay propina`() {
        val sinPropina = solicitud(
            "sol-1",
            mesa = 1,
            sesion = 11,
            monto = "1500.00",
            montoSinPropina = "1500"
        )

        assertMonto("1500", sinPropina.montoAMostrar())
        assertNull(sinPropina.propina())
    }

    @Test
    fun `Borde de la propina · con una diferencia de 0,01 hay propina de 0,01`() {
        val centavo = solicitud(
            "sol-1",
            mesa = 1,
            sesion = 11,
            monto = "1500.01",
            montoSinPropina = "1500"
        )

        assertMonto("1500", centavo.montoAMostrar())
        assertMonto("0.01", centavo.propina())
    }

    @Test
    fun `HU-06_c2 · sin noTipAmount se muestra el amount y no hay propina`() {
        val sinMontoSinPropina = solicitud(
            "sol-1",
            mesa = 1,
            sesion = 11,
            monto = "1500",
            montoSinPropina = null
        )

        assertMonto("1500", sinMontoSinPropina.montoAMostrar())
        assertNull(sinMontoSinPropina.propina())
    }

    @Test
    fun `HU-06_c2 · con amount menor que noTipAmount no hay propina`() {
        val alReves = solicitud(
            "sol-1",
            mesa = 1,
            sesion = 11,
            monto = "1400",
            montoSinPropina = "1500"
        )

        assertMonto("1500", alReves.montoAMostrar())
        assertNull(alReves.propina())
    }

    // ---------- medioDePago (D3) ----------

    @Test
    fun `HU-06_c2 · Cash es Efectivo y POS es POS, sin importar mayúsculas`() {
        listOf("Cash", "cash", "CASH").forEach {
            assertEquals(
                "Con method $it",
                MedioDePago.Efectivo,
                solicitud("sol-1", 1, 11, metodo = it).medioDePago()
            )
        }
        listOf("POS", "pos", "Pos").forEach {
            assertEquals(
                "Con method $it",
                MedioDePago.Pos,
                solicitud("sol-1", 1, 11, metodo = it).medioDePago()
            )
        }
    }

    @Test
    fun `HU-06_c2 · otro method va tal cual`() {
        assertEquals(
            MedioDePago.Otro("Transferencia"),
            solicitud("sol-1", 1, 11, metodo = "Transferencia").medioDePago()
        )
    }

    // ---------- toString (D2, HU-06.h6) ----------

    @Test
    fun `HU-06_h6 · el toString de la solicitud no tiene el nombre del comensal`() {
        val nombre = "Comensal Distintivo Del ToString"
        val conNombre = solicitud("sol-1", mesa = 1, sesion = 11, nombre = nombre)

        // Control positivo: la solicitud tiene el nombre.
        assertEquals(nombre, conNombre.nombre)
        val texto = conNombre.toString()
        assertFalse("El toString tiene el nombre: $texto", texto.contains(nombre))
        assertFalse("El toString tiene parte del nombre: $texto", texto.contains("Distintivo"))
    }

    // ---------- estadoPagos (D4, D5) ----------

    private val mesa1 = MesaActiva(1, 11)
    private val mesa2 = MesaActiva(2, 12)
    private val mesa3 = MesaActiva(3, 13)
    private val solA = solicitud("sol-a", mesa = 1, sesion = 11)
    private val conDatos = EstadoDeCobros(solicitudes = listOf(solA))
    private val conError = EstadoDeCobros(errorSinDatos = true)

    @Test
    fun `Pagos · con el Salón cargando está en carga, tenga o no solicitudes`() {
        listOf(EstadoDeCobros(), conDatos, conError).forEach { cobros ->
            val estado = estadoPagos(EstadoSalon.Cargando, cobros)
            assertEquals("Con $cobros", EstadoPagos.Cargando, estado)
            assertEquals(0, estado.cantidadDeSolicitudes)
        }
    }

    @Test
    fun `Pagos · con el Salón en error está en error, tenga o no solicitudes`() {
        listOf(EstadoDeCobros(), conDatos, conError).forEach { cobros ->
            val estado = estadoPagos(EstadoSalon.Error, cobros)
            assertEquals("Con $cobros", EstadoPagos.Error, estado)
            assertEquals(0, estado.cantidadDeSolicitudes)
        }
    }

    @Test
    fun `Pagos · sin mesas ocupadas está vacío, tenga o no solicitudes`() {
        listOf(EstadoDeCobros(), conDatos, conError).forEach { cobros ->
            val estado = estadoPagos(EstadoSalon.SinMesas, cobros)
            assertEquals("Con $cobros", EstadoPagos.SinMesas, estado)
            assertEquals(0, estado.cantidadDeSolicitudes)
        }
    }

    @Test
    fun `Pagos · con mesas y sin respuesta de T06, o con un corte, está en carga`() {
        val estado = estadoPagos(EstadoSalon.ConMesas(listOf(mesa1)), EstadoDeCobros())

        assertEquals(EstadoPagos.Cargando, estado)
        assertEquals(0, estado.cantidadDeSolicitudes)
    }

    @Test
    fun `Pagos · con mesas y T06 que falló sin datos, sin ser un corte, está en error`() {
        val estado = estadoPagos(EstadoSalon.ConMesas(listOf(mesa1)), conError)

        assertEquals(EstadoPagos.Error, estado)
        assertEquals(0, estado.cantidadDeSolicitudes)
    }

    @Test
    fun `Pagos · con mesas y T06 sin solicitudes, cada mesa con su tarjeta vacía`() {
        val estado = estadoPagos(
            EstadoSalon.ConMesas(listOf(mesa2, mesa1)),
            EstadoDeCobros(solicitudes = emptyList())
        )

        assertEquals(
            EstadoPagos.ConMesas(
                listOf(MesaDePagos(1, 11, emptyList()), MesaDePagos(2, 12, emptyList()))
            ),
            estado
        )
        assertEquals(0, estado.cantidadDeSolicitudes)
    }

    @Test
    fun `HU-06_c1 · una MesaDePagos por mesa, por número, con las solicitudes de su sesión`() {
        val solB = solicitud("sol-b", mesa = 3, sesion = 13)
        val solC = solicitud("sol-c", mesa = 1, sesion = 11)
        // De una sesión que no es de ninguna mesa de Salón.
        val ajena = solicitud("sol-x", mesa = 9, sesion = 99)
        // De la mesa 2, pero de una sesión anterior: no es de los comensales que están sentados.
        val sesionVieja = solicitud("sol-v", mesa = 2, sesion = 14)
        val cobros = EstadoDeCobros(solicitudes = listOf(solC, ajena, solB, sesionVieja, solA))

        val estado = estadoPagos(EstadoSalon.ConMesas(listOf(mesa3, mesa1, mesa2)), cobros)

        assertEquals(
            EstadoPagos.ConMesas(
                listOf(
                    // En el orden de la lista de Cobros: C llegó antes que A.
                    MesaDePagos(1, 11, listOf(solC, solA)),
                    MesaDePagos(2, 12, emptyList()),
                    MesaDePagos(3, 13, listOf(solB))
                )
            ),
            estado
        )
        assertEquals(3, estado.cantidadDeSolicitudes)
    }

    @Test
    fun `HU-06_c2 · las de MercadoPago no aparecen ni cuentan, por method o por mp-`() {
        val porMetodo = solicitud("sol-m", mesa = 1, sesion = 11, metodo = "Mercadopago")
        val porId = solicitud("mp-12-34-1700000000", mesa = 1, sesion = 11, metodo = "POS")
        val mpx = solicitud("mpx-1", mesa = 1, sesion = 11, metodo = "POS")
        val cobros = EstadoDeCobros(solicitudes = listOf(porMetodo, solA, porId, mpx))

        val estado = estadoPagos(EstadoSalon.ConMesas(listOf(mesa1)), cobros)

        assertEquals(
            EstadoPagos.ConMesas(listOf(MesaDePagos(1, 11, listOf(solA, mpx)))),
            estado
        )
        assertEquals(2, estado.cantidadDeSolicitudes)
    }

    @Test
    fun `HU-06_h7 · la solicitud sin comensal identificado se ve y cuenta`() {
        val guest = solicitud("sol-g", mesa = 3, sesion = 13, userId = "guest", nombre = "Otro")
        val estado = estadoPagos(
            EstadoSalon.ConMesas(listOf(mesa3)),
            EstadoDeCobros(solicitudes = listOf(guest))
        )

        assertEquals(EstadoPagos.ConMesas(listOf(MesaDePagos(3, 13, listOf(guest)))), estado)
        assertEquals(1, estado.cantidadDeSolicitudes)
    }

    @Test
    fun `HU-06_h4 · la mesa que sale de Salón se lleva sus solicitudes, aunque T06 las traiga`() {
        val solB = solicitud("sol-b", mesa = 2, sesion = 12)
        val cobros = EstadoDeCobros(solicitudes = listOf(solA, solB))
        // Control positivo: con las dos mesas, se ven y cuentan las dos.
        assertEquals(
            2,
            estadoPagos(EstadoSalon.ConMesas(listOf(mesa1, mesa2)), cobros).cantidadDeSolicitudes
        )

        val estado = estadoPagos(EstadoSalon.ConMesas(listOf(mesa2)), cobros)

        assertEquals(EstadoPagos.ConMesas(listOf(MesaDePagos(2, 12, listOf(solB)))), estado)
        assertEquals(1, estado.cantidadDeSolicitudes)
    }

    @Test
    fun `Pagos · con datos y una T06 que después falló, se conservan las solicitudes`() {
        // errorSinDatos solo cuenta sin solicitudes: con datos, la pantalla los conserva.
        val estado = estadoPagos(
            EstadoSalon.ConMesas(listOf(mesa1)),
            EstadoDeCobros(solicitudes = listOf(solA), errorSinDatos = true)
        )

        assertEquals(EstadoPagos.ConMesas(listOf(MesaDePagos(1, 11, listOf(solA)))), estado)
    }

    // ---------- cantidadDeSolicitudes ----------

    @Test
    fun `HU-06_h1 · el conteo es la suma de las solicitudes de todas las tarjetas`() {
        val estado = EstadoPagos.ConMesas(
            listOf(
                MesaDePagos(1, 11, listOf(solA, solicitud("sol-b", 1, 11))),
                MesaDePagos(2, 12, emptyList()),
                MesaDePagos(4, 14, listOf(solicitud("sol-d", 4, 14)))
            )
        )

        assertEquals(3, estado.cantidadDeSolicitudes)
        assertEquals(0, EstadoPagos.ConMesas(emptyList()).cantidadDeSolicitudes)
        assertEquals(0, EstadoPagos.Cargando.cantidadDeSolicitudes)
        assertEquals(0, EstadoPagos.Error.cantidadDeSolicitudes)
        assertEquals(0, EstadoPagos.SinMesas.cantidadDeSolicitudes)
    }
}
