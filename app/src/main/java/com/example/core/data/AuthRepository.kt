package com.example.core.data

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.core.firebase.OperationType
import com.example.core.firebase.handleFirestoreError
import com.example.core.model.AccountStatus
import com.example.core.model.UserProfile
import com.example.core.model.UserRole
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        trySend(firebaseAuth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

class AuthRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    fun currentUser(): FirebaseUser? = auth.currentUser

    fun observeUserProfile(uid: String): Flow<UserProfile?> =
        db.collection("users").document(uid)
            .snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) null
                else snapshot.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }

    suspend fun registerUserProfile(
        displayName: String,
        role: UserRole,
        city: String?,
        phone: String?
    ): Result<Unit> {
        val currentUser = auth.currentUser
            ?: return Result.failure(IllegalStateException("Pengguna belum login dengan Google."))
        val uid = currentUser.uid
        val path = "users/$uid"
        return try {
            val cleanName = displayName.trim().ifBlank {
                currentUser.displayName ?: "Anggota Atelier"
            }
            require(cleanName.length in 2..60) { "Nama tampilan harus 2–60 karakter." }
            val email = currentUser.email ?: "member@atelierkurasi.id"
            val profile = UserProfile(
                uid = uid,
                displayName = cleanName,
                email = email,
                role = role.firestoreValue,
                accountStatus = AccountStatus.ACTIVE.firestoreValue,
                photoUrl = currentUser.photoUrl?.toString(),
                phone = phone?.trim()?.takeIf { it.isNotBlank() },
                city = city?.trim()?.takeIf { it.isNotBlank() }
            )
            db.collection("users").document(uid).set(profile.toCreateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateOwnProfile(
        displayName: String,
        city: String?,
        phone: String?
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Pengguna belum login."))
        val path = "users/$uid"
        return try {
            val cleanName = displayName.trim()
            require(cleanName.length in 2..60) { "Nama tampilan harus 2–60 karakter." }
            val payload = mutableMapOf<String, Any>(
                "displayName" to cleanName,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            city?.trim()?.takeIf { it.isNotBlank() }?.take(60)?.let { payload["city"] = it }
            phone?.trim()?.takeIf { it.isNotBlank() }?.take(30)?.let { payload["phone"] = it }
            db.collection("users").document(uid).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    companion object {
        private const val TAG = "Auth"

        fun attemptAutoSignIn(
            context: Context,
            credentialManager: CredentialManager,
            onAuthSuccess: () -> Unit,
            onUnauthenticated: () -> Unit,
            scope: CoroutineScope
        ) {
            if (Firebase.auth.currentUser != null) {
                onAuthSuccess()
                return
            }
            val clientId = try {
                context.getString(R.string.default_web_client_id)
            } catch (_: Exception) {
                onUnauthenticated()
                return
            }
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(clientId)
                .setAutoSelectEnabled(true)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()
            scope.launch {
                try {
                    val cred = credentialManager.getCredential(context, request).credential
                    if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                        val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                        Firebase.auth.signInWithCredential(
                            GoogleAuthProvider.getCredential(token, null)
                        ).await()
                        onAuthSuccess()
                    } else {
                        onUnauthenticated()
                    }
                } catch (_: Exception) {
                    onUnauthenticated()
                }
            }
        }

        fun onGoogleSignInClicked(
            context: Context,
            credentialManager: CredentialManager,
            onAuthSuccess: () -> Unit,
            onAuthError: (String) -> Unit,
            scope: CoroutineScope,
            onAuthCancelled: () -> Unit = {}
        ) {
            val clientId = try {
                context.getString(R.string.default_web_client_id)
            } catch (_: Exception) {
                onAuthError("Konfigurasi Google Sign-In tidak ditemukan (default_web_client_id).")
                return
            }
            val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(signInOption)
                .build()
            scope.launch {
                try {
                    val activityContext = context as? Activity
                        ?: throw IllegalStateException("Activity context diperlukan untuk Google Sign-In.")
                    val cred = credentialManager.getCredential(activityContext, request).credential
                    if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                        val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                        Firebase.auth.signInWithCredential(
                            GoogleAuthProvider.getCredential(token, null)
                        ).await()
                        onAuthSuccess()
                    } else {
                        onAuthError("Tipe kredensial tidak dikenali.")
                    }
                } catch (e: GetCredentialCancellationException) {
                    Log.w(TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
                    onAuthCancelled()
                } catch (e: Exception) {
                    Log.e(TAG, "Google Sign-In failed", e)
                    onAuthError(e.localizedMessage ?: "Gagal masuk dengan Google.")
                }
            }
        }

        fun signOut(
            credentialManager: CredentialManager,
            scope: CoroutineScope,
            onSignOutComplete: () -> Unit = {}
        ) {
            scope.launch {
                withContext(NonCancellable) {
                    try {
                        credentialManager.clearCredentialState(ClearCredentialStateRequest())
                    } catch (e: Exception) {
                        Log.w(TAG, "Failed to clear credential state: ${e.message}")
                    } finally {
                        Firebase.auth.signOut()
                        onSignOutComplete()
                    }
                }
            }
        }
    }
}
