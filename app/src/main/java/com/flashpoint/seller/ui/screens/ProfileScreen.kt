package com.flashpoint.seller.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.flashpoint.seller.AppState
import com.flashpoint.seller.core.NotificationInfo
import com.flashpoint.seller.core.SellerProfile
import com.flashpoint.seller.ui.EmptyState
import com.flashpoint.seller.ui.SellerAvatar
import com.flashpoint.seller.ui.openUrl
import java.text.DateFormat
import java.util.Date

@Composable
fun ProfileScreen(
    s: AppState, onSave: (SellerProfile) -> Unit, onNotifications: () -> Unit, onLogout: () -> Unit,
    onPhoto: (Uri) -> Unit, onRemovePhoto: () -> Unit,
) {
    val p = s.profile
    var name by remember(p) { mutableStateOf(p.name) }
    var phone by remember(p) { mutableStateOf(p.phone) }
    var address by remember(p) { mutableStateOf(p.address) }
    var category by remember(p) { mutableStateOf(p.category) }
    var description by remember(p) { mutableStateOf(p.description) }
    var opening by remember(p) { mutableStateOf(p.openingHours) }
    var closing by remember(p) { mutableStateOf(p.closingHours) }
    var confirm by remember { mutableStateOf(false) }
    // Android system picker (Gallery, Photos, Files...). Cancelling returns null and does nothing.
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) onPhoto(uri) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp).imePadding(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SellerAvatar(p.photo, p.name, 96.dp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ picker.launch(arrayOf("image/*")) }, enabled = !s.busy) {
                    Text(if (p.photo.isBlank()) "Upload profile picture" else "Change picture")
                }
                if (p.photo.isNotBlank()) TextButton(onRemovePhoto, enabled = !s.busy) { Text("Remove") }
            }
            if (s.busy) LinearProgressIndicator(progress = { s.uploadProgress / 100f }, modifier = Modifier.fillMaxWidth())
            Text("Customers and delivery partners can see this picture.", style = MaterialTheme.typography.labelSmall)
        }
        Text(p.email.ifBlank { s.user?.email.orEmpty() }, style = MaterialTheme.typography.titleMedium)
        AssistChip({}, { Text("Account: ${p.status}") })
        OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Business name *") }, singleLine = true)
        OutlinedTextField(phone, { phone = it }, Modifier.fillMaxWidth(), label = { Text("Phone *") }, singleLine = true)
        OutlinedTextField(address, { address = it }, Modifier.fillMaxWidth(), label = { Text("Address") }, minLines = 2)
        OutlinedTextField(category, { category = it }, Modifier.fillMaxWidth(), label = { Text("Business category") }, singleLine = true)
        OutlinedTextField(description, { description = it }, Modifier.fillMaxWidth(), label = { Text("Description") }, minLines = 3)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(opening, { opening = it }, Modifier.weight(1f), label = { Text("Opens") }, singleLine = true)
            OutlinedTextField(closing, { closing = it }, Modifier.weight(1f), label = { Text("Closes") }, singleLine = true)
        }
        Button({ onSave(p.copy(name = name.trim(), phone = phone.trim(), address = address.trim(), category = category.trim(),
            description = description.trim(), openingHours = opening.trim(), closingHours = closing.trim())) },
            Modifier.fillMaxWidth(), enabled = !s.busy) { Text("Save profile") }
        OutlinedButton(onNotifications, Modifier.fillMaxWidth()) { Text("Notifications${if (s.unread > 0) " (${s.unread})" else ""}") }
        OutlinedButton({ confirm = true }, Modifier.fillMaxWidth()) { Text("Log out") }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Log out") }, text = { Text("Do you want to log out?") },
        confirmButton = { TextButton({ confirm = false; onLogout() }) { Text("Log out") } },
        dismissButton = { TextButton({ confirm = false }) { Text("Cancel") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(s: AppState, onBack: () -> Unit, onRead: (NotificationInfo) -> Unit) {
    val ctx = LocalContext.current
    Scaffold(topBar = {
        TopAppBar(title = { Text("Notifications") }, navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } })
    }) { pad ->
        if (s.notifications.isEmpty()) { Box(Modifier.padding(pad)) { EmptyState("No notifications yet.") }; return@Scaffold }
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(s.notifications, key = { it.id }) { n ->
                Card(Modifier.fillMaxWidth().clickable { onRead(n) }) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(if (n.read) n.title else "● ${n.title}", style = MaterialTheme.typography.titleSmall,
                            fontWeight = if (n.read) FontWeight.Normal else FontWeight.Bold)
                        if (n.imageUrl.isNotBlank()) AsyncImage(n.imageUrl, n.title, Modifier.fillMaxWidth().height(140.dp).clip(MaterialTheme.shapes.medium), contentScale = ContentScale.Crop)
                        Text(n.message)
                        if (n.linkUrl.isNotBlank()) Button({ onRead(n); openUrl(ctx, n.linkUrl) }) { Text(n.buttonText.ifBlank { "Open" }) }
                        Text(DateFormat.getDateTimeInstance().format(Date(n.createdAt)), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}
