package com.flashpoint.seller

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.flashpoint.seller.core.*
import com.flashpoint.seller.data.*
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AppState(
    val checking: Boolean = true,
    val user: UserInfo? = null,
    val profile: SellerProfile = SellerProfile(),
    val profileLoaded: Boolean = false,
    val products: List<ProductItem> = emptyList(),
    val categories: List<CategoryItem> = emptyList(),
    val orders: List<OrderItem> = emptyList(),
    val notifications: List<NotificationInfo> = emptyList(),
    val authLoading: Boolean = false,
    val authError: String? = null,
    val busy: Boolean = false,
    val uploadProgress: Int = 0,
    val message: String? = null,
) {
    val unread: Int get() = notifications.count { !it.read }
}

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val auth = FirebaseAuth.getInstance()
    private val authRepo = AuthRepository()
    private val catalog = CatalogRepository()
    private val orderRepo = OrderRepository()
    private val notifRepo = NotificationRepository()

    private val _state = MutableStateFlow(AppState())
    val state: StateFlow<AppState> = _state
    private val userJobs = mutableListOf<Job>()
    private var saveJob: Job? = null
    private val listener = FirebaseAuth.AuthStateListener { onUser(it.currentUser) }

    init { auth.addAuthStateListener(listener) }
    override fun onCleared() { auth.removeAuthStateListener(listener) }

    private fun onUser(u: FirebaseUser?) {
        userJobs.forEach { it.cancel() }; userJobs.clear()
        if (u == null) { _state.value = AppState(checking = false); return }
        _state.update { it.copy(checking = false, user = UserInfo(u.uid, u.email.orEmpty())) }
        userJobs += viewModelScope.launch {
            authRepo.profile(u.uid).catch { }.collect { p -> _state.update { it.copy(profile = p, profileLoaded = true) } }
        }
        userJobs += viewModelScope.launch { catalog.products(u.uid).catch { }.collect { p -> _state.update { it.copy(products = p) } } }
        userJobs += viewModelScope.launch { catalog.categories(u.uid).catch { }.collect { c -> _state.update { it.copy(categories = c) } } }
        userJobs += viewModelScope.launch { orderRepo.orders(u.uid).catch { }.collect { o -> _state.update { it.copy(orders = o) } } }
        userJobs += viewModelScope.launch { notifRepo.notifications(u.uid).catch { }.collect { n -> _state.update { it.copy(notifications = n) } } }
        FirebaseMessaging.getInstance().token.addOnSuccessListener { t ->
            Db.db.getReference("sellers/${u.uid}/fcmTokens/$t").setValue(true)
        }
    }

    fun toast(msg: String) = _state.update { it.copy(message = msg) }
    fun messageShown() = _state.update { it.copy(message = null) }
    fun clearAuthError() = _state.update { it.copy(authError = null) }

    private fun authAction(block: suspend () -> Unit) {
        viewModelScope.launch {
            _state.update { it.copy(authLoading = true, authError = null) }
            try { block() }
            catch (e: CancellationException) { throw e }
            catch (e: GetCredentialCancellationException) { }
            catch (e: Exception) { _state.update { it.copy(authError = e.toUserMessage()) } }
            finally { _state.update { it.copy(authLoading = false) } }
        }
    }

    fun signIn(email: String, password: String) {
        if (email.isBlank() || password.isBlank()) { _state.update { it.copy(authError = "Please complete all required fields.") }; return }
        authAction { authRepo.signIn(email.trim(), password) }
    }

    fun register(name: String, email: String, phone: String, password: String) {
        if (name.isBlank() || email.isBlank() || phone.isBlank() || password.isBlank()) {
            _state.update { it.copy(authError = "Please complete all required fields.") }; return
        }
        if (password.length < 6) { _state.update { it.copy(authError = "Please choose a stronger password.") }; return }
        authAction { authRepo.register(name.trim(), email.trim(), phone.trim(), password) }
    }

    fun google(ctx: Context) = authAction { authRepo.signInWithGoogle(ctx) }
    fun signOut(ctx: Context) { viewModelScope.launch { authRepo.signOut(ctx) } }

    private fun act(ok: String?, block: suspend (String) -> Unit) {
        val uid = _state.value.user?.uid ?: return
        viewModelScope.launch {
            _state.update { it.copy(busy = true) }
            try { block(uid); if (ok != null) toast(ok) }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { toast(e.toUserMessage()) }
            finally { _state.update { it.copy(busy = false) } }
        }
    }

    fun saveProfile(p: SellerProfile) {
        if (p.name.isBlank() || p.phone.isBlank()) { toast("Please complete all required fields."); return }
        act("Profile updated.") { authRepo.updateProfile(it, p) }
    }

    // --- profile picture
    fun uploadPhoto(uri: Uri) = act("Profile picture updated.") { uid ->
        _state.update { it.copy(uploadProgress = 0) }
        val m = CloudinaryUploader.upload(getApplication(), uri) { p -> _state.update { it.copy(uploadProgress = p) } }
        authRepo.setPhoto(uid, m.url, m.publicId)
    }

    fun removePhoto() = act("Profile picture removed.") { authRepo.removePhoto(it) }

    // --- categories
    fun saveCategory(id: String?, name: String) = act("Category saved.") { catalog.saveCategory(it, id, name) }
    fun deleteCategory(c: CategoryItem, moveTo: CategoryItem?) = act("Category deleted.") { catalog.deleteCategory(it, c, moveTo) }

    // --- products
    fun saveProduct(d: ProductDraft, kept: List<ImageMeta>, newImages: List<Uri>, onSuccess: () -> Unit) {
        val uid = _state.value.user?.uid ?: return
        if (!_state.value.profile.approved) { toast("Your account is awaiting admin approval."); return }
        if (_state.value.busy) return
        saveJob = viewModelScope.launch {
            _state.update { it.copy(busy = true, uploadProgress = 0) }
            try {
                catalog.saveProduct(getApplication(), uid, d, kept, newImages) { p -> _state.update { it.copy(uploadProgress = p) } }
                toast("Product saved.")
                onSuccess()
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { toast(e.toUserMessage()) }
            finally { _state.update { it.copy(busy = false) } }
        }
    }

    fun cancelSave() { saveJob?.cancel(); _state.update { it.copy(busy = false) }; toast("Upload cancelled.") }
    fun setAvailable(id: String, v: Boolean) = act(null) { catalog.setAvailable(it, id, v) }
    fun deleteProduct(id: String) = act("Product deleted.") { catalog.deleteProduct(it, id) }

    // --- orders
    fun accept(o: OrderItem) = act("Order accepted.") { orderRepo.accept(it, o) }
    fun reject(o: OrderItem) = act("Order rejected.") { orderRepo.setStatus(o.id, "CANCELLED") }
    fun ready(o: OrderItem) = act("Marked ready for pickup.") { orderRepo.setStatus(o.id, "READY_FOR_PICKUP") }

    fun markRead(n: NotificationInfo) {
        val uid = _state.value.user?.uid ?: return
        if (n.read) return
        viewModelScope.launch { runCatching { notifRepo.markRead(uid, n.id) } }
    }
}
