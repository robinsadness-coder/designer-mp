package com.example.feature.seller

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Publish
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.firebase.UiState
import com.example.core.model.CuratedLookbookPresets
import com.example.core.model.DesignerProfile
import com.example.core.model.DesignerStatus
import com.example.core.model.FashionCategories
import com.example.core.model.Order
import com.example.core.model.OrderStatus
import com.example.core.model.Product
import com.example.core.model.ProductStatus
import com.example.core.model.ProductVariant
import com.example.core.util.formatIdr
import androidx.compose.material3.CircularProgressIndicator
import com.example.ui.components.AtelierImage
import com.example.ui.components.BadgeTone
import com.example.ui.components.BusyButtonContent
import com.example.ui.components.EditorialEmptyState
import com.example.ui.components.EditorialErrorBox
import com.example.ui.components.EditorialLoadingBox
import com.example.ui.components.StatusPill

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SellerDashboardScreen(
    defaultDisplayName: String,
    viewModel: SellerViewModel,
    onOpenAccount: () -> Unit
) {
    val designerState by viewModel.designerProfilesState.collectAsStateWithLifecycle()
    val productsState by viewModel.productsState.collectAsStateWithLifecycle()
    val ordersState by viewModel.ordersState.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var showProductEditor by remember { mutableStateOf(false) }
    var stockEditorProduct by remember { mutableStateOf<Product?>(null) }

    val activeDesigner = (designerState as? UiState.Success)?.data?.firstOrNull()
    val products = (productsState as? UiState.Success)?.data.orEmpty()

    val orders = (ordersState as? UiState.Success)?.data.orEmpty()

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = activeDesigner?.brandName ?: "Studio Desainer",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = "DASHBOARD SELLER & ATELIER",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = onOpenAccount,
                        modifier = Modifier.testTag("seller_account_button")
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
        },
        floatingActionButton = {
            if (selectedTab == 0 && activeDesigner != null) {
                FloatingActionButton(
                    onClick = {
                        editingProduct = null
                        showProductEditor = true
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("seller_add_product_fab")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "Tambah produk baru")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Produk (${products.size})") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Pesanan (${orders.size})") }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Profil Maison") }
                )
            }

            when (selectedTab) {
                0 -> SellerProductsTab(
                    designerState = designerState,
                    productsState = productsState,
                    isBusy = isBusy,
                    onRetry = viewModel::retry,
                    onSetupDesignerTab = { selectedTab = 2 },
                    onAddProduct = {
                        editingProduct = null
                        showProductEditor = true
                    },
                    onEditProduct = {
                        editingProduct = it
                        showProductEditor = true
                    },
                    onEditStock = { stockEditorProduct = it },
                    onToggleStatus = { viewModel.toggleProductStatus(it) }
                )
                1 -> SellerOrdersTab(
                    ordersState = ordersState,
                    isBusy = isBusy,
                    onRetry = viewModel::retry,
                    onAdvanceStatus = { id, status -> viewModel.advanceOrderStatus(id, status) }
                )
                2 -> SellerDesignerProfileTab(
                    defaultDisplayName = defaultDisplayName,
                    designerState = designerState,
                    isBusy = isBusy,
                    onRetry = viewModel::retry,
                    onSaveProfile = { existing, draft ->
                        viewModel.saveDesignerProfile(existing, draft)
                    }
                )
            }
        }
    }

    if (showProductEditor && activeDesigner != null) {
        SellerProductEditorDialog(
            designer = activeDesigner,
            initialProduct = editingProduct,
            isBusy = isBusy,
            onUploadPhoto = { uri, callback -> viewModel.uploadLookbookPhoto(uri, callback) },
            onDismiss = { showProductEditor = false },
            onSave = { product ->
                viewModel.saveProduct(editingProduct?.id, product) {
                    showProductEditor = false
                }
            }
        )
    }

    val targetForStock = stockEditorProduct
    if (targetForStock != null) {
        SellerVariantStockDialog(
            product = targetForStock,
            isBusy = isBusy,
            onDismiss = { stockEditorProduct = null },
            onSave = { updatedVariants ->
                viewModel.updateVariants(targetForStock.id, updatedVariants) {
                    stockEditorProduct = null
                }
            }
        )
    }
}

