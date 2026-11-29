package com.flashpoint.seller.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.flashpoint.seller.AppState
import com.flashpoint.seller.core.ImageMeta
import com.flashpoint.seller.core.ProductDraft
import com.flashpoint.seller.core.ProductItem
import com.flashpoint.seller.ui.EmptyState
import com.flashpoint.seller.ui.money

@Composable
fun ProductsScreen(
    s: AppState, onAdd: () -> Unit, onEdit: (ProductItem) -> Unit,
    onToggle: (String, Boolean) -> Unit, onDelete: (String) -> Unit,
) {
    var deleteFor by remember { mutableStateOf<ProductItem?>(null) }
    Box(Modifier.fillMaxSize()) {
        if (s.products.isEmpty()) EmptyState("No products yet. Tap Add Product.", Modifier.align(Alignment.Center))
        LazyColumn(contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 96.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(s.products, key = { it.id }) { p ->
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AsyncImage(p.images.firstOrNull()?.url, p.name, Modifier.size(84.dp), contentScale = ContentScale.Crop)
                        Column(Modifier.weight(1f)) {
                            Text(p.name, style = MaterialTheme.typography.titleSmall)
                            Text(money(p.price), color = MaterialTheme.colorScheme.primary)
                            Text("Stock ${p.stock} • ${p.categoryName.ifBlank { "No category" }} • ${p.images.size} image(s)", style = MaterialTheme.typography.bodySmall)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Switch(p.available, { onToggle(p.id, it) })
                                Text(if (p.available) " Available" else " Hidden", style = MaterialTheme.typography.bodySmall)
                                Spacer(Modifier.weight(1f))
                                IconButton({ onEdit(p) }) { Icon(Icons.Default.Edit, "Edit") }
                                IconButton({ deleteFor = p }) { Icon(Icons.Default.Delete, "Delete") }
                            }
                        }
                    }
                }
            }
        }
        ExtendedFloatingActionButton(onClick = onAdd, modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            icon = { Icon(Icons.Default.Add, null) }, text = { Text("Add Product") })
    }
    deleteFor?.let { p ->
        AlertDialog(
            onDismissRequest = { deleteFor = null },
            title = { Text("Delete product") }, text = { Text("Delete \"${p.name}\"? This cannot be undone.") },
            confirmButton = { TextButton({ onDelete(p.id); deleteFor = null }) { Text("Delete") } },
            dismissButton = { TextButton({ deleteFor = null }) { Text("Cancel") } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductEditor(
    s: AppState, existing: ProductItem?, onBack: () -> Unit,
    onSave: (ProductDraft, List<ImageMeta>, List<Uri>) -> Unit, onCancelUpload: () -> Unit,
) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var description by remember { mutableStateOf(existing?.description.orEmpty()) }
    var price by remember { mutableStateOf(existing?.price?.toString().orEmpty()) }
    var stock by remember { mutableStateOf(existing?.stock?.toString() ?: "0") }
    var available by remember { mutableStateOf(existing?.available ?: true) }
    var categoryId by remember { mutableStateOf(existing?.categoryId.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    val variantRows = remember {
        mutableStateListOf<Pair<String, String>>().apply { existing?.variants?.forEach { (k, v) -> add(k to v.joinToString(", ")) } }
    }
    val kept = remember { mutableStateListOf<ImageMeta>().apply { existing?.images?.let { addAll(it) } } }
    val newImages = remember { mutableStateListOf<Uri>() }

    // Android system picker: Gallery, Google Photos, Files, Downloads and other providers. Cancelling returns an empty list.
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        uris.forEach { if (it !in newImages) newImages += it }
        error = null
    }

    Scaffold(topBar = {
        TopAppBar(title = { Text(if (existing == null) "Add product" else "Edit product") },
            navigationIcon = { IconButton({ if (s.busy) onCancelUpload(); onBack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } })
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp).imePadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Images", style = MaterialTheme.typography.titleSmall)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                kept.toList().forEach { m ->
                    Box { AsyncImage(m.url, null, Modifier.size(96.dp), contentScale = ContentScale.Crop)
                        IconButton({ kept.remove(m) }, Modifier.align(Alignment.TopEnd).size(28.dp), enabled = !s.busy) { Icon(Icons.Default.Close, "Remove image") } }
                }
                newImages.toList().forEach { u ->
                    Box { AsyncImage(u, null, Modifier.size(96.dp), contentScale = ContentScale.Crop)
                        IconButton({ newImages.remove(u) }, Modifier.align(Alignment.TopEnd).size(28.dp), enabled = !s.busy) { Icon(Icons.Default.Close, "Remove image") } }
                }
            }
            OutlinedButton({ picker.launch(arrayOf("image/*")) }, enabled = !s.busy) { Text("Add Product Images") }
            OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Name *") }, singleLine = true)
            OutlinedTextField(description, { description = it }, Modifier.fillMaxWidth(), label = { Text("Description") }, minLines = 3)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(price, { price = it }, Modifier.weight(1f), label = { Text("Price *") }, singleLine = true)
                OutlinedTextField(stock, { stock = it }, Modifier.weight(1f), label = { Text("Stock *") }, singleLine = true)
            }
            Row(verticalAlignment = Alignment.CenterVertically) { Switch(available, { available = it }); Text(if (available) " Available to customers" else " Hidden from customers") }

            Text("Category", style = MaterialTheme.typography.titleSmall)
            if (s.categories.isEmpty()) Text("No categories yet. Create one in the Categories tab.", style = MaterialTheme.typography.bodySmall)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(categoryId.isBlank(), { categoryId = "" }, { Text("None") })
                s.categories.forEach { c -> FilterChip(categoryId == c.id, { categoryId = c.id }, { Text(c.name) }) }
            }

            Text("Variants (optional)", style = MaterialTheme.typography.titleSmall)
            variantRows.forEachIndexed { i, (n, o) ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(n, { variantRows[i] = it to variantRows[i].second }, Modifier.weight(1f), label = { Text("Name (Size)") }, singleLine = true)
                    OutlinedTextField(o, { variantRows[i] = variantRows[i].first to it }, Modifier.weight(1.5f), label = { Text("Options: S, M, L") }, singleLine = true)
                    IconButton({ variantRows.removeAt(i) }) { Icon(Icons.Default.Close, "Remove variant") }
                }
            }
            TextButton({ variantRows.add("" to "") }) { Text("+ Add variant") }

            if (s.busy) {
                LinearProgressIndicator(progress = { s.uploadProgress / 100f }, modifier = Modifier.fillMaxWidth())
                Text("Uploading images… ${s.uploadProgress}%", style = MaterialTheme.typography.bodySmall)
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = !s.busy, onClick = {
                    val p = price.toDoubleOrNull(); val st = stock.toLongOrNull()
                    val variants = linkedMapOf<String, List<String>>()
                    var bad = false
                    variantRows.forEach { (n, o) ->
                        val opts = o.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                        if (n.isBlank() && opts.isEmpty()) return@forEach
                        if (n.isBlank() || opts.isEmpty()) bad = true else variants[n.trim()] = opts
                    }
                    error = when {
                        name.isBlank() || p == null || p <= 0 || st == null || st < 0 -> "Please complete all required fields."
                        kept.isEmpty() && newImages.isEmpty() -> "Please add at least one product image."
                        bad -> "Each variant needs a name and at least one option."
                        else -> null
                    }
                    if (error == null) {
                        val cat = s.categories.firstOrNull { it.id == categoryId }
                        onSave(ProductDraft(existing?.id.orEmpty(), name, description, p!!, cat?.id.orEmpty(), cat?.name.orEmpty(), available, st!!, variants),
                            kept.toList(), newImages.toList())
                    }
                }) { Text(if (s.busy) "Saving…" else "Save product") }
                if (s.busy) OutlinedButton(onCancelUpload) { Text("Cancel upload") }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
