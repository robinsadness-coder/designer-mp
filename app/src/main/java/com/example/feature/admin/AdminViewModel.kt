package com.example.feature.admin

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.data.AdminRepository
import com.example.core.data.CatalogRepository
import com.example.core.firebase.UiState
import com.example.core.firebase.extractFriendlyFirestoreError
import com.example.core.model.AccountStatus
import com.example.core.model.AffiliateConversion
import com.example.core.model.CommissionStatus
import com.example.core.model.DesignerProfile
import com.example.core.model.DesignerStatus
import com.example.core.model.Order
import com.example.core.model.OrderStatus
import com.example.core.model.PlatformSettings
import com.example.core.model.Product
import com.example.core.model.ProductStatus
import com.example.core.model.UserProfile
import com.example.core.model.UserRole
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class AdminViewModel(
    private val adminRepository: AdminRepository,
    catalogRepository: CatalogRepository,
    val currentUserId: String
) : ViewModel() {

    private val _retrySignal = MutableStateFlow(0)

    val usersState: StateFlow<UiState<List<UserProfile>>> =
        _retrySignal.flatMapLatest { adminRepository.observeAllUsers() }
            .toUiState("Gagal memuat daftar pengguna")

    val designersState: StateFlow<UiState<List<DesignerProfile>>> =
        _retrySignal.flatMapLatest { adminRepository.observeAllDesigners() }
            .toUiState("Gagal memuat profil desainer")

    val productsState: StateFlow<UiState<List<Product>>> =
        _retrySignal.flatMapLatest { adminRepository.observeAllProducts() }
            .toUiState("Gagal memuat daftar produk")

    val ordersState: StateFlow<UiState<List<Order>>> =
        _retrySignal.flatMapLatest { adminRepository.observeAllOrders() }
            .toUiState("Gagal memuat seluruh pesanan platform")

    val conversionsState: StateFlow<UiState<List<AffiliateConversion>>> =
        _retrySignal.flatMapLatest { adminRepository.observeAllConversions() }
            .toUiState("Gagal memuat seluruh konversi komisi")

    val platformSettings: StateFlow<PlatformSettings> =
        _retrySignal.flatMapLatest { catalogRepository.observePlatformSettings() }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(PlatformSettings())
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = PlatformSettings()
            )

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun clearMessage() {
        _message.value = null
    }

    fun retry() {
        _retrySignal.value += 1
    }

    fun curateDesigner(
        designerId: String,
        status: DesignerStatus,
        featuredRank: Long,
        curatedNote: String?
    ) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            adminRepository.updateDesignerCuration(designerId, status, featuredRank, curatedNote)
                .onSuccess {
                    _message.value = "Status kurasi desainer diperbarui ke ${status.labelId}."
                }
                .onFailure { e ->
                    _message.value = extractFriendlyFirestoreError(e, "Gagal memperbarui kurasi desainer.")
                }
            _isBusy.value = false
        }
    }

    fun updateDesignerCommission(designerId: String, commissionPercent: Long?) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            adminRepository.updateDesignerCommission(designerId, commissionPercent)
                .onSuccess {
                    _message.value = if (commissionPercent == null) {
                        "Tarif komisi desainer dikembalikan ke default global."
                    } else {
                        "Tarif komisi desainer diatur ke $commissionPercent%."
                    }
                }
                .onFailure { e ->
                    _message.value = extractFriendlyFirestoreError(e, "Gagal mengatur komisi desainer.")
                }
            _isBusy.value = false
        }
    }

    fun moderateProduct(
        productId: String,
        status: ProductStatus,
        featured: Boolean,
        moderationNote: String?
    ) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            adminRepository.moderateProduct(productId, status, featured, moderationNote)
                .onSuccess {
                    _message.value = "Moderasi produk disimpan (${status.labelId})."
                }
                .onFailure { e ->
                    _message.value = extractFriendlyFirestoreError(e, "Gagal memoderasi produk.")
                }
            _isBusy.value = false
        }
    }

    fun updateProductCommission(productId: String, commissionOverride: Long?) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            adminRepository.updateProductCommission(productId, commissionOverride)
                .onSuccess {
                    _message.value = if (commissionOverride == null) {
                        "Override komisi produk dihapus (ikuti desainer/global)."
                    } else {
                        "Komisi produk diatur ke $commissionOverride%."
                    }
                }
                .onFailure { e ->
                    _message.value = extractFriendlyFirestoreError(e, "Gagal mengatur komisi produk.")
                }
            _isBusy.value = false
        }
    }

    fun updateConversionStatus(conversionId: String, status: CommissionStatus) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            adminRepository.updateConversionStatus(conversionId, status)
                .onSuccess {
                    _message.value = "Status komisi diubah ke ${status.labelId}."
                }
                .onFailure { e ->
                    _message.value = extractFriendlyFirestoreError(e, "Gagal mengubah status komisi.")
                }
            _isBusy.value = false
        }
    }

    fun updateOrderStatus(orderId: String, status: OrderStatus) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            adminRepository.updateOrderStatus(orderId, status)
                .onSuccess {
                    _message.value = "Status pesanan diperbarui ke ${status.labelId}."
                }
                .onFailure { e ->
                    _message.value = extractFriendlyFirestoreError(e, "Gagal memperbarui pesanan.")
                }
            _isBusy.value = false
        }
    }

    fun updateUserRbac(targetUid: String, role: UserRole, accountStatus: AccountStatus) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            adminRepository.updateUserRbac(targetUid, role, accountStatus)
                .onSuccess {
                    _message.value = "Peran & status pengguna diperbarui."
                }
                .onFailure { e ->
                    _message.value = extractFriendlyFirestoreError(e, "Gagal memperbarui RBAC pengguna.")
                }
            _isBusy.value = false
        }
    }

    fun savePlatformSettings(settings: PlatformSettings) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            adminRepository.savePlatformSettings(settings)
                .onSuccess {
                    _message.value = "Pengaturan platform berhasil disimpan."
                }
                .onFailure { e ->
                    _message.value = extractFriendlyFirestoreError(e, "Gagal menyimpan pengaturan platform.")
                }
            _isBusy.value = false
        }
    }

    fun seedCuratedCatalog() {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            adminRepository.seedCuratedAtelierCatalog()
                .onSuccess {
                    _message.value = "Katalog desainer terkurasi & pengaturan awal berhasil ditambahkan ke Firestore!"
                }
                .onFailure { e ->
                    _message.value = extractFriendlyFirestoreError(e, "Gagal menginisialisasi katalog kurasi.")
                }
            _isBusy.value = false
        }
    }

    private fun <T> Flow<T>.toUiState(fallbackError: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, fallbackError, root)
                emit(UiState.Error(extractFriendlyFirestoreError(root, fallbackError)))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    private companion object {
        const val TAG = "AdminVM"
    }
}
