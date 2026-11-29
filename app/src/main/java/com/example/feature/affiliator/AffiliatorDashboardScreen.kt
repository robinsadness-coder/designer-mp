package com.example.feature.affiliator

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddLink
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Storefront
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.firebase.UiState
import com.example.core.model.AffiliateConversion
import com.example.core.model.AffiliateLink
import com.example.core.model.CommissionStatus
import com.example.core.model.DesignerProfile
import com.example.core.model.Product
import com.example.core.model.resolveCommissionPercent
import com.example.core.model.resolveCommissionRuleLabel
import com.example.core.util.formatIdr
import com.example.ui.components.BadgeTone
import com.example.ui.components.BusyButtonContent
import com.example.ui.components.EditorialEmptyState
import com.example.ui.components.EditorialErrorBox
import com.example.ui.components.EditorialLoadingBox
import com.example.ui.components.StatusPill
import java.util.Locale

private val AFFILIATE_CODE_REGEX = Regex("^[A-Z0-9_-]{3,32}$")

private sealed interface AffiliateTargetDraft {
    data class ForProduct(val product: Product, val effectivePercent: Long, val ruleLabel: String) : AffiliateTargetDraft
    data class ForDesigner(val designer: DesignerProfile, val effectivePercent: Long, val ruleLabel: String) : AffiliateTargetDraft
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AffiliatorDashboardScreen(
    viewModel: AffiliatorViewModel,
    onPreviewProductWithAffiliate: (productId: String, code: String) -> Unit,
    onPreviewDesignerWithAffiliate: (designerId: String, code: String) -> Unit,
    onOpenAccount: () -> Unit,
    onNotify: (String) -> Unit
) {
    val linksState by viewModel.linksState.collectAsStateWithLifecycle()
    val conversionsState by viewModel.conversionsState.collectAsStateWithLifecycle()
    val productsState by viewModel.activeProductsState.collectAsStateWithLifecycle()
    val designersState by viewModel.approvedDesignersState.collectAsStateWithLifecycle()
    val platformSettings by viewModel.platformSettings.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var createMode by remember { mutableIntStateOf(0) } // 0 = Produk, 1 = Koleksi Desainer
    var createSearchQuery by remember { mutableStateOf("") }
    var targetForCode by remember { mutableStateOf<AffiliateTargetDraft?>(null) }

    val links = (linksState as? UiState.Success)?.data.orEmpty()
    val conversions = (conversionsState as? UiState.Success)?.data.orEmpty()
    val designers = (designersState as? UiState.Success)?.data.orEmpty()
    val designersById = designers.associateBy { it.id }

    val totalClicks = links.sumOf { it.clickCount }
    val totalConversionsCount = conversions.size
    val pendingCommission = conversions.filter { it.resolvedStatus() == CommissionStatus.PENDING }.sumOf { it.commissionIdr }
    val eligibleCommission = conversions.filter { it.resolvedStatus() == CommissionStatus.ELIGIBLE }.sumOf { it.commissionIdr }
    val paidCommission = conversions.filter { it.resolvedStatus() == CommissionStatus.PAID }.sumOf { it.commissionIdr }
    val conversionRateText = if (totalClicks > 0L) {
        String.format(Locale.US, "%.1f%%", (totalConversionsCount.toDouble() * 100.0) / totalClicks.toDouble())
    } else {
        "0%"
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Studio Affiliator", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            text = "KURASI LINK & ESTIMASI KOMISI",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onOpenAccount) {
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AffMetricCard("Total Klik", totalClicks.toString(), Modifier.weight(1f))
                AffMetricCard("Konversi", "$totalConversionsCount ($conversionRateText)", Modifier.weight(1.2f))
                AffMetricCard("Est. Pending", formatIdr(pendingCommission), Modifier.weight(1.3f))
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AffMetricCard("Komisi Eligible", formatIdr(eligibleCommission), Modifier.weight(1f))
                AffMetricCard("Sudah Dibayar", formatIdr(paidCommission), Modifier.weight(1f))
            }

            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Link (${links.size})") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Buat Link") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Komisi (${conversions.size})") })
            }

            when (selectedTab) {
                0 -> {
                    when (val state = linksState) {
                        is UiState.Loading -> EditorialLoadingBox("Memuat tautan affiliator...")
                        is UiState.Error -> EditorialErrorBox(state.message, onRetry = viewModel::retry)
                        is UiState.Success -> {
                            if (state.data.isEmpty()) {
                                Column(modifier = Modifier.padding(20.dp)) {
                                    EditorialEmptyState(
                                        icon = Icons.Outlined.AddLink,
                                        title = "Belum Ada Link Affiliator",
                                        subtitle = "Pilih produk atau koleksi desainer di tab 'Buat Link' untuk mendapatkan kode referral unik.",
                                        actionLabel = "Buat Link Sekarang",
                                        onAction = { selectedTab = 1 }
                                    )
                                }
                            } else {
                                LazyColumn(
                                    contentPadding = PaddingValues(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(state.data, key = { it.id }) { link ->
                                        AffiliateLinkCard(
                                            link = link,
                                            isBusy = isBusy,
                                            onPreview = {
                                                if (link.targetType == "designer" && link.designerId.isNotBlank()) {
                                                    onPreviewDesignerWithAffiliate(link.designerId, link.code)
                                                } else {
                                                    onPreviewProductWithAffiliate(link.productId, link.code)
                                                }
                                            },
                                            onToggleActive = { viewModel.toggleLinkActive(link) },
                                            onDelete = { viewModel.deleteLink(link.id) },
                                            onCopied = { onNotify("Tautan ${link.deepLinkUri()} disalin.") }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        OutlinedTextField(
                            value = createSearchQuery,
                            onValueChange = { createSearchQuery = it },
                            placeholder = { Text("Cari produk atau rumah mode...") },
                            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = createMode == 0,
                                onClick = { createMode = 0 },
                                label = { Text("Produk Kurasi") }
                            )
                            FilterChip(
                                selected = createMode == 1,
                                onClick = { createMode = 1 },
                                label = { Text("Koleksi Desainer") }
                            )
                        }

                        if (createMode == 0) {
                            when (val state = productsState) {
                                is UiState.Loading -> EditorialLoadingBox("Memuat produk kurasi...")
                                is UiState.Error -> EditorialErrorBox(state.message, onRetry = viewModel::retry)
                                is UiState.Success -> {
                                    val filteredProducts = state.data.filter { p ->
                                        createSearchQuery.isBlank() ||
                                            p.title.contains(createSearchQuery, ignoreCase = true) ||
                                            p.brandName.contains(createSearchQuery, ignoreCase = true)
                                    }
                                    if (filteredProducts.isEmpty()) {
                                        Column(modifier = Modifier.padding(20.dp)) {
                                            EditorialEmptyState(
                                                title = if (state.data.isEmpty()) "Belum Ada Produk Aktif" else "Produk Tidak Ditemukan",
                                                subtitle = if (state.data.isEmpty()) {
                                                    "Produk desainer yang aktif akan muncul di sini untuk dipromosikan."
                                                } else {
                                                    "Tidak ada produk yang cocok dengan pencarian \"$createSearchQuery\"."
                                                },
                                                actionLabel = if (createSearchQuery.isNotBlank()) "Reset Pencarian" else null,
                                                onAction = if (createSearchQuery.isNotBlank()) {
                                                    { createSearchQuery = "" }
                                                } else null
                                            )
                                        }
                                    } else {
                                        LazyColumn(
                                            contentPadding = PaddingValues(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            items(filteredProducts, key = { it.id }) { product ->
                                                val designer = designersById[product.designerId]
                                                val effectiveRate = resolveCommissionPercent(product, designer, platformSettings)
                                                val ruleLabel = resolveCommissionRuleLabel(product, designer)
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
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(
                                                                text = product.brandName.uppercase(),
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.secondary
                                                            )
                                                            Text(product.title, style = MaterialTheme.typography.titleMedium)
                                                            Text(
                                                                text = "${formatIdr(product.priceIdr)} • Komisi $effectiveRate% ($ruleLabel)",
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                        }
                                                        Button(
                                                            onClick = {
                                                                targetForCode = AffiliateTargetDraft.ForProduct(
                                                                    product = product,
                                                                    effectivePercent = effectiveRate,
                                                                    ruleLabel = ruleLabel
                                                                )
                                                            }
                                                        ) {
                                                            Text("Buat Kode")
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            when (val state = designersState) {
                                is UiState.Loading -> EditorialLoadingBox("Memuat koleksi desainer...")
                                is UiState.Error -> EditorialErrorBox(state.message, onRetry = viewModel::retry)
                                is UiState.Success -> {
                                    val filteredDesigners = state.data.filter { d ->
                                        createSearchQuery.isBlank() ||
                                            d.brandName.contains(createSearchQuery, ignoreCase = true) ||
                                            d.designerName.contains(createSearchQuery, ignoreCase = true)
                                    }
                                    if (filteredDesigners.isEmpty()) {
                                        Column(modifier = Modifier.padding(20.dp)) {
                                            EditorialEmptyState(
                                                icon = Icons.Outlined.Storefront,
                                                title = if (state.data.isEmpty()) "Belum Ada Desainer Terkurasi" else "Desainer Tidak Ditemukan",
                                                subtitle = if (state.data.isEmpty()) {
                                                    "Rumah mode terkurasi akan tampil di sini untuk pembuatan tautan koleksi."
                                                } else {
                                                    "Tidak ada rumah mode yang cocok dengan pencarian \"$createSearchQuery\"."
                                                },
                                                actionLabel = if (createSearchQuery.isNotBlank()) "Reset Pencarian" else null,
                                                onAction = if (createSearchQuery.isNotBlank()) {
                                                    { createSearchQuery = "" }
                                                } else null
                                            )
                                        }
                                    } else {
                                        LazyColumn(
                                            contentPadding = PaddingValues(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            items(filteredDesigners, key = { it.id }) { designer ->
                                                val effectiveRate = resolveCommissionPercent(null, designer, platformSettings)
                                                val ruleLabel = resolveCommissionRuleLabel(null, designer)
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
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(
                                                                text = designer.originCity.uppercase(),
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.secondary
                                                            )
                                                            Text(designer.brandName, style = MaterialTheme.typography.titleMedium)
                                                            Text(
                                                                text = "Desainer ${designer.designerName} • Komisi $effectiveRate% ($ruleLabel)",
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                        }
                                                        Button(
                                                            onClick = {
                                                                targetForCode = AffiliateTargetDraft.ForDesigner(
                                                                    designer = designer,
                                                                    effectivePercent = effectiveRate,
                                                                    ruleLabel = ruleLabel
                                                                )
                                                            }
                                                        ) {
                                                            Text("Buat Kode")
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
                }
                2 -> {
                    when (val state = conversionsState) {
                        is UiState.Loading -> EditorialLoadingBox("Memuat konversi...")
                        is UiState.Error -> EditorialErrorBox(state.message, onRetry = viewModel::retry)
                        is UiState.Success -> {
                            if (state.data.isEmpty()) {
                                Column(modifier = Modifier.padding(20.dp)) {
                                    EditorialEmptyState(
                                        title = "Belum Ada Konversi",
                                        subtitle = "Setiap transaksi menggunakan kode affiliator Anda akan tercatat otomatis."
                                    )
                                }
                            } else {
                                LazyColumn(
                                    contentPadding = PaddingValues(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(state.data, key = { it.id }) { conv ->
                                        ConversionCard(conv)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val draft = targetForCode
    if (draft != null) {
        val suggestedPrefix = when (draft) {
            is AffiliateTargetDraft.ForProduct -> draft.product.brandName.take(4).uppercase().replace(" ", "")
            is AffiliateTargetDraft.ForDesigner -> draft.designer.brandName.take(5).uppercase().replace(" ", "")
        }
        val commissionRate = when (draft) {
            is AffiliateTargetDraft.ForProduct -> draft.effectivePercent
            is AffiliateTargetDraft.ForDesigner -> draft.effectivePercent
        }
        var customCode by remember(draft) {
            mutableStateOf("AK-$suggestedPrefix-$commissionRate")
        }
        val normalizedCode = customCode.trim().uppercase()
        val codeError = !AFFILIATE_CODE_REGEX.matches(normalizedCode)

        AlertDialog(
            onDismissRequest = { targetForCode = null },
            title = { Text("Buat Kode Affiliator") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val subtitle = when (draft) {
                        is AffiliateTargetDraft.ForProduct ->
                            "${draft.product.title} • Komisi ${draft.effectivePercent}% (${draft.ruleLabel})"
                        is AffiliateTargetDraft.ForDesigner ->
                            "Koleksi ${draft.designer.brandName} • Komisi ${draft.effectivePercent}% (${draft.ruleLabel})"
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = customCode,
                        onValueChange = { customCode = it.uppercase().replace(" ", "") },
                        label = { Text("Kode Referral (A-Z, 0-9, -, _)") },
                        isError = codeError,
                        supportingText = {
                            if (codeError) {
                                Text("Gunakan 3–32 karakter (huruf A-Z, angka, '-' atau '_').")
                            } else {
                                Text("Kode siap digunakan untuk tautan eksklusif Anda.")
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        when (draft) {
                            is AffiliateTargetDraft.ForProduct -> {
                                viewModel.createProductLink(draft.product, normalizedCode) {
                                    targetForCode = null
                                    selectedTab = 0
                                }
                            }
                            is AffiliateTargetDraft.ForDesigner -> {
                                viewModel.createDesignerLink(draft.designer, normalizedCode) {
                                    targetForCode = null
                                    selectedTab = 0
                                }
                            }
                        }
                    },
                    enabled = !isBusy && !codeError
                ) {
                    BusyButtonContent(
                        isBusy = isBusy,
                        idleText = "Simpan Kode",
                        busyText = "Menyimpan..."
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { targetForCode = null }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun AffMetricCard(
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
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun AffiliateLinkCard(
    link: AffiliateLink,
    isBusy: Boolean,
    onPreview: () -> Unit,
    onToggleActive: () -> Unit,
    onDelete: () -> Unit,
    onCopied: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val isDesignerLink = link.targetType == "designer"
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(link.code, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.secondary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusPill(
                        label = if (isDesignerLink) "Koleksi" else "Produk",
                        tone = BadgeTone.NEUTRAL
                    )
                    StatusPill(
                        label = if (link.active) "Aktif" else "Nonaktif",
                        tone = if (link.active) BadgeTone.POSITIVE else BadgeTone.NEUTRAL
                    )
                }
            }
            Text(link.productTitle, style = MaterialTheme.typography.titleSmall)
            Text(
                text = "Komisi ${link.commissionPercent}% • ${link.clickCount} klik • ${link.conversionCount} konversi",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = link.deepLinkUri(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
            HorizontalDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(link.deepLinkUri()))
                        onCopied()
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Salin")
                }
                Button(
                    onClick = onPreview,
                    modifier = Modifier.weight(1.3f)
                ) {
                    Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (isDesignerLink) "Buka Koleksi" else "Buka Produk")
                }
                IconButton(onClick = onToggleActive, enabled = !isBusy) {
                    Text(if (link.active) "Off" else "On", style = MaterialTheme.typography.labelMedium)
                }
                IconButton(onClick = onDelete, enabled = !isBusy) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus link", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun ConversionCard(conversion: AffiliateConversion) {
    val st = conversion.resolvedStatus()
    val tone = when (st) {
        CommissionStatus.PAID, CommissionStatus.ELIGIBLE -> BadgeTone.POSITIVE
        CommissionStatus.PENDING -> BadgeTone.WARNING
        CommissionStatus.VOID -> BadgeTone.NEGATIVE
    }
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Kode ${conversion.affiliateCode}", style = MaterialTheme.typography.titleMedium)
                StatusPill(label = st.labelId, tone = tone)
            }
            Text(
                text = "Order #${conversion.orderId.take(10).uppercase()} • Nilai: ${formatIdr(conversion.orderAmountIdr)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val pctInfo = if (conversion.commissionPercent > 0L) " (${conversion.commissionPercent}%)" else ""
            Text(
                text = "Komisi Anda$pctInfo: ${formatIdr(conversion.commissionIdr)}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.secondary
            )
        }
    }
}
