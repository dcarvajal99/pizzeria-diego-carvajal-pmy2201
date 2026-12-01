package com.example.pizzeriaapp.ui

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import com.example.pizzeriaapp.datos.logica.RepositorioPizzeria
import com.example.pizzeriaapp.datos.logica.ResumenPizzeria
import com.example.pizzeriaapp.datos.logica.crearPizzeriaDeEjemplo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

/** Verifica que el LiveData del ViewModel publica los cambios que la pantalla dibuja. */
@OptIn(ExperimentalCoroutinesApi::class)
class PizzeriaViewModelTest {
    // LiveData publica sus valores de inmediato, sin el hilo principal de Android.
    @get:Rule
    val reglaLiveData = InstantTaskExecutorRule()

    private val despachador = UnconfinedTestDispatcher()

    @Before
    fun preparar() = Dispatchers.setMain(despachador)

    @After
    fun limpiar() = Dispatchers.resetMain()

    private fun viewModel() = PizzeriaViewModel(
        RepositorioPizzeria(crearPizzeriaDeEjemplo(), despachador) { LocalDate.of(2026, 1, 15) },
    ).also { it.cargarDatosIniciales() }

    @Test
    fun cargaElResumenInicial() {
        val estado = viewModel().estado.value
        assertEquals(ResumenPizzeria(2, 2, "Luis Soto"), estado?.datos?.resumen)
        assertFalse(estado?.ocupado ?: true)
    }

    @Test
    fun registrarClienteActualizaElResumenYAvisaExito() {
        val viewModel = viewModel()
        var registrado = false
        viewModel.registrarCliente("Diego Carvajal", "diego@duocuc.cl", "56 912 345 6789", "") { registrado = it }
        val estado = viewModel.estado.value
        assertTrue(registrado)
        assertEquals(ResumenPizzeria(3, 2, "Diego Carvajal"), estado?.datos?.resumen)
        assertEquals("Cliente Diego Carvajal registrado.", estado?.mensaje?.texto)
        assertFalse(estado?.mensaje?.esError ?: true)
    }

    @Test
    fun registraClienteConCelularChileno() {
        val viewModel = viewModel()
        viewModel.registrarCliente("Juan Pérez", "juan@gmail.com", "+56 9 1234 5678", "")
        assertEquals(ResumenPizzeria(3, 2, "Juan Pérez"), viewModel.estado.value?.datos?.resumen)
    }

    @Test
    fun avisosRepetidosTienenIdentificadorDistinto() {
        val viewModel = viewModel()
        viewModel.registrarCliente("Diego", "sin-arroba", "56 912 345 6789", "")
        val primero = viewModel.estado.value?.mensaje
        viewModel.registrarCliente("Diego", "sin-arroba", "56 912 345 6789", "")
        val segundo = viewModel.estado.value?.mensaje
        assertEquals(primero?.texto, segundo?.texto)
        assertTrue((segundo?.id ?: 0) > (primero?.id ?: 0))
    }

    @Test
    fun mensajeResumenUsaSingularYPlural() {
        assertEquals("Hay 3 clientes registrados y 2 pedidos realizados.", mensajeResumen(ResumenPizzeria(3, 2, "Ana")))
        assertEquals("Hay 1 cliente registrado y 1 pedido realizado.", mensajeResumen(ResumenPizzeria(1, 1, "Ana")))
    }

    @Test
    fun registrarPedidoAumentaLosPedidos() {
        val viewModel = viewModel()
        val datos = viewModel.estado.value?.datos ?: error("Sin datos")
        viewModel.registrarPedido(datos.clientes.last(), datos.carta.first(), 2)
        val estado = viewModel.estado.value
        assertEquals(3, estado?.datos?.resumen?.totalPedidos)
        assertEquals("Pedido #4 registrado para Luis Soto.", estado?.mensaje?.texto)
    }

    @Test
    fun datoInvalidoMuestraErrorYNoCambiaElResumen() {
        val viewModel = viewModel()
        var registrado = true
        viewModel.registrarCliente("Diego", "sin-arroba", "56 912 345 6789", "") { registrado = it }
        val estado = viewModel.estado.value
        assertFalse(registrado)
        assertTrue(estado?.mensaje?.esError ?: false)
        assertEquals(ResumenPizzeria(2, 2, "Luis Soto"), estado?.datos?.resumen)
    }

    /** Semana 6: al rotar, la pantalla no debe volver a mostrar un aviso que ya se vio. */
    @Test
    fun mensajeMostradoSeDescartaSinBorrarUnoMasNuevo() {
        val viewModel = viewModel()
        viewModel.registrarCliente("Diego", "sin-arroba", "56 912 345 6789", "")
        val primero = viewModel.estado.value?.mensaje ?: error("Sin mensaje")
        viewModel.mensajeMostrado(primero.id)
        assertEquals(null, viewModel.estado.value?.mensaje)

        viewModel.registrarCliente("Diego", "sin-arroba", "56 912 345 6789", "")
        val segundo = viewModel.estado.value?.mensaje ?: error("Sin mensaje")
        // Confirmar un aviso antiguo no borra el que todavía no se ha mostrado.
        viewModel.mensajeMostrado(primero.id)
        assertEquals(segundo, viewModel.estado.value?.mensaje)
    }
}
