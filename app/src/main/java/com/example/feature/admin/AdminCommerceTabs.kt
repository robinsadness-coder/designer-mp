package com.example.feature.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Loyalty
import androidx.compose.material.icons.outlined.Percent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.firebase.UiState
import com.example.core.model.AffiliateConversion
import com.example.core.model.CommissionStatus
import com.example.core.model.DesignerProfile
import com.example.core.model.Order
import com.example.core.model.OrderStatus
import com.example.core.model.PlatformSettings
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminOrdersTab(
    ordersState: UiState<List<Order>>,
    isBusy: Boolean,
    onRetry: () -> Unit,
    onUpdateOrderStatus: (orderId: String, status: OrderStatus) -> Unit
) {
    var statusFilter by remember { mutableStateOf("Semua") }

    when (ordersState) {
        is UiState.Loading -> EditorialLoadingBox("Memuat seluruh pesanan platform...")
        is UiState.Error -> EditorialErrorBox(ordersState.message, onRetry = onRetry)
        is UiState.Success -> {
            val orders = ordersState.data
            val filtered = orders.filter { order ->
                when (statusFilter) {
                    "Aktif" -> order.resolvedStatus() !in setOf(OrderStatus.COMPLETED, OrderStatus.CANCELLED)
                    "Selesai" -> order.resolvedStatus() == OrderStatus.COMPLETED
                    "Affiliator" -> !order.affiliateCode.isNullOrBlank()
                    else -> true
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Semua", "Aktif", "Selesai", "Affiliator").forEach { filter ->
                            FilterChip(
                                selected = statusFilter == filter,
                                onClick = { statusFilter = filter },
                                label = { Text(filter) }
                            )
                        }
                    }
                }
                if (filtered.isEmpty()) {
                    item {
                        EditorialEmptyState(
                            title = "Belum Ada Pesanan",
                            subtitle = "Transaksi pesanan customer di seluruh platform akan tampil di sini."
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { order ->
                        AdminOrderCard(
                            order = order,
                            isBusy = isBusy,
                            onUpdateStatus = { next -> onUpdateOrderStatus(order.id, next) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminOrderCard(
    order: Order,
    isBusy: Boolean,
    onUpdateStatus: (OrderStatus) -> Unit
) {
    val status = order.resolvedStatus()
    val tone = when (status) {
        OrderStatus.COMPLETED, OrderStatus.PAID, OrderStatus.CONFIRMED, OrderStatus.SHIPPED -> BadgeTone.POSITIVE
        OrderStatus.CANCELLED -> BadgeTone.NEGATIVE
        else -> BadgeTone.WARNING
    }
    val nextChoices = listOf(
        OrderStatus.CONFIRMED,
        OrderStatus.PACKED,
        OrderStatus.SHIPPED,
        OrderStatus.COMPLETED,
        OrderStatus.CANCELLED
    )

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
                StatusPill(label = status.labelId, tone = tone)
            }
            order.items.forEach { item ->
                Text(
                    text = "${item.quantity}x ${item.brandName} — ${item.title} (${item.size}/${item.color})",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            val addressLine = listOf(order.shippingAddress, order.shippingCity, order.postalCode)
                .filter { it.isNotBlank() }
                .joinToString(", ")
            if (addressLine.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.LocalShipping,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "$addressLine (${order.shippingPhone})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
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
                    val comm = order.affiliateCommissionIdr?.let { formatIdr(it) }.orEmpty()
                    Text(
                        text = "Aff: ${order.affiliateCode} ($comm)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
            if (status != OrderStatus.COMPLETED && status != OrderStatus.CANCELLED) {
                HorizontalDivider()
                Text(
                    text = "Perbarui Status Pesanan:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    nextChoices.forEach { choice ->
                        FilterChip(
                            selected = status == choice,
                            enabled = !isBusy && status != choice,
                            onClick = { onUpdateStatus(choice) },
                            label = { Text(choice.labelId) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminCommissionsTab(
    platformSettings: PlatformSettings,
    designersState: UiState<List<DesignerProfile>>,
    productsState: UiState<List<Product>>,
    conversionsState: UiState<List<AffiliateConversion>>,
    isBusy: Boolean,
    onRetry: () -> Unit,
    onSaveGlobalCommission: (Long) -> Unit,
    onUpdateDesignerCommission: (designerId: String, percent: Long?) -> Unit,
    onUpdateProductCommission: (productId: String, percent: Long?) -> Unit,
    onUpdateConversionStatus: (conversionId: String, status: CommissionStatus) -> Unit
) {
    var section by remember { mutableIntStateOf(0) } // 0 = Konversi Komisi, 1 = Aturan Komisi
    var globalPctText by remember(platformSettings.defaultCommissionPercent) {
        mutableStateOf(platformSettings.defaultCommissionPercent.toString())
    }
    var editingDesigner by remember { mutableStateOf<DesignerProfile?>(null) }
    var editingProduct by remember { mutableStateOf<Product?>(null) }

    val parsedGlobalPct = globalPctText.toLongOrNull()
    val globalPctError = parsedGlobalPct == null || parsedGlobalPct !in 0L..30L

    val designers = (designersState as? UiState.Success)?.data.orEmpty()
    val designersById = designers.associateBy { it.id }
    val products = (productsState as? UiState.Success)?.data.orEmpty()
    val conversions = (conversionsState as? UiState.Success)?.data.orEmpty()

    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = section == 0,
                onClick = { section = 0 },
                label = { Text("Status Konversi (${conversions.size})") }
            )
            FilterChip(
                selected = section == 1,
                onClick = { section = 1 },
                label = { Text("Aturan Komisi %") }
            )
        }

        if (section == 0) {
            when (conversionsState) {
                is UiState.Loading -> EditorialLoadingBox("Memuat konversi komisi...")
                is UiState.Error -> EditorialErrorBox(conversionsState.message, onRetry = onRetry)
                is UiState.Success -> {
                    if (conversions.isEmpty()) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            EditorialEmptyState(
                                icon = Icons.Outlined.Loyalty,
                                title = "Belum Ada Konversi Komisi",
                                subtitle = "Pesanan dengan kode affiliator akan otomatis membuat entri komisi di sini."
                            )
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(conversions, key = { it.id }) { conv ->
                                val st = conv.resolvedStatus()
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
                                            Text(
                                                text = "Kode ${conv.affiliateCode}",
                                                style = MaterialTheme.typography.titleMedium
                                            )
                                            StatusPill(
                                                label = st.labelId,
                                                tone = when (st) {
                                                    CommissionStatus.PAID, CommissionStatus.ELIGIBLE -> BadgeTone.POSITIVE
                                                    CommissionStatus.PENDING -> BadgeTone.WARNING
                                                    CommissionStatus.VOID -> BadgeTone.NEGATIVE
                                                }
                                            )
                                        }
                                        Text(
                                            text = "Order #${conv.orderId.take(10).uppercase()} • Nilai ${formatIdr(conv.orderAmountIdr)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "Komisi (${conv.commissionPercent}%): ${formatIdr(conv.commissionIdr)}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                        HorizontalDivider()
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            listOf(
                                                CommissionStatus.PENDING,
                                                CommissionStatus.ELIGIBLE,
                                                CommissionStatus.PAID,
                                                CommissionStatus.VOID
                                            ).forEach { target ->
                                                FilterChip(
                                                    selected = st == target,
                                                    enabled = !isBusy && st != target,
                                                    onClick = { onUpdateConversionStatus(conv.id, target) },
                                                    label = { Text(target.labelId) }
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
        } else {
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
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.Percent, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Komisi Default Global (0–30%)", style = MaterialTheme.typography.titleSmall)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = globalPctText,
                                    onValueChange = { globalPctText = it.filter(Char::isDigit).take(2) },
                                    label = { Text("Persentase Global (%)") },
                                    isError = globalPctError,
                                    supportingText = if (globalPctError) {
                                        { Text("Masukkan nilai 0–30%") }
                                    } else null,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = {
                                        parsedGlobalPct?.takeIf { it in 0L..30L }?.let(onSaveGlobalCommission)
                                    },
                                    enabled = !isBusy && !globalPctError
                                ) {
                                    BusyButtonContent(
                                        isBusy = isBusy,
                                        idleText = "Simpan",
                                        busyText = "..."
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = "KOMISI PER DESAINER (PRIORITAS 2)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                if (designers.isEmpty()) {
                    item {
                        Text(
                            text = "Belum ada desainer terdaftar untuk penyesuaian tarif khusus.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                items(designers, key = { "des_comm_${it.id}" }) { designer ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(designer.brandName, style = MaterialTheme.typography.titleSmall)
                                val rateText = designer.defaultCommissionPercent?.let { "$it% (Khusus Desainer)" }
                                    ?: "${platformSettings.defaultCommissionPercent}% (Ikuti Global)"
                                Text(
                                    text = "Tarif: $rateText",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            OutlinedButton(onClick = { editingDesigner = designer }) {
                                Text("Atur %")
                            }
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "KOMISI OVERRIDE PER PRODUK (PRIORITAS 1)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                if (products.isEmpty()) {
                    item {
                        Text(
                            text = "Belum ada produk di katalog untuk override komisi.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                items(products, key = { "prod_comm_${it.id}" }) { product ->
                    val des = designersById[product.designerId]
                    val eff = resolveCommissionPercent(product, des, platformSettings)
                    val rule = resolveCommissionRuleLabel(product, des)
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(product.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${product.brandName} • Aktif: $eff% ($rule)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            OutlinedButton(onClick = { editingProduct = product }) {
                                Text("Override %")
                            }
                        }
                    }
                }
            }
        }
    }

    val targetDesigner = editingDesigner
    if (targetDesigner != null) {
        CommissionOverrideDialog(
            title = "Komisi Desainer — ${targetDesigner.brandName}",
            initialValue = targetDesigner.defaultCommissionPercent,
            fallbackLabel = "Default Global (${platformSettings.defaultCommissionPercent}%)",
            isBusy = isBusy,
            onDismiss = { editingDesigner = null },
            onSave = { value ->
                onUpdateDesignerCommission(targetDesigner.id, value)
                editingDesigner = null
            }
        )
    }

    val targetProduct = editingProduct
    if (targetProduct != null) {
        val des = designersById[targetProduct.designerId]
        val fallbackPct = des?.defaultCommissionPercent ?: platformSettings.defaultCommissionPercent
        CommissionOverrideDialog(
            title = "Override Komisi — ${targetProduct.title}",
            initialValue = targetProduct.commissionPercentOverride,
            fallbackLabel = if (des?.defaultCommissionPercent != null) "Tarif Desainer ($fallbackPct%)" else "Default Global ($fallbackPct%)",
            isBusy = isBusy,
            onDismiss = { editingProduct = null },
            onSave = { value ->
                onUpdateProductCommission(targetProduct.id, value)
                editingProduct = null
            }
        )
    }
}

@Composable
private fun CommissionOverrideDialog(
    title: String,
    initialValue: Long?,
    fallbackLabel: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (Long?) -> Unit
) {
    var rateText by remember(title) { mutableStateOf(initialValue?.toString().orEmpty()) }
    val parsedRate = rateText.toLongOrNull()
    val rateError = rateText.isNotEmpty() && (parsedRate == null || parsedRate !in 0L..30L)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Masukkan persentase khusus (0–30%). Kosongkan atau tekan Reset untuk mengikuti $fallbackLabel.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = rateText,
                    onValueChange = { rateText = it.filter(Char::isDigit).take(2) },
                    label = { Text("Persentase Komisi (0–30%)") },
                    isError = rateError,
                    supportingText = if (rateError) {
                        { Text("Nilai komisi harus antara 0% sampai 30%.") }
                    } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsed = if (rateText.isBlank()) null else parsedRate?.coerceIn(0L, 30L)
                    onSave(parsed)
                },
                enabled = !isBusy && !rateError
            ) {
                BusyButtonContent(
                    isBusy = isBusy,
                    idleText = "Simpan",
                    busyText = "Menyimpan..."
                )
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    onClick = { onSave(null) },
                    enabled = !isBusy
                ) {
                    Text("Reset")
                }
                TextButton(onClick = onDismiss) {
                    Text("Batal")
                }
            }
        }
    )
}
