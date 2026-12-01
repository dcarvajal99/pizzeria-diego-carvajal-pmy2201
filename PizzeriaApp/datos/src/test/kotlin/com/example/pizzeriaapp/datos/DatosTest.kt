package com.example.pizzeriaapp.datos

import com.example.pizzeriaapp.datos.logica.Carga
import com.example.pizzeriaapp.datos.logica.EtapaCarga
import com.example.pizzeriaapp.datos.logica.Inventario
import com.example.pizzeriaapp.datos.logica.RepositorioPizzeria
import com.example.pizzeriaapp.datos.logica.ResumenPizzeria
import com.example.pizzeriaapp.datos.logica.crearPizzeriaDeEjemplo
import com.example.pizzeriaapp.datos.modelo.Categoria
import com.example.pizzeriaapp.datos.modelo.Cliente
import com.example.pizzeriaapp.datos.modelo.Combo
import com.example.pizzeriaapp.datos.modelo.EstadoPedido
import com.example.pizzeriaapp.datos.modelo.IngredienteAdicional
import com.example.pizzeriaapp.datos.modelo.ItemPedido
import com.example.pizzeriaapp.datos.modelo.Pedido
import com.example.pizzeriaapp.datos.modelo.Pizza
import com.example.pizzeriaapp.datos.modelo.PizzaEspecial
import com.example.pizzeriaapp.datos.modelo.TotalesPedido
import com.example.pizzeriaapp.datos.modelo.promocion
import com.example.pizzeriaapp.utilidades.Resultado
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

// currentTime (tiempo virtual de runTest) es experimental en kotlinx-coroutines-test.
@OptIn(ExperimentalCoroutinesApi::class)
class DatosTest {
    private val fueraDePromocion = LocalDate.of(2026, 1, 15)

    private fun cliente(nombre: String = "Ana", correo: String = "ana@example.com") =
        Cliente(nombre, "+56 (912) 345-6789", correo, "Central 100", 9)

    private fun pizza(nombre: String = "Pizza", precio: Int = 1000) = Pizza(nombre, precio, listOf("Masa", "Queso", "Queso"))

    private fun pedido(cantidad: Int = 1, id: Int = 1, comprador: Cliente = cliente()) =
        Pedido(id, comprador, listOf(ItemPedido(pizza(), cantidad)), fecha = fueraDePromocion)

    /** El repositorio usa el mismo despachador de prueba que runTest, sin hilos reales. */
    private fun TestScope.repositorio(latencia: Duration = Duration.ZERO) =
        RepositorioPizzeria(crearPizzeriaDeEjemplo(), StandardTestDispatcher(testScheduler), latencia) { fueraDePromocion }

    // ---------- Lógica de las semanas 1 a 4 ----------
    @Test
    fun descuentoPorVolumenSoloAlSuperarTresPizzas() {
        assertEquals(TotalesPedido(3000, 0, 0, 0, 570, 3570), pedido(3).calcularTotal())
        assertEquals(TotalesPedido(4000, 0, 400, 0, 684, 4284), pedido(4).calcularTotal())
    }

    @Test
    fun anotacionPromocionableSeLeeConReflection() {
        assertEquals(15, PizzaEspecial("Especial", 10_000, listOf("Masa")).promocion()?.porcentaje)
        assertEquals(20, Combo("Combo", 10_000, listOf(pizza())).promocion()?.porcentaje)
        assertNull(pizza().promocion())
    }

    @Test
    fun sumaDePedidosAgrupaProductosYRecalculaDescuentos() {
        val combinado = pedido(2, id = 1) + pedido(2, id = 2, comprador = cliente("ANA", "ANA@EXAMPLE.COM"))
        assertEquals(listOf(ItemPedido(pizza(), 4)), combinado.items)
        assertEquals(400, combinado.calcularTotal().descuentoVolumen)
    }

    @Test
    fun igualdadDeProductosYClientes() {
        assertEquals(pizza("Margarita", 1000), pizza("MARGARITA", 2000))
        assertNotEquals(pizza("Pepperoni"), IngredienteAdicional("Pepperoni", 500, "Pepperoni"))
        assertEquals(2, setOf(cliente(), cliente("ANA"), cliente("Luis", "luis@example.com")).size)
    }

    @Test
    fun inventarioDevuelveFaltantesSinDescontar() {
        val inventario = Inventario(mapOf("Masa" to 10, "Queso" to 1))
        val nuevo = pedido()
        val resultado = inventario.prepararPedido(nuevo)
        assertFalse(resultado.aceptado)
        assertEquals(mapOf("Queso" to 1), resultado.faltantes)
        assertEquals(EstadoPedido.RECHAZADO, nuevo.estado)
    }

