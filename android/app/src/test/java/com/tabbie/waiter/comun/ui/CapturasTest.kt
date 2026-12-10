// S-008 · Prueba visual (DP-106): una captura por cada @Preview de la app, comparada sin tolerancia
// con su referencia de src/test/capturas/. Con una captura que no está o que cambió, falla.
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
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import sergio.sastre.composable.preview.scanner.android.AndroidComposablePreviewScanner
import sergio.sastre.composable.preview.scanner.android.AndroidPreviewInfo
import sergio.sastre.composable.preview.scanner.core.preview.ComposablePreview

internal const val CARPETA_DE_CAPTURAS = "src/test/capturas"

/**
 * Todos los @Preview de la app. Ordenados: el runner los vuelve a buscar para cada test y elige por
 * posición, así que el orden tiene que ser siempre el mismo.
 */
internal fun previewsDeLaApp(): List<ComposablePreview<AndroidPreviewInfo>> =
    AndroidComposablePreviewScanner()
        .scanPackageTrees("com.tabbie.waiter")
        .getPreviews()
        .sortedBy { it.methodName }

@OptIn(ExperimentalRoborazziApi::class)
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w960dp-h600dp-land-tvdpi")
class CapturasTest(
    private val nombre: String,
    private val preview: ComposablePreview<AndroidPreviewInfo>
) {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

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
