package com.example.feature.auth

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.data.AuthRepository
import com.example.core.firebase.UiState
import com.example.core.firebase.extractFriendlyFirestoreError
import com.example.core.model.UserProfile
import com.example.core.model.UserRole
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SessionViewModel(
    private val authRepository: AuthRepository,
    val currentUserId: String
) : ViewModel() {

    val userProfileState: StateFlow<UiState<UserProfile?>> =
        authRepository.observeUserProfile(currentUserId)
            .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Failed observing user profile", root)
                emit(UiState.Error(extractFriendlyFirestoreError(root, "Gagal memuat profil pengguna.")))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    fun clearError() {
        _actionError.value = null
    }

    fun registerProfile(
        displayName: String,
        role: UserRole,
        city: String?,
        phone: String?
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            _actionError.value = null
            val result = authRepository.registerUserProfile(
                displayName = displayName,
                role = role,
                city = city,
                phone = phone
            )
            result.onFailure { e ->
                _actionError.value = extractFriendlyFirestoreError(e, "Gagal menyimpan pendaftaran.")
            }
            _isSubmitting.value = false
        }
    }

    private companion object {
        const val TAG = "SessionViewModel"
    }
}
