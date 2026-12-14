// Change tk-04-app-base (TK-04) · ViewModel del inicio de sesión, con el repositorio en MockK,
// Turbine y el Dispatcher principal reemplazado por uno de prueba.
// Change tk-11-inicio-de-sesion (TK-11) · Reescrito sobre el formulario de design D6 (DP-183): el
// EstadoInicioDeSesion sellado de TK-04 desaparece y el ViewModel expone FormularioDeInicio (email,
// contraseña, envío y aviso). Se conserva lo que probaba TK-04: el envío pasa por "enviando" y
// termina en el aviso de cada resultado; un segundo toque mientras envía no vuelve a llamar; tras un
// error no se reintenta solo (RNF-6, 0007) y el mozo sí puede volver a intentar.
// Cubre los scenarios HU-01.c1 (Iniciada: sin aviso), HU-01.c2 (NO_ES_MOZO con los dos campos
// vacíos), HU-01.h1 (DATOS_INCORRECTOS con los campos como estaban) y HU-01.h2 (SIN_CONEXION con los
// campos como estaban y sin reintento), el error genérico, el email sin espacios a los lados, los
// bordes de "Entrar" (email "" y "  " frente a "a"; contraseña "" frente a "a") y el toString del
// formulario sin la contraseña.
package com.tabbie.waiter.sesion

