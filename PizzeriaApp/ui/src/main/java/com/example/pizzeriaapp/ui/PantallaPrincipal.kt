package com.example.pizzeriaapp.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import com.example.pizzeriaapp.datos.logica.DatosPizzeria
import com.example.pizzeriaapp.datos.logica.ResumenPizzeria
import com.example.pizzeriaapp.datos.logica.crearPizzeriaDeEjemplo
import com.example.pizzeriaapp.datos.modelo.Cliente
import com.example.pizzeriaapp.datos.modelo.Producto
import com.example.pizzeriaapp.ui.theme.PizzeriaAppTheme

const val ETIQUETA_BOTON_VOLVER: String = "boton_volver"

/** Observa el LiveData del ViewModel y le pasa cada estado nuevo a la pantalla. */
@Composable
fun PantallaPrincipal(viewModel: PizzeriaViewModel, modifier: Modifier = Modifier) {
    val estado by viewModel.estado.observeAsState(EstadoPantalla())
    LaunchedEffect(viewModel) { viewModel.cargarDatosIniciales() }
    PantallaPrincipal(
        estado = estado,
        onActualizarResumen = viewModel::actualizarResumen,
        onRegistrarCliente = { nombre, correo, telefono, direccion, alTerminar ->
            viewModel.registrarCliente(nombre, correo, telefono, direccion, alTerminar)
        },
        onRegistrarPedido = { cliente, producto, cantidad, alTerminar ->
            viewModel.registrarPedido(cliente, producto, cantidad, alTerminar)
        },
        onMensajeMostrado = viewModel::mensajeMostrado,
        modifier = modifier,
    )
}

/**
 * Pantalla principal de la semana 6:
 * - barra superior con el menú desplegable (DropdownMenu) que lleva a cada sección;
 * - cada sección entra con Fade In y sale con Fade Out (AnimatedVisibility);
 * - indicadores de progreso con mensajes mientras el módulo de datos trabaja.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaPrincipal(
    estado: EstadoPantalla,
    onActualizarResumen: () -> Unit,
    onRegistrarCliente: (String, String, String, String, (Boolean) -> Unit) -> Unit,
    onRegistrarPedido: (Cliente, Producto, Int, (Boolean) -> Unit) -> Unit,
    modifier: Modifier = Modifier,
    onMensajeMostrado: (Long) -> Unit = {},
) {
    var seccion by rememberSaveable { mutableStateOf(Seccion.INICIO) }
    val irA: (Seccion) -> Unit = { seccion = it }
    // El botón Atrás del sistema vuelve al inicio con el mismo Fade Out / Fade In que el menú.
    BackHandler(enabled = seccion != Seccion.INICIO) { seccion = Seccion.INICIO }

    val avisos = remember { SnackbarHostState() }
    LaunchedEffect(estado.mensaje?.id) {
        val mensaje = estado.mensaje ?: return@LaunchedEffect
        avisos.showSnackbar(mensaje.texto, withDismissAction = true)
        // Recién cuando se cerró se descarta: si la pantalla rota mientras se ve, se vuelve a mostrar.
        onMensajeMostrado(mensaje.id)
    }
    val avisoEsError = estado.mensaje?.esError == true

    // Último progreso mostrado: el aviso conserva su texto mientras se desvanece.
    var ultimoProgreso by remember { mutableStateOf<Progreso?>(null) }
    LaunchedEffect(estado.progreso) { estado.progreso?.let { ultimoProgreso = it } }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        // Con el teclado abierto, la lista se achica y la Snackbar sube sobre él en vez de quedar tapadas.
        contentWindowInsets = ScaffoldDefaults.contentWindowInsets.union(WindowInsets.ime),
        topBar = {
            TopAppBar(
                title = { TituloBarra(seccion) },
                navigationIcon = {
                    AnimatedVisibility(
                        visible = seccion != Seccion.INICIO,
                        enter = fadeIn(tween(DURACION_FADE_IN_MS)),
                        exit = fadeOut(tween(DURACION_FADE_OUT_MS)),
                    ) {
                        IconButton(onClick = { seccion = Seccion.INICIO }, modifier = Modifier.testTag(ETIQUETA_BOTON_VOLVER)) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver al inicio")
                        }
                    }
                },
                actions = {
                    // El menú aparece cuando ya hay datos que mostrar en las secciones.
                    AnimatedVisibility(visible = estado.datos != null, enter = fadeIn(tween(DURACION_FADE_IN_MS)), exit = fadeOut()) {
                        MenuPrincipal(
                            seccionActual = seccion,
                            ocupado = estado.ocupado,
                            alElegirSeccion = irA,
                            alActualizarResumen = onActualizarResumen,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
                    actionIconContentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        },
        snackbarHost = {
            SnackbarHost(avisos) { datos ->
                Snackbar(
                    snackbarData = datos,
                    containerColor = if (avisoEsError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.inverseSurface,
                    contentColor = if (avisoEsError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.inverseOnSurface,
                )
            }
        },
    ) { relleno ->
        Column(modifier = Modifier.padding(relleno).consumeWindowInsets(relleno).fillMaxSize()) {
            // Notificación de progreso de las operaciones (generar resumen, registrar cliente o pedido).
            AnimatedVisibility(visible = estado.datos != null && estado.progreso != null, enter = entradaAviso, exit = salidaAviso) {
                (estado.progreso ?: ultimoProgreso)?.let { AvisoProgreso(it) }
            }
            AreaSecciones(
                estado = estado,
                seccion = seccion,
                ultimoProgreso = ultimoProgreso,
                irA = irA,
                onActualizarResumen = onActualizarResumen,
                onRegistrarCliente = onRegistrarCliente,
                onRegistrarPedido = onRegistrarPedido,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
        }
    }
}

/** Carga inicial y secciones, apiladas: solo la visible ocupa la pantalla (las demás se desvanecen). */
@Composable
private fun AreaSecciones(
    estado: EstadoPantalla,
    seccion: Seccion,
    ultimoProgreso: Progreso?,
    irA: (Seccion) -> Unit,
    onActualizarResumen: () -> Unit,
    onRegistrarCliente: (String, String, String, String, (Boolean) -> Unit) -> Unit,
    onRegistrarPedido: (Cliente, Producto, Int, (Boolean) -> Unit) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier) {
        // Fade In al iniciar: la pantalla de carga aparece suavemente al abrir la app.
        // MutableTransitionState parte en false para que la animación corra desde el primer cuadro.
        val cargaVisible = remember { MutableTransitionState(false) }
        cargaVisible.targetState = estado.datos == null
        AnimatedVisibility(visibleState = cargaVisible, enter = fadeIn(tween(DURACION_FADE_IN_MS)), exit = fadeOutPantalla) {
            PantallaCarga(estado.progreso ?: ultimoProgreso)
        }
        // Cada sección conserva su estado (formulario y desplazamiento) mientras no está visible.
        val estadosGuardados = rememberSaveableStateHolder()
        Seccion.entries.forEach { opcion ->
            // Cuando llegan los datos, la sección actual entra con Fade In. Al cambiar de
            // sección, la anterior sale con Fade Out y la nueva entra con Fade In.
            AnimatedVisibility(
                visible = estado.datos != null && opcion == seccion,
                enter = fadeInPantalla,
                exit = fadeOutPantalla,
                modifier = Modifier.testTag(opcion.etiqueta),
            ) {
                val datos = estado.datos ?: return@AnimatedVisibility
                estadosGuardados.SaveableStateProvider(opcion.name) {
                    ContenidoSeccion(opcion, datos, estado.ocupado, irA, onActualizarResumen, onRegistrarCliente, onRegistrarPedido)
                }
            }
        }
    }
}