@Composable
private fun SellerProductsTab(
    designerState: UiState<List<DesignerProfile>>,
    productsState: UiState<List<Product>>,
    isBusy: Boolean,
    onRetry: () -> Unit,
    onSetupDesignerTab: () -> Unit,
    onAddProduct: () -> Unit,
    onEditProduct: (Product) -> Unit,
    onEditStock: (Product) -> Unit,
    onToggleStatus: (Product) -> Unit
) {
    val designer = (designerState as? UiState.Success)?.data?.firstOrNull()

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (designerState is UiState.Loading) {
            item { EditorialLoadingBox("Memuat profil rumah mode...") }
        } else if (designerState is UiState.Error) {
            item { EditorialErrorBox(designerState.message, onRetry = onRetry) }
        } else if (designer == null && designerState is UiState.Success) {
            item {
                EditorialEmptyState(
                    icon = Icons.Outlined.Storefront,
                    title = "Lengkapi Profil Rumah Mode Dahulu",
                    subtitle = "Sebelum menambahkan produk fashion ke Atelier Kurasi, daftarkan profil desainer/brand Anda terlebih dahulu.",
                    actionLabel = "Buat Profil Desainer",
                    onAction = onSetupDesignerTab
                )
            }
        } else if (designer != null) {
            item {
                val status = designer.resolvedStatus()
                val tone = when (status) {
                    DesignerStatus.APPROVED -> BadgeTone.POSITIVE
                    DesignerStatus.PENDING -> BadgeTone.WARNING
                    DesignerStatus.SUSPENDED -> BadgeTone.NEGATIVE
                }
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(designer.brandName, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Kurasi: ${status.labelId}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(label = status.labelId, tone = tone)
                    }
                }
            }

            when (productsState) {
                is UiState.Loading -> item { EditorialLoadingBox("Memuat inventaris produk...") }
                is UiState.Error -> item { EditorialErrorBox(productsState.message, onRetry = onRetry) }
                is UiState.Success -> {
                    val list = productsState.data
                    if (list.isEmpty()) {
                        item {
                            EditorialEmptyState(
                                icon = Icons.Outlined.Checkroom,
                                title = "Belum Ada Produk di Studio Anda",
                                subtitle = "Tambahkan karya fashion perdana Anda beserta galeri foto, varian ukuran/warna, dan stok.",
                                actionLabel = "Tambah Produk Pertama",
                                onAction = onAddProduct
                            )
                        }
                    } else {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                SellerStatChip(
                                    label = "Aktif",
                                    value = list.count { it.resolvedStatus() == ProductStatus.ACTIVE }.toString(),
                                    modifier = Modifier.weight(1f)
                                )
                                SellerStatChip(
                                    label = "Arsip",
                                    value = list.count { it.resolvedStatus() == ProductStatus.ARCHIVED }.toString(),
                                    modifier = Modifier.weight(1f)
                                )
                                SellerStatChip(
                                    label = "Total Stok",
                                    value = list.sumOf { it.totalStock }.toString(),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        items(list, key = { it.id }) { product ->
                            SellerProductCard(
                                product = product,
                                isBusy = isBusy,
                                onEdit = { onEditProduct(product) },
                                onEditStock = { onEditStock(product) },
                                onToggleStatus = { onToggleStatus(product) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SellerStatChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SellerProductCard(
    product: Product,
    isBusy: Boolean,
    onEdit: () -> Unit,
    onEditStock: () -> Unit,
    onToggleStatus: () -> Unit
) {
    val status = product.resolvedStatus()
    val tone = when (status) {
        ProductStatus.ACTIVE -> BadgeTone.POSITIVE
        ProductStatus.ARCHIVED -> BadgeTone.NEUTRAL
        ProductStatus.MODERATION_HOLD -> BadgeTone.NEGATIVE
    }
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AtelierImage(
                    imageSource = product.imageUrls.firstOrNull().orEmpty(),
                    contentDescription = product.title,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(MaterialTheme.shapes.small)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = product.category.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        StatusPill(label = status.labelId, tone = tone)
                    }
                    Text(product.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "${formatIdr(product.priceIdr)} • Stok: ${product.totalStock} (${product.variants.size} varian)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (!product.moderationNote.isNullOrBlank()) {
                Text(
                    text = "Catatan Moderasi: ${product.moderationNote}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            HorizontalDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onEdit,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Edit")
                }
                OutlinedButton(
                    onClick = onEditStock,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Outlined.Inventory2, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Varian/Stok")
                }
                OutlinedButton(
                    onClick = onToggleStatus,
                    enabled = !isBusy && status != ProductStatus.MODERATION_HOLD,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = if (status == ProductStatus.ACTIVE) Icons.Outlined.Archive else Icons.Outlined.Publish,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (status == ProductStatus.ACTIVE) "Arsip" else "Aktifkan")
                }
            }
        }
    }
}

@Composable
private fun SellerOrdersTab(
    ordersState: UiState<List<Order>>,
    isBusy: Boolean,
    onRetry: () -> Unit,
    onAdvanceStatus: (orderId: String, nextStatus: OrderStatus) -> Unit
) {
    when (ordersState) {
        is UiState.Loading -> EditorialLoadingBox("Memuat pesanan masuk...")
        is UiState.Error -> EditorialErrorBox(ordersState.message, onRetry = onRetry)
        is UiState.Success -> {
            if (ordersState.data.isEmpty()) {
                Column(modifier = Modifier.padding(20.dp)) {
                    EditorialEmptyState(
                        title = "Belum Ada Pesanan Masuk",
                        subtitle = "Pesanan customer untuk karya Anda akan tampil di sini."
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(ordersState.data, key = { it.id }) { order ->
                        val status = order.resolvedStatus()
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Order #${order.id.take(10).uppercase()}",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = "${order.recipientName.ifBlank { order.customerName }} • ${order.shippingCity}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    StatusPill(
                                        label = status.labelId,
                                        tone = when (status) {
                                            OrderStatus.COMPLETED, OrderStatus.PAID, OrderStatus.CONFIRMED, OrderStatus.SHIPPED -> BadgeTone.POSITIVE
                                            OrderStatus.CANCELLED -> BadgeTone.NEGATIVE
                                            else -> BadgeTone.WARNING
                                        }
                                    )
                                }
                                order.items.forEach { item ->
                                    Text(
                                        text = "${item.quantity}x ${item.title} (${item.size}/${item.color})",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                val addressLine = listOf(order.shippingAddress, order.shippingCity, order.postalCode)
                                    .filter { it.isNotBlank() }
                                    .joinToString(", ")
                                if (addressLine.isNotBlank()) {
                                    Text(
                                        text = "Alamat: $addressLine (${order.shippingPhone})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Total: ${formatIdr(order.totalIdr)}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (!order.affiliateCode.isNullOrBlank()) {
                                        Text(
                                            text = "Affiliator: ${order.affiliateCode}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }
                                val nextAction = when (status) {
                                    OrderStatus.PENDING_PAYMENT, OrderStatus.PAID ->
                                        OrderStatus.CONFIRMED to "Konfirmasi Pesanan"
                                    OrderStatus.CONFIRMED ->
                                        OrderStatus.PACKED to "Kemas Pesanan"
                                    OrderStatus.PACKED, OrderStatus.PROCESSING ->
                                        OrderStatus.SHIPPED to "Kirim Pesanan"
                                    OrderStatus.SHIPPED ->
                                        OrderStatus.COMPLETED to "Tandai Selesai"
                                    else -> null
                                }
                                if (nextAction != null) {
                                    Button(
                                        onClick = { onAdvanceStatus(order.id, nextAction.first) },
                                        enabled = !isBusy,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        BusyButtonContent(
                                            isBusy = isBusy,
                                            idleText = nextAction.second,
                                            busyText = "Memperbarui..."
                                        )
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
private fun SellerDesignerProfileTab(
    defaultDisplayName: String,
    designerState: UiState<List<DesignerProfile>>,
    isBusy: Boolean,
    onRetry: () -> Unit,
    onSaveProfile: (existing: DesignerProfile?, draft: DesignerProfile) -> Unit
) {
    when (designerState) {
        is UiState.Loading -> EditorialLoadingBox("Memuat profil rumah mode...")
        is UiState.Error -> EditorialErrorBox(designerState.message, onRetry = onRetry)
        is UiState.Success -> {
            val existing = designerState.data.firstOrNull()
            var brandName by remember(existing?.id) { mutableStateOf(existing?.brandName ?: "") }
            var designerName by remember(existing?.id) {
                mutableStateOf(existing?.designerName ?: defaultDisplayName)
            }
            var tagline by remember(existing?.id) { mutableStateOf(existing?.tagline ?: "") }
            var originCity by remember(existing?.id) { mutableStateOf(existing?.originCity ?: "Jakarta") }
            var specialty by remember(existing?.id) { mutableStateOf(existing?.specialty ?: "Couture & Silk") }
            var bio by remember(existing?.id) { mutableStateOf(existing?.bio ?: "") }
            var attemptedSubmit by remember(existing?.id) { mutableStateOf(false) }

            val brandError = brandName.trim().length < 2
            val designerError = designerName.trim().length < 2
            val cityError = originCity.trim().length < 2
            val specialtyError = specialty.trim().length < 2
            val bioError = bio.trim().length < 10

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (existing != null) {
                    StatusPill(
                        label = "Status Kurasi: ${existing.resolvedStatus().labelId}",
                        tone = when (existing.resolvedStatus()) {
                            DesignerStatus.APPROVED -> BadgeTone.POSITIVE
                            DesignerStatus.PENDING -> BadgeTone.WARNING
                            DesignerStatus.SUSPENDED -> BadgeTone.NEGATIVE
                        }
                    )
                    if (!existing.curatedNote.isNullOrBlank()) {
                        Text(
                            text = "Catatan Kurator: ${existing.curatedNote}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }

                OutlinedTextField(
                    value = brandName,
                    onValueChange = { brandName = it },
                    label = { Text("Nama Rumah Mode / Brand") },
                    isError = (attemptedSubmit || brandName.isNotEmpty()) && brandError,
                    supportingText = if ((attemptedSubmit || brandName.isNotEmpty()) && brandError) {
                        { Text("Nama brand minimal 2 karakter.") }
                    } else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = designerName,
                    onValueChange = { designerName = it },
                    label = { Text("Nama Desainer Utama") },
                    isError = (attemptedSubmit || designerName.isNotEmpty()) && designerError,
                    supportingText = if ((attemptedSubmit || designerName.isNotEmpty()) && designerError) {
                        { Text("Nama desainer minimal 2 karakter.") }
                    } else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = tagline,
                    onValueChange = { tagline = it },
                    label = { Text("Tagline Editorial (Opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = originCity,
                        onValueChange = { originCity = it },
                        label = { Text("Kota Asal") },
                        isError = (attemptedSubmit || originCity.isNotEmpty()) && cityError,
                        supportingText = if ((attemptedSubmit || originCity.isNotEmpty()) && cityError) {
                            { Text("Min. 2 huruf.") }
                        } else null,
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = specialty,
                        onValueChange = { specialty = it },
                        label = { Text("Spesialisasi") },
                        isError = (attemptedSubmit || specialty.isNotEmpty()) && specialtyError,
                        supportingText = if ((attemptedSubmit || specialty.isNotEmpty()) && specialtyError) {
                            { Text("Min. 2 huruf.") }
                        } else null,
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it },
                    label = { Text("Biografi & Filosofi Desain (min. 10 karakter)") },
                    isError = (attemptedSubmit || bio.isNotEmpty()) && bioError,
                    supportingText = {
                        val trimmed = bio.trim().length
                        if ((attemptedSubmit || bio.isNotEmpty()) && bioError) {
                            Text("Tambahkan deskripsi minimal 10 karakter ($trimmed/10).")
                        } else {
                            Text("$trimmed/600 karakter")
                        }
                    },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        attemptedSubmit = true
                        if (!brandError && !designerError && !cityError && !specialtyError && !bioError) {
                            onSaveProfile(
                                existing,
                                DesignerProfile(
                                    brandName = brandName,
                                    designerName = designerName,
                                    tagline = tagline,
                                    bio = bio,
                                    originCity = originCity,
                                    specialty = specialty,
                                    avatarUrl = existing?.avatarUrl ?: CuratedLookbookPresets.DESIGNER_ATELIER,
                                    bannerUrl = existing?.bannerUrl ?: CuratedLookbookPresets.HERO_EDITORIAL
                                )
                            )
                        }
                    },
                    enabled = !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    BusyButtonContent(
                        isBusy = isBusy,
                        idleText = if (existing == null) "Ajukan Profil untuk Kurasi" else "Simpan Perubahan Profil",
                        busyText = "Menyimpan profil..."
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SellerProductEditorDialog(
    designer: DesignerProfile,
    initialProduct: Product?,
    isBusy: Boolean,
    onUploadPhoto: (android.net.Uri, (String) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    onSave: (Product) -> Unit
) {
    var title by remember(initialProduct?.id) { mutableStateOf(initialProduct?.title ?: "") }
    var category by remember(initialProduct?.id) {
        mutableStateOf(initialProduct?.category ?: FashionCategories.ALL.first())
    }
    var priceText by remember(initialProduct?.id) {
        mutableStateOf((initialProduct?.priceIdr ?: 4500000L).toString())
    }
    var materials by remember(initialProduct?.id) {
        mutableStateOf(initialProduct?.materials ?: "100% Mulberry Silk")
    }
    var description by remember(initialProduct?.id) {
        mutableStateOf(initialProduct?.description ?: "")
    }
    var commissionText by remember(initialProduct?.id) {
        mutableStateOf((initialProduct?.affiliateCommissionPercent ?: 10L).toString())
    }
    var imageUrl by remember(initialProduct?.id) {
        mutableStateOf(initialProduct?.imageUrls?.firstOrNull() ?: CuratedLookbookPresets.FASHION_EVENING)
    }
    var sizesCsv by remember(initialProduct?.id) {
        mutableStateOf(initialProduct?.sizes?.joinToString(", ") ?: "S, M, L")
    }
    var colorsCsv by remember(initialProduct?.id) {
        mutableStateOf(initialProduct?.colors?.joinToString(", ") ?: "Champagne Gold, Obsidian")
    }
    var defaultStockText by remember(initialProduct?.id) {
        mutableStateOf((initialProduct?.totalStock ?: 5L).toString())
    }
    var sizeGuideNote by remember(initialProduct?.id) {
        mutableStateOf(
            initialProduct?.sizeGuide?.entries?.joinToString("\n") { "${it.key}: ${it.value}" }
                ?: "S: LD 84 cm | LP 66 cm\nM: LD 88 cm | LP 70 cm\nL: LD 94 cm | LP 76 cm"
        )
    }

    var attemptedSubmit by remember(initialProduct?.id) { mutableStateOf(false) }

    val titleError = title.trim().length < 3
    val parsedPrice = priceText.toLongOrNull() ?: 0L
    val priceError = parsedPrice < 1000L
    val parsedCommission = commissionText.toLongOrNull()
    val commissionError = parsedCommission == null || parsedCommission !in 0L..30L
    val descriptionError = description.trim().length < 10

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onUploadPhoto(uri) { uploadedUrl ->
                imageUrl = uploadedUrl
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (initialProduct == null) "Tambah Karya Fashion" else "Edit Karya Fashion")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Nama Produk") },
                    isError = (attemptedSubmit || title.isNotEmpty()) && titleError,
                    supportingText = if ((attemptedSubmit || title.isNotEmpty()) && titleError) {
                        { Text("Nama produk minimal 3 karakter.") }
                    } else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Kategori Fashion", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FashionCategories.ALL.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it.filter(Char::isDigit) },
                        label = { Text("Harga (IDR)") },
                        isError = (attemptedSubmit || priceText.isNotEmpty()) && priceError,
                        supportingText = if ((attemptedSubmit || priceText.isNotEmpty()) && priceError) {
                            { Text("Minimal Rp 1.000") }
                        } else null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1.4f)
                    )
                    OutlinedTextField(
                        value = commissionText,
                        onValueChange = { commissionText = it.filter(Char::isDigit).take(2) },
                        label = { Text("Komisi %") },
                        isError = (attemptedSubmit || commissionText.isNotEmpty()) && commissionError,
                        supportingText = if ((attemptedSubmit || commissionText.isNotEmpty()) && commissionError) {
                            { Text("0–30%") }
                        } else null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(0.8f)
                    )
                }
                OutlinedTextField(
                    value = materials,
                    onValueChange = { materials = it },
                    label = { Text("Material & Bahan") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Deskripsi Karya (min. 10 karakter)") },
                    isError = (attemptedSubmit || description.isNotEmpty()) && descriptionError,
                    supportingText = if ((attemptedSubmit || description.isNotEmpty()) && descriptionError) {
                        { Text("Tambahkan deskripsi minimal 10 karakter.") }
                    } else null,
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = sizesCsv,
                    onValueChange = { sizesCsv = it },
                    label = { Text("Ukuran (pisahkan koma)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = colorsCsv,
                    onValueChange = { colorsCsv = it },
                    label = { Text("Warna (pisahkan koma)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (initialProduct == null) {
                    OutlinedTextField(
                        value = defaultStockText,
                        onValueChange = { defaultStockText = it.filter(Char::isDigit) },
                        label = { Text("Stok Awal per Varian") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = sizeGuideNote,
                    onValueChange = { sizeGuideNote = it },
                    label = { Text("Panduan Ukuran (baris: S: LD 84 cm)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = imageUrl,
                    onValueChange = { imageUrl = it },
                    label = { Text("URL / Preset Foto Lookbook") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Mengunggah Foto...")
                    } else {
                        Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pilih Foto dari Galeri (Maks. 5 MB)")
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CuratedLookbookPresets.PRODUCT_PRESETS.forEach { (label, preset) ->
                        FilterChip(
                            selected = imageUrl == preset,
                            onClick = { imageUrl = preset },
                            label = { Text(label) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    attemptedSubmit = true
                    if (titleError || priceError || commissionError || descriptionError) return@Button
                    val sizes = sizesCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }.ifEmpty { listOf("M") }
                    val colors = colorsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }.ifEmpty { listOf("Obsidian") }
                    val perStock = defaultStockText.toLongOrNull()?.coerceAtLeast(0L) ?: 3L
                    val variants = initialProduct?.variants?.takeIf { it.isNotEmpty() } ?: buildList {
                        sizes.take(5).forEach { s ->
                            colors.take(3).forEach { c ->
                                add(
                                    ProductVariant(
                                        sku = "${designer.brandName.take(2).uppercase()}-${s.take(2).uppercase()}-${c.take(2).uppercase()}",
                                        size = s,
                                        color = c,
                                        stock = perStock
                                    )
                                )
                            }
                        }
                    }
                    val sizeGuideMap = sizeGuideNote.lines()
                        .mapNotNull { line ->
                            val idx = line.indexOf(':')
                            if (idx > 0) line.substring(0, idx).trim() to line.substring(idx + 1).trim()
                            else null
                        }
                        .toMap()

                    onSave(
                        Product(
                            designerId = designer.id,
                            sellerUid = designer.ownerUid,
                            designerName = designer.designerName,
                            brandName = designer.brandName,
                            title = title,
                            category = category,
                            description = description,
                            materials = materials,
                            priceIdr = parsedPrice,
                            status = initialProduct?.status ?: ProductStatus.ACTIVE.firestoreValue,
                            imageUrls = listOf(imageUrl.ifBlank { CuratedLookbookPresets.FASHION_EVENING }),
                            sizes = sizes,
                            colors = colors,
                            variants = variants,
                            sizeGuide = sizeGuideMap,
                            affiliateCommissionPercent = (parsedCommission ?: 10L).coerceIn(0L, 30L)
                        )
                    )
                },
                enabled = !isBusy
            ) {
                BusyButtonContent(
                    isBusy = isBusy,
                    idleText = "Simpan Produk",
                    busyText = "Menyimpan..."
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}

@Composable
private fun SellerVariantStockDialog(
    product: Product,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (List<ProductVariant>) -> Unit
) {
    val editableVariants = remember(product.id) {
        mutableStateListOf<ProductVariant>().apply {
            addAll(product.variants.ifEmpty {
                listOf(ProductVariant("SKU-01", "M", "Obsidian", product.totalStock))
            })
        }
    }
    var newSize by remember { mutableStateOf("L") }
    var newColor by remember { mutableStateOf("Ivory") }
    var newStock by remember { mutableStateOf("3") }
    var variantInputError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Varian & Stok — ${product.title}") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                editableVariants.forEachIndexed { index, variant ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${variant.size} • ${variant.color}", style = MaterialTheme.typography.titleSmall)
                            Text(variant.sku, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        OutlinedTextField(
                            value = variant.stock.toString(),
                            onValueChange = { txt ->
                                val parsed = txt.filter(Char::isDigit).toLongOrNull() ?: 0L
                                editableVariants[index] = variant.copy(stock = parsed)
                            },
                            label = { Text("Stok") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.width(92.dp)
                        )
                        if (editableVariants.size > 1) {
                            IconButton(onClick = { editableVariants.removeAt(index) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus varian")
                            }
                        }
                    }
                }
                HorizontalDivider()
                Text("Tambah Varian Baru", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = newSize,
                        onValueChange = {
                            newSize = it
                            variantInputError = null
                        },
                        label = { Text("Size") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = newColor,
                        onValueChange = {
                            newColor = it
                            variantInputError = null
                        },
                        label = { Text("Warna") },
                        singleLine = true,
                        modifier = Modifier.weight(1.3f)
                    )
                    OutlinedTextField(
                        value = newStock,
                        onValueChange = { newStock = it.filter(Char::isDigit) },
                        label = { Text("Stok") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(0.9f)
                    )
                }
                if (!variantInputError.isNullOrBlank()) {
                    Text(
                        text = variantInputError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                OutlinedButton(
                    onClick = {
                        val trimmedSize = newSize.trim()
                        val trimmedColor = newColor.trim()
                        val duplicate = editableVariants.any {
                            it.size.equals(trimmedSize, ignoreCase = true) &&
                                it.color.equals(trimmedColor, ignoreCase = true)
                        }
                        when {
                            trimmedSize.isBlank() || trimmedColor.isBlank() ->
                                variantInputError = "Ukuran dan warna wajib diisi."
                            duplicate ->
                                variantInputError = "Varian $trimmedSize • $trimmedColor sudah ada."
                            else -> {
                                variantInputError = null
                                editableVariants.add(
                                    ProductVariant(
                                        sku = "VAR-${trimmedSize.uppercase()}-${trimmedColor.take(3).uppercase()}",
                                        size = trimmedSize,
                                        color = trimmedColor,
                                        stock = newStock.toLongOrNull() ?: 1L
                                    )
                                )
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("+ Tambah Varian")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(editableVariants.toList()) },
                enabled = !isBusy && editableVariants.isNotEmpty()
            ) {
                BusyButtonContent(
                    isBusy = isBusy,
                    idleText = "Simpan Stok",
                    busyText = "Menyimpan..."
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup")
            }
        }
    )
}
