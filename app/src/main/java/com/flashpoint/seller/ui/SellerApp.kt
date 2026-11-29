package com.flashpoint.seller.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.flashpoint.seller.AppViewModel
import com.flashpoint.seller.core.ProductItem
import com.flashpoint.seller.ui.screens.*

private val TABS = listOf("Dashboard", "Orders", "Products", "Categories", "Reports", "Profile")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SellerApp(vm: AppViewModel = viewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    val snack = remember { SnackbarHostState() }
    val online by rememberIsOnline()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var registerMode by rememberSaveable { mutableStateOf(false) }
    var editorOpen by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<ProductItem?>(null) }
    var showNotifications by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(s.message) { s.message?.let { snack.showSnackbar(it); vm.messageShown() } }
    LaunchedEffect(registerMode) { vm.clearAuthError() }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            if (!online) Text("No internet connection. Please check your network.",
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.errorContainer).padding(8.dp),
                color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall)
            Box(Modifier.weight(1f)) {
                when {
                    s.checking -> Loading()
                    s.user == null -> AuthScreen(registerMode, s, { registerMode = !registerMode }, vm::signIn, vm::register, vm::google)
                    !s.profileLoaded -> Loading()
                    !s.profile.approved -> ApprovalScreen(s) { vm.signOut(ctx) }
                    editorOpen -> {
                        BackHandler { if (s.busy) vm.cancelSave(); editorOpen = false }
                        ProductEditor(s, editing, { editorOpen = false }, { d, kept, uris -> vm.saveProduct(d, kept, uris) { editorOpen = false } }, vm::cancelSave)
                    }
                    showNotifications -> {
                        BackHandler { showNotifications = false }
                        NotificationsScreen(s, { showNotifications = false }, vm::markRead)
                    }
                    else -> Scaffold(
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        topBar = {
                            TopAppBar(title = { Text("flashpoint seller") }, actions = {
                                Text(TABS[tab], Modifier.padding(end = 4.dp), style = MaterialTheme.typography.titleSmall)
                                IconButton({ showNotifications = true }) {
                                    BadgedBox(badge = { if (s.unread > 0) Badge { Text("${s.unread}") } }) { Icon(Icons.Default.Notifications, "Notifications") }
                                }
                            })
                        },
                        bottomBar = {
                            NavigationBar {
                                listOf(Icons.Default.Dashboard, Icons.Default.ShoppingBag, Icons.Default.Inventory2,
                                    Icons.Default.Category, Icons.Default.BarChart, Icons.Default.Person).forEachIndexed { i, icon ->
                                    NavigationBarItem(tab == i, { tab = i }, { Icon(icon, TABS[i]) }, label = { Text(TABS[i], maxLines = 1) }, alwaysShowLabel = false)
                                }
                            }
                        },
                    ) { pad ->
                        Box(Modifier.padding(pad)) {
                            when (tab) {
                                0 -> DashboardScreen(s)
                                1 -> OrdersScreen(s, vm::accept, vm::reject, vm::ready)
                                2 -> ProductsScreen(s, { editing = null; editorOpen = true }, { editing = it; editorOpen = true }, vm::setAvailable, vm::deleteProduct)
                                3 -> CategoriesScreen(s, vm::saveCategory, vm::deleteCategory)
                                4 -> ReportsScreen(s)
                                else -> ProfileScreen(s, vm::saveProfile, { showNotifications = true }, { vm.signOut(ctx) }, vm::uploadPhoto, vm::removePhoto)
                            }
                        }
                    }
                }
            }
        }
        SnackbarHost(snack, Modifier.align(Alignment.BottomCenter).padding(bottom = 88.dp))
    }
}
