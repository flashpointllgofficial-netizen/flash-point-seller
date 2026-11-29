package com.flashpoint.seller.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.flashpoint.seller.AppState
import com.flashpoint.seller.ui.money
import java.text.DateFormat
import java.util.Date

@Composable
fun DashboardScreen(s: AppState) {
    val o = s.orders
    val cards = listOf(
        "Total Products" to "${s.products.size}",
        "Available Products" to "${s.products.count { it.available && it.stock > 0 }}",
        "Pending Orders" to "${o.count { it.status == "PLACED" }}",
        "Accepted Orders" to "${o.count { it.status in setOf("ACCEPTED", "READY_FOR_PICKUP", "PICKED_UP", "OUT_FOR_DELIVERY") }}",
        "Completed Orders" to "${o.count { it.status == "DELIVERED" }}",
        "Total Sales" to money(o.filter { it.status == "DELIVERED" }.sumOf { it.sales }),
    )
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items(cards.chunked(2)) { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { (l, v) ->
                    Card(Modifier.weight(1f), shape = RoundedCornerShape(16.dp)) {
                        Column(Modifier.padding(16.dp)) {
                            Text(v, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                            Text(l, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
        item { Text("Recent Orders", style = MaterialTheme.typography.titleMedium) }
        if (o.isEmpty()) item { Text("No orders yet.") }
        items(o.take(5)) { r ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text("#${r.id}", style = MaterialTheme.typography.titleSmall)
                    Text("${r.customerName} • ${money(r.total)} • ${r.status}")
                    Text(DateFormat.getDateTimeInstance().format(Date(r.createdAt)), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
