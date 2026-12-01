package com.example.pizzeriaapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.pizzeriaapp.datos.modelo.Cliente
import com.example.pizzeriaapp.datos.modelo.Pedido
import com.example.pizzeriaapp.datos.modelo.Producto
import com.example.pizzeriaapp.datos.modelo.TASA_DESCUENTO
import com.example.pizzeriaapp.datos.modelo.TASA_IMPUESTO
import com.example.pizzeriaapp.datos.modelo.promocion
import com.example.pizzeriaapp.utilidades.TASA_PROMOCION_TEMPORADA
import com.example.pizzeriaapp.utilidades.formatearFecha
import com.example.pizzeriaapp.utilidades.formatearPesos
import com.example.pizzeriaapp.utilidades.porcentaje

@Composable
fun TituloSeccion(titulo: String, modifier: Modifier = Modifier) {
    Text(
        text = titulo,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        modifier = modifier.padding(top = 8.dp),
    )
}

@Composable
fun TarjetaCliente(cliente: Cliente, esUltimo: Boolean, modifier: Modifier = Modifier) {
    val (nombre, correo, telefono) = cliente
    Card(modifier = modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = nombre.trim().take(1).uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Column(modifier = Modifier.padding(start = 12.dp)) {
                Text(text = nombre, style = MaterialTheme.typography.titleMedium)
                Text(text = "$correo · $telefono", style = MaterialTheme.typography.bodySmall)
                if (esUltimo) {
                    Text(
                        text = "Último cliente registrado",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
fun TarjetaProducto(producto: Producto, modifier: Modifier = Modifier) {
    // La anotación @Promocionable se lee en tiempo de ejecución desde la clase del producto.
    val promocion = producto.promocion()
    Card(modifier = modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = producto.nombre, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = producto.categoria.texto,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (promocion != null) {
                    Text(
                        text = "Promoción ${promocion.porcentaje}%: ${promocion.motivo}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Text(text = formatearPesos(producto.precio), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun TarjetaPedido(pedido: Pedido, modifier: Modifier = Modifier) {
    val (cliente, productos, total) = pedido
    val totales = pedido.calcularTotal()
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text = "Pedido #${pedido.id} · ${cliente.nombre}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(text = "${formatearFecha(pedido.fecha)} · ${pedido.estado.texto}", style = MaterialTheme.typography.bodySmall)
            for (item in productos) {
                Text(text = "${item.cantidad} × ${item.producto.nombre}: ${formatearPesos(item.subtotal)}", style = MaterialTheme.typography.bodyMedium)
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            if (totales.descuentoPromocion > 0) LineaTotal("Promociones especiales", -totales.descuentoPromocion)
            if (totales.descuentoVolumen > 0) LineaTotal("Descuento por volumen (${porcentaje(TASA_DESCUENTO)})", -totales.descuentoVolumen)
            if (totales.descuentoTemporada > 0) LineaTotal("Descuento de temporada (${porcentaje(TASA_PROMOCION_TEMPORADA)})", -totales.descuentoTemporada)
            LineaTotal("Impuestos (${porcentaje(TASA_IMPUESTO)})", totales.impuestos)
            LineaTotal("Total", total, destacado = true)
        }
    }
}

@Composable
private fun LineaTotal(etiqueta: String, monto: Int, destacado: Boolean = false) {
    val estilo = if (destacado) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(text = etiqueta, style = estilo, modifier = Modifier.weight(1f))
        Text(
            text = if (monto < 0) "-${formatearPesos(-monto)}" else formatearPesos(monto),
            style = estilo,
            fontWeight = if (destacado) FontWeight.Bold else null,
        )
    }
}