@Composable
private fun ContenidoSeccion(
    seccion: Seccion,
    datos: DatosPizzeria,
    ocupado: Boolean,
    irA: (Seccion) -> Unit,
    onActualizarResumen: () -> Unit,
    onRegistrarCliente: (String, String, String, String, (Boolean) -> Unit) -> Unit,
    onRegistrarPedido: (Cliente, Producto, Int, (Boolean) -> Unit) -> Unit,
) {
    when (seccion) {
        Seccion.INICIO -> SeccionInicio(datos, ocupado, irA, onActualizarResumen)
        Seccion.CLIENTES -> SeccionClientes(datos, ocupado, onRegistrarCliente)
        Seccion.PRODUCTOS -> SeccionProductos(datos)
        Seccion.PEDIDOS -> SeccionPedidos(datos, ocupado, onRegistrarPedido)
    }
}

/** El título de la barra también cambia con un fundido. */
@Composable
private fun TituloBarra(seccion: Seccion) {
    AnimatedContent(
        targetState = seccion,
        transitionSpec = { fadeIn(tween(DURACION_FADE_IN_MS)) togetherWith fadeOut(tween(DURACION_FADE_OUT_MS)) },
        label = "titulo",
    ) { actual ->
        Text(
            text = if (actual == Seccion.INICIO) stringResource(R.string.titulo_app) else actual.titulo,
            fontWeight = FontWeight.Bold,
        )
    }
}

private fun datosDeEjemplo(): DatosPizzeria {
    val pizzeria = crearPizzeriaDeEjemplo()
    return DatosPizzeria(
        ResumenPizzeria(pizzeria.clientes.size, pizzeria.pedidosActivos.size, pizzeria.ultimoCliente?.nombre),
        pizzeria.clientes, pizzeria.carta, pizzeria.pedidosActivos,
    )
}

@Preview(showBackground = true)
@Composable
private fun PantallaPrincipalPreview() {
    PizzeriaAppTheme {
        PantallaPrincipal(
            estado = EstadoPantalla(datos = datosDeEjemplo(), progreso = Progreso(TITULO_GENERAR_RESUMEN, "Paso 2 de 4 · Leyendo la carta", 0.5f)),
            onActualizarResumen = {},
            onRegistrarCliente = { _, _, _, _, _ -> },
            onRegistrarPedido = { _, _, _, _ -> },
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun PantallaCargaPreview() {
    PizzeriaAppTheme { PantallaCarga(Progreso(TITULO_CARGA_INICIAL, "Paso 1 de 4 · Leyendo clientes", 0.25f)) }
}
