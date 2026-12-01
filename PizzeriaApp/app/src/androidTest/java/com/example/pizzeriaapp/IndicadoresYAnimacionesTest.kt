package com.example.pizzeriaapp

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.pizzeriaapp.datos.logica.DatosPizzeria
import com.example.pizzeriaapp.datos.logica.ResumenPizzeria
import com.example.pizzeriaapp.datos.logica.crearPizzeriaDeEjemplo
import com.example.pizzeriaapp.ui.DURACION_CAMBIO_PANTALLA_MS
import com.example.pizzeriaapp.ui.DURACION_FADE_OUT_MS
import com.example.pizzeriaapp.ui.ETIQUETA_AVISO_PROGRESO
import com.example.pizzeriaapp.ui.ETIQUETA_BOTON_ACTUALIZAR
import com.example.pizzeriaapp.ui.ETIQUETA_BOTON_MENU
import com.example.pizzeriaapp.ui.ETIQUETA_CARGA_INICIAL
import com.example.pizzeriaapp.ui.ETIQUETA_RESUMEN
import com.example.pizzeriaapp.ui.EstadoPantalla
import com.example.pizzeriaapp.ui.PantallaPrincipal
import com.example.pizzeriaapp.ui.Progreso
import com.example.pizzeriaapp.ui.Seccion
import com.example.pizzeriaapp.ui.TITULO_CARGA_INICIAL
import com.example.pizzeriaapp.ui.TITULO_GENERAR_RESUMEN
import com.example.pizzeriaapp.ui.TITULO_REGISTRAR_PEDIDO
import com.example.pizzeriaapp.ui.theme.PizzeriaAppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * La pantalla recibe el estado que publicaría el LiveData y se revisa cómo lo dibuja: indicadores
 * de progreso y fundidos. Al controlar el estado y el reloj de Compose, el resultado no depende de
 * cuánto tarde el emulador (la latencia real se prueba aparte, en ProgresoViewModelTest).
 */
@RunWith(AndroidJUnit4::class)
class IndicadoresYAnimacionesTest {
    @get:Rule
    val regla = createComposeRule()

    private val datos: DatosPizzeria = crearPizzeriaDeEjemplo().let { pizzeria ->
        DatosPizzeria(
            ResumenPizzeria(pizzeria.clientes.size, pizzeria.pedidosActivos.size, pizzeria.ultimoCliente?.nombre),
            pizzeria.clientes, pizzeria.carta, pizzeria.pedidosActivos,
        )
    }

    private fun mostrar(inicial: EstadoPantalla): MutableState<EstadoPantalla> {
        val estado = mutableStateOf(inicial)
        regla.setContent {
            PizzeriaAppTheme {
                PantallaPrincipal(
                    estado = estado.value,
                    onActualizarResumen = {},
                    onRegistrarCliente = { _, _, _, _, _ -> },
                    onRegistrarPedido = { _, _, _, _ -> },
                )
            }
        }
        return estado
    }

    @Test
    fun cargaInicialMuestraElMensajeLaEtapaYSuAvance() {
        mostrar(EstadoPantalla(progreso = Progreso(TITULO_CARGA_INICIAL, "Paso 2 de 4 · Leyendo la carta", 0.5f)))
        regla.onNodeWithTag(ETIQUETA_CARGA_INICIAL).assertIsDisplayed()
        regla.onNodeWithText("Cargando datos...").assertIsDisplayed()
        regla.onNodeWithText("Paso 2 de 4 · Leyendo la carta").assertIsDisplayed()
        regla.onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo(0.5f, 0f..1f))).assertIsDisplayed()
        // Sin datos todavía no hay secciones a las que ir: el menú aparece cuando terminan de cargar.
        regla.onNodeWithTag(ETIQUETA_BOTON_MENU).assertDoesNotExist()
    }

    /** Paso 1: al terminar la carga, el indicador hace Fade Out y el inicio entra con Fade In. */
    @Test
    fun alLlegarLosDatosLaCargaSeDesvaneceYElInicioAparece() {
        val estado = mostrar(EstadoPantalla(progreso = Progreso(TITULO_CARGA_INICIAL, "Paso 4 de 4 · Calculando el resumen", 1f)))
        regla.waitForIdle()
        regla.mainClock.autoAdvance = false
        estado.value = EstadoPantalla(datos = datos)
        regla.mainClock.advanceTimeBy(DURACION_FADE_OUT_MS / 2L)
        regla.onNodeWithTag(ETIQUETA_CARGA_INICIAL).assertExists()
        regla.onNodeWithTag(Seccion.INICIO.etiqueta).assertExists()
        regla.mainClock.advanceTimeBy(DURACION_CAMBIO_PANTALLA_MS.toLong())
        regla.onNodeWithTag(ETIQUETA_CARGA_INICIAL).assertDoesNotExist()
        regla.onNodeWithTag(ETIQUETA_RESUMEN).assertIsDisplayed()
        regla.mainClock.autoAdvance = true
        regla.onNodeWithTag(ETIQUETA_BOTON_MENU).assertIsDisplayed()
    }

    @Test
    fun avisoDeProgresoApareceDuranteLaOperacionYBloqueaLosBotones() {
        val estado = mostrar(EstadoPantalla(datos = datos))
        regla.onNodeWithTag(ETIQUETA_AVISO_PROGRESO).assertDoesNotExist()
        regla.onNodeWithTag(ETIQUETA_BOTON_ACTUALIZAR).assertIsEnabled()

        estado.value = estado.value.copy(progreso = Progreso(TITULO_REGISTRAR_PEDIDO))
        regla.onNodeWithTag(ETIQUETA_AVISO_PROGRESO).assertIsDisplayed()
        regla.onNodeWithText(TITULO_REGISTRAR_PEDIDO).assertIsDisplayed()
        regla.onNodeWithTag(ETIQUETA_BOTON_ACTUALIZAR).assertIsNotEnabled()

        estado.value = estado.value.copy(progreso = null)
        regla.onNodeWithTag(ETIQUETA_AVISO_PROGRESO).assertDoesNotExist()
        regla.onNodeWithTag(ETIQUETA_BOTON_ACTUALIZAR).assertIsEnabled()
    }

    @Test
    fun generandoResumenMuestraLaEtapaYElAvance() {
        mostrar(EstadoPantalla(datos = datos, progreso = Progreso(TITULO_GENERAR_RESUMEN, "Paso 3 de 4 · Leyendo pedidos", 0.75f)))
        regla.onNodeWithText("Generando resumen...").assertIsDisplayed()
        regla.onNodeWithText("Paso 3 de 4 · Leyendo pedidos").assertIsDisplayed()
        regla.onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo(0.75f, 0f..1f))).assertIsDisplayed()
    }

    /** El aviso no queda en blanco al irse: conserva su texto mientras hace Fade Out. */
    @Test
    fun avisoConservaSuTextoMientrasSeDesvanece() {
        val estado = mostrar(EstadoPantalla(datos = datos, progreso = Progreso(TITULO_REGISTRAR_PEDIDO)))
        regla.waitForIdle()
        regla.mainClock.autoAdvance = false
        estado.value = estado.value.copy(progreso = null)
        regla.mainClock.advanceTimeBy(DURACION_FADE_OUT_MS / 2L)
        regla.onNodeWithText(TITULO_REGISTRAR_PEDIDO).assertExists()
        regla.mainClock.advanceTimeBy(DURACION_CAMBIO_PANTALLA_MS.toLong())
        regla.onNodeWithTag(ETIQUETA_AVISO_PROGRESO).assertDoesNotExist()
        regla.mainClock.autoAdvance = true
    }
}
