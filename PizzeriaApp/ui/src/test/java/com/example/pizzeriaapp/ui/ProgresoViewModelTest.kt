package com.example.pizzeriaapp.ui

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import com.example.pizzeriaapp.datos.logica.RepositorioPizzeria
import com.example.pizzeriaapp.datos.logica.ResumenPizzeria
import com.example.pizzeriaapp.datos.logica.crearPizzeriaDeEjemplo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import kotlin.time.Duration.Companion.milliseconds

/**
 * Semana 6: el LiveData publica un [Progreso] mientras se cargan o guardan datos, y lo quita al
 * terminar. El tiempo es virtual: la latencia simulada de 400 ms no hace esperar a la prueba.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ProgresoViewModelTest {
    @get:Rule
    val reglaLiveData = InstantTaskExecutorRule()

    private val despachador = StandardTestDispatcher()

    @Before
    fun preparar() = Dispatchers.setMain(despachador)

    @After
    fun limpiar() = Dispatchers.resetMain()

    private fun viewModel() = PizzeriaViewModel(
        RepositorioPizzeria(crearPizzeriaDeEjemplo(), despachador, latencia = 400.milliseconds) { LocalDate.of(2026, 1, 15) },
    ).also { it.cargarDatosIniciales() }

    private val PizzeriaViewModel.progreso: Progreso? get() = estado.value?.progreso

    @Test
    fun cargaInicialMuestraCargandoDatosPorEtapas() = runTest(despachador) {
        val viewModel = viewModel()
        // Desde el mismo instante en que se pide la carga, antes de que la coroutine empiece.
        assertEquals(Progreso(TITULO_CARGA_INICIAL), viewModel.progreso)
        runCurrent()
        assertEquals(Progreso("Cargando datos...", "Paso 1 de 4 · Leyendo clientes", 0.25f), viewModel.progreso)
        advanceTimeBy(400)
        runCurrent()
        assertEquals(Progreso("Cargando datos...", "Paso 2 de 4 · Leyendo la carta", 0.5f), viewModel.progreso)
        advanceUntilIdle()
        assertNull(viewModel.progreso)
        assertEquals(ResumenPizzeria(2, 2, "Luis Soto"), viewModel.estado.value?.datos?.resumen)
    }

    @Test
    fun laCargaInicialNoSeRepiteAlVolverAPedirla() = runTest(despachador) {
        val viewModel = viewModel()
        advanceUntilIdle()
        // Por ejemplo, al rotar la pantalla: el ViewModel ya tiene los datos y no vuelve a cargar.
        viewModel.cargarDatosIniciales()
        assertNull(viewModel.progreso)
        assertEquals(ResumenPizzeria(2, 2, "Luis Soto"), viewModel.estado.value?.datos?.resumen)
    }

    @Test
    fun actualizarResumenMuestraGenerandoResumenYAvisaAlTerminar() = runTest(despachador) {
        val viewModel = viewModel()
        advanceUntilIdle()
        viewModel.actualizarResumen()
        assertEquals("Generando resumen...", viewModel.progreso?.titulo)
        advanceTimeBy(1_200)
        runCurrent()
        assertEquals(Progreso("Generando resumen...", "Paso 4 de 4 · Calculando el resumen", 1f), viewModel.progreso)
        advanceUntilIdle()
        assertNull(viewModel.progreso)
        assertEquals("Resumen actualizado.", viewModel.estado.value?.mensaje?.texto)
    }

    @Test
    fun registrarClienteMuestraRegistrandoMientrasGuarda() = runTest(despachador) {
        val viewModel = viewModel()
        advanceUntilIdle()
        viewModel.registrarCliente("Juan Pérez", "juan@gmail.com", "9 1234 5678", "")
        assertEquals(Progreso("Registrando cliente..."), viewModel.progreso)
        advanceTimeBy(399)
        runCurrent()
        assertNotNull(viewModel.progreso)
        advanceUntilIdle()
        assertNull(viewModel.progreso)
        assertEquals(ResumenPizzeria(3, 2, "Juan Pérez"), viewModel.estado.value?.datos?.resumen)
    }

    @Test
    fun registrarPedidoMuestraRegistrandoPedido() = runTest(despachador) {
        val viewModel = viewModel()
        advanceUntilIdle()
        val datos = viewModel.estado.value?.datos ?: error("Sin datos")
        viewModel.registrarPedido(datos.clientes.first(), datos.carta.first(), 1)
        assertEquals(Progreso("Registrando pedido..."), viewModel.progreso)
        advanceUntilIdle()
        assertNull(viewModel.progreso)
        assertEquals(3, viewModel.estado.value?.datos?.resumen?.totalPedidos)
    }

    @Test
    fun mientrasHayProgresoNoSeIniciaOtraOperacion() = runTest(despachador) {
        val viewModel = viewModel()
        var registrado: Boolean? = null
        // La carga inicial sigue en curso: el registro se rechaza de inmediato y no se guarda.
        viewModel.registrarCliente("Juan Pérez", "juan@gmail.com", "9 1234 5678", "") { registrado = it }
        assertEquals(false, registrado)
        assertEquals(TITULO_CARGA_INICIAL, viewModel.progreso?.titulo)
        advanceUntilIdle()
        assertEquals(2, viewModel.estado.value?.datos?.resumen?.totalClientes)
    }
}
