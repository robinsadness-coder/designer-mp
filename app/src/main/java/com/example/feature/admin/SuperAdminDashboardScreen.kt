package com.example.feature.admin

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
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.core.model.AccountStatus
import com.example.core.model.DesignerProfile
import com.example.core.model.DesignerStatus
import com.example.core.model.PlatformSettings
import com.example.core.model.Product
import com.example.core.model.ProductStatus
import com.example.core.model.UserProfile
import com.example.core.model.UserRole
import com.example.core.util.formatIdr
import com.example.ui.components.AtelierImage
import com.example.ui.components.BadgeTone
import com.example.ui.components.BusyButtonContent
import com.example.ui.components.EditorialEmptyState
import com.example.ui.components.EditorialErrorBox
import com.example.ui.components.EditorialLoadingBox
import com.example.ui.components.StatusPill

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SuperAdminDashboardScreen(
    viewModel: AdminViewModel,
    onOpenAccount: () -> Unit
) {
    val usersState by viewModel.usersState.collectAsStateWithLifecycle()
    val designersState by viewModel.designersState.collectAsStateWithLifecycle()
    val productsState by viewModel.productsState.collectAsStateWithLifecycle()
    val ordersState by viewModel.ordersState.collectAsStateWithLifecycle()
    val conversionsState by viewModel.conversionsState.collectAsStateWithLifecycle()
    val platformSettings by viewModel.platformSettings.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var designerFilter by remember { mutableStateOf("Semua") }
    var moderatingProduct by remember { mutableStateOf<Product?>(null) }
    var editingUser by remember { mutableStateOf<UserProfile?>(null) }

    val usersCount = (usersState as? UiState.Success)?.data?.size ?: 0
    val designers = (designersState as? UiState.Success)?.data.orEmpty()
    val products = (productsState as? UiState.Success)?.data.orEmpty()
    val orders = (ordersState as? UiState.Success)?.data.orEmpty()

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Panel Super Admin", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            text = "KURASI DESAINER • MODERASI • RBAC",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = onOpenAccount,
                        modifier = Modifier.testTag("admin_account_button")
                    ) {
                        Icon(Icons.Outlined.PersonOutline, contentDescription = "Profil akun")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Quick Admin Summary Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AdminStatPill("Desainer", designers.size.toString(), Modifier.weight(1f))
                AdminStatPill("Pesanan", orders.size.toString(), Modifier.weight(1f))
                AdminStatPill("Produk", products.size.toString(), Modifier.weight(1f))
                AdminStatPill("Pengguna", usersCount.toString(), Modifier.weight(1f))
            }

            ScrollableTabRow(
                selectedTabIndex = selectedTab,
                edgePadding = 12.dp
            ) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Desainer") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Produk") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Pesanan") })
                Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("Komisi") })
                Tab(selected = selectedTab == 4, onClick = { selectedTab = 4 }, text = { Text("Pengguna") })
                Tab(selected = selectedTab == 5, onClick = { selectedTab = 5 }, text = { Text("Platform") })
            }

            when (selectedTab) {
                0 -> AdminDesignersTab(
                    designersState = designersState,
                    selectedFilter = designerFilter,
                    isBusy = isBusy,
                    onRetry = viewModel::retry,
                    onFilterChange = { designerFilter = it },
                    onSeedCatalog = { viewModel.seedCuratedCatalog() },
                    onApprove = { d ->
                        viewModel.curateDesigner(
                            d.id,
                            DesignerStatus.APPROVED,
                            if (d.featuredRank <= 0L) 1L else d.featuredRank,
                            d.curatedNote ?: "Disetujui Kurator Atelier Kurasi"
                        )
                    },
                    onPending = { d ->
                        viewModel.curateDesigner(d.id, DesignerStatus.PENDING, d.featuredRank, d.curatedNote)
                    },
                    onSuspend = { d ->
                        viewModel.curateDesigner(d.id, DesignerStatus.SUSPENDED, d.featuredRank, "Ditangguhkan sementara oleh Kurator")
                    }
                )
                1 -> AdminProductsTab(
                    productsState = productsState,
                    onRetry = viewModel::retry,
                    onOpenModerate = { moderatingProduct = it }
                )
                2 -> AdminOrdersTab(
                    ordersState = ordersState,
                    isBusy = isBusy,
                    onRetry = viewModel::retry,
                    onUpdateOrderStatus = { orderId, next -> viewModel.updateOrderStatus(orderId, next) }
                )
                3 -> AdminCommissionsTab(
                    platformSettings = platformSettings,
                    designersState = designersState,
                    productsState = productsState,
                    conversionsState = conversionsState,
                    isBusy = isBusy,
                    onRetry = viewModel::retry,
                    onSaveGlobalCommission = { pct ->
                        viewModel.savePlatformSettings(platformSettings.copy(defaultCommissionPercent = pct))
                    },
                    onUpdateDesignerCommission = { designerId, pct ->
                        viewModel.updateDesignerCommission(designerId, pct)
                    },
                    onUpdateProductCommission = { productId, pct ->
                        viewModel.updateProductCommission(productId, pct)
                    },
                    onUpdateConversionStatus = { convId, st ->
                        viewModel.updateConversionStatus(convId, st)
                    }
                )
                4 -> AdminUsersTab(
                    usersState = usersState,
                    onRetry = viewModel::retry,
                    onEditUser = { editingUser = it }
                )
                5 -> AdminPlatformSettingsTab(
                    settings = platformSettings,
                    isBusy = isBusy,
                    onSave = { viewModel.savePlatformSettings(it) }
                )
            }
        }
    }

    val targetProduct = moderatingProduct
    if (targetProduct != null) {
        ProductModerationDialog(
            product = targetProduct,
            isBusy = isBusy,
            onDismiss = { moderatingProduct = null },
            onSave = { status, featured, note ->
                viewModel.moderateProduct(targetProduct.id, status, featured, note)
                moderatingProduct = null
            }
        )
    }

    val targetUser = editingUser
    if (targetUser != null) {
        UserRbacDialog(
            user = targetUser,
            isBusy = isBusy,
            onDismiss = { editingUser = null },
            onSave = { role, status ->
                viewModel.updateUserRbac(targetUser.uid, role, status)
                editingUser = null
            }
        )
    }
}