    @Test
    fun datosDeEjemploConservanLosTotalesDeLaSemana3() {
        val pizzeria = crearPizzeriaDeEjemplo()
        assertEquals(35_774, pizzeria.buscarPedido(1)?.calcularTotal()?.total)
        assertEquals(29_254, pizzeria.buscarPedido(3)?.calcularTotal()?.total)
        assertEquals("Luis Soto", pizzeria.ultimoCliente?.nombre)
    }

    // ---------- Repositorio con coroutines (semana 5) ----------
    @Test
    fun resumenInicialCuentaClientesPedidosYUltimoCliente() = runTest {
        assertEquals(ResumenPizzeria(2, 2, "Luis Soto"), repositorio().obtenerDatos().resumen)
    }

    @Test
    fun registrarClienteActualizaElResumen() = runTest {
        val repositorio = repositorio()
        val resultado = repositorio.registrarCliente("Diego Carvajal", "Diego@DuocUC.cl", "56 912 345 6789", "")
        assertTrue(resultado is Resultado.Exito)
        val datos = repositorio.obtenerDatos()
        assertEquals(ResumenPizzeria(3, 2, "Diego Carvajal"), datos.resumen)
        assertEquals("diego@duocuc.cl", datos.clientes.last().correo)
        assertEquals("+56 (912) 345-6789", datos.clientes.last().telefono)
    }

    @Test
    fun registrarClienteAceptaUnCelularChileno() = runTest {
        val repositorio = repositorio()
        val resultado = repositorio.registrarCliente("Juan Pérez", "juan@gmail.com", "+56 9 1234 5678", "")
        assertEquals("+56 9 1234 5678", (resultado as Resultado.Exito).valor.telefono)
        assertEquals(ResumenPizzeria(3, 2, "Juan Pérez"), repositorio.obtenerDatos().resumen)
    }

    @Test
    fun registrarClienteRechazaDatosInvalidosYDuplicados() = runTest {
        val repositorio = repositorio()
        assertEquals(
            Resultado.Error("Usa el formato nombre@dominio.com."),
            repositorio.registrarCliente("Diego", "diego@duoc", "56 912 345 6789", ""),
        )
        assertTrue(repositorio.registrarCliente("Diego", "diego@duoc.cl", "123", "") is Resultado.Error)
        assertTrue(repositorio.registrarCliente(" ", "diego@duoc.cl", "56 912 345 6789", "") is Resultado.Error)
        val duplicado = repositorio.registrarCliente("ANA PÉREZ", "ana@pizzeria.cl", "56 900 000 0000", "")
        assertEquals(Resultado.Error("Ana Pérez ya está registrado con ese correo."), duplicado)
        assertEquals(ResumenPizzeria(2, 2, "Luis Soto"), repositorio.obtenerDatos().resumen)
    }

    @Test
    fun registrarPedidoSumaUnPedidoConNumeroNuevo() = runTest {
        val repositorio = repositorio()
        val datos = repositorio.obtenerDatos()
        val margarita = datos.carta.first { it.nombre == "Margarita" && it.categoria == Categoria.PIZZA }
        val resultado = repositorio.registrarPedido(datos.clientes.first(), margarita, 2)
        assertEquals(4, (resultado as Resultado.Exito).valor.id)
        assertEquals(3, repositorio.obtenerDatos().resumen.totalPedidos)
        assertTrue(repositorio.registrarPedido(datos.clientes.first(), margarita, 0) is Resultado.Error)
        assertEquals(3, repositorio.obtenerDatos().resumen.totalPedidos)
    }

    // ---------- Carga por etapas con latencia simulada (semana 6) ----------
    @Test
    fun cargarDatosInformaCadaEtapaYTerminaConLosDatos() = runTest {
        val cargas = repositorio(latencia = 400.milliseconds).cargarDatos().toList()
        assertEquals(EtapaCarga.entries.map { Carga.Avance(it) }, cargas.dropLast(1))
        val datos = (cargas.last() as Carga.Lista).datos
        assertEquals(ResumenPizzeria(2, 2, "Luis Soto"), datos.resumen)
        assertEquals(2, datos.clientes.size)
        // Cada una de las 4 etapas espera la latencia simulada (tiempo virtual de runTest).
        assertEquals(1_600L, currentTime)
    }

    @Test
    fun etapasDeCargaAvanzanHastaCompletar() {
        assertEquals(listOf(1, 2, 3, 4), EtapaCarga.entries.map { it.numero })
        assertEquals(listOf(0.25f, 0.5f, 0.75f, 1f), EtapaCarga.entries.map { it.fraccion })
    }

    @Test
    fun registrarEsperaLaLatenciaYObtenerDatosNo() = runTest {
        val repositorio = repositorio(latencia = 400.milliseconds)
        repositorio.registrarCliente("Juan Pérez", "juan@gmail.com", "9 1234 5678", "")
        assertEquals(400L, currentTime)
        assertEquals(ResumenPizzeria(3, 2, "Juan Pérez"), repositorio.obtenerDatos().resumen)
        assertEquals(400L, currentTime)
    }
}
