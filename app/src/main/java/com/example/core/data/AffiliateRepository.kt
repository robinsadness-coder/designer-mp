package com.example.core.data

import com.example.core.firebase.OperationType
import com.example.core.firebase.handleFirestoreError
import com.example.core.model.AffiliateConversion
import com.example.core.model.AffiliateLink
import com.example.core.model.DesignerProfile
import com.example.core.model.PlatformSettings
import com.example.core.model.Product
import com.example.core.model.resolveCommissionPercent
import com.example.core.util.generateSafeDocId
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

class AffiliateRepository(
    private val db: FirebaseFirestore
) {
    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Pengguna harus login.")

    fun observeMyAffiliateLinks(affiliatorUid: String): Flow<List<AffiliateLink>> =
        db.collection("affiliate_links")
            .whereEqualTo("affiliatorUid", affiliatorUid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    AffiliateLink::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt?.seconds ?: 0L }
            }

    fun observeMyConversions(affiliatorUid: String): Flow<List<AffiliateConversion>> =
        db.collection("affiliate_conversions")
            .whereEqualTo("affiliatorUid", affiliatorUid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    AffiliateConversion::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt?.seconds ?: 0L }
            }

    suspend fun createProductAffiliateLink(
        product: Product,
        designer: DesignerProfile?,
        platformSettings: PlatformSettings,
        customCode: String
    ): Result<AffiliateLink> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Pengguna belum login."))
        val sanitizedCode = customCode.trim().uppercase().replace(Regex("[^A-Z0-9_\\-]"), "-")
        val linkId = generateSafeDocId("aff")
        val path = "affiliate_links/$linkId"
        return try {
            require(sanitizedCode.length in 3..32) { "Kode affiliator harus 3–32 karakter (A-Z, 0-9, -, _)." }
            val effectivePercent = resolveCommissionPercent(product, designer, platformSettings)
            val link = AffiliateLink(
                affiliatorUid = uid,
                code = sanitizedCode,
                targetType = "product",
                productId = product.id,
                designerId = "",
                productTitle = "${product.brandName} — ${product.title}",
                commissionPercent = effectivePercent,
                clickCount = 0L,
                conversionCount = 0L,
                active = true
            )
            db.collection("affiliate_links").document(linkId).set(link.toCreateMap()).await()
            Result.success(link.copy(id = linkId))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun createDesignerAffiliateLink(
        designer: DesignerProfile,
        platformSettings: PlatformSettings,
        customCode: String
    ): Result<AffiliateLink> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Pengguna belum login."))
        val sanitizedCode = customCode.trim().uppercase().replace(Regex("[^A-Z0-9_\\-]"), "-")
        val linkId = generateSafeDocId("aff")
        val path = "affiliate_links/$linkId"
        return try {
            require(sanitizedCode.length in 3..32) { "Kode affiliator harus 3–32 karakter (A-Z, 0-9, -, _)." }
            val effectivePercent = resolveCommissionPercent(null, designer, platformSettings)
            val link = AffiliateLink(
                affiliatorUid = uid,
                code = sanitizedCode,
                targetType = "designer",
                productId = "",
                designerId = designer.id,
                productTitle = "Koleksi ${designer.brandName} (${designer.designerName})",
                commissionPercent = effectivePercent,
                clickCount = 0L,
                conversionCount = 0L,
                active = true
            )
            db.collection("affiliate_links").document(linkId).set(link.toCreateMap()).await()
            Result.success(link.copy(id = linkId))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleAffiliateLinkActive(linkId: String, active: Boolean): Result<Unit> {
        requireUserId()
        val path = "affiliate_links/$linkId"
        return try {
            db.document(path).update(
                mapOf(
                    "active" to active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAffiliateLink(linkId: String): Result<Unit> {
        requireUserId()
        val path = "affiliate_links/$linkId"
        return try {
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
