package com.example.core.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

enum class UserRole(val firestoreValue: String, val labelId: String, val subtitleId: String) {
    CUSTOMER(
        "customer",
        "Customer",
        "Jelajahi kurasi rumah mode, lookbook desainer, dan belanja koleksi eksklusif."
    ),
    SELLER(
        "seller",
        "Seller / Desainer",
        "Kelola profil rumah mode, tambah produk adibusana, atur varian & stok."
    ),
    AFFILIATOR(
        "affiliator",
        "Affiliator",
        "Buat tautan kurasi eksklusif dengan kode referral & pantau konversi komisi."
    ),
    SUPER_ADMIN(
        "super_admin",
        "Super Admin",
        "Kurasi profil desainer, moderasi produk, kelola pengguna & pengaturan platform."
    );

    companion object {
        fun fromRaw(raw: String?): UserRole =
            entries.firstOrNull { it.firestoreValue == raw || it.name == raw } ?: CUSTOMER
    }
}

enum class AccountStatus(val firestoreValue: String, val labelId: String) {
    ACTIVE("active", "Aktif"),
    SUSPENDED("suspended", "Ditangguhkan");

    companion object {
        fun fromRaw(raw: String?): AccountStatus =
            entries.firstOrNull { it.firestoreValue == raw || it.name == raw } ?: ACTIVE
    }
}

enum class DesignerStatus(val firestoreValue: String, val labelId: String) {
    PENDING("pending", "Menunggu Kurasi"),
    APPROVED("approved", "Terkurasi"),
    SUSPENDED("suspended", "Ditangguhkan");

    companion object {
        fun fromRaw(raw: String?): DesignerStatus =
            entries.firstOrNull { it.firestoreValue == raw || it.name == raw } ?: PENDING
    }
}

enum class ProductStatus(val firestoreValue: String, val labelId: String) {
    ACTIVE("active", "Aktif"),
    ARCHIVED("archived", "Arsip"),
    MODERATION_HOLD("moderation_hold", "Ditahan Moderasi");

    companion object {
        fun fromRaw(raw: String?): ProductStatus =
            entries.firstOrNull { it.firestoreValue == raw || it.name == raw } ?: ACTIVE
    }
}

enum class OrderStatus(val firestoreValue: String, val labelId: String) {
    PENDING_PAYMENT("pending_payment", "Menunggu Pembayaran"),
    PAID("paid", "Dibayar"),
    CONFIRMED("confirmed", "Dikonfirmasi"),
    PACKED("packed", "Dikemas"),
    PROCESSING("processing", "Disiapkan Atelier"),
    SHIPPED("shipped", "Dikirim"),
    COMPLETED("completed", "Selesai"),
    CANCELLED("cancelled", "Dibatalkan");

    companion object {
        fun fromRaw(raw: String?): OrderStatus =
            entries.firstOrNull { it.firestoreValue == raw || it.name == raw } ?: PENDING_PAYMENT
    }
}

enum class CommissionStatus(val firestoreValue: String, val labelId: String) {
    PENDING("pending", "Pending"),
    ELIGIBLE("eligible", "Eligible"),
    PAID("paid", "Paid"),
    VOID("void", "Dibatalkan");

    companion object {
        fun fromRaw(raw: String?): CommissionStatus = when (raw) {
            "pending", "recorded" -> PENDING
            "eligible", "verified" -> ELIGIBLE
            "paid", "paid_out" -> PAID
            "void" -> VOID
            else -> entries.firstOrNull { it.firestoreValue == raw || it.name == raw } ?: PENDING
        }
    }
}

object FashionCategories {
    val ALL = listOf(
        "Couture",
        "Ready-to-Wear",
        "Outerwear",
        "Evening",
        "Leather & Bags",
        "Footwear",
        "Accessories"
    )
}

