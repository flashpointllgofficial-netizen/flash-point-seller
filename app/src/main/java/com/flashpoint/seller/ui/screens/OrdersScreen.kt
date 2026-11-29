package com.flashpoint.seller.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.flashpoint.seller.AppState
import com.flashpoint.seller.core.OrderItem
import com.flashpoint.seller.ui.EmptyState
import com.flashpoint.seller.ui.money
import java.text.DateFormat
import java.util.Date

private val STATUSES = listOf("PLACED", "ACCEPTED", "READY_FOR_PICKUP", "PICKED_UP", "OUT_FOR_DELIVERY", "DELIVERED", "CANCELLED")

@Composable
fun OrdersScreen(s: AppState, onAccept: (OrderItem) -> Unit, onReject: (OrderItem) -> Unit, onReady: (OrderItem) -> Unit) {
    var filter by remember { mutableStateOf<String?>(null) }
    var confirm by remember { mutableStateOf<Pair<OrderItem, Boolean>?>(null) } // true = accept
    val list = s.orders.filter { filter == null || it.status == filter }
    Column(Modifier.fillMaxSize()) {
        LazyRow(Modifier.padding(vertical = 8.dp), contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item { FilterChip(filter == null, { filter = null }, { Text("ALL") }) }
            items(STATUSES) { st -> FilterChip(filter == st, { filter = if (filter == st) null else st }, { Text(st) }) }
        }
        if (list.isEmpty()) EmptyState("No orders here.")
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(list, key = { it.id }) { o ->
                var open by remember { mutableStateOf(false) }
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Order #${o.id}", style = MaterialTheme.typography.titleMedium)
                        Text("${o.customerName} • ${o.phone}")
                        o.items.forEach { Text("${it.qty} × ${it.name}${if (it.variant.isNotBlank()) " (${it.variant})" else ""} — ${money(it.price * it.qty)}", style = MaterialTheme.typography.bodySmall) }
                        Text("Order amount (COD): ${money(o.total)}")
                        AssistChip({}, { Text(o.status) })
                        TextButton({ open = !open }) { Text(if (open) "Hide details" else "View customer & address") }
                        if (open) {
                            Text("Address: ${o.address}", style = MaterialTheme.typography.bodySmall)
                            if (o.notes.isNotBlank()) Text("Notes: ${o.notes}", style = MaterialTheme.typography.bodySmall)
                            Text("Delivery charge: ${money(o.deliveryCharge)} • Your sales: ${money(o.sales)}", style = MaterialTheme.typography.bodySmall)
                            Text("Placed: ${DateFormat.getDateTimeInstance().format(Date(o.createdAt))}", style = MaterialTheme.typography.bodySmall)
                            if (o.deliveryName.isNotBlank()) Text("Delivery partner: ${o.deliveryName}", style = MaterialTheme.typography.bodySmall)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            when (o.status) {
                                "PLACED" -> {
                                    Button({ confirm = o to true }, enabled = !s.busy) { Text("Accept") }
                                    OutlinedButton({ confirm = o to false }, enabled = !s.busy) { Text("Reject") }
                                }
                                "ACCEPTED" -> Button({ onReady(o) }, enabled = !s.busy) { Text("Mark ready for pickup") }
                            }
                        }
                    }
                }
            }
        }
    }
    confirm?.let { (o, accept) ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(if (accept) "Accept order" else "Reject order") },
            text = { Text(if (accept) "Accept order #${o.id}? Stock for its items will be reserved." else "Reject order #${o.id}? This cannot be undone.") },
            confirmButton = { TextButton({ confirm = null; if (accept) onAccept(o) else onReject(o) }) { Text(if (accept) "Accept" else "Reject") } },
            dismissButton = { TextButton({ confirm = null }) { Text("Cancel") } },
        )
    }
}
