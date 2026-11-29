package com.flashpoint.seller.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.flashpoint.seller.AppState
import com.flashpoint.seller.ui.GoogleButton
import com.flashpoint.seller.ui.OrDivider

@Composable
fun AuthScreen(
    register: Boolean, s: AppState, onSwitch: () -> Unit,
    onLogin: (String, String) -> Unit, onRegister: (String, String, String, String) -> Unit,
    onGoogle: (android.content.Context) -> Unit,
) {
    val ctx = LocalContext.current
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var show by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp).imePadding(),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text("FLASH POINT Seller", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
        Text(if (register) "Become a seller" else "Seller sign in", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(20.dp))

        // 1st option: Google
        GoogleButton({ onGoogle(ctx) }, enabled = !s.authLoading)
        OrDivider()

        // 2nd option: email and password
        if (register) {
            OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Business name") }, singleLine = true)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(phone, { phone = it }, Modifier.fillMaxWidth(), label = { Text("Phone") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
            Spacer(Modifier.height(8.dp))
        }
        OutlinedTextField(email, { email = it }, Modifier.fillMaxWidth(), label = { Text("Email") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(password, { password = it }, Modifier.fillMaxWidth(), label = { Text("Password") }, singleLine = true,
            visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            trailingIcon = { IconButton({ show = !show }) { Icon(if (show) Icons.Default.VisibilityOff else Icons.Default.Visibility, "Toggle password") } })
        s.authError?.let { Spacer(Modifier.height(8.dp)); Text(it, color = MaterialTheme.colorScheme.error) }
        Spacer(Modifier.height(16.dp))
        Button({ if (register) onRegister(name, email, phone, password) else onLogin(email, password) },
            Modifier.fillMaxWidth().height(52.dp), enabled = !s.authLoading) {
            if (s.authLoading) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
            else Text(if (register) "Continue with email" else "Sign in with email")
        }
        TextButton(onSwitch) { Text(if (register) "Already a seller? Sign in" else "New seller? Create an account") }
    }
}

@Composable
fun ApprovalScreen(s: AppState, onLogout: () -> Unit) {
    val msg = when (s.profile.status) {
        "REJECTED" -> "Your application was not approved. Please contact support."
        "SUSPENDED" -> "Your account is suspended. Please contact support."
        else -> "Your account is awaiting admin approval."
    }
    Column(Modifier.fillMaxSize().padding(24.dp), Arrangement.Center, Alignment.CenterHorizontally) {
        Text(msg, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        Text("You can sign in again any time. This screen updates by itself once you are approved.", style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(16.dp))
        OutlinedButton(onLogout) { Text("Log out") }
    }
}
