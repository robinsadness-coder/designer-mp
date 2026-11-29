package com.example.core.data

import com.example.core.firebase.OperationType
import com.example.core.firebase.handleFirestoreError
import com.example.core.model.DesignerProfile
import com.example.core.model.DesignerStatus
import com.example.core.model.Order
import com.example.core.model.OrderStatus
import com.example.core.model.Product
import com.example.core.model.ProductStatus
import com.example.core.model.ProductVariant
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

class SellerRepository(
    private val db: FirebaseFirestore
) {
    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Pengguna harus login.")

    fun observeSellerDesignerProfiles(sellerUid: String): Flow<List<DesignerProfile>> =
        db.collection("designer_profiles")
            .whereEqualTo("ownerUid", sellerUid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    DesignerProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }

    fun observeSellerProducts(sellerUid: String): Flow<List<Product>> =
        db.collection("products")
            .whereEqualTo("sellerUid", sellerUid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    Product::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
            }

    fun observeSellerOrders(sellerUid: String): Flow<List<Order>> =
        db.collection("orders")
            .whereArrayContains("sellerUids", sellerUid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    Order::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt?.seconds ?: 0L }
            }

    suspend fun submitDesignerProfile(profile: DesignerProfile): Result<String> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Pengguna belum login."))
        val docId = generateSafeDocId("des")
        val path = "designer_profiles/$docId"
        return try {
            val clean = profile.copy(
                ownerUid = uid,
                status = DesignerStatus.PENDING.firestoreValue,
                featuredRank = 0L,
                curatedNote = null
            )
            require(clean.brandName.trim().length in 2..80) { "Nama brand harus 2–80 karakter." }
            require(clean.designerName.trim().length in 2..80) { "Nama desainer harus 2–80 karakter." }
            require(clean.bio.trim().length in 10..800) { "Biografi singkat minimal 10 karakter." }
            db.collection("designer_profiles").document(docId).set(clean.toCreateMap()).await()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDesignerProfile(profile: DesignerProfile): Result<Unit> {
        requireUserId()
        require(profile.id.isNotBlank()) { "ID profil desainer tidak valid." }
        val path = "designer_profiles/${profile.id}"
        return try {
            require(profile.brandName.trim().length in 2..80) { "Nama brand harus 2–80 karakter." }
            require(profile.designerName.trim().length in 2..80) { "Nama desainer harus 2–80 karakter." }
            require(profile.bio.trim().length in 10..800) { "Biografi minimal 10 karakter." }
            db.document(path).update(
                mapOf(
                    "brandName" to profile.brandName.trim().take(80),
                    "designerName" to profile.designerName.trim().take(80),
                    "tagline" to profile.tagline.trim().take(140),
                    "bio" to profile.bio.trim().take(800),
                    "originCity" to profile.originCity.trim().take(60),
                    "specialty" to profile.specialty.trim().take(60),
                    "avatarUrl" to profile.avatarUrl.trim().take(500),
                    "bannerUrl" to profile.bannerUrl.trim().take(500),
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

    suspend fun createProduct(product: Product): Result<String> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Pengguna belum login."))
        val docId = generateSafeDocId("prod")
        val path = "products/$docId"
        return try {
            require(product.designerId.isNotBlank()) { "Profil desainer diperlukan." }
            require(product.title.trim().length in 3..120) { "Nama produk harus 3–120 karakter." }
            require(product.description.trim().length in 10..1500) { "Deskripsi produk minimal 10 karakter." }
            require(product.priceIdr > 0L) { "Harga produk harus lebih dari Rp 0." }
            val clean = product.copy(
                sellerUid = uid,
                featured = false,
                moderationNote = null,
                status = if (product.status == ProductStatus.ARCHIVED.firestoreValue) {
                    ProductStatus.ARCHIVED.firestoreValue
                } else {
                    ProductStatus.ACTIVE.firestoreValue
                }
            )
            db.collection("products").document(docId).set(clean.toCreateMap()).await()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProduct(product: Product): Result<Unit> {
        requireUserId()
        require(product.id.isNotBlank()) { "ID produk tidak valid." }
        val path = "products/${product.id}"
        return try {
            require(product.title.trim().length in 3..120) { "Nama produk harus 3–120 karakter." }
            require(product.description.trim().length in 10..1500) { "Deskripsi minimal 10 karakter." }
            require(product.priceIdr > 0L) { "Harga harus lebih dari Rp 0." }
            val safeVariants = product.variants.ifEmpty {
                listOf(ProductVariant("SKU-UPD", product.sizes.firstOrNull() ?: "M", product.colors.firstOrNull() ?: "Obsidian", product.totalStock))
            }
            val totalStock = safeVariants.sumOf { it.stock.coerceAtLeast(0L) }
            db.document(path).update(
                mapOf(
                    "designerName" to product.designerName.trim().take(80),
                    "brandName" to product.brandName.trim().take(80),
                    "title" to product.title.trim().take(120),
                    "category" to product.category,
                    "description" to product.description.trim().take(1500),
                    "materials" to product.materials.trim().take(300),
                    "priceIdr" to product.priceIdr,
                    "status" to if (product.status == ProductStatus.ARCHIVED.firestoreValue) "archived" else "active",
                    "totalStock" to totalStock,
                    "imageUrls" to product.imageUrls.take(8),
                    "sizes" to product.sizes.take(10),
                    "colors" to product.colors.take(10),
                    "variants" to safeVariants.take(30).map { it.toMap() },
                    "sizeGuide" to product.sizeGuide,
                    "affiliateCommissionPercent" to product.affiliateCommissionPercent.coerceIn(0L, 30L),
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

    suspend fun toggleProductStatus(productId: String, nextStatus: ProductStatus): Result<Unit> {
        requireUserId()
        val path = "products/$productId"
        return try {
            val safe = if (nextStatus == ProductStatus.ARCHIVED) "archived" else "active"
            db.document(path).update(
                mapOf(
                    "status" to safe,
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

    suspend fun updateProductVariantsAndStock(
        productId: String,
        variants: List<ProductVariant>
    ): Result<Unit> {
        requireUserId()
        val path = "products/$productId"
        return try {
            require(variants.isNotEmpty()) { "Minimal 1 varian diperlukan." }
            val sizes = variants.map { it.size.trim() }.filter { it.isNotBlank() }.distinct().take(10)
            val colors = variants.map { it.color.trim() }.filter { it.isNotBlank() }.distinct().take(10)
            val totalStock = variants.sumOf { it.stock.coerceAtLeast(0L) }
            db.document(path).update(
                mapOf(
                    "sizes" to sizes,
                    "colors" to colors,
                    "variants" to variants.take(30).map { it.toMap() },
                    "totalStock" to totalStock,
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

    suspend fun advanceOrderStatus(orderId: String, nextStatus: OrderStatus): Result<Unit> {
        requireUserId()
        val path = "orders/$orderId"
        return try {
            db.document(path).update(
                mapOf(
                    "status" to nextStatus.firestoreValue,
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
}
