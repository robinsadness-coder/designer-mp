package com.example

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
import com.example.core.model.ProductVariant
import com.example.core.model.UserProfile
import com.example.core.model.UserRole
import com.example.core.model.buildReviewDocId
import com.example.core.model.computeProductRatingSummaries
import com.example.core.model.groupCartItemsByDesigner
import com.example.core.model.resolveCommissionPercent
import com.example.core.util.formatIdr
import com.example.core.util.formatRating
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MarketplaceModelTest {

    @Test
    fun `userRole safely falls back on unknown value`() {
        assertEquals(UserRole.SELLER, UserRole.fromRaw("seller"))
        assertEquals(UserRole.SUPER_ADMIN, UserRole.fromRaw("super_admin"))
        assertEquals(UserRole.CUSTOMER, UserRole.fromRaw("unknown_role"))
    }

    @Test
    fun `firestore create maps never emit document id key`() {
        val user = UserProfile(
            id = "uid_123",
            uid = "uid_123",
            displayName = "Alya",
            email = "alya@example.com",
            phone = null
        )
        val userMap = user.toCreateMap()
        assertFalse(userMap.containsKey("id"))
        assertFalse(userMap.containsKey("phone"))

        val designer = DesignerProfile(
            id = "des_1",
            ownerUid = "uid_123",
            brandName = "Surya Atelier",
            designerName = "Surya",
            bio = "Haute couture silk atelier."
        )
        assertFalse(designer.toCreateMap().containsKey("id"))

        val product = Product(
            id = "prod_1",
            designerId = "des_1",
            sellerUid = "uid_123",
            designerName = "Surya",
            brandName = "Surya Atelier",
            title = "Gaun Sutera",
            description = "Gaun malam eksklusif",
            materials = "Mulberry Silk",
            priceIdr = 12500000L,
            variants = listOf(
                ProductVariant("SKU-1", "S", "Gold", 2L),
                ProductVariant("SKU-2", "M", "Gold", 3L)
            )
        )
        val prodMap = product.toCreateMap()
        assertFalse(prodMap.containsKey("id"))
        assertEquals(5L, prodMap["totalStock"])

        val order = Order(
            id = "ord_1",
            customerUid = "cust_1",
            customerName = "Nadia",
            recipientName = "Nadia Kusuma",
            shippingPhone = "08123456789",
            shippingAddress = "Jl. Kemang Raya No. 12",
            shippingCity = "Jakarta Selatan",
            postalCode = "12730",
            sellerUids = listOf("sell_1"),
            items = listOf(OrderItem("prod_1", "des_1", "Gaun Sutera", "Surya Atelier", "S", "Gold", 1L, 12500000L)),
            subtotalIdr = 12500000L,
            shippingFeeIdr = 45000L,
            serviceFeeIdr = 187500L,
            totalIdr = 12732500L,
            status = OrderStatus.PENDING_PAYMENT.firestoreValue
        )
        val orderMap = order.toCreateMap()
        assertFalse(orderMap.containsKey("id"))
        assertEquals("Nadia Kusuma", orderMap["recipientName"])
        assertEquals(45000L, orderMap["shippingFeeIdr"])
    }

    @Test
    fun `commission resolution follows strict product over designer over global precedence`() {
        val global = PlatformSettings(defaultCommissionPercent = 10L)
        val designerDefault = DesignerProfile(id = "des_1", defaultCommissionPercent = null)
        val designerCustom = DesignerProfile(id = "des_1", defaultCommissionPercent = 15L)
        val productDefault = Product(id = "p_1", designerId = "des_1", commissionPercentOverride = null)
        val productOverride = Product(id = "p_1", designerId = "des_1", commissionPercentOverride = 22L)

        assertEquals(10L, resolveCommissionPercent(productDefault, designerDefault, global))
        assertEquals(15L, resolveCommissionPercent(productDefault, designerCustom, global))
        assertEquals(22L, resolveCommissionPercent(productOverride, designerCustom, global))
    }

    @Test
    fun `cart items group cleanly per designer with accurate subtotals`() {
        val items = listOf(
            CartItem(id = "1", designerId = "d1", brandName = "Surya Atelier", quantity = 2L, unitPriceIdr = 1000000L),
            CartItem(id = "2", designerId = "d1", brandName = "Surya Atelier", quantity = 1L, unitPriceIdr = 500000L),
            CartItem(id = "3", designerId = "d2", brandName = "Maison Kartika", quantity = 1L, unitPriceIdr = 3000000L)
        )
        val grouped = groupCartItemsByDesigner(items)
        assertEquals(2, grouped.size)
        assertEquals(2500000L, grouped.first { it.designerId == "d1" }.subtotalIdr)
        assertEquals(3000000L, grouped.first { it.designerId == "d2" }.subtotalIdr)
    }

    @Test
    fun `affiliate link generates product and designer deep links and maps statuses`() {
        val prodLink = AffiliateLink(code = "AK-PROD", targetType = "product", productId = "p1")
        val desLink = AffiliateLink(code = "AK-DES", targetType = "designer", designerId = "d1")
        assertEquals("atelierkurasi://product/p1?aff=AK-PROD", prodLink.deepLinkUri())
        assertEquals("atelierkurasi://designer/d1?aff=AK-DES", desLink.deepLinkUri())
        assertEquals(CommissionStatus.ELIGIBLE, CommissionStatus.fromRaw("eligible"))
        assertEquals(CommissionStatus.PAID, CommissionStatus.fromRaw("paid"))
    }

    @Test
    fun `formatIdr formats Indonesian Rupiah cleanly`() {
        val formatted = formatIdr(14800000L)
        assertTrue(formatted.startsWith("Rp "))
        assertTrue(formatted.contains("14"))
    }

    @Test
    fun `product review serialization clamps rating, strips id, and builds deterministic doc id`() {
        val review = ProductReview(
            id = "should_not_emit",
            orderId = " ord_77 ",
            productId = " prod_99 ",
            designerId = "des_1",
            customerUid = "cust_1",
            customerName = "Alya Putri",
            rating = 9L,
            comment = "  Jahitan sangat rapi dan sutera jatuh elegan.  "
        )
        val map = review.toCreateMap()
        assertFalse(map.containsKey("id"))
        assertEquals(5L, map["rating"])
        assertEquals("ord_77", map["orderId"])
        assertEquals("prod_99", map["productId"])
        assertEquals("Jahitan sangat rapi dan sutera jatuh elegan.", map["comment"])
        assertEquals("rev_ord_77_prod_99", buildReviewDocId(" ord_77 ", " prod_99 "))
    }

    @Test
    fun `computeProductRatingSummaries aggregates averages and counts accurately`() {
        val reviews = listOf(
            ProductReview(id = "1", productId = "p1", rating = 5L),
            ProductReview(id = "2", productId = "p1", rating = 4L),
            ProductReview(id = "3", productId = "p2", rating = 3L),
            ProductReview(id = "4", productId = "p1", rating = 0L) // invalid ignored
        )
        val summaries = computeProductRatingSummaries(reviews)
        assertEquals(2, summaries.size)
        val p1 = summaries.getValue("p1")
        assertEquals(2, p1.reviewCount)
        assertEquals(4.5, p1.averageRating, 0.001)
        assertEquals("4.5", formatRating(p1.averageRating))
        assertEquals("3.0", formatRating(summaries.getValue("p2").averageRating))
    }
}
