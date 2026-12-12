// S-008 · Prueba visual (DP-106): una captura por cada @Preview de la app, comparada sin tolerancia
// con su referencia de src/test/capturas/. Con una captura que no está o que cambió, falla.
// Change tk-09-ordenes (TK-09): un @Preview con widthDp o heightDp mayor que 960 × 600 dp (los de
// "Órdenes" a 1280 × 800 dp, DP-148) se captura a su tamaño: una regla le cambia los calificadores a
// Robolectric antes de que se abra la actividad. Los de 960 × 600 dp, o sin tamaño, siguen con la
// configuración de la clase, así ninguna referencia que ya existe cambia.
package com.tabbie.waiter.comun.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.dropbox.differ.SimpleImageComparator
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import sergio.sastre.composable.preview.scanner.android.AndroidComposablePreviewScanner
import sergio.sastre.composable.preview.scanner.android.AndroidPreviewInfo
import sergio.sastre.composable.preview.scanner.core.preview.ComposablePreview

internal const val CARPETA_DE_CAPTURAS = "src/test/capturas"

/** El lienzo de la clase (DP-106): el de casi todos los @Preview. */
private const val ANCHO_BASE_DP = 960
private const val ALTO_BASE_DP = 600

/**
 * Todos los @Preview de la app. Ordenados: el runner los vuelve a buscar para cada test y elige por
 * posición, así que el orden tiene que ser siempre el mismo.
 */
internal fun previewsDeLaApp(): List<ComposablePreview<AndroidPreviewInfo>> =
    AndroidComposablePreviewScanner()
        .scanPackageTrees("com.tabbie.waiter")
        .getPreviews()
        .sortedBy { it.methodName }

/**
 * Los calificadores de Robolectric para un @Preview de [anchoDp] × [altoDp] (0 o menos, sin tamaño),
 * o null si entra en el lienzo de la clase y se captura con su configuración.
 */
internal fun calificadoresPara(anchoDp: Int, altoDp: Int): String? {
    val ancho = maxOf(anchoDp, ANCHO_BASE_DP)
    val alto = maxOf(altoDp, ALTO_BASE_DP)
    if (ancho == ANCHO_BASE_DP && alto == ALTO_BASE_DP) return null
    return "w${ancho}dp-h${alto}dp-land-tvdpi"
}

@OptIn(ExperimentalRoborazziApi::class)
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w960dp-h600dp-land-tvdpi")
class CapturasTest(
    private val nombre: String,
    private val preview: ComposablePreview<AndroidPreviewInfo>
) {
    /** Antes de abrir la actividad, la pantalla del tamaño del @Preview, si es más grande. */
    private val tamanoDelPreview = object : TestWatcher() {
        override fun starting(description: Description) {
            val info = preview.previewInfo
            calificadoresPara(info.widthDp, info.heightDp)?.let {
                RuntimeEnvironment.setQualifiers(it)
            }
        }
    }

    val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val reglas: RuleChain = RuleChain.outerRule(tamanoDelPreview).around(compose)

    // Sin tolerancia: un solo píxel distinto es un fallo. Las imágenes de la diferencia van a
    // build/, no a la carpeta de las referencias, que se versiona.
    private val opciones = RoborazziOptions(
        compareOptions = RoborazziOptions.CompareOptions(
            outputDirectoryPath = "build/outputs/roborazzi",
            changeThreshold = 0F,
            imageComparator = SimpleImageComparator(maxDistance = 0F)
        )
    )

    @Test
    fun captura() {
        // Reloj parado en el mismo instante: los indicadores circulares salen siempre igual.
        compose.mainClock.autoAdvance = false
        compose.setContent { preview() }
        compose.mainClock.advanceTimeBy(500)

        val archivo = "$CARPETA_DE_CAPTURAS/$nombre.png"
        // Los que ocupan la pantalla (los diálogos) abren otra ventana: se captura todo.
        if (preview.previewInfo.heightDp > 0) {
            captureScreenRoboImage(archivo, opciones)
        } else {
            compose.onNode(isRoot()).captureRoboImage(archivo, opciones)
        }
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun previews(): List<Array<Any>> = previewsDeLaApp().map { arrayOf(it.methodName, it) }
    }
}
