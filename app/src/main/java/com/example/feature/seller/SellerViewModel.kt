package com.example.feature.seller

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.data.SellerRepository
import com.example.core.firebase.StorageService
import com.example.core.firebase.UiState
import com.example.core.firebase.extractFriendlyFirestoreError
import com.example.core.model.DesignerProfile
import com.example.core.model.Order
import com.example.core.model.OrderStatus
import com.example.core.model.Product
import com.example.core.model.ProductStatus
import com.example.core.model.ProductVariant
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
class SellerViewModel(
    private val sellerRepository: SellerRepository,
    private val storageService: StorageService,
    val currentUserId: String
) : ViewModel() {

    private val _retrySignal = MutableStateFlow(0)

    val designerProfilesState: StateFlow<UiState<List<DesignerProfile>>> =
        _retrySignal.flatMapLatest { sellerRepository.observeSellerDesignerProfiles(currentUserId) }
            .toUiState("Gagal memuat profil desainer")

    val productsState: StateFlow<UiState<List<Product>>> =
        _retrySignal.flatMapLatest { sellerRepository.observeSellerProducts(currentUserId) }
            .toUiState("Gagal memuat produk seller")

    val ordersState: StateFlow<UiState<List<Order>>> =
        _retrySignal.flatMapLatest { sellerRepository.observeSellerOrders(currentUserId) }
            .toUiState("Gagal memuat pesanan masuk")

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

    fun saveDesignerProfile(existing: DesignerProfile?, draft: DesignerProfile, onDone: () -> Unit = {}) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = if (existing == null || existing.id.isBlank()) {
                sellerRepository.submitDesignerProfile(draft).map { Unit }
            } else {
                sellerRepository.updateDesignerProfile(draft.copy(id = existing.id))
            }
            result.onSuccess {
                _message.value = if (existing == null) {
                    "Profil rumah mode diajukan untuk kurasi Super Admin."
                } else {
                    "Profil rumah mode berhasil diperbarui."
                }
                onDone()
            }.onFailure { e ->
                _message.value = extractFriendlyFirestoreError(e, "Gagal menyimpan profil desainer.")
            }
            _isBusy.value = false
        }
    }

    fun saveProduct(existingId: String?, product: Product, onDone: () -> Unit) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = if (existingId.isNullOrBlank()) {
                sellerRepository.createProduct(product).map { Unit }
            } else {
                sellerRepository.updateProduct(product.copy(id = existingId))
            }
            result.onSuccess {
                _message.value = if (existingId.isNullOrBlank()) {
                    "Produk baru berhasil ditambahkan ke katalog."
                } else {
                    "Perubahan produk berhasil disimpan."
                }
                onDone()
            }.onFailure { e ->
                _message.value = extractFriendlyFirestoreError(e, "Gagal menyimpan produk.")
            }
            _isBusy.value = false
        }
    }

    fun toggleProductStatus(product: Product) {
        if (_isBusy.value) return
        if (product.resolvedStatus() == ProductStatus.MODERATION_HOLD) {
            _message.value = "Produk sedang ditahan moderasi Super Admin."
            return
        }
        val next = if (product.resolvedStatus() == ProductStatus.ACTIVE) {
            ProductStatus.ARCHIVED
        } else {
            ProductStatus.ACTIVE
        }
        viewModelScope.launch {
            _isBusy.value = true
            sellerRepository.toggleProductStatus(product.id, next)
                .onSuccess {
                    _message.value = "Status \"${product.title}\" diubah ke ${next.labelId}."
                }
                .onFailure { e ->
                    _message.value = extractFriendlyFirestoreError(e, "Gagal mengubah status produk.")
                }
            _isBusy.value = false
        }
    }

    fun updateVariants(productId: String, variants: List<ProductVariant>, onDone: () -> Unit) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            sellerRepository.updateProductVariantsAndStock(productId, variants)
                .onSuccess {
                    _message.value = "Varian dan stok produk berhasil diperbarui."
                    onDone()
                }
                .onFailure { e ->
                    _message.value = extractFriendlyFirestoreError(e, "Gagal memperbarui stok varian.")
                }
            _isBusy.value = false
        }
    }

    fun uploadLookbookPhoto(uri: Uri, onUploaded: (String) -> Unit) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = storageService.uploadProductLookbookImage(uri, currentUserId)
            res.onSuccess { downloadUrl ->
                _message.value = "Foto lookbook berhasil diunggah ke Firebase Storage."
                onUploaded(downloadUrl)
            }.onFailure { e ->
                _message.value = e.message ?: "Gagal mengunggah foto ke Storage."
            }
            _isBusy.value = false
        }
    }

    fun advanceOrderStatus(orderId: String, nextStatus: OrderStatus) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            sellerRepository.advanceOrderStatus(orderId, nextStatus)
                .onSuccess {
                    _message.value = "Status pesanan diperbarui ke ${nextStatus.labelId}."
                }
                .onFailure { e ->
                    _message.value = extractFriendlyFirestoreError(e, "Gagal memperbarui pesanan.")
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
        const val TAG = "SellerVM"
    }
}
