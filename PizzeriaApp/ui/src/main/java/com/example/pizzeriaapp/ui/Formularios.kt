package com.example.pizzeriaapp.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.pizzeriaapp.datos.modelo.Cliente
import com.example.pizzeriaapp.datos.modelo.Producto
import com.example.pizzeriaapp.utilidades.ErroresCliente
import com.example.pizzeriaapp.utilidades.RANGO_CANTIDAD
import com.example.pizzeriaapp.utilidades.validarDatosCliente

const val ETIQUETA_CAMPO_NOMBRE: String = "campo_nombre"
const val ETIQUETA_CAMPO_CORREO: String = "campo_correo"
const val ETIQUETA_CAMPO_TELEFONO: String = "campo_telefono"
const val ETIQUETA_CAMPO_DIRECCION: String = "campo_direccion"
const val ETIQUETA_BOTON_CLIENTE: String = "boton_registrar_cliente"
const val ETIQUETA_BOTON_PEDIDO: String = "boton_registrar_pedido"

/** Registro de clientes (semana 5): valida cada campo y muestra el error bajo él. */
@Composable
fun FormularioCliente(ocupado: Boolean, onRegistrar: (String, String, String, String, (Boolean) -> Unit) -> Unit) {
    var nombre by rememberSaveable { mutableStateOf("") }
    var correo by rememberSaveable { mutableStateOf("") }
    var telefono by rememberSaveable { mutableStateOf("") }
    var direccion by rememberSaveable { mutableStateOf("") }
    var errores by remember { mutableStateOf(ErroresCliente()) }
    val foco = LocalFocusManager.current
    // Se valida aquí para mostrar cada error bajo su campo; el repositorio vuelve a validar al guardar.
    val enviar = {
        errores = validarDatosCliente(nombre, correo, telefono)
        if (!errores.hayErrores && !ocupado) {
            onRegistrar(nombre, correo, telefono, direccion) { registrado ->
                if (registrado) {
                    // Al quitar el foco se cierra el teclado y se ve la Snackbar de confirmación.
                    foco.clearFocus()
                    nombre = ""
                    correo = ""
                    telefono = ""
                    direccion = ""
                }
            }
        }
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(text = stringResource(R.string.titulo_registrar_cliente), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            CampoTexto(nombre, { nombre = it; errores = errores.copy(nombre = null) }, "Nombre", null, errores.nombre, ETIQUETA_CAMPO_NOMBRE)
            CampoTexto(
                correo, { correo = it; errores = errores.copy(correo = null) }, "Correo", "nombre@dominio.com", errores.correo,
                ETIQUETA_CAMPO_CORREO, KeyboardType.Email,
            )
            CampoTexto(
                telefono, { telefono = it; errores = errores.copy(telefono = null) }, "Celular", "Ej.: 9 1234 5678 o +56 9 1234 5678",
                errores.telefono, ETIQUETA_CAMPO_TELEFONO, KeyboardType.Phone,
            )
            CampoTexto(
                direccion, { direccion = it }, "Dirección (opcional)", null, null, ETIQUETA_CAMPO_DIRECCION,
                accion = ImeAction.Done, alConfirmar = enviar,
            )
            Button(
                onClick = enviar,
                enabled = !ocupado,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).testTag(ETIQUETA_BOTON_CLIENTE),
            ) { Text("Registrar cliente") }
        }
    }
}

/** Campo con ayuda de formato bajo él; si hay un error, lo muestra en su lugar (en rojo). */
@Composable
private fun CampoTexto(
    valor: String,
    alCambiar: (String) -> Unit,
    etiqueta: String,
    ayuda: String?,
    error: String?,
    etiquetaPrueba: String,
    teclado: KeyboardType = KeyboardType.Text,
    accion: ImeAction = ImeAction.Next,
    alConfirmar: () -> Unit = {},
) {
    val textoInferior = error ?: ayuda
    OutlinedTextField(
        value = valor,
        onValueChange = alCambiar,
        label = { Text(etiqueta) },
        isError = error != null,
        supportingText = textoInferior?.let { { Text(it) } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = teclado, imeAction = accion),
        keyboardActions = KeyboardActions(onDone = { alConfirmar() }),
        modifier = Modifier.fillMaxWidth().testTag(etiquetaPrueba),
    )
}

/** Nuevo pedido: cliente, producto y cantidad. Parte con el último cliente registrado. */
@Composable
fun FormularioPedido(
    clientes: List<Cliente>,
    carta: List<Producto>,
    ocupado: Boolean,
    onRegistrar: (Cliente, Producto, Int, (Boolean) -> Unit) -> Unit,
) {
    // Al cambiar la cantidad de clientes, la selección vuelve al último registrado.
    var indiceCliente by rememberSaveable(clientes.size) { mutableIntStateOf(clientes.lastIndex) }
    var indiceProducto by rememberSaveable { mutableIntStateOf(0) }
    var cantidad by rememberSaveable { mutableIntStateOf(1) }
    val cliente = clientes.getOrNull(indiceCliente)
    val producto = carta.getOrNull(indiceProducto)
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(text = stringResource(R.string.titulo_nuevo_pedido), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(text = "Cliente", style = MaterialTheme.typography.labelLarge)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                clientes.forEachIndexed { indice, opcion ->
                    FilterChip(selected = indice == indiceCliente, onClick = { indiceCliente = indice }, label = { Text(opcion.nombre) })
                }
            }
            Text(text = "Producto", style = MaterialTheme.typography.labelLarge)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                carta.forEachIndexed { indice, opcion ->
                    FilterChip(selected = indice == indiceProducto, onClick = { indiceProducto = indice }, label = { Text(opcion.nombre) })
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(text = "Cantidad", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                BotonCantidad("−", habilitado = cantidad > RANGO_CANTIDAD.first) { cantidad-- }
                Text(text = "$cantidad", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                BotonCantidad("+", habilitado = cantidad < RANGO_CANTIDAD.last) { cantidad++ }
            }
            Button(
                onClick = {
                    if (cliente != null && producto != null) {
                        onRegistrar(cliente, producto, cantidad) { registrado -> if (registrado) cantidad = 1 }
                    }
                },
                enabled = !ocupado && cliente != null && producto != null,
                modifier = Modifier.fillMaxWidth().testTag(ETIQUETA_BOTON_PEDIDO),
            ) { Text("Registrar pedido") }
        }
    }
}

@Composable
private fun BotonCantidad(texto: String, habilitado: Boolean, alPresionar: () -> Unit) {
    OutlinedButton(
        onClick = alPresionar,
        enabled = habilitado,
        contentPadding = PaddingValues(0.dp),
        modifier = Modifier.size(48.dp),
    ) { Text(text = texto, style = MaterialTheme.typography.titleLarge) }
}