object CuratedLookbookPresets {
    const val HERO_EDITORIAL = "drawable://img_hero_editorial"
    const val DESIGNER_ATELIER = "drawable://img_designer_atelier"
    const val FASHION_EVENING = "drawable://img_fashion_evening"
    const val FASHION_TAILORED = "drawable://img_fashion_tailored"

    val PRODUCT_PRESETS = listOf(
        "Gaun Sutera Lipit" to FASHION_EVENING,
        "Mantel Kasmir Tailored" to FASHION_TAILORED,
        "Editorial Runway Trench" to HERO_EDITORIAL,
        "Koleksi Studio Atelier" to DESIGNER_ATELIER
    )
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val displayName: String = "",
    val email: String = "",
    val role: String = UserRole.CUSTOMER.firestoreValue,
    val accountStatus: String = AccountStatus.ACTIVE.firestoreValue,
    val photoUrl: String? = null,
    val phone: String? = null,
    val city: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun resolvedRole(): UserRole = UserRole.fromRaw(role)
    fun resolvedStatus(): AccountStatus = AccountStatus.fromRaw(accountStatus)

    fun toCreateMap(): Map<String, Any> {
        val raw = mapOf<String, Any?>(
            "uid" to uid,
            "displayName" to displayName.trim().take(60),
            "email" to email.trim().take(120),
            "role" to role,
            "accountStatus" to accountStatus,
            "photoUrl" to photoUrl?.takeIf { it.isNotBlank() }?.take(500),
            "phone" to phone?.takeIf { it.isNotBlank() }?.take(30),
            "city" to city?.takeIf { it.isNotBlank() }?.take(60),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class DesignerProfile(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val brandName: String = "",
    val designerName: String = "",
    val tagline: String = "",
    val bio: String = "",
    val originCity: String = "",
    val specialty: String = "",
    val avatarUrl: String = CuratedLookbookPresets.DESIGNER_ATELIER,
    val bannerUrl: String = CuratedLookbookPresets.HERO_EDITORIAL,
    val status: String = DesignerStatus.PENDING.firestoreValue,
    val featuredRank: Long = 0L,
    val defaultCommissionPercent: Long? = null,
    val curatedNote: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun resolvedStatus(): DesignerStatus = DesignerStatus.fromRaw(status)

    fun toCreateMap(): Map<String, Any> {
        val raw = mapOf<String, Any?>(
            "ownerUid" to ownerUid,
            "brandName" to brandName.trim().take(80),
            "designerName" to designerName.trim().take(80),
            "tagline" to tagline.trim().take(140),
            "bio" to bio.trim().take(800),
            "originCity" to originCity.trim().take(60),
            "specialty" to specialty.trim().take(60),
            "avatarUrl" to avatarUrl.trim().take(500),
            "bannerUrl" to bannerUrl.trim().take(500),
            "status" to status,
            "featuredRank" to featuredRank,
            "defaultCommissionPercent" to defaultCommissionPercent?.coerceIn(0L, 30L),
            "curatedNote" to curatedNote?.takeIf { it.isNotBlank() }?.take(300),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class ProductVariant(
    val sku: String = "",
    val size: String = "",
    val color: String = "",
    val stock: Long = 0L
) {
    fun toMap(): Map<String, Any> = mapOf(
        "sku" to sku.trim().take(40),
        "size" to size.trim().take(20),
        "color" to color.trim().take(40),
        "stock" to stock.coerceAtLeast(0L)
    )
}

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val designerId: String = "",
    val sellerUid: String = "",
    val designerName: String = "",
    val brandName: String = "",
    val title: String = "",
    val category: String = FashionCategories.ALL.first(),
    val description: String = "",
    val materials: String = "",
    val priceIdr: Long = 0L,
    val status: String = ProductStatus.ACTIVE.firestoreValue,
    val totalStock: Long = 0L,
    val imageUrls: List<String> = emptyList(),
    val sizes: List<String> = emptyList(),
    val colors: List<String> = emptyList(),
    val variants: List<ProductVariant> = emptyList(),
    val sizeGuide: Map<String, String> = emptyMap(),
    val affiliateCommissionPercent: Long = 10L,
    val commissionPercentOverride: Long? = null,
    val featured: Boolean = false,
    val moderationNote: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun resolvedStatus(): ProductStatus = ProductStatus.fromRaw(status)

    fun stockFor(size: String, color: String): Long {
        val exact = variants.firstOrNull {
            it.size.equals(size, ignoreCase = true) && it.color.equals(color, ignoreCase = true)
        }
        return exact?.stock ?: totalStock
    }

    fun toCreateMap(): Map<String, Any> {
        val safeVariants = if (variants.isNotEmpty()) {
            variants.take(30).map { it.toMap() }
        } else {
            listOf(ProductVariant("SKU-DEFAULT", sizes.firstOrNull() ?: "M", colors.firstOrNull() ?: "Obsidian", totalStock).toMap())
        }
        val computedTotalStock = if (variants.isNotEmpty()) variants.sumOf { it.stock.coerceAtLeast(0L) } else totalStock.coerceAtLeast(0L)
        val raw = mapOf<String, Any?>(
            "designerId" to designerId,
            "sellerUid" to sellerUid,
            "designerName" to designerName.trim().take(80),
            "brandName" to brandName.trim().take(80),
            "title" to title.trim().take(120),
            "category" to category,
            "description" to description.trim().take(1500),
            "materials" to materials.trim().take(300),
            "priceIdr" to priceIdr.coerceAtLeast(1L),
            "status" to status,
            "totalStock" to computedTotalStock,
            "imageUrls" to imageUrls.ifEmpty { listOf(CuratedLookbookPresets.FASHION_EVENING) }.take(8),
            "sizes" to sizes.ifEmpty { listOf("S", "M", "L") }.take(10),
            "colors" to colors.ifEmpty { listOf("Obsidian") }.take(10),
            "variants" to safeVariants,
            "sizeGuide" to sizeGuide,
            "affiliateCommissionPercent" to affiliateCommissionPercent.coerceIn(0L, 30L),
            "commissionPercentOverride" to commissionPercentOverride?.coerceIn(0L, 30L),
            "featured" to featured,
            "moderationNote" to moderationNote?.takeIf { it.isNotBlank() }?.take(300),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class CartItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val productId: String = "",
    val designerId: String = "",
    val sellerUid: String = "",
    val title: String = "",
    val brandName: String = "",
    val imageUrl: String = "",
    val selectedSize: String = "",
    val selectedColor: String = "",
    val quantity: Long = 1L,
    val unitPriceIdr: Long = 0L,
    val affiliateCode: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> {
        val raw = mapOf<String, Any?>(
            "userId" to userId,
            "productId" to productId,
            "designerId" to designerId,
            "sellerUid" to sellerUid,
            "title" to title.trim().take(120),
            "brandName" to brandName.trim().take(80),
            "imageUrl" to imageUrl.take(500),
            "selectedSize" to selectedSize.take(20),
            "selectedColor" to selectedColor.take(40),
            "quantity" to quantity.coerceIn(1L, 20L),
            "unitPriceIdr" to unitPriceIdr.coerceAtLeast(1L),
            "affiliateCode" to affiliateCode?.takeIf { it.isNotBlank() }?.take(40),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class OrderItem(
    val productId: String = "",
    val designerId: String = "",
    val title: String = "",
    val brandName: String = "",
    val size: String = "",
    val color: String = "",
    val quantity: Long = 1L,
    val unitPriceIdr: Long = 0L
) {
    fun toMap(): Map<String, Any> {
        val raw = mapOf<String, Any?>(
            "productId" to productId,
            "designerId" to designerId.takeIf { it.isNotBlank() },
            "title" to title.take(120),
            "brandName" to brandName.take(80),
            "size" to size.take(20),
            "color" to color.take(40),
            "quantity" to quantity,
            "unitPriceIdr" to unitPriceIdr
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class Order(
    @DocumentId val id: String = "",
    val customerUid: String = "",
    val customerName: String = "",
    val recipientName: String = "",
    val shippingPhone: String = "",
    val shippingAddress: String = "",
    val shippingCity: String = "",
    val postalCode: String = "",
    val sellerUids: List<String> = emptyList(),
    val items: List<OrderItem> = emptyList(),
    val subtotalIdr: Long = 0L,
    val shippingFeeIdr: Long = 0L,
    val serviceFeeIdr: Long = 0L,
    val totalIdr: Long = 0L,
    val status: String = OrderStatus.PENDING_PAYMENT.firestoreValue,
    val affiliateCode: String? = null,
    val affiliateLinkId: String? = null,
    val affiliatorUid: String? = null,
    val affiliateCommissionPercent: Long? = null,
    val affiliateCommissionIdr: Long? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun resolvedStatus(): OrderStatus = OrderStatus.fromRaw(status)

    fun toCreateMap(): Map<String, Any> {
        val raw = mapOf<String, Any?>(
            "customerUid" to customerUid,
            "customerName" to customerName.trim().take(80),
            "recipientName" to recipientName.trim().ifBlank { customerName.trim() }.take(80),
            "shippingPhone" to shippingPhone.trim().take(30),
            "shippingAddress" to shippingAddress.trim().take(300),
            "shippingCity" to shippingCity.trim().take(80),
            "postalCode" to postalCode.trim().take(15),
            "sellerUids" to sellerUids.distinct().take(10),
            "items" to items.take(20).map { it.toMap() },
            "subtotalIdr" to subtotalIdr.coerceAtLeast(0L),
            "shippingFeeIdr" to shippingFeeIdr.coerceAtLeast(0L),
            "serviceFeeIdr" to serviceFeeIdr.coerceAtLeast(0L),
            "totalIdr" to totalIdr.coerceAtLeast(0L),
            "status" to status,
            "affiliateCode" to affiliateCode?.takeIf { it.isNotBlank() }?.take(40),
            "affiliateLinkId" to affiliateLinkId?.takeIf { it.isNotBlank() }?.take(128),
            "affiliatorUid" to affiliatorUid?.takeIf { it.isNotBlank() }?.take(128),
            "affiliateCommissionPercent" to affiliateCommissionPercent?.coerceIn(0L, 30L),
            "affiliateCommissionIdr" to affiliateCommissionIdr?.coerceAtLeast(0L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class AffiliateLink(
    @DocumentId val id: String = "",
    val affiliatorUid: String = "",
    val code: String = "",
    val targetType: String = "product",
    val productId: String = "",
    val designerId: String = "",
    val productTitle: String = "",
    val commissionPercent: Long = 10L,
    val clickCount: Long = 0L,
    val conversionCount: Long = 0L,
    val active: Boolean = true,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun deepLinkUri(): String = if (targetType == "designer" && designerId.isNotBlank()) {
        "atelierkurasi://designer/$designerId?aff=$code"
    } else {
        "atelierkurasi://product/$productId?aff=$code"
    }

    fun toCreateMap(): Map<String, Any> {
        val cleanType = if (targetType == "designer") "designer" else "product"
        val raw = mapOf<String, Any?>(
            "affiliatorUid" to affiliatorUid,
            "code" to code.trim().uppercase().take(32),
            "targetType" to cleanType,
            "productId" to productId.takeIf { it.isNotBlank() },
            "designerId" to designerId.takeIf { it.isNotBlank() },
            "productTitle" to productTitle.trim().take(120),
            "commissionPercent" to commissionPercent.coerceIn(0L, 30L),
            "clickCount" to 0L,
            "conversionCount" to 0L,
            "active" to active,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class AffiliateConversion(
    @DocumentId val id: String = "",
    val affiliateLinkId: String = "",
    val affiliateCode: String = "",
    val affiliatorUid: String = "",
    val orderId: String = "",
    val customerUid: String = "",
    val productId: String = "",
    val orderAmountIdr: Long = 0L,
    val commissionPercent: Long = 0L,
    val commissionIdr: Long = 0L,
    val status: String = CommissionStatus.PENDING.firestoreValue,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun resolvedStatus(): CommissionStatus = CommissionStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class PlatformSettings(
    @DocumentId val id: String = "",
    val marketplaceName: String = "Atelier Kurasi",
    val defaultCommissionPercent: Long = 10L,
    val featuredBannerHeadline: String = "Kurasi Adibusana & Siluet Arsitektural",
    val featuredSeasonLabel: String = "KOLEKSI EKSKLUSIF 2026",
    val curationMinimumPriceIdr: Long = 2000000L,
    val maintenanceMode: Boolean = false,
    val updatedByUid: String = "",
    val updatedAt: Timestamp? = null
)

/**
 * Resolves the active affiliate commission percentage following strict precedence:
 * 1) Per-product Super Admin override (`product.commissionPercentOverride`)
 * 2) Per-designer Super Admin rate (`designer.defaultCommissionPercent`)
 * 3) Global platform default (`settings.defaultCommissionPercent`)
 */
fun resolveCommissionPercent(
    product: Product?,
    designer: DesignerProfile?,
    settings: PlatformSettings
): Long {
    val override = product?.commissionPercentOverride
    val designerRate = designer?.defaultCommissionPercent
    return (override ?: designerRate ?: settings.defaultCommissionPercent).coerceIn(0L, 30L)
}

fun resolveCommissionRuleLabel(
    product: Product?,
    designer: DesignerProfile?
): String = when {
    product?.commissionPercentOverride != null -> "Override Produk"
    designer?.defaultCommissionPercent != null -> "Tarif Desainer"
    else -> "Default Global"
}

data class DesignerCartGroup(
    val designerId: String,
    val brandName: String,
    val items: List<CartItem>,
    val subtotalIdr: Long
)

fun groupCartItemsByDesigner(items: List<CartItem>): List<DesignerCartGroup> =
    items.groupBy { it.designerId to it.brandName }
        .map { (key, groupItems) ->
            DesignerCartGroup(
                designerId = key.first,
                brandName = key.second.ifBlank { "Maison Kurasi" },
                items = groupItems,
                subtotalIdr = groupItems.sumOf { it.unitPriceIdr * it.quantity }
            )
        }

@Keep
@IgnoreExtraProperties
data class ProductReview(
    @DocumentId val id: String = "",
    val orderId: String = "",
    val productId: String = "",
    val designerId: String = "",
    val customerUid: String = "",
    val customerName: String = "",
    val rating: Long = 5L,
    val comment: String = "",
    val verifiedPurchase: Boolean = true,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "orderId" to orderId.trim(),
        "productId" to productId.trim(),
        "designerId" to designerId.trim().take(128),
        "customerUid" to customerUid.trim(),
        "customerName" to customerName.trim().take(60),
        "rating" to rating.coerceIn(1L, 5L),
        "comment" to comment.trim().take(600),
        "verifiedPurchase" to verifiedPurchase,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

data class ProductRatingSummary(
    val productId: String,
    val averageRating: Double,
    val reviewCount: Int
)

fun buildReviewDocId(orderId: String, productId: String): String =
    "rev_${orderId.trim()}_${productId.trim()}"

fun computeProductRatingSummaries(reviews: List<ProductReview>): Map<String, ProductRatingSummary> =
    reviews.filter { it.productId.isNotBlank() && it.rating in 1L..5L }
        .groupBy { it.productId }
        .mapValues { (productId, list) ->
            val avg = list.sumOf { it.rating }.toDouble() / list.size.toDouble()
            ProductRatingSummary(
                productId = productId,
                averageRating = avg,
                reviewCount = list.size
            )
        }
