package com.example.core.data

import com.example.core.firebase.OperationType
import com.example.core.firebase.handleFirestoreError
import com.example.core.model.AccountStatus
import com.example.core.model.AffiliateConversion
import com.example.core.model.CommissionStatus
import com.example.core.model.CuratedLookbookPresets
import com.example.core.model.DesignerProfile
import com.example.core.model.DesignerStatus
import com.example.core.model.Order
import com.example.core.model.OrderStatus
import com.example.core.model.PlatformSettings
import com.example.core.model.Product
import com.example.core.model.ProductStatus
import com.example.core.model.ProductVariant
import com.example.core.model.UserProfile
import com.example.core.model.UserRole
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

class AdminRepository(
    private val db: FirebaseFirestore
) {
    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Pengguna harus login.")

    fun observeAllUsers(): Flow<List<UserProfile>> =
        db.collection("users")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt?.seconds ?: 0L }
            }

    fun observeAllDesigners(): Flow<List<DesignerProfile>> =
        db.collection("designer_profiles")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    DesignerProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedWith(
                    compareBy<DesignerProfile> {
                        when (it.resolvedStatus()) {
                            DesignerStatus.PENDING -> 0
                            DesignerStatus.APPROVED -> 1
                            DesignerStatus.SUSPENDED -> 2
                        }
                    }.thenBy { if (it.featuredRank <= 0L) 999L else it.featuredRank }
                )
            }

    fun observeAllProducts(): Flow<List<Product>> =
        db.collection("products")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    Product::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
            }

    suspend fun updateDesignerCuration(
        designerId: String,
        status: DesignerStatus,
        featuredRank: Long,
        curatedNote: String?
    ): Result<Unit> {
        requireUserId()
        val path = "designer_profiles/$designerId"
        return try {
            val payload = mutableMapOf<String, Any>(
                "status" to status.firestoreValue,
                "featuredRank" to featuredRank.coerceIn(0L, 1000L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            curatedNote?.trim()?.takeIf { it.isNotBlank() }?.take(300)?.let {
                payload["curatedNote"] = it
            }
            db.document(path).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun moderateProduct(
        productId: String,
        status: ProductStatus,
        featured: Boolean,
        moderationNote: String?
    ): Result<Unit> {
        requireUserId()
        val path = "products/$productId"
        return try {
            val payload = mutableMapOf<String, Any>(
                "status" to status.firestoreValue,
                "featured" to featured,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            moderationNote?.trim()?.takeIf { it.isNotBlank() }?.take(300)?.let {
                payload["moderationNote"] = it
            }
            db.document(path).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserRbac(
        targetUid: String,
        role: UserRole,
        accountStatus: AccountStatus
    ): Result<Unit> {
        requireUserId()
        val path = "users/$targetUid"
        return try {
            db.document(path).update(
                mapOf(
                    "role" to role.firestoreValue,
                    "accountStatus" to accountStatus.firestoreValue,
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

    fun observeAllOrders(): Flow<List<Order>> =
        db.collection("orders")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    Order::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt?.seconds ?: 0L }
            }

    fun observeAllConversions(): Flow<List<AffiliateConversion>> =
        db.collection("affiliate_conversions")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    AffiliateConversion::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt?.seconds ?: 0L }
            }

    suspend fun updateDesignerCommission(
        designerId: String,
        defaultCommissionPercent: Long?
    ): Result<Unit> {
        requireUserId()
        val path = "designer_profiles/$designerId"
        return try {
            val payload = mutableMapOf<String, Any?>(
                "defaultCommissionPercent" to defaultCommissionPercent?.coerceIn(0L, 30L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.document(path).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProductCommission(
        productId: String,
        commissionPercentOverride: Long?
    ): Result<Unit> {
        requireUserId()
        val path = "products/$productId"
        return try {
            val payload = mutableMapOf<String, Any?>(
                "commissionPercentOverride" to commissionPercentOverride?.coerceIn(0L, 30L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (commissionPercentOverride != null) {
                payload["affiliateCommissionPercent"] = commissionPercentOverride.coerceIn(0L, 30L)
            }
            db.document(path).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateConversionStatus(
        conversionId: String,
        status: CommissionStatus
    ): Result<Unit> {
        requireUserId()
        val path = "affiliate_conversions/$conversionId"
        return try {
            db.document(path).update(
                mapOf(
                    "status" to status.firestoreValue,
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

    suspend fun updateOrderStatus(orderId: String, status: OrderStatus): Result<Unit> {
        requireUserId()
        val path = "orders/$orderId"
        return try {
            db.document(path).update(
                mapOf(
                    "status" to status.firestoreValue,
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

    suspend fun savePlatformSettings(settings: PlatformSettings): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Pengguna belum login."))
        val path = "platform_settings/global"
        return try {
            val payload = mapOf(
                "marketplaceName" to settings.marketplaceName.trim().ifBlank { "Atelier Kurasi" }.take(60),
                "defaultCommissionPercent" to settings.defaultCommissionPercent.coerceIn(0L, 30L),
                "featuredBannerHeadline" to settings.featuredBannerHeadline.trim().ifBlank { "Kurasi Adibusana" }.take(120),
                "featuredSeasonLabel" to settings.featuredSeasonLabel.trim().ifBlank { "KOLEKSI 2026" }.take(60),
                "curationMinimumPriceIdr" to settings.curationMinimumPriceIdr.coerceAtLeast(0L),
                "maintenanceMode" to settings.maintenanceMode,
                "updatedByUid" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.document(path).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /**
     * Explicit Super Admin action to initialize curated designer houses, flagship pieces,
     * and platform settings in Firestore.
     */
    suspend fun seedCuratedAtelierCatalog(): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Pengguna belum login."))
        return try {
            val batch = db.batch()

            val designers = listOf(
                "des_surya_atelier" to DesignerProfile(
                    ownerUid = uid,
                    brandName = "Surya Atelier",
                    designerName = "Surya Pranata",
                    tagline = "Siluet Adibusana & Sutera Tenun Kontemporer",
                    bio = "Dikenal melalui drapery presisi dan eksplorasi tekstil sutera Nusantara yang dipadukan dengan struktur modern Paris.",
                    originCity = "Jakarta",
                    specialty = "Evening & Haute Couture",
                    avatarUrl = CuratedLookbookPresets.DESIGNER_ATELIER,
                    bannerUrl = CuratedLookbookPresets.HERO_EDITORIAL,
                    status = DesignerStatus.APPROVED.firestoreValue,
                    featuredRank = 1L,
                    curatedNote = "Maison Unggulan — Jakarta Fashion Week"
                ),
                "des_maison_kartika" to DesignerProfile(
                    ownerUid = uid,
                    brandName = "Maison Kartika",
                    designerName = "Kartika Wijaya",
                    tagline = "Tailoring Arsitektural & Kasmir Italia",
                    bio = "Mengusung siluet mantel tajam, wol kasmir bersertifikat, dan aksen kulit nabati buatan pengrajin lokal.",
                    originCity = "Bandung",
                    specialty = "Outerwear & Tailoring",
                    avatarUrl = CuratedLookbookPresets.FASHION_TAILORED,
                    bannerUrl = CuratedLookbookPresets.DESIGNER_ATELIER,
                    status = DesignerStatus.APPROVED.firestoreValue,
                    featuredRank = 2L,
                    curatedNote = "Pilihan Kurator untuk Koleksi Musim Gugur"
                ),
                "des_renata_studio" to DesignerProfile(
                    ownerUid = uid,
                    brandName = "Renata Studio",
                    designerName = "Renata Kusuma",
                    tagline = "Minimalisme Puitis & Ready-to-Wear Eksklusif",
                    bio = "Karya bernapas tenang dengan garis bahu tegas, palet travertine, serta finishing jahit tangan artisan.",
                    originCity = "Bali",
                    specialty = "Resort & Ready-to-Wear",
                    avatarUrl = CuratedLookbookPresets.HERO_EDITORIAL,
                    bannerUrl = CuratedLookbookPresets.FASHION_EVENING,
                    status = DesignerStatus.APPROVED.firestoreValue,
                    featuredRank = 3L,
                    curatedNote = "Sorotan Kurasi Resort 2026"
                )
            )

            designers.forEach { (id, profile) ->
                batch.set(db.collection("designer_profiles").document(id), profile.toCreateMap())
            }

            val products = listOf(
                "prod_gaun_sutera_surya" to Product(
                    designerId = "des_surya_atelier",
                    sellerUid = uid,
                    designerName = "Surya Pranata",
                    brandName = "Surya Atelier",
                    title = "Gaun Malam Lipit Sutera Champagne",
                    category = "Evening",
                    description = "Gaun malam panjang berpotongan bias-cut dengan lipit tangan mikro yang mengalir mengikuti gerak tubuh.",
                    materials = "100% Mulberry Silk & Organza Pelapis",
                    priceIdr = 14800000L,
                    status = ProductStatus.ACTIVE.firestoreValue,
                    imageUrls = listOf(
                        CuratedLookbookPresets.FASHION_EVENING,
                        CuratedLookbookPresets.HERO_EDITORIAL,
                        CuratedLookbookPresets.DESIGNER_ATELIER
                    ),
                    sizes = listOf("XS", "S", "M", "L"),
                    colors = listOf("Champagne Gold", "Obsidian Black"),
                    variants = listOf(
                        ProductVariant("SA-EV-XS-CG", "XS", "Champagne Gold", 2L),
                        ProductVariant("SA-EV-S-CG", "S", "Champagne Gold", 4L),
                        ProductVariant("SA-EV-M-CG", "M", "Champagne Gold", 3L),
                        ProductVariant("SA-EV-L-OB", "L", "Obsidian Black", 2L)
                    ),
                    sizeGuide = mapOf(
                        "XS" to "LD 80 cm | LP 62 cm | Panjang 142 cm",
                        "S" to "LD 84 cm | LP 66 cm | Panjang 144 cm",
                        "M" to "LD 88 cm | LP 70 cm | Panjang 145 cm",
                        "L" to "LD 94 cm | LP 76 cm | Panjang 146 cm"
                    ),
                    affiliateCommissionPercent = 12L,
                    featured = true
                ),
                "prod_mantel_kasmir_kartika" to Product(
                    designerId = "des_maison_kartika",
                    sellerUid = uid,
                    designerName = "Kartika Wijaya",
                    brandName = "Maison Kartika",
                    title = "Mantel Kasmir Arsitektural Camel",
                    category = "Outerwear",
                    description = "Mantel double-breasted dengan konstruksi bahu tegas dan kerah notch lebar dari kasmir Italia murni.",
                    materials = "90% Virgin Cashmere, 10% Mulberry Silk",
                    priceIdr = 18500000L,
                    status = ProductStatus.ACTIVE.firestoreValue,
                    imageUrls = listOf(
                        CuratedLookbookPresets.FASHION_TAILORED,
                        CuratedLookbookPresets.DESIGNER_ATELIER
                    ),
                    sizes = listOf("S", "M", "L", "XL"),
                    colors = listOf("Warm Camel", "Espresso"),
                    variants = listOf(
                        ProductVariant("MK-OW-S-WC", "S", "Warm Camel", 3L),
                        ProductVariant("MK-OW-M-WC", "M", "Warm Camel", 5L),
                        ProductVariant("MK-OW-L-ES", "L", "Espresso", 2L),
                        ProductVariant("MK-OW-XL-ES", "XL", "Espresso", 2L)
                    ),
                    sizeGuide = mapOf(
                        "S" to "LD 96 cm | Bahu 42 cm | Panjang 112 cm",
                        "M" to "LD 102 cm | Bahu 44 cm | Panjang 114 cm",
                        "L" to "LD 108 cm | Bahu 46 cm | Panjang 116 cm",
                        "XL" to "LD 114 cm | Bahu 48 cm | Panjang 118 cm"
                    ),
                    affiliateCommissionPercent = 10L,
                    featured = true
                ),
                "prod_trench_ivory_renata" to Product(
                    designerId = "des_renata_studio",
                    sellerUid = uid,
                    designerName = "Renata Kusuma",
                    brandName = "Renata Studio",
                    title = "Trench Runway Organza Ivory",
                    category = "Couture",
                    description = "Trench coat transparan berlapis organza sutera dan kancing tanduk alami untuk siluet editorial.",
                    materials = "Silk Organza & Fine Cotton Gabardine",
                    priceIdr = 11200000L,
                    status = ProductStatus.ACTIVE.firestoreValue,
                    imageUrls = listOf(
                        CuratedLookbookPresets.HERO_EDITORIAL,
                        CuratedLookbookPresets.FASHION_TAILORED
                    ),
                    sizes = listOf("S", "M", "L"),
                    colors = listOf("Alabaster Ivory", "Travertine"),
                    variants = listOf(
                        ProductVariant("RS-CT-S-AI", "S", "Alabaster Ivory", 3L),
                        ProductVariant("RS-CT-M-AI", "M", "Alabaster Ivory", 4L),
                        ProductVariant("RS-CT-L-TR", "L", "Travertine", 2L)
                    ),
                    sizeGuide = mapOf(
                        "S" to "LD 92 cm | Lengan 58 cm | Panjang 118 cm",
                        "M" to "LD 98 cm | Lengan 60 cm | Panjang 120 cm",
                        "L" to "LD 104 cm | Lengan 61 cm | Panjang 122 cm"
                    ),
                    affiliateCommissionPercent = 10L,
                    featured = true
                ),
                "prod_tote_kulit_kartika" to Product(
                    designerId = "des_maison_kartika",
                    sellerUid = uid,
                    designerName = "Kartika Wijaya",
                    brandName = "Maison Kartika",
                    title = "Tas Struktur Calfskin Atelier No. 04",
                    category = "Leather & Bags",
                    description = "Tas tangan berstruktur geometris menggunakan kulit anak sapi full-grain dengan pengait kuningan sepuh emas.",
                    materials = "Full-Grain Italian Calfskin, Brass Hardware",
                    priceIdr = 9600000L,
                    status = ProductStatus.ACTIVE.firestoreValue,
                    imageUrls = listOf(
                        CuratedLookbookPresets.FASHION_TAILORED,
                        CuratedLookbookPresets.HERO_EDITORIAL
                    ),
                    sizes = listOf("One Size"),
                    colors = listOf("Espresso", "Warm Camel"),
                    variants = listOf(
                        ProductVariant("MK-BG-OS-ES", "One Size", "Espresso", 4L),
                        ProductVariant("MK-BG-OS-WC", "One Size", "Warm Camel", 3L)
                    ),
                    sizeGuide = mapOf(
                        "One Size" to "Lebar 30 cm | Tinggi 23 cm | Kedalaman 12 cm"
                    ),
                    affiliateCommissionPercent = 8L,
                    featured = false
                )
            )

            products.forEach { (id, product) ->
                batch.set(db.collection("products").document(id), product.toCreateMap())
            }

            batch.set(
                db.collection("platform_settings").document("global"),
                mapOf(
                    "marketplaceName" to "Atelier Kurasi",
                    "defaultCommissionPercent" to 10L,
                    "featuredBannerHeadline" to "Kurasi Adibusana & Siluet Arsitektural 2026",
                    "featuredSeasonLabel" to "KOLEKSI KURASI EKSKLUSIF",
                    "curationMinimumPriceIdr" to 2500000L,
                    "maintenanceMode" to false,
                    "updatedByUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "seed_catalog")
            Result.failure(e)
        }
    }
}
