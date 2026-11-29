package com.flashpoint.seller.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.flashpoint.seller.AppState
import com.flashpoint.seller.core.CategoryItem

@Composable
fun CategoriesScreen(s: AppState, onSave: (String?, String) -> Unit, onDelete: (CategoryItem, CategoryItem?) -> Unit) {
    var edit by remember { mutableStateOf<CategoryItem?>(null) }
    var creating by remember { mutableStateOf(false) }
    var deleteFor by remember { mutableStateOf<CategoryItem?>(null) }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 96.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Text("Quick add", style = MaterialTheme.typography.labelLarge)
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Electronics", "Handicrafts", "Fashion", "Groceries").filter { n -> s.categories.none { it.name.equals(n, true) } }
                        .forEach { n -> AssistChip({ onSave(null, n) }, { Text(n) }) }
                }
            }
            if (s.categories.isEmpty()) item { Text("No categories yet.") }
            items(s.categories, key = { it.id }) { c ->
                val count = s.products.count { it.categoryId == c.id }
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(c.name, style = MaterialTheme.typography.titleSmall)
                            Text("$count product(s)", style = MaterialTheme.typography.bodySmall)
                        }
                        IconButton({ edit = c }) { Icon(Icons.Default.Edit, "Rename") }
                        IconButton({ deleteFor = c }) { Icon(Icons.Default.Delete, "Delete") }
                    }
                }
            }
        }
        ExtendedFloatingActionButton(onClick = { creating = true }, modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            icon = { Icon(Icons.Default.Add, null) }, text = { Text("New category") })
    }
    if (creating || edit != null) {
        var name by remember(edit) { mutableStateOf(edit?.name.orEmpty()) }
        AlertDialog(
            onDismissRequest = { creating = false; edit = null },
            title = { Text(if (edit == null) "New category" else "Rename category") },
            text = { OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true) },
            confirmButton = { TextButton({ if (name.isNotBlank()) { onSave(edit?.id, name); creating = false; edit = null } }) { Text("Save") } },
            dismissButton = { TextButton({ creating = false; edit = null }) { Text("Cancel") } },
        )
    }
    deleteFor?.let { c ->
        var moveTo by remember(c) { mutableStateOf<CategoryItem?>(null) }
        val others = s.categories.filter { it.id != c.id }
        val count = s.products.count { it.categoryId == c.id }
        AlertDialog(
            onDismissRequest = { deleteFor = null },
            title = { Text("Delete \"${c.name}\"") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (count == 0) "No products use this category." else "$count product(s) use this category. Move them to:")
                    if (count > 0) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(moveTo == null, { moveTo = null }, { Text("No category") })
                        others.forEach { o -> FilterChip(moveTo?.id == o.id, { moveTo = o }, { Text(o.name) }) }
                    }
                }
            },
            confirmButton = { TextButton({ onDelete(c, moveTo); deleteFor = null }) { Text("Delete") } },
            dismissButton = { TextButton({ deleteFor = null }) { Text("Cancel") } },
        )
    }
}
