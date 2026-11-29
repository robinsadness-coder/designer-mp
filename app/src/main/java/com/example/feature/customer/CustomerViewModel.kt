package com.example.feature.customer

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.data.CartAndOrderRepository
import com.example.core.data.CatalogRepository
import com.example.core.data.ShippingDetailsInput
import com.example.core.firebase.UiState
import com.example.core.firebase.extractFriendlyFirestoreError
import com.example.core.model.AffiliateLink
import com.example.core.model.CartItem
import com.example.core.model.DesignerProfile
import com.example.core.model.Order
import com.example.core.model.OrderItem
import com.example.core.model.OrderStatus
import com.example.core.model.PlatformSettings
import com.example.core.model.Product
import com.example.core.model.ProductRatingSummary
import com.example.core.model.ProductReview
import com.example.core.model.computeProductRatingSummaries
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class CustomerViewModel(
    private val catalogRepository: CatalogRepository,
    private val cartAndOrderRepository: CartAndOrderRepository,
    val currentUserId: String
) : ViewModel() {

    private val _retrySignal = MutableStateFlow(0)

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow("Semua")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    private val _activeAffiliateCode = MutableStateFlow<String?>(null)
    val activeAffiliateCode: StateFlow<String?> = _activeAffiliateCode.asStateFlow()

    private val _resolvedAffiliateLink = MutableStateFlow<AffiliateLink?>(null)
    val resolvedAffiliateLink: StateFlow<AffiliateLink?> = _resolvedAffiliateLink.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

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

    val designersState: StateFlow<UiState<List<DesignerProfile>>> =
        _retrySignal.flatMapLatest { catalogRepository.observeApprovedDesigners() }
            .toUiState("Gagal memuat kurasi desainer")

    val productsState: StateFlow<UiState<List<Product>>> =
        _retrySignal.flatMapLatest { catalogRepository.observeActiveProducts() }
            .toUiState("Gagal memuat katalog produk")

    val filteredProductsState: StateFlow<UiState<List<Product>>> =
        combine(productsState, _searchQuery, _selectedCategory) { state, query, category ->
            when (state) {
                is UiState.Loading -> UiState.Loading
                is UiState.Error -> state
                is UiState.Success -> {
                    val q = query.trim().lowercase()
                    val filtered = state.data.filter { product ->
                        val matchesCategory = category == "Semua" ||
                            product.category.equals(category, ignoreCase = true)
                        val matchesQuery = q.isBlank() ||
                            product.title.lowercase().contains(q) ||
                            product.brandName.lowercase().contains(q) ||
                            product.designerName.lowercase().contains(q) ||
                            product.category.lowercase().contains(q)
                        matchesCategory && matchesQuery
                    }
                    UiState.Success(filtered)
                }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val allReviewsState: StateFlow<UiState<List<ProductReview>>> =
        _retrySignal.flatMapLatest { catalogRepository.observeAllReviews() }
            .toUiState("Gagal memuat ulasan produk")

    val productRatingsMap: StateFlow<Map<String, ProductRatingSummary>> =
        allReviewsState.map { state ->
            when (state) {
                is UiState.Success -> computeProductRatingSummaries(state.data)
                else -> emptyMap()
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyMap()
        )

    val myReviewsMap: StateFlow<Map<String, ProductReview>> =
        _retrySignal.flatMapLatest { cartAndOrderRepository.observeCustomerReviews(currentUserId) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(emptyList())
            }
            .map { reviews ->
                reviews.associateBy { "${it.orderId}_${it.productId}" }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = emptyMap()
            )

    val cartItemsState: StateFlow<UiState<List<CartItem>>> =
        _retrySignal.flatMapLatest { cartAndOrderRepository.observeCartItems(currentUserId) }
            .toUiState("Gagal memuat keranjang belanja")

    val ordersState: StateFlow<UiState<List<Order>>> =
        _retrySignal.flatMapLatest { cartAndOrderRepository.observeCustomerOrders(currentUserId) }
            .toUiState("Gagal memuat riwayat pesanan")

    fun retry() {
        _retrySignal.value += 1
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setCategory(category: String) {
        _selectedCategory.value = category
    }

    fun clearMessage() {
        _message.value = null
    }

    fun applyAffiliateCode(
        code: String?,
        productId: String? = null,
        designerId: String? = null
    ) {
        val clean = code?.trim()?.uppercase()?.takeIf { it.isNotBlank() }
        if (clean == null) {
            _activeAffiliateCode.value = null
            _resolvedAffiliateLink.value = null
            return
        }
        val alreadyMatched = clean == _activeAffiliateCode.value &&
            _resolvedAffiliateLink.value != null &&
            ((productId != null && _resolvedAffiliateLink.value?.productId == productId) ||
                (designerId != null && _resolvedAffiliateLink.value?.designerId == designerId))
        if (alreadyMatched) return

        _activeAffiliateCode.value = clean
        viewModelScope.launch {
            _isBusy.value = true
            val result = catalogRepository.resolveAndTrackAffiliateCode(
                rawCode = clean,
                productId = productId,
                designerId = designerId
            )
            result.onSuccess { link ->
                _resolvedAffiliateLink.value = link
                if (link != null) {
                    _message.value = "Kode affiliator ${link.code} aktif."
                } else {
                    _message.value = "Kode $clean diterapkan, namun belum terdaftar pada katalog aktif."
                }
            }.onFailure { e ->
                _message.value = extractFriendlyFirestoreError(e, "Gagal memverifikasi kode affiliator.")
            }
            _isBusy.value = false
        }
    }

    fun addToCart(
        product: Product,
        size: String,
        color: String,
        quantity: Long
    ) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = cartAndOrderRepository.addToCart(
                product = product,
                selectedSize = size,
                selectedColor = color,
                quantity = quantity,
                affiliateCode = _activeAffiliateCode.value
            )
            result.onSuccess {
                _message.value = "\"${product.title}\" ($size, $color) ditambahkan ke keranjang."
            }.onFailure { e ->
                _message.value = extractFriendlyFirestoreError(e, "Gagal menambahkan ke keranjang.")
            }
            _isBusy.value = false
        }
    }

    fun updateCartQuantity(itemId: String, newQty: Long) {
        viewModelScope.launch {
            cartAndOrderRepository.updateCartItemQuantity(itemId, newQty)
                .onFailure { e ->
                    _message.value = extractFriendlyFirestoreError(e, "Gagal memperbarui jumlah item.")
                }
        }
    }

    fun removeCartItem(itemId: String) {
        viewModelScope.launch {
            cartAndOrderRepository.removeCartItem(itemId)
                .onFailure { e ->
                    _message.value = extractFriendlyFirestoreError(e, "Gagal menghapus item.")
                }
        }
    }

    fun checkout(
        shipping: ShippingDetailsInput,
        cartItems: List<CartItem>,
        onSuccess: (orderId: String) -> Unit
    ) {
        if (_isBusy.value) return
        val productsMap = (productsState.value as? UiState.Success)?.data
            ?.associateBy { it.id }
            .orEmpty()
        val designersMap = (designersState.value as? UiState.Success)?.data
            ?.associateBy { it.id }
            .orEmpty()
        viewModelScope.launch {
            _isBusy.value = true
            val result = cartAndOrderRepository.checkoutCart(
                shipping = shipping,
                cartItems = cartItems,
                productsById = productsMap,
                designersById = designersMap,
                platformSettings = platformSettings.value,
                sessionAffiliateCode = _activeAffiliateCode.value
            )
            result.onSuccess { orderId ->
                _message.value = "Pesanan #${orderId.take(10).uppercase()} berhasil dibuat!"
                onSuccess(orderId)
            }.onFailure { e ->
                _message.value = extractFriendlyFirestoreError(e, "Gagal melakukan checkout.")
            }
            _isBusy.value = false
        }
    }

    fun updateOrderStatus(orderId: String, status: OrderStatus) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            cartAndOrderRepository.updateCustomerOrderStatus(orderId, status)
                .onSuccess {
                    _message.value = "Status pesanan diperbarui ke ${status.labelId}."
                }
                .onFailure { e ->
                    _message.value = extractFriendlyFirestoreError(e, "Gagal memperbarui status pesanan.")
                }
            _isBusy.value = false
        }
    }

    fun submitProductReview(
        order: Order,
        item: OrderItem,
        customerName: String,
        rating: Int,
        comment: String,
        onSuccess: () -> Unit
    ) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            cartAndOrderRepository.submitProductReview(
                order = order,
                item = item,
                customerName = customerName,
                rating = rating,
                comment = comment
            ).onSuccess {
                _message.value = "Terima kasih! Ulasan $rating bintang untuk \"${item.title}\" tersimpan."
                onSuccess()
            }.onFailure { e ->
                _message.value = extractFriendlyFirestoreError(e, "Gagal mengirim ulasan produk.")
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
        const val TAG = "CustomerVM"
    }
}
