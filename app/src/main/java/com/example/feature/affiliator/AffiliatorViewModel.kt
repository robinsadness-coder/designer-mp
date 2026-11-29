package com.example.feature.affiliator

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.data.AffiliateRepository
import com.example.core.data.CatalogRepository
import com.example.core.firebase.UiState
import com.example.core.firebase.extractFriendlyFirestoreError
import com.example.core.model.AffiliateConversion
import com.example.core.model.AffiliateLink
import com.example.core.model.DesignerProfile
import com.example.core.model.PlatformSettings
import com.example.core.model.Product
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
class AffiliatorViewModel(
    private val affiliateRepository: AffiliateRepository,
    catalogRepository: CatalogRepository,
    val currentUserId: String
) : ViewModel() {

    private val _retrySignal = MutableStateFlow(0)

    val linksState: StateFlow<UiState<List<AffiliateLink>>> =
        _retrySignal.flatMapLatest { affiliateRepository.observeMyAffiliateLinks(currentUserId) }
            .toUiState("Gagal memuat link affiliator")

    val conversionsState: StateFlow<UiState<List<AffiliateConversion>>> =
        _retrySignal.flatMapLatest { affiliateRepository.observeMyConversions(currentUserId) }
            .toUiState("Gagal memuat riwayat konversi")

    val activeProductsState: StateFlow<UiState<List<Product>>> =
        _retrySignal.flatMapLatest { catalogRepository.observeActiveProducts() }
            .toUiState("Gagal memuat produk kurasi")

    val approvedDesignersState: StateFlow<UiState<List<DesignerProfile>>> =
        _retrySignal.flatMapLatest { catalogRepository.observeApprovedDesigners() }
            .toUiState("Gagal memuat daftar desainer terkurasi")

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

    fun createProductLink(product: Product, customCode: String, onDone: () -> Unit) {
        if (_isBusy.value) return
        val designers = (approvedDesignersState.value as? UiState.Success)?.data.orEmpty()
        val designer = designers.firstOrNull { it.id == product.designerId }
        viewModelScope.launch {
            _isBusy.value = true
            affiliateRepository.createProductAffiliateLink(
                product = product,
                designer = designer,
                platformSettings = platformSettings.value,
                customCode = customCode
            )
                .onSuccess { link ->
                    _message.value = "Kode affiliator ${link.code} (komisi ${link.commissionPercent}%) berhasil dibuat."
                    onDone()
                }
                .onFailure { e ->
                    _message.value = extractFriendlyFirestoreError(e, "Gagal membuat link affiliator.")
                }
            _isBusy.value = false
        }
    }

    fun createDesignerLink(designer: DesignerProfile, customCode: String, onDone: () -> Unit) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            affiliateRepository.createDesignerAffiliateLink(
                designer = designer,
                platformSettings = platformSettings.value,
                customCode = customCode
            )
                .onSuccess { link ->
                    _message.value = "Kode koleksi ${designer.brandName} (${link.code}) berhasil dibuat."
                    onDone()
                }
                .onFailure { e ->
                    _message.value = extractFriendlyFirestoreError(e, "Gagal membuat link koleksi desainer.")
                }
            _isBusy.value = false
        }
    }

    fun toggleLinkActive(link: AffiliateLink) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            affiliateRepository.toggleAffiliateLinkActive(link.id, !link.active)
                .onSuccess {
                    _message.value = "Link ${link.code} ${if (!link.active) "diaktifkan" else "dinonaktifkan"}."
                }
                .onFailure { e ->
                    _message.value = extractFriendlyFirestoreError(e, "Gagal mengubah status link.")
                }
            _isBusy.value = false
        }
    }

    fun deleteLink(linkId: String) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            affiliateRepository.deleteAffiliateLink(linkId)
                .onSuccess { _message.value = "Link affiliator dihapus." }
                .onFailure { e -> _message.value = extractFriendlyFirestoreError(e, "Gagal menghapus link.") }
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
        const val TAG = "AffiliatorVM"
    }
}
