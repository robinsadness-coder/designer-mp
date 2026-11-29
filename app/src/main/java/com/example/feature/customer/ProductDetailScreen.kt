package com.example.feature.customer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Loyalty
import androidx.compose.material.icons.outlined.RateReview
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.firebase.UiState
import com.example.core.model.ProductReview
import com.example.core.util.formatIdr
import com.example.core.util.formatRating
import com.example.core.util.formatReviewDate
import com.example.ui.components.AtelierImage
import com.example.ui.components.BadgeTone
import com.example.ui.components.EditorialEmptyState
import com.example.ui.components.EditorialErrorBox
import com.example.ui.components.EditorialLoadingBox
import com.example.ui.components.StarRatingRow
import com.example.ui.components.StatusPill
import com.example.ui.theme.Obsidian

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProductDetailScreen(
    productId: String,
    initialAffiliateCode: String?,
    viewModel: CustomerViewModel,
    onBack: () -> Unit,
    onOpenDesigner: (designerId: String) -> Unit,
    onOpenCart: () -> Unit
) {
    val productsState by viewModel.productsState.collectAsStateWithLifecycle()
    val allReviewsState by viewModel.allReviewsState.collectAsStateWithLifecycle()
    val productRatingsMap by viewModel.productRatingsMap.collectAsStateWithLifecycle()
    val activeAffiliateCode by viewModel.activeAffiliateCode.collectAsStateWithLifecycle()
    val resolvedAffiliateLink by viewModel.resolvedAffiliateLink.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    LaunchedEffect(productId, initialAffiliateCode) {
        if (!initialAffiliateCode.isNullOrBlank()) {
            viewModel.applyAffiliateCode(initialAffiliateCode, productId)
        }
    }

    val product = (productsState as? UiState.Success)?.data?.firstOrNull { it.id == productId }
    val productReviews = (allReviewsState as? UiState.Success)?.data
        ?.filter { it.productId == productId }
        .orEmpty()
    val ratingSummary = productRatingsMap[productId]

    var selectedSize by remember(productId) { mutableStateOf("") }
    var selectedColor by remember(productId) { mutableStateOf("") }
    var quantity by remember(productId) { mutableLongStateOf(1L) }
    var showSizeGuide by remember { mutableStateOf(false) }
    var manualAffCode by remember(initialAffiliateCode) {
        mutableStateOf(initialAffiliateCode.orEmpty())
    }
    var affCodeError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(product?.id) {
        if (product != null) {
            if (selectedSize.isBlank()) selectedSize = product.sizes.firstOrNull() ?: "M"
            if (selectedColor.isBlank()) selectedColor = product.colors.firstOrNull() ?: "Obsidian"
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("product_detail_back")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Kembali"
                        )
                    }
                },
                title = {
                    Text(
                        text = product?.brandName ?: "Detail Karya",
                        style = MaterialTheme.typography.headlineSmall
                    )
                },
                actions = {
                    IconButton(onClick = onOpenCart) {
                        Icon(
                            imageVector = Icons.Outlined.ShoppingBag,
                            contentDescription = "Buka keranjang"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            if (product != null) {
                val variantStock = product.stockFor(selectedSize, selectedColor)
                val canAdd = variantStock > 0L && !isBusy
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    shadowElevation = 8.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { if (quantity > 1L) quantity-- },
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Icon(Icons.Outlined.Remove, contentDescription = "Kurangi jumlah")
                                }
                                Text(
                                    text = quantity.toString(),
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.padding(horizontal = 6.dp)
                                )
                                IconButton(
                                    onClick = { if (quantity < variantStock.coerceAtMost(20L)) quantity++ },
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Icon(Icons.Outlined.Add, contentDescription = "Tambah jumlah")
                                }
                            }
                        }
                        Button(
                            onClick = {
                                viewModel.addToCart(
                                    product = product,
                                    size = selectedSize.ifBlank { "M" },
                                    color = selectedColor.ifBlank { "Obsidian" },
                                    quantity = quantity
                                )
                            },
                            enabled = canAdd,
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("add_to_cart_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Menambahkan...")
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.ShoppingBag,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (variantStock > 0L) "Tambah ke Keranjang" else "Stok Habis")
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        when (val state = productsState) {
            is UiState.Loading -> EditorialLoadingBox(
                "Memuat lookbook karya...",
                modifier = Modifier.padding(innerPadding)
            )
            is UiState.Error -> EditorialErrorBox(
                message = state.message,
                onRetry = viewModel::retry,
                modifier = Modifier.padding(innerPadding)
            )
            is UiState.Success -> {
                if (product == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        EditorialEmptyState(
                            title = "Produk Tidak Ditemukan",
                            subtitle = "Karya fashion ini mungkin sedang diarsipkan atau belum tersedia.",
                            actionLabel = "Kembali ke Katalog",
                            onAction = onBack
                        )
                    }
                } else {
                    val gallery = product.imageUrls.ifEmpty { listOf("") }
                    val pagerState = rememberPagerState(pageCount = { gallery.size })
                    val currentStock = product.stockFor(selectedSize, selectedColor)

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Lookbook Gallery Pager
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(390.dp)
                        ) {
                            HorizontalPager(
                                state = pagerState,
                                modifier = Modifier.fillMaxSize()
                            ) { page ->
                                AtelierImage(
                                    imageSource = gallery[page],
                                    contentDescription = "${product.title} lookbook ${page + 1}",
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            if (gallery.size > 1) {
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(14.dp)
                                        .background(Obsidian.copy(alpha = 0.55f), RoundedCornerShape(50))
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    repeat(gallery.size) { idx ->
                                        Box(
                                            modifier = Modifier
                                                .size(if (pagerState.currentPage == idx) 8.dp else 6.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (pagerState.currentPage == idx)
                                                        MaterialTheme.colorScheme.secondary
                                                    else Color.White.copy(alpha = 0.5f)
                                                )
                                        )
                                    }
                                }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .widthIn(max = 680.dp)
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            // Brand + Category + Title + Price
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusPill(label = product.category, tone = BadgeTone.NEUTRAL)
                                StatusPill(
                                    label = if (currentStock > 0L) "Stok: $currentStock" else "Habis",
                                    tone = if (currentStock > 0L) BadgeTone.POSITIVE else BadgeTone.NEGATIVE
                                )
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = product.brandName.uppercase(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Text(
                                    text = product.title,
                                    style = MaterialTheme.typography.headlineLarge
                                )
                                Text(
                                    text = formatIdr(product.priceIdr),
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.testTag("product_rating_summary_row")
                                ) {
                                    if (ratingSummary != null && ratingSummary.reviewCount > 0) {
                                        StarRatingRow(
                                            rating = kotlin.math.round(ratingSummary.averageRating).toInt().coerceIn(1, 5),
                                            starSize = 16
                                        )
                                        Text(
                                            text = "${formatRating(ratingSummary.averageRating)} • ${ratingSummary.reviewCount} ulasan terverifikasi",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    } else {
                                        StarRatingRow(rating = 0, starSize = 16)
                                        Text(
                                            text = "Belum ada ulasan pembeli",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            // Designer Info Card
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenDesigner(product.designerId) }
                                    .testTag("detail_designer_card"),
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Verified,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Desainer: ${product.designerName}",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = "${product.brandName} • Ketuk untuk lihat profil atelier",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            // Affiliate Code Attribution Banner & Parameter Input
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                border = BorderStroke(
                                    1.dp,
                                    if (!activeAffiliateCode.isNullOrBlank()) MaterialTheme.colorScheme.secondary
                                    else MaterialTheme.colorScheme.outline
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Outlined.Loyalty,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Kode / Parameter Affiliator",
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                    }
                                    if (!activeAffiliateCode.isNullOrBlank()) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.CheckCircle,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.secondary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = if (resolvedAffiliateLink != null)
                                                    "Terhubung ke kode ${activeAffiliateCode} (Komisi ${resolvedAffiliateLink!!.commissionPercent}%)"
                                                else
                                                    "Parameter kode $activeAffiliateCode diterapkan pada sesi ini",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        OutlinedTextField(
                                            value = manualAffCode,
                                            onValueChange = {
                                                manualAffCode = it.uppercase()
                                                affCodeError = null
                                            },
                                            label = { Text("Masukkan kode affiliator (opsional)") },
                                            isError = affCodeError != null,
                                            supportingText = affCodeError?.let { msg -> { Text(msg) } },
                                            singleLine = true,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("affiliate_code_input")
                                        )
                                        OutlinedButton(
                                            onClick = {
                                                val clean = manualAffCode.trim().uppercase()
                                                when {
                                                    clean.isEmpty() -> {
                                                        affCodeError = null
                                                        viewModel.applyAffiliateCode(null, productId)
                                                    }
                                                    !clean.matches(Regex("^[A-Z0-9_\\-]{3,32}$")) -> {
                                                        affCodeError = "Kode harus 3–32 karakter (A-Z, 0-9, -, _)."
                                                    }
                                                    else -> {
                                                        affCodeError = null
                                                        viewModel.applyAffiliateCode(clean, productId)
                                                    }
                                                }
                                            },
                                            enabled = !isBusy,
                                            modifier = Modifier
                                                .padding(top = 8.dp)
                                                .testTag("apply_affiliate_code_button")
                                        ) {
                                            Text("Terapkan")
                                        }
                                    }
                                    if (!activeAffiliateCode.isNullOrBlank()) {
                                        TextButton(
                                            onClick = {
                                                manualAffCode = ""
                                                affCodeError = null
                                                viewModel.applyAffiliateCode(null, productId)
                                            },
                                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                                        ) {
                                            Text("Hapus Kode Affiliator")
                                        }
                                    }
                                }
                            }

                            // Color Variant Selector
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "PILIH WARNA",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    product.colors.forEach { colorName ->
                                        FilterChip(
                                            selected = selectedColor == colorName,
                                            onClick = { selectedColor = colorName },
                                            label = { Text(colorName) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                            )
                                        )
                                    }
                                }
                            }

                            // Size Variant Selector + Size Guide Trigger
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "PILIH UKURAN",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                    TextButton(
                                        onClick = { showSizeGuide = true },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                        modifier = Modifier.testTag("size_guide_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Straighten,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Panduan Ukuran")
                                    }
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    product.sizes.forEach { sizeName ->
                                        FilterChip(
                                            selected = selectedSize == sizeName,
                                            onClick = { selectedSize = sizeName },
                                            label = { Text(sizeName) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                            )
                                        )
                                    }
                                }
                            }

                            HorizontalDivider()

                            // Materials & Description
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "DETAIL KARYA & MATERIAL",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Text(
                                    text = product.description,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    Text(
                                        text = "Material: ${product.materials}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }

                            HorizontalDivider()

                            // Verified Buyer Ratings & Reviews Section
                            ProductReviewsSection(
                                reviewsState = allReviewsState,
                                productReviews = productReviews,
                                averageRating = ratingSummary?.averageRating ?: 0.0
                            )
                            Spacer(modifier = Modifier.height(24.dp))
                        }
                    }

                    if (showSizeGuide) {
                        AlertDialog(
                            onDismissRequest = { showSizeGuide = false },
                            title = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Outlined.Straighten,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Panduan Ukuran — ${product.brandName}")
                                }
                            },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    if (product.sizeGuide.isEmpty()) {
                                        Text(
                                            text = "Standar ukuran butik Atelier Kurasi: XS (LD 80), S (LD 84), M (LD 88-96), L (LD 94-106), XL (LD 110+).",
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    } else {
                                        product.sizeGuide.entries.forEach { (sizeKey, measurement) ->
                                            Surface(
                                                modifier = Modifier.fillMaxWidth(),
                                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                                shape = MaterialTheme.shapes.small
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(10.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(
                                                        text = sizeKey,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.secondary
                                                    )
                                                    Spacer(modifier = Modifier.width(12.dp))
                                                    Text(
                                                        text = measurement,
                                                        style = MaterialTheme.typography.bodySmall
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = { showSizeGuide = false }) {
                                    Text("Tutup")
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProductReviewsSection(
    reviewsState: UiState<List<ProductReview>>,
    productReviews: List<ProductReview>,
    averageRating: Double
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "RATING & ULASAN PEMBELI",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.secondary
        )

        when (reviewsState) {
            is UiState.Loading -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = "Memuat ulasan pembeli...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            is UiState.Error -> {
                Text(
                    text = reviewsState.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            is UiState.Success -> {
                if (productReviews.isEmpty()) {
                    EditorialEmptyState(
                        icon = Icons.Outlined.RateReview,
                        title = "Belum Ada Ulasan Karya Ini",
                        subtitle = "Ulasan dan rating bintang dapat dikirim oleh pembeli setelah pesanan selesai diterima."
                    )
                } else {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Filled.Star,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = formatRating(averageRating),
                                        style = MaterialTheme.typography.headlineMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = "${productReviews.size} ulasan",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                (5 downTo 1).forEach { star ->
                                    val count = productReviews.count { it.rating.toInt() == star }
                                    val fraction = count.toFloat() / productReviews.size.toFloat()
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "$star★",
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.width(22.dp)
                                        )
                                        LinearProgressIndicator(
                                            progress = { fraction },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(6.dp)
                                                .clip(RoundedCornerShape(3.dp)),
                                            color = MaterialTheme.colorScheme.secondary,
                                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                                        )
                                        Text(
                                            text = count.toString(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.width(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    productReviews.forEach { review ->
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = review.customerName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = formatReviewDate(review.createdAt?.seconds),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    StatusPill(label = "Pembelian Terverifikasi", tone = BadgeTone.POSITIVE)
                                }
                                StarRatingRow(rating = review.rating.toInt(), starSize = 15)
                                Text(
                                    text = review.comment,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
