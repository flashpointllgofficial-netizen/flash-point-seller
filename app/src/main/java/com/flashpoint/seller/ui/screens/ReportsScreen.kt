package com.flashpoint.seller.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import com.flashpoint.seller.AppState
import com.flashpoint.seller.ui.money
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun ReportsScreen(s: AppState) {
    var preset by remember { mutableStateOf("ALL") }
    var from by remember { mutableLongStateOf(0L) }
    var to by remember { mutableLongStateOf(Long.MAX_VALUE) }
    var fromText by remember { mutableStateOf("") }
    var toText by remember { mutableStateOf("") }
    var dateError by remember { mutableStateOf<String?>(null) }
    val fmt = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false } }
    val day = 24L * 60 * 60 * 1000

    fun startOfToday() = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    val inRange = s.orders.filter { it.createdAt in from..to }
    val delivered = inRange.filter { it.status == "DELIVERED" }
    val daily = delivered.groupBy { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(it.createdAt) }
        .map { it.key to it.value.sumOf { o -> o.sales } }.sortedBy { it.first }
    val monthly = delivered.groupBy { SimpleDateFormat("yyyy-MM", Locale.US).format(it.createdAt) }
        .map { it.key to it.value.sumOf { o -> o.sales } }.sortedBy { it.first }
    val perProduct = delivered.flatMap { it.items }.groupBy { it.name }
        .map { (n, l) -> Triple(n, l.sumOf { it.qty }, l.sumOf { it.qty * it.price }) }.sortedByDescending { it.second }
    val cancelled = inRange.filter { it.status == "CANCELLED" }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("ALL" to "All time", "TODAY" to "Today", "7D" to "Last 7 days", "30D" to "Last 30 days").forEach { (k, l) ->
                FilterChip(preset == k, {
                    preset = k; dateError = null; to = Long.MAX_VALUE
                    from = when (k) { "TODAY" -> startOfToday(); "7D" -> startOfToday() - 6 * day; "30D" -> startOfToday() - 29 * day; else -> 0L }
                    fromText = if (from > 0) fmt.format(from) else ""; toText = ""
                }, { Text(l) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(fromText, { fromText = it }, Modifier.weight(1f), singleLine = true, label = { Text("From (yyyy-MM-dd)") })
            OutlinedTextField(toText, { toText = it }, Modifier.weight(1f), singleLine = true, label = { Text("To (yyyy-MM-dd)") })
        }
        Button({
            val f = if (fromText.isBlank()) 0L else runCatching { fmt.parse(fromText.trim())?.time }.getOrNull()
            val t = if (toText.isBlank()) Long.MAX_VALUE else runCatching { fmt.parse(toText.trim())?.time?.plus(day - 1) }.getOrNull()
            dateError = when { f == null || t == null -> "Use date format yyyy-MM-dd."; t < f -> "End date must be after the start date."; else -> null }
            if (dateError == null) { from = f!!; to = t!!; preset = "CUSTOM" }
        }) { Text("Apply dates") }
        dateError?.let { Text(it, color = MaterialTheme.colorScheme.error) }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Stat("Total sales", money(delivered.sumOf { it.sales }), Modifier.weight(1f))
            Stat("Orders", inRange.size.toString(), Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Stat("Delivered", delivered.size.toString(), Modifier.weight(1f))
            Stat("Cancelled", cancelled.size.toString(), Modifier.weight(1f))
        }
        Chart("Daily sales", daily.takeLast(14))
        Chart("Monthly sales", monthly.takeLast(12))
        Table("Daily sales", daily.reversed().map { Triple(it.first, money(it.second), "") })
        Table("Monthly sales", monthly.reversed().map { Triple(it.first, money(it.second), "") })
        Table("Best-selling products", perProduct.take(10).map { Triple(it.first, "${it.second} sold", money(it.third)) })
        Table("Product performance (stock left)", s.products.map { p ->
            val sold = perProduct.firstOrNull { it.first == p.name }
            Triple(p.name, "${sold?.second ?: 0} sold", "stock ${p.stock}")
        })
        Table("Cancelled orders", cancelled.map { Triple("#${it.id}", it.customerName, money(it.total)) })
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier) {
    Card(modifier, shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(14.dp)) {
            Text(value, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun Chart(title: String, points: List<Pair<String, Double>>) {
    val color = MaterialTheme.colorScheme.primary
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (points.isEmpty()) { Text("No data in this period.", style = MaterialTheme.typography.bodySmall); return@Column }
            val max = points.maxOf { it.second }.coerceAtLeast(1.0)
            Canvas(Modifier.fillMaxWidth().height(110.dp).padding(top = 10.dp)) {
                val slot = size.width / points.size
                points.forEachIndexed { i, p ->
                    val h = (size.height * (p.second / max)).toFloat()
                    drawRoundRect(color, Offset(i * slot + slot * 0.15f, size.height - h), Size(slot * 0.7f, h), CornerRadius(6f))
                }
            }
            Text("${points.first().first} → ${points.last().first} • max ${money(max)}", style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun Table(title: String, rows: List<Triple<String, String, String>>) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (rows.isEmpty()) Text("No data in this period.", style = MaterialTheme.typography.bodySmall)
            rows.forEach { (a, b, c) ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(a, Modifier.weight(1.4f)); Text(b, Modifier.weight(1f))
                    if (c.isNotEmpty()) Text(c, Modifier.weight(1f))
                }
            }
        }
    }
}
