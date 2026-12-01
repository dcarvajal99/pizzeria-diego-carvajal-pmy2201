package com.example.pizzeriaapp.datos.logica

import com.example.pizzeriaapp.datos.modelo.Cliente
import com.example.pizzeriaapp.datos.modelo.ItemPedido
import com.example.pizzeriaapp.datos.modelo.Pedido
import com.example.pizzeriaapp.datos.modelo.Producto
import com.example.pizzeriaapp.utilidades.RANGO_CANTIDAD
import com.example.pizzeriaapp.utilidades.Resultado
import com.example.pizzeriaapp.utilidades.ejecutarSeguro
import com.example.pizzeriaapp.utilidades.formatearTelefono
import com.example.pizzeriaapp.utilidades.normalizarCorreo
import com.example.pizzeriaapp.utilidades.validarDatosCliente
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate
import kotlin.time.Duration

/** Mensaje de resumen de la pantalla inicial (Paso 5). Los pedidos combinados cuentan como uno solo. */
data class ResumenPizzeria(val totalClientes: Int, val totalPedidos: Int, val ultimoCliente: String?)

/** Fotografía de los datos que muestra la interfaz. */
data class DatosPizzeria(
    val resumen: ResumenPizzeria,
    val clientes: List<Cliente>,
    val carta: List<Producto>,
    val pedidos: List<Pedido>,
)

/** Etapas de la carga de datos (semana 6). La interfaz muestra cuál está en curso y cuánto falta. */
enum class EtapaCarga {
    CLIENTES, CARTA, PEDIDOS, RESUMEN;

    /** Posición de la etapa, de 1 a 4. */
    val numero: Int get() = ordinal + 1

    /** Avance total al terminar la etapa: 0,25; 0,5; 0,75 y 1. */
    val fraccion: Float get() = numero.toFloat() / entries.size
}

/** Lo que emite [RepositorioPizzeria.cargarDatos]: primero un [Avance] por etapa y al final los datos. */
sealed interface Carga {
    data class Avance(val etapa: EtapaCarga) : Carga
    data class Lista(val datos: DatosPizzeria) : Carga
}

/** Ubicación simulada que reciben los clientes registrados desde la app (el formulario no la pide). */
const val UBICACION_PREDETERMINADA_KM: Int = 5

/**
 * Punto de acceso a los datos para la interfaz. Las operaciones son suspend: se ejecutan en
 * [despachador] (fuera del hilo principal) y el Mutex impide que dos operaciones modifiquen
 * la pizzería al mismo tiempo.
 *
 * [latencia] simula el tiempo de acceso a una base de datos o a un servidor: la carga espera esa
 * latencia en cada etapa y cada registro la espera una vez. Vale cero en las pruebas.
 */
class RepositorioPizzeria(
    private val pizzeria: Pizzeria = crearPizzeriaDeEjemplo(),
    private val despachador: CoroutineDispatcher = Dispatchers.Default,
    private val latencia: Duration = Duration.ZERO,
    private val hoy: () -> LocalDate = { LocalDate.now() },
) {
    private val bloqueo = Mutex()

    /**
     * Carga los datos por etapas y avisa el avance de cada una, para que la interfaz muestre
     * "Cargando datos..." o "Generando resumen..." con su progreso real.
     */
    fun cargarDatos(): Flow<Carga> = flow {
        bloqueo.withLock {
            emit(Carga.Avance(EtapaCarga.CLIENTES))
            delay(latencia)
            val clientes = pizzeria.clientes
            emit(Carga.Avance(EtapaCarga.CARTA))
            delay(latencia)
            val carta = pizzeria.carta
            emit(Carga.Avance(EtapaCarga.PEDIDOS))
            delay(latencia)
            val pedidos = pizzeria.pedidosActivos
            emit(Carga.Avance(EtapaCarga.RESUMEN))
            delay(latencia)
            val resumen = ResumenPizzeria(clientes.size, pedidos.size, pizzeria.ultimoCliente?.nombre)
            emit(Carga.Lista(DatosPizzeria(resumen, clientes, carta, pedidos)))
        }
    }.flowOn(despachador)

    /** Datos actuales al instante, sin latencia (se usa para refrescar la pantalla tras un registro). */
    suspend fun obtenerDatos(): DatosPizzeria = conBloqueo(simularLatencia = false) { datosActuales() }

    /** Valida con el módulo de utilidades y rechaza duplicados (mismo nombre y correo). */
    suspend fun registrarCliente(nombre: String, correo: String, telefono: String, direccion: String): Resultado<Cliente> =
        conBloqueo {
            ejecutarSeguro {
                val errores = validarDatosCliente(nombre, correo, telefono)
                require(!errores.hayErrores) { errores.primero.orEmpty() }
                val correoValido = requireNotNull(normalizarCorreo(correo))
                val telefonoValido = requireNotNull(formatearTelefono(telefono))
                val nuevo = Cliente(
                    nombre.trim(), telefonoValido, correoValido,
                    direccion.trim().ifEmpty { "Dirección no informada" }, UBICACION_PREDETERMINADA_KM,
                )
                val registrado = pizzeria.registrarCliente(nuevo)
                require(registrado === nuevo) { "${registrado.nombre} ya está registrado con ese correo." }
                registrado
            }
        }

    suspend fun registrarPedido(cliente: Cliente, producto: Producto, cantidad: Int): Resultado<Pedido> =
        conBloqueo {
            ejecutarSeguro {
                require(cantidad in RANGO_CANTIDAD) {
                    "La cantidad debe estar entre ${RANGO_CANTIDAD.first} y ${RANGO_CANTIDAD.last}."
                }
                val pedido = Pedido(pizzeria.siguienteIdPedido(), cliente, listOf(ItemPedido(producto, cantidad)), fecha = hoy())
                pizzeria.registrarPedido(pedido)
                pedido
            }
        }

    private fun datosActuales(): DatosPizzeria {
        val pedidos = pizzeria.pedidosActivos
        val resumen = ResumenPizzeria(pizzeria.clientes.size, pedidos.size, pizzeria.ultimoCliente?.nombre)
        return DatosPizzeria(resumen, pizzeria.clientes, pizzeria.carta, pedidos)
    }

    private suspend fun <T> conBloqueo(simularLatencia: Boolean = true, accion: () -> T): T =
        withContext(despachador) {
            bloqueo.withLock {
                if (simularLatencia) delay(latencia)
                accion()
            }
        }
}
