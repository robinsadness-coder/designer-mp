package com.example.feature.customer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.firebase.UiState
import com.example.core.model.CuratedLookbookPresets
import com.example.core.model.DesignerProfile
import com.example.core.model.FashionCategories
import com.example.core.model.Product
import com.example.core.model.ProductRatingSummary
import com.example.core.util.formatIdr
import com.example.ui.components.AtelierImage
import com.example.ui.components.CompactRatingPill
import com.example.ui.components.EditorialEmptyState
import com.example.ui.components.EditorialErrorBox
import com.example.ui.components.EditorialLoadingBox
import com.example.ui.components.EditorialSectionHeader
import com.example.ui.theme.Obsidian

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerHomeScreen(
    viewModel: CustomerViewModel,
    onOpenProduct: (productId: String, affiliateCode: String?) -> Unit,
    onOpenDesigner: (designerId: String) -> Unit,
    onOpenCart: () -> Unit,
    onOpenAccount: () -> Unit
) {
    val designersState by viewModel.designersState.collectAsStateWithLifecycle()
    val filteredProductsState by viewModel.filteredProductsState.collectAsStateWithLifecycle()
    val productRatingsMap by viewModel.productRatingsMap.collectAsStateWithLifecycle()
    val cartState by viewModel.cartItemsState.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val settings by viewModel.platformSettings.collectAsStateWithLifecycle()
    val activeAffCode by viewModel.activeAffiliateCode.collectAsStateWithLifecycle()

    val cartCount = (cartState as? UiState.Success)?.data?.sumOf { it.quantity } ?: 0L

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = settings.marketplaceName.ifBlank { "Atelier Kurasi" },
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = "KURASI FASHION DESAINER",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = onOpenCart,
                        modifier = Modifier.testTag("open_cart_button")
                    ) {
                        BadgedBox(
                            badge = {
                                if (cartCount > 0L) {
                                    Badge(
                                        containerColor = MaterialTheme.colorScheme.secondary,
                                        contentColor = MaterialTheme.colorScheme.onSecondary
                                    ) {
                                        Text(cartCount.toString())
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ShoppingBag,
                                contentDescription = "Keranjang belanja"
                            )
                        }
                    }
                    IconButton(
                        onClick = onOpenAccount,
                        modifier = Modifier.testTag("open_account_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PersonOutline,
                            contentDescription = "Profil akun"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val columns = if (maxWidth >= 720.dp) 3 else 2

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // Search Bar
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = viewModel::setSearchQuery,
                        placeholder = { Text("Cari karya, desainer, atau rumah mode...") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = "Cari produk"
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotBlank()) {
                                IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = "Hapus pencarian"
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                            focusedBorderColor = MaterialTheme.colorScheme.secondary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .testTag("customer_search_input")
                    )
                }

                // Editorial Hero Banner
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .height(210.dp)
                            .clip(MaterialTheme.shapes.large)
                    ) {
                        AtelierImage(
                            imageSource = CuratedLookbookPresets.HERO_EDITORIAL,
                            contentDescription = "Banner kurasi editorial",
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            Obsidian.copy(alpha = 0.85f),
                                            Obsidian.copy(alpha = 0.35f),
                                            Color.Transparent
                                        )
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(20.dp)
                                .fillMaxWidth(0.78f)
                        ) {
                            Text(
                                text = settings.featuredSeasonLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = settings.featuredBannerHeadline,
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (settings.maintenanceMode) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Mode Kurasi Pemeliharaan Aktif",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFFFD580)
                                )
                            }
                        }
                    }
                }

                // Curated Designers Section
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        EditorialSectionHeader(
                            eyebrow = "RUMAH MODE PILIHAN",
                            title = "Desainer Terkurasi",
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )

                        when (val dState = designersState) {
                            is UiState.Loading -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(120.dp)
                                ) {
                                    EditorialLoadingBox("Memuat rumah mode...")
                                }
                            }
                            is UiState.Error -> {
                                EditorialErrorBox(
                                    message = dState.message,
                                    onRetry = viewModel::retry,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                            is UiState.Success -> {
                                if (dState.data.isEmpty()) {
                                    EditorialEmptyState(
                                        title = "Belum Ada Desainer Terkurasi",
                                        subtitle = "Desainer yang telah disetujui Super Admin akan tampil di beranda kurasi ini.",
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    )
                                } else {
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        items(dState.data, key = { it.id }) { designer ->
                                            DesignerShowcaseCard(
                                                designer = designer,
                                                onClick = { onOpenDesigner(designer.id) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Category Chips
                item {
                    val categories = listOf("Semua") + FashionCategories.ALL
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        EditorialSectionHeader(
                            eyebrow = "KATALOG EKSKLUSIF",
                            title = "Koleksi Fashion",
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(categories) { category ->
                                val selected = selectedCategory == category
                                FilterChip(
                                    selected = selected,
                                    onClick = { viewModel.setCategory(category) },
                                    label = { Text(category) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier.testTag("category_chip_$category")
                                )
                            }
                        }
                    }
                }

                // Products Grid Rows
                when (val pState = filteredProductsState) {
                    is UiState.Loading -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(220.dp)
                            ) {
                                EditorialLoadingBox("Menyiapkan koleksi kurasi...")
                            }
                        }
                    }
                    is UiState.Error -> {
                        item {
                            EditorialErrorBox(
                                message = pState.message,
                                onRetry = viewModel::retry,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }
                    is UiState.Success -> {
                        if (pState.data.isEmpty()) {
                            item {
                                val hasFilter = searchQuery.isNotBlank() || selectedCategory != "Semua"
                                EditorialEmptyState(
                                    icon = Icons.Outlined.AutoAwesome,
                                    title = if (hasFilter) "Koleksi Tidak Ditemukan" else "Belum Ada Koleksi Tersedia",
                                    subtitle = if (hasFilter) {
                                        "Tidak ada karya yang cocok dengan kata kunci atau kategori pilihan Anda."
                                    } else {
                                        "Produk aktif dari desainer atau kurasi Super Admin akan segera muncul di sini."
                                    },
                                    actionLabel = if (hasFilter) "Reset Filter" else null,
                                    onAction = if (hasFilter) {
                                        {
                                            viewModel.setSearchQuery("")
                                            viewModel.setCategory("Semua")
                                        }
                                    } else null,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        } else {
                            val rows = pState.data.chunked(columns)
                            items(rows) { rowItems ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    rowItems.forEach { product ->
                                        ProductCatalogCard(
                                            product = product,
                                            ratingSummary = productRatingsMap[product.id],
                                            onClick = { onOpenProduct(product.id, activeAffCode) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    repeat(columns - rowItems.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DesignerShowcaseCard(
    designer: DesignerProfile,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .width(230.dp)
            .clickable(onClick = onClick)
            .testTag("designer_card_${designer.id}"),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
            ) {
                AtelierImage(
                    imageSource = designer.bannerUrl,
                    contentDescription = designer.brandName,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Obsidian.copy(alpha = 0.25f))
                )
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp)
                        .size(44.dp),
                    shape = CircleShape,
                    border = BorderStroke(1.5.dp, Color.White)
                ) {
                    AtelierImage(
                        imageSource = designer.avatarUrl,
                        contentDescription = designer.designerName,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = designer.brandName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Outlined.Verified,
                        contentDescription = "Terkurasi",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(15.dp)
                    )
                }
                Text(
                    text = "${designer.designerName} • ${designer.originCity}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = designer.specialty,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun ProductCatalogCard(
    product: Product,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    ratingSummary: ProductRatingSummary? = null
) {
    Surface(
        modifier = modifier
            .clickable(onClick = onClick)
            .testTag("product_card_${product.id}"),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.82f)
            ) {
                AtelierImage(
                    imageSource = product.imageUrls.firstOrNull().orEmpty(),
                    contentDescription = product.title,
                    modifier = Modifier.fillMaxSize()
                )
                if (product.featured) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp),
                        color = Obsidian.copy(alpha = 0.8f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "KURASI",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = product.brandName.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (ratingSummary != null && ratingSummary.reviewCount > 0) {
                        Spacer(modifier = Modifier.width(4.dp))
                        CompactRatingPill(
                            averageRating = ratingSummary.averageRating,
                            reviewCount = ratingSummary.reviewCount
                        )
                    }
                }
                Text(
                    text = product.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = formatIdr(product.priceIdr),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (product.totalStock > 0) "Stok ${product.totalStock} • ${product.category}" else "Stok Habis",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
