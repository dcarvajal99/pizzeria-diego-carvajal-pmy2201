package com.example.pizzeriaapp.ui

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pizzeriaapp.datos.logica.Carga
import com.example.pizzeriaapp.datos.logica.DatosPizzeria
import com.example.pizzeriaapp.datos.logica.EtapaCarga
import com.example.pizzeriaapp.datos.logica.RepositorioPizzeria
import com.example.pizzeriaapp.datos.modelo.Cliente
import com.example.pizzeriaapp.datos.modelo.Producto
import com.example.pizzeriaapp.utilidades.Resultado
import com.example.pizzeriaapp.utilidades.map
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

const val TITULO_CARGA_INICIAL: String = "Cargando datos..."
const val TITULO_GENERAR_RESUMEN: String = "Generando resumen..."
const val TITULO_REGISTRAR_CLIENTE: String = "Registrando cliente..."
const val TITULO_REGISTRAR_PEDIDO: String = "Registrando pedido..."

/**
 * Latencia simulada del módulo :datos en la app, para que los indicadores de progreso se vean
 * como con una base de datos real: la carga completa (4 etapas) toma unos 1,8 segundos.
 */
val LATENCIA_SIMULADA: Duration = 450.milliseconds

/** [id] cambia con cada aviso, para que la pantalla lo muestre aunque el texto se repita. */
data class Mensaje(val texto: String, val esError: Boolean, val id: Long = 0)

/**
 * Notificación de progreso (semana 6). [fraccion] entre 0 y 1 cuando se conoce el avance
 * (barra determinada); null cuando no (indicador indeterminado).
 */
data class Progreso(val titulo: String, val detalle: String? = null, val fraccion: Float? = null)

/** Lo que dibuja la pantalla. [datos] es null mientras se cargan por primera vez. */
data class EstadoPantalla(
    val datos: DatosPizzeria? = null,
    val mensaje: Mensaje? = null,
    val progreso: Progreso? = null,
) {
    /** Mientras hay una operación en curso, los botones se deshabilitan. */
    val ocupado: Boolean get() = progreso != null
}

/** Texto de cada etapa, por ejemplo "Paso 2 de 4 · Leyendo la carta". */
fun EtapaCarga.descripcion(): String {
    val accion = when (this) {
        EtapaCarga.CLIENTES -> "Leyendo clientes"
        EtapaCarga.CARTA -> "Leyendo la carta"
        EtapaCarga.PEDIDOS -> "Leyendo pedidos"
        EtapaCarga.RESUMEN -> "Calculando el resumen"
    }
    return "Paso $numero de ${EtapaCarga.entries.size} · $accion"
}

/**
 * Conecta la lógica del módulo :datos con las pantallas Compose. La interfaz observa [estado]
 * (LiveData): cada operación publica primero un [Progreso], después los datos actualizados y
 * un [Mensaje], y por último quita el progreso.
 */
class PizzeriaViewModel(
    private val repositorio: RepositorioPizzeria = RepositorioPizzeria(latencia = LATENCIA_SIMULADA),
) : ViewModel() {
    private val estadoMutable = MutableLiveData(EstadoPantalla())
    val estado: LiveData<EstadoPantalla> = estadoMutable
    private var avisosEmitidos = 0L
    private var cargaIniciada = false

    /**
     * Primera carga de datos. La pantalla la pide al mostrarse (no durante el splash del sistema),
     * así el usuario ve el progreso completo. Las llamadas siguientes no hacen nada, por ejemplo al
     * rotar la pantalla, porque el ViewModel ya tiene los datos.
     */
    fun cargarDatosIniciales() {
        if (cargaIniciada) return
        cargaIniciada = true
        cargar(TITULO_CARGA_INICIAL, mensajeFinal = null)
    }

    /** Vuelve a generar el resumen desde el módulo de datos, mostrando el avance por etapas. */
    fun actualizarResumen() {
        if (!estadoActual().ocupado) cargar(TITULO_GENERAR_RESUMEN, mensajeFinal = "Resumen actualizado.")
    }

    /** [alTerminar] recibe true si el cliente quedó registrado (la pantalla limpia el formulario). */
    fun registrarCliente(nombre: String, correo: String, telefono: String, direccion: String, alTerminar: (Boolean) -> Unit = {}) =
        ejecutar(TITULO_REGISTRAR_CLIENTE, alTerminar) {
            repositorio.registrarCliente(nombre, correo, telefono, direccion).map { "Cliente ${it.nombre} registrado." }
        }

    fun registrarPedido(cliente: Cliente, producto: Producto, cantidad: Int, alTerminar: (Boolean) -> Unit = {}) =
        ejecutar(TITULO_REGISTRAR_PEDIDO, alTerminar) {
            repositorio.registrarPedido(cliente, producto, cantidad)
                .map { "Pedido #${it.id} registrado para ${it.cliente.nombre}." }
        }

    /**
     * La pantalla avisa que ya mostró el mensaje [id]; se descarta para que no vuelva a aparecer
     * al rotar. Si entretanto llegó otro mensaje, ese se conserva.
     */
    fun mensajeMostrado(id: Long) {
        if (estadoActual().mensaje?.id == id) publicar { copy(mensaje = null) }
    }

    private fun cargar(titulo: String, mensajeFinal: String?) {
        // Se publica antes de lanzar la coroutine: el indicador aparece en el mismo cuadro del toque.
        publicar { copy(progreso = Progreso(titulo)) }
        viewModelScope.launch {
            repositorio.cargarDatos()
                .catch { publicar { copy(progreso = null, mensaje = nuevoMensaje("No se pudieron cargar los datos.", esError = true)) } }
                .collect { carga ->
                    when (carga) {
                        is Carga.Avance -> publicar {
                            copy(progreso = Progreso(titulo, carga.etapa.descripcion(), carga.etapa.fraccion))
                        }
                        is Carga.Lista -> publicar {
                            copy(datos = carga.datos, progreso = null, mensaje = mensajeFinal?.let { nuevoMensaje(it, esError = false) } ?: mensaje)
                        }
                    }
                }
        }
    }

    private fun ejecutar(titulo: String, alTerminar: (Boolean) -> Unit, operacion: suspend () -> Resultado<String>) {
        if (estadoActual().ocupado) {
            alTerminar(false)
            return
        }
        publicar { copy(progreso = Progreso(titulo), mensaje = null) }
        viewModelScope.launch {
            val mensaje = when (val resultado = operacion()) {
                is Resultado.Exito -> nuevoMensaje(resultado.valor, esError = false)
                is Resultado.Error -> nuevoMensaje(resultado.mensaje, esError = true)
            }
            estadoMutable.value = EstadoPantalla(datos = repositorio.obtenerDatos(), mensaje = mensaje, progreso = null)
            alTerminar(!mensaje.esError)
        }
    }

    private fun nuevoMensaje(texto: String, esError: Boolean): Mensaje {
        avisosEmitidos++
        return Mensaje(texto, esError, avisosEmitidos)
    }

    private inline fun publicar(cambio: EstadoPantalla.() -> EstadoPantalla) {
        estadoMutable.value = estadoActual().cambio()
    }

    private fun estadoActual(): EstadoPantalla = estadoMutable.value ?: EstadoPantalla()
}
