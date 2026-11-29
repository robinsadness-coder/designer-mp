package com.example.core.data

import com.example.core.firebase.OperationType
import com.example.core.firebase.handleFirestoreError
import com.example.core.model.AffiliateLink
import com.example.core.model.CartItem
import com.example.core.model.CommissionStatus
import com.example.core.model.DesignerProfile
import com.example.core.model.Order
import com.example.core.model.OrderItem
import com.example.core.model.OrderStatus
import com.example.core.model.PlatformSettings
import com.example.core.model.Product
import com.example.core.model.ProductReview
import com.example.core.model.buildReviewDocId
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

data class ShippingDetailsInput(
    val customerName: String,
    val recipientName: String,
    val shippingPhone: String,
    val shippingAddress: String,
    val shippingCity: String,
    val postalCode: String
)

class CartAndOrderRepository(
    private val db: FirebaseFirestore
) {
    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Pengguna harus login.")

    fun observeCartItems(userId: String): Flow<List<CartItem>> =
        db.collection("carts").document(userId).collection("items")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    CartItem::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt?.seconds ?: 0L }
            }

    fun observeCustomerOrders(userId: String): Flow<List<Order>> =
        db.collection("orders")
            .whereEqualTo("customerUid", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    Order::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt?.seconds ?: 0L }
            }

    suspend fun addToCart(
        product: Product,
        selectedSize: String,
        selectedColor: String,
        quantity: Long,
        affiliateCode: String?
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Pengguna belum login."))
        val cartRef = db.collection("carts").document(uid)
        val cleanCode = affiliateCode?.trim()?.uppercase()?.takeIf { it.isNotBlank() }
        val itemId = generateSafeDocId("ci")
        val itemRef = cartRef.collection("items").document(itemId)
        return try {
            val existingItemsSnap = cartRef.collection("items").get().await()
            val existingSame = existingItemsSnap.toObjects(
                CartItem::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).firstOrNull {
                it.productId == product.id &&
                    it.selectedSize == selectedSize &&
                    it.selectedColor == selectedColor
            }

            val cartSnap = cartRef.get().await()
            val batch = db.batch()
            if (!cartSnap.exists()) {
                batch.set(
                    cartRef,
                    mapOf("userId" to uid, "updatedAt" to FieldValue.serverTimestamp())
                )
            } else {
                batch.update(cartRef, mapOf("updatedAt" to FieldValue.serverTimestamp()))
            }

            if (existingSame != null && existingSame.id.isNotBlank()) {
                val newQty = (existingSame.quantity + quantity).coerceIn(1L, 20L)
                val updatePayload = mutableMapOf<String, Any>(
                    "quantity" to newQty,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanCode != null) updatePayload["affiliateCode"] = cleanCode
                batch.update(cartRef.collection("items").document(existingSame.id), updatePayload)
            } else {
                val item = CartItem(
                    userId = uid,
                    productId = product.id,
                    designerId = product.designerId,
                    sellerUid = product.sellerUid,
                    title = product.title,
                    brandName = product.brandName,
                    imageUrl = product.imageUrls.firstOrNull().orEmpty(),
                    selectedSize = selectedSize,
                    selectedColor = selectedColor,
                    quantity = quantity.coerceIn(1L, 20L),
                    unitPriceIdr = product.priceIdr,
                    affiliateCode = cleanCode
                )
                batch.set(itemRef, item.toCreateMap())
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "carts/$uid/items")
            Result.failure(e)
        }
    }

    suspend fun updateCartItemQuantity(itemId: String, newQuantity: Long): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Pengguna belum login."))
        val path = "carts/$uid/items/$itemId"
        return try {
            if (newQuantity <= 0L) {
                db.document(path).delete().await()
            } else {
                db.document(path).update(
                    mapOf(
                        "quantity" to newQuantity.coerceIn(1L, 20L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun removeCartItem(itemId: String): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Pengguna belum login."))
        val path = "carts/$uid/items/$itemId"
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

    suspend fun checkoutCart(
        shipping: ShippingDetailsInput,
        cartItems: List<CartItem>,
        productsById: Map<String, Product>,
        designersById: Map<String, DesignerProfile>,
        platformSettings: PlatformSettings,
        sessionAffiliateCode: String? = null
    ): Result<String> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Pengguna belum login."))
        if (cartItems.isEmpty()) {
            return Result.failure(IllegalStateException("Keranjang belanja masih kosong."))
        }
        val orderId = generateSafeDocId("ord")
        val path = "orders/$orderId"
        return try {
            val cleanRecipient = shipping.recipientName.trim().ifBlank { shipping.customerName.trim() }
            require(cleanRecipient.length in 2..80) { "Nama penerima minimal 2 karakter." }
            require(shipping.shippingPhone.trim().length in 5..30) { "Nomor telepon pengiriman minimal 5 digit." }
            require(shipping.shippingAddress.trim().length in 5..300) { "Alamat lengkap pengiriman minimal 5 karakter." }
            require(shipping.shippingCity.trim().length in 2..80) { "Kota tujuan minimal 2 karakter." }
            require(shipping.postalCode.trim().length in 3..15) { "Kode pos minimal 3 karakter." }

            val subtotal = cartItems.sumOf { it.unitPriceIdr * it.quantity }
            val designerCount = cartItems.map { it.designerId }.distinct().size.coerceAtLeast(1)
            val shippingFeeIdr = designerCount * 45000L
            val serviceFeeIdr = ((subtotal * 15L) / 1000L).coerceIn(25000L, 250000L)
            val totalIdr = subtotal + shippingFeeIdr + serviceFeeIdr

            val primaryAffCode = (cartItems.firstNotNullOfOrNull { it.affiliateCode?.takeIf { c -> c.isNotBlank() } }
                ?: sessionAffiliateCode?.trim()?.uppercase()?.takeIf { it.isNotBlank() })

            var matchedAffiliateLink: AffiliateLink? = null
            if (primaryAffCode != null) {
                val linkQuery = db.collection("affiliate_links")
                    .whereEqualTo("active", true)
                    .whereEqualTo("code", primaryAffCode.uppercase())
                    .get()
                    .await()
                val candidates = linkQuery.toObjects(
                    AffiliateLink::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                val cartProductIds = cartItems.map { it.productId }.toSet()
                val cartDesignerIds = cartItems.map { it.designerId }.toSet()
                matchedAffiliateLink = candidates.firstOrNull {
                    (it.targetType == "product" && it.productId in cartProductIds) ||
                        (it.targetType == "designer" && it.designerId in cartDesignerIds)
                } ?: candidates.firstOrNull()
            }

            var attributedItems: List<CartItem> = emptyList()
            var commissionPercentUsed = 0L
            var totalCommissionIdr = 0L
            var commissionBaseAmountIdr = 0L

            if (matchedAffiliateLink != null && matchedAffiliateLink.id.isNotBlank()) {
                attributedItems = when (matchedAffiliateLink.targetType) {
                    "designer" -> cartItems.filter { it.designerId == matchedAffiliateLink.designerId }
                    else -> cartItems.filter { it.productId == matchedAffiliateLink.productId }
                }.ifEmpty { cartItems }

                val weightedAmounts = attributedItems.map { item ->
                    val prod = productsById[item.productId]
                    val des = designersById[item.designerId]
                    val rate = resolveCommissionPercent(prod, des, platformSettings)
                    val amount = item.unitPriceIdr * item.quantity
                    Triple(amount, rate, (amount * rate) / 100L)
                }
                commissionBaseAmountIdr = weightedAmounts.sumOf { it.first }
                totalCommissionIdr = weightedAmounts.sumOf { it.third }
                val leadItem = attributedItems.first()
                commissionPercentUsed = resolveCommissionPercent(
                    productsById[leadItem.productId],
                    designersById[leadItem.designerId],
                    platformSettings
                )
            }

            val order = Order(
                customerUid = uid,
                customerName = shipping.customerName.trim().ifBlank { cleanRecipient }.take(80),
                recipientName = cleanRecipient.take(80),
                shippingPhone = shipping.shippingPhone.trim().take(30),
                shippingAddress = shipping.shippingAddress.trim().take(300),
                shippingCity = shipping.shippingCity.trim().take(80),
                postalCode = shipping.postalCode.trim().take(15),
                sellerUids = cartItems.map { it.sellerUid }.distinct().take(10),
                items = cartItems.take(20).map {
                    OrderItem(
                        productId = it.productId,
                        designerId = it.designerId,
                        title = it.title,
                        brandName = it.brandName,
                        size = it.selectedSize,
                        color = it.selectedColor,
                        quantity = it.quantity,
                        unitPriceIdr = it.unitPriceIdr
                    )
                },
                subtotalIdr = subtotal,
                shippingFeeIdr = shippingFeeIdr,
                serviceFeeIdr = serviceFeeIdr,
                totalIdr = totalIdr,
                status = OrderStatus.PENDING_PAYMENT.firestoreValue,
                affiliateCode = matchedAffiliateLink?.code ?: primaryAffCode,
                affiliateLinkId = matchedAffiliateLink?.id?.takeIf { it.isNotBlank() },
                affiliatorUid = matchedAffiliateLink?.affiliatorUid?.takeIf { it.isNotBlank() },
                affiliateCommissionPercent = if (matchedAffiliateLink != null) commissionPercentUsed else null,
                affiliateCommissionIdr = if (matchedAffiliateLink != null) totalCommissionIdr else null
            )

            val batch = db.batch()
            val orderRef = db.collection("orders").document(orderId)
            batch.set(orderRef, order.toCreateMap())

            if (matchedAffiliateLink != null && matchedAffiliateLink.id.isNotBlank()) {
                val convId = generateSafeDocId("conv")
                val leadProductId = attributedItems.firstOrNull()?.productId
                    ?: matchedAffiliateLink.productId
                val convRef = db.collection("affiliate_conversions").document(convId)
                batch.set(
                    convRef,
                    mapOf(
                        "affiliateLinkId" to matchedAffiliateLink.id,
                        "affiliateCode" to matchedAffiliateLink.code,
                        "affiliatorUid" to matchedAffiliateLink.affiliatorUid,
                        "orderId" to orderId,
                        "customerUid" to uid,
                        "productId" to leadProductId,
                        "orderAmountIdr" to commissionBaseAmountIdr,
                        "commissionPercent" to commissionPercentUsed,
                        "commissionIdr" to totalCommissionIdr,
                        "status" to CommissionStatus.PENDING.firestoreValue,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    db.collection("affiliate_links").document(matchedAffiliateLink.id),
                    mapOf(
                        "conversionCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            cartItems.forEach { item ->
                if (item.id.isNotBlank()) {
                    batch.delete(
                        db.collection("carts").document(uid).collection("items").document(item.id)
                    )
                }
            }
            batch.commit().await()
            Result.success(orderId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCustomerOrderStatus(orderId: String, nextStatus: OrderStatus): Result<Unit> {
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

    fun observeCustomerReviews(customerUid: String): Flow<List<ProductReview>> =
        db.collection("product_reviews")
            .whereEqualTo("customerUid", customerUid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    ProductReview::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt?.seconds ?: 0L }
            }

    suspend fun submitProductReview(
        order: Order,
        item: OrderItem,
        customerName: String,
        rating: Int,
        comment: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Pengguna belum login."))
        val reviewId = buildReviewDocId(order.id, item.productId)
        val path = "product_reviews/$reviewId"
        return try {
            require(order.customerUid == uid) { "Anda hanya dapat mengulas pesanan milik Anda sendiri." }
            require(order.resolvedStatus() == OrderStatus.COMPLETED) {
                "Ulasan hanya dapat dikirim setelah pesanan berstatus Selesai."
            }
            require(item.productId.isNotBlank()) { "Produk tidak valid untuk diulas." }
            require(rating in 1..5) { "Rating harus antara 1 sampai 5 bintang." }
            val cleanComment = comment.trim()
            require(cleanComment.length in 5..600) { "Ulasan harus 5–600 karakter." }
            val cleanName = customerName.trim().ifBlank { "Pembeli Terverifikasi" }.take(60)
            require(cleanName.length >= 2) { "Nama pengulas minimal 2 karakter." }

            val review = ProductReview(
                orderId = order.id,
                productId = item.productId,
                designerId = item.designerId,
                customerUid = uid,
                customerName = cleanName,
                rating = rating.toLong(),
                comment = cleanComment,
                verifiedPurchase = true
            )
            db.document(path).set(review.toCreateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }
}
