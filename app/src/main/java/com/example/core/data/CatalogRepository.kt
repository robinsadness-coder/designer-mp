package com.example.core.data

import com.example.core.firebase.OperationType
import com.example.core.firebase.handleFirestoreError
import com.example.core.model.AffiliateLink
import com.example.core.model.DesignerProfile
import com.example.core.model.PlatformSettings
import com.example.core.model.Product
import com.example.core.model.ProductStatus
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CatalogRepository(
    private val db: FirebaseFirestore
) {
    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Pengguna harus login.")

    fun observeApprovedDesigners(): Flow<List<DesignerProfile>> =
        db.collection("designer_profiles")
            .whereEqualTo("status", "approved")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    DesignerProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedBy { if (it.featuredRank <= 0L) 999L else it.featuredRank }
            }

    fun observeDesigner(designerId: String): Flow<DesignerProfile?> =
        db.collection("designer_profiles")
            .document(designerId)
            .snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) null
                else snapshot.toObject(
                    DesignerProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }

    fun observeActiveProducts(): Flow<List<Product>> =
        db.collection("products")
            .whereEqualTo("status", ProductStatus.ACTIVE.firestoreValue)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    Product::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedWith(
                    compareByDescending<Product> { it.featured }
                        .thenByDescending { it.createdAt?.seconds ?: 0L }
                )
            }

    fun observeProduct(productId: String): Flow<Product?> =
        db.collection("products")
            .document(productId)
            .snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) null
                else snapshot.toObject(
                    Product::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }

    fun observePlatformSettings(): Flow<PlatformSettings> =
        db.collection("platform_settings")
            .document("global")
            .snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) PlatformSettings()
                else snapshot.toObject(
                    PlatformSettings::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: PlatformSettings()
            }

    suspend fun resolveAndTrackAffiliateCode(
        rawCode: String,
        productId: String? = null,
        designerId: String? = null
    ): Result<AffiliateLink?> {
        val cleanCode = rawCode.trim().uppercase()
        if (cleanCode.isBlank()) return Result.success(null)
        val path = "affiliate_links"
        return try {
            requireUserId()
            val querySnap = db.collection("affiliate_links")
                .whereEqualTo("active", true)
                .whereEqualTo("code", cleanCode)
                .get()
                .await()
            val candidates = querySnap.toObjects(
                AffiliateLink::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            val matched = candidates.firstOrNull { link ->
                (productId != null && link.targetType == "product" && link.productId == productId) ||
                    (designerId != null && link.targetType == "designer" && link.designerId == designerId)
            } ?: candidates.firstOrNull()

            if (matched != null && matched.id.isNotBlank()) {
                db.collection("affiliate_links").document(matched.id)
                    .update(
                        mapOf(
                            "clickCount" to FieldValue.increment(1L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    .await()
            }
            Result.success(matched)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun lookupActiveAffiliateLink(rawCode: String): Result<AffiliateLink?> {
        val cleanCode = rawCode.trim().uppercase()
        if (cleanCode.isBlank()) return Result.success(null)
        val path = "affiliate_links"
        return try {
            requireUserId()
            val querySnap = db.collection("affiliate_links")
                .whereEqualTo("active", true)
                .whereEqualTo("code", cleanCode)
                .get()
                .await()
            val link = querySnap.toObjects(
                AffiliateLink::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).firstOrNull()
            Result.success(link)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    fun observeAllReviews(): Flow<List<com.example.core.model.ProductReview>> =
        db.collection("product_reviews")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    com.example.core.model.ProductReview::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
}