import app.cash.turbine.test
import com.tabbie.waiter.DatosDePrueba
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class InicioDeSesionViewModelTest {
    private val despachador = StandardTestDispatcher()
    private val repositorio = mockk<RepositorioDeSesion>()
    private val email = "lucia@example.com"
    private val contrasena = DatosDePrueba.CONTRASENA_SINTETICA

    @Before
    fun reemplazarMain() {
        Dispatchers.setMain(despachador)
    }

    @After
    fun restaurarMain() {
        Dispatchers.resetMain()
    }

    /** El repositorio tarda un segundo de tiempo virtual y devuelve [resultados] en orden. */
    private fun repositorioResponde(vararg resultados: ResultadoInicioDeSesion) {
        val pendientes = resultados.toMutableList()
        coEvery { repositorio.iniciarSesion(any(), any()) } coAnswers {
            delay(1_000)
            pendientes.removeAt(0)
        }
    }

    private fun conLosCampos(
        email: String = this.email,
        contrasena: String = this.contrasena
    ): InicioDeSesionViewModel {
        val viewModel = InicioDeSesionViewModel(repositorio)
        viewModel.alCambiarEmail(email)
        viewModel.alCambiarContrasena(contrasena)
        return viewModel
    }

    /**
     * Escribe los dos campos, toca "Entrar" y comprueba que pasa por "enviando" con los mismos
     * campos y termina en [esperado], con una sola llamada al repositorio.
     */
    private fun alTerminar(
        resultado: ResultadoInicioDeSesion,
        esperado: FormularioDeInicio
    ): TestResult = runTest {
        repositorioResponde(resultado)
        val viewModel = conLosCampos()

        viewModel.formulario.test {
            assertEquals(FormularioDeInicio(email = email, contrasena = contrasena), awaitItem())
            viewModel.entrar()
            val enviando = awaitItem()
            assertEquals(
                FormularioDeInicio(email = email, contrasena = contrasena, enviando = true),
                enviando
            )
            assertFalse(enviando.puedeEntrar)
            cancelAndIgnoreRemainingEvents()
        }
        advanceUntilIdle()

        assertEquals(esperado, viewModel.formulario.value)
        coVerify(exactly = 1) { repositorio.iniciarSesion(email, contrasena) }
    }

    // ---------- Un resultado por scenario ----------

    @Test
    fun `HU-01_c1 · iniciada · termina sin enviar, sin aviso y con los campos como estaban`() =
        alTerminar(
            ResultadoInicioDeSesion.Iniciada,
            FormularioDeInicio(email = email, contrasena = contrasena)
        )

    @Test
    fun `HU-01_h1 · rechazada · aviso DATOS_INCORRECTOS con los campos como estaban`() = alTerminar(
        ResultadoInicioDeSesion.Rechazada,
        FormularioDeInicio(
            email = email,
            contrasena = contrasena,
            aviso = AvisoDeInicio.DATOS_INCORRECTOS
        )
    )

    @Test
    fun `HU-01_h2 · sin conexión · aviso SIN_CONEXION con los campos como estaban`() = alTerminar(
        ResultadoInicioDeSesion.SinConexion,
        FormularioDeInicio(
            email = email,
            contrasena = contrasena,
            aviso = AvisoDeInicio.SIN_CONEXION
        )
    )

    @Test
    fun `HU-01_c2 · no es mozo · aviso NO_ES_MOZO con los dos campos vacíos`() = alTerminar(
        ResultadoInicioDeSesion.NoEsMozo,
        FormularioDeInicio(email = "", contrasena = "", aviso = AvisoDeInicio.NO_ES_MOZO)
    )

    @Test
    fun `Inicio de sesión · fallida · aviso ERROR con los campos como estaban`() = alTerminar(
        ResultadoInicioDeSesion.Fallida,
        FormularioDeInicio(email = email, contrasena = contrasena, aviso = AvisoDeInicio.ERROR)
    )

    // ---------- Lo que se manda ----------

    @Suppress("ktlint:standard:max-line-length")
    @Test
    fun `HU-01_c1 · manda el email sin espacios a los lados y la contraseña tal cual`() = runTest {
        repositorioResponde(ResultadoInicioDeSesion.Iniciada)
        val conEspacios = " clave con espacios "
        val viewModel = conLosCampos(email = "  a@example.com ", contrasena = conEspacios)

        viewModel.entrar()
        advanceUntilIdle()

        coVerify(exactly = 1) { repositorio.iniciarSesion("a@example.com", conEspacios) }
    }

    // ---------- RNF-6: sin repetir ----------

    @Test
    fun `RNF-6 · enviando · un segundo toque no vuelve a llamar`() = runTest {
        repositorioResponde(ResultadoInicioDeSesion.Iniciada, ResultadoInicioDeSesion.Iniciada)
        val viewModel = conLosCampos()

        viewModel.entrar()
        runCurrent()
        assertTrue(viewModel.formulario.value.enviando)
        viewModel.entrar()
        runCurrent()
        advanceUntilIdle()

        coVerify(exactly = 1) { repositorio.iniciarSesion(any(), any()) }
        assertFalse(viewModel.formulario.value.enviando)
    }

    @Test
    fun `RNF-6 · sin conexión · no vuelve a intentar solo`() = runTest {
        repositorioResponde(ResultadoInicioDeSesion.SinConexion, ResultadoInicioDeSesion.Iniciada)
        val viewModel = conLosCampos()

        viewModel.entrar()
        advanceUntilIdle()

        coVerify(exactly = 1) { repositorio.iniciarSesion(any(), any()) }
        assertEquals(AvisoDeInicio.SIN_CONEXION, viewModel.formulario.value.aviso)
    }

    @Test
    fun `RNF-6 · error · el mozo puede volver a tocar Entrar`() = runTest {
        repositorioResponde(ResultadoInicioDeSesion.Fallida, ResultadoInicioDeSesion.Iniciada)
        val viewModel = conLosCampos()

        viewModel.entrar()
        advanceUntilIdle()
        assertEquals(AvisoDeInicio.ERROR, viewModel.formulario.value.aviso)
        viewModel.entrar()
        advanceUntilIdle()

        coVerify(exactly = 2) { repositorio.iniciarSesion(email, contrasena) }
        assertEquals(
            FormularioDeInicio(email = email, contrasena = contrasena),
            viewModel.formulario.value
        )
    }

    // ---------- Bordes de "Entrar" ----------

    /** Con esos campos, tocar "Entrar" no llama al repositorio ni cambia el formulario. */
    private fun noPuedeEntrar(email: String, contrasena: String): TestResult = runTest {
        repositorioResponde(ResultadoInicioDeSesion.Iniciada)
        val viewModel = conLosCampos(email = email, contrasena = contrasena)
        val antes = viewModel.formulario.value

        assertFalse(antes.puedeEntrar)
        viewModel.entrar()
        advanceUntilIdle()

        coVerify(exactly = 0) { repositorio.iniciarSesion(any(), any()) }
        assertEquals(antes, viewModel.formulario.value)
    }

    /** Con esos campos, tocar "Entrar" llama al repositorio una vez. */
    private fun puedeEntrar(email: String, contrasena: String): TestResult = runTest {
        repositorioResponde(ResultadoInicioDeSesion.Iniciada)
        val viewModel = conLosCampos(email = email, contrasena = contrasena)

        assertTrue(viewModel.formulario.value.puedeEntrar)
        viewModel.entrar()
        advanceUntilIdle()

        coVerify(exactly = 1) { repositorio.iniciarSesion(email, contrasena) }
    }

    @Test
    fun `Entrar · borde del email · vacío no puede`() = noPuedeEntrar(email = "", contrasena = "a")

    @Test
    fun `Entrar · borde del email · en blanco no puede`() =
        noPuedeEntrar(email = "  ", contrasena = "a")

    @Test
    fun `Entrar · borde del email · una letra puede`() = puedeEntrar(email = "a", contrasena = "a")

    @Test
    fun `Entrar · borde de la contraseña · vacía no puede`() =
        noPuedeEntrar(email = "a", contrasena = "")

    @Test
    fun `Entrar · borde de la contraseña · una letra puede`() =
        puedeEntrar(email = "a", contrasena = "a")

    @Test
    fun `Entrar · el formulario dice si puede entrar en cada borde y mientras envía`() {
        assertFalse(FormularioDeInicio(email = "", contrasena = "a").puedeEntrar)
        assertFalse(FormularioDeInicio(email = "  ", contrasena = "a").puedeEntrar)
        assertTrue(FormularioDeInicio(email = "a", contrasena = "a").puedeEntrar)
        assertFalse(FormularioDeInicio(email = "a", contrasena = "").puedeEntrar)
        assertFalse(FormularioDeInicio(email = "a", contrasena = "a", enviando = true).puedeEntrar)
    }

    // ---------- PA-6 ----------

    @Test
    fun `PA-6 · el formulario pasado a texto no tiene la contraseña`() {
        val formulario = FormularioDeInicio(email = email, contrasena = contrasena)

        val texto = formulario.toString()

        assertFalse("toString() muestra la contraseña", texto.contains(contrasena))
        // Control positivo: la contraseña sí es parte del formulario.
        assertNotEquals(formulario, formulario.copy(contrasena = "otra-$contrasena"))
        assertEquals(contrasena, formulario.contrasena)
    }
}