@Composable
private fun AdminStatPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AdminDesignersTab(
    designersState: UiState<List<DesignerProfile>>,
    selectedFilter: String,
    isBusy: Boolean,
    onRetry: () -> Unit,
    onFilterChange: (String) -> Unit,
    onSeedCatalog: () -> Unit,
    onApprove: (DesignerProfile) -> Unit,
    onPending: (DesignerProfile) -> Unit,
    onSuspend: (DesignerProfile) -> Unit
) {
    when (designersState) {
        is UiState.Loading -> EditorialLoadingBox("Memuat profil desainer...")
        is UiState.Error -> EditorialErrorBox(designersState.message, onRetry = onRetry)
        is UiState.Success -> {
            val filters = listOf("Semua", "Menunggu Kurasi", "Terkurasi", "Ditangguhkan")
            val filtered = designersState.data.filter { d ->
                when (selectedFilter) {
                    "Menunggu Kurasi" -> d.resolvedStatus() == DesignerStatus.PENDING
                    "Terkurasi" -> d.resolvedStatus() == DesignerStatus.APPROVED
                    "Ditangguhkan" -> d.resolvedStatus() == DesignerStatus.SUSPENDED
                    else -> true
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Katalog Kurasi Awal", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "Tambahkan 3 rumah mode terkenal & 4 karya eksklusif langsung ke Firestore.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Button(
                                onClick = onSeedCatalog,
                                enabled = !isBusy,
                                modifier = Modifier.testTag("admin_seed_catalog_button")
                            ) {
                                BusyButtonContent(
                                    isBusy = isBusy,
                                    idleText = "Inisialisasi",
                                    busyText = "Memuat..."
                                )
                            }
                        }
                    }
                }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        filters.forEach { f ->
                            FilterChip(
                                selected = selectedFilter == f,
                                onClick = { onFilterChange(f) },
                                label = { Text(f) }
                            )
                        }
                    }
                }

                if (filtered.isEmpty()) {
                    item {
                        EditorialEmptyState(
                            title = "Belum Ada Profil Desainer",
                            subtitle = "Tekan 'Inisialisasi' di atas atau tunggu Seller mengajukan profil rumah mode."
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { designer ->
                        val status = designer.resolvedStatus()
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    AtelierImage(
                                        imageSource = designer.avatarUrl,
                                        contentDescription = designer.brandName,
                                        modifier = Modifier
                                            .size(52.dp)
                                            .clip(MaterialTheme.shapes.small)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(designer.brandName, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = "${designer.designerName} • ${designer.originCity}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    StatusPill(
                                        label = status.labelId,
                                        tone = when (status) {
                                            DesignerStatus.APPROVED -> BadgeTone.POSITIVE
                                            DesignerStatus.PENDING -> BadgeTone.WARNING
                                            DesignerStatus.SUSPENDED -> BadgeTone.NEGATIVE
                                        }
                                    )
                                }
                                Text(designer.bio, style = MaterialTheme.typography.bodySmall)
                                HorizontalDivider()
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { onApprove(designer) },
                                        enabled = !isBusy && status != DesignerStatus.APPROVED,
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Approve")
                                    }
                                    OutlinedButton(
                                        onClick = { onPending(designer) },
                                        enabled = !isBusy && status != DesignerStatus.PENDING,
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                    ) {
                                        Text("Pending")
                                    }
                                    OutlinedButton(
                                        onClick = { onSuspend(designer) },
                                        enabled = !isBusy && status != DesignerStatus.SUSPENDED,
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Outlined.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Suspend")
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
private fun AdminProductsTab(
    productsState: UiState<List<Product>>,
    onRetry: () -> Unit,
    onOpenModerate: (Product) -> Unit
) {
    when (productsState) {
        is UiState.Loading -> EditorialLoadingBox("Memuat daftar produk...")
        is UiState.Error -> EditorialErrorBox(productsState.message, onRetry = onRetry)
        is UiState.Success -> {
            if (productsState.data.isEmpty()) {
                Column(modifier = Modifier.padding(20.dp)) {
                    EditorialEmptyState(
                        title = "Belum Ada Produk",
                        subtitle = "Produk dari seller maupun katalog kurasi awal akan tampil untuk dimoderasi."
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(productsState.data, key = { it.id }) { product ->
                        val status = product.resolvedStatus()
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AtelierImage(
                                    imageSource = product.imageUrls.firstOrNull().orEmpty(),
                                    contentDescription = product.title,
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(MaterialTheme.shapes.small)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        StatusPill(
                                            label = status.labelId,
                                            tone = when (status) {
                                                ProductStatus.ACTIVE -> BadgeTone.POSITIVE
                                                ProductStatus.ARCHIVED -> BadgeTone.NEUTRAL
                                                ProductStatus.MODERATION_HOLD -> BadgeTone.NEGATIVE
                                            }
                                        )
                                        if (product.featured) {
                                            StatusPill(label = "Kurasi", tone = BadgeTone.WARNING)
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(product.title, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "${product.brandName} • ${formatIdr(product.priceIdr)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                OutlinedButton(onClick = { onOpenModerate(product) }) {
                                    Text("Moderasi")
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
private fun AdminUsersTab(
    usersState: UiState<List<UserProfile>>,
    onRetry: () -> Unit,
    onEditUser: (UserProfile) -> Unit
) {
    when (usersState) {
        is UiState.Loading -> EditorialLoadingBox("Memuat daftar pengguna...")
        is UiState.Error -> EditorialErrorBox(usersState.message, onRetry = onRetry)
        is UiState.Success -> {
            if (usersState.data.isEmpty()) {
                Column(modifier = Modifier.padding(20.dp)) {
                    EditorialEmptyState(
                        title = "Belum Ada Pengguna Terdaftar",
                        subtitle = "Akun pengguna yang bergabung akan tampil di sini untuk pengelolaan peran RBAC."
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(usersState.data, key = { it.uid }) { user ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(user.displayName, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = user.email,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    StatusPill(label = user.resolvedRole().labelId, tone = BadgeTone.NEUTRAL)
                                    StatusPill(
                                        label = user.resolvedStatus().labelId,
                                        tone = if (user.accountStatus == "active") BadgeTone.POSITIVE else BadgeTone.NEGATIVE
                                    )
                                }
                            }
                            OutlinedButton(onClick = { onEditUser(user) }) {
                                Text("Atur RBAC")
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
private fun AdminPlatformSettingsTab(
    settings: PlatformSettings,
    isBusy: Boolean,
    onSave: (PlatformSettings) -> Unit
) {
    var name by remember(settings.marketplaceName) { mutableStateOf(settings.marketplaceName) }
    var headline by remember(settings.featuredBannerHeadline) { mutableStateOf(settings.featuredBannerHeadline) }
    var season by remember(settings.featuredSeasonLabel) { mutableStateOf(settings.featuredSeasonLabel) }
    var commission by remember(settings.defaultCommissionPercent) { mutableStateOf(settings.defaultCommissionPercent.toString()) }
    var minPrice by remember(settings.curationMinimumPriceIdr) { mutableStateOf(settings.curationMinimumPriceIdr.toString()) }
    var maintenance by remember(settings.maintenanceMode) { mutableStateOf(settings.maintenanceMode) }
    var attemptedSubmit by remember { mutableStateOf(false) }

    val nameError = name.trim().length < 2
    val seasonError = season.trim().length < 2
    val headlineError = headline.trim().length < 5
    val parsedCommission = commission.toLongOrNull()
    val commissionError = parsedCommission == null || parsedCommission !in 0L..30L

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Settings, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Pengaturan Global Marketplace", style = MaterialTheme.typography.titleLarge)
        }
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Nama Marketplace") },
            isError = (attemptedSubmit || name.isNotEmpty()) && nameError,
            supportingText = if ((attemptedSubmit || name.isNotEmpty()) && nameError) {
                { Text("Nama marketplace minimal 2 karakter.") }
            } else null,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = season,
            onValueChange = { season = it },
            label = { Text("Label Musim Kurasi") },
            isError = (attemptedSubmit || season.isNotEmpty()) && seasonError,
            supportingText = if ((attemptedSubmit || season.isNotEmpty()) && seasonError) {
                { Text("Label musim minimal 2 karakter.") }
            } else null,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = headline,
            onValueChange = { headline = it },
            label = { Text("Headline Banner Editorial") },
            isError = (attemptedSubmit || headline.isNotEmpty()) && headlineError,
            supportingText = if ((attemptedSubmit || headline.isNotEmpty()) && headlineError) {
                { Text("Headline minimal 5 karakter.") }
            } else null,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = commission,
                onValueChange = { commission = it.filter(Char::isDigit).take(2) },
                label = { Text("Komisi Default (%)") },
                isError = (attemptedSubmit || commission.isNotEmpty()) && commissionError,
                supportingText = if ((attemptedSubmit || commission.isNotEmpty()) && commissionError) {
                    { Text("0–30%") }
                } else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = minPrice,
                onValueChange = { minPrice = it.filter(Char::isDigit) },
                label = { Text("Min. Harga Kurasi (IDR)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1.3f)
            )
        }
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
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
                    Text("Mode Pemeliharaan", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "Tampilkan penanda kurasi pemeliharaan pada beranda customer.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = maintenance, onCheckedChange = { maintenance = it })
            }
        }
        Button(
            onClick = {
                attemptedSubmit = true
                if (!nameError && !seasonError && !headlineError && !commissionError) {
                    onSave(
                        PlatformSettings(
                            marketplaceName = name,
                            featuredSeasonLabel = season,
                            featuredBannerHeadline = headline,
                            defaultCommissionPercent = (parsedCommission ?: 10L).coerceIn(0L, 30L),
                            curationMinimumPriceIdr = minPrice.toLongOrNull() ?: 0L,
                            maintenanceMode = maintenance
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
                idleText = "Simpan Pengaturan Platform",
                busyText = "Menyimpan..."
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProductModerationDialog(
    product: Product,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (ProductStatus, Boolean, String?) -> Unit
) {
    var status by remember(product.id) { mutableStateOf(product.resolvedStatus()) }
    var featured by remember(product.id) { mutableStateOf(product.featured) }
    var note by remember(product.id) { mutableStateOf(product.moderationNote.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Moderasi Produk") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(product.title, style = MaterialTheme.typography.titleMedium)
                Text("Status Produk", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ProductStatus.entries.forEach { s ->
                        FilterChip(
                            selected = status == s,
                            onClick = { status = s },
                            label = { Text(s.labelId) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.StarOutline, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Sorotan Kurasi (Featured)")
                    }
                    Switch(checked = featured, onCheckedChange = { featured = it })
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Catatan Moderasi (Opsional)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(status, featured, note) },
                enabled = !isBusy
            ) {
                BusyButtonContent(
                    isBusy = isBusy,
                    idleText = "Terapkan",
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UserRbacDialog(
    user: UserProfile,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (UserRole, AccountStatus) -> Unit
) {
    var selectedRole by remember(user.uid) { mutableStateOf(user.resolvedRole()) }
    var selectedStatus by remember(user.uid) { mutableStateOf(user.resolvedStatus()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Atur Peran & Status Pengguna") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${user.displayName} (${user.email})", style = MaterialTheme.typography.bodyMedium)
                Text("Peran RBAC", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    UserRole.entries.forEach { r ->
                        FilterChip(
                            selected = selectedRole == r,
                            onClick = { selectedRole = r },
                            label = { Text(r.labelId) }
                        )
                    }
                }
                Text("Status Akun", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AccountStatus.entries.forEach { st ->
                        FilterChip(
                            selected = selectedStatus == st,
                            onClick = { selectedStatus = st },
                            label = { Text(st.labelId) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(selectedRole, selectedStatus) },
                enabled = !isBusy
            ) {
                BusyButtonContent(
                    isBusy = isBusy,
                    idleText = "Simpan RBAC",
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
