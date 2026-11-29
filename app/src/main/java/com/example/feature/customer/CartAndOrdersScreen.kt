package com.example.feature.customer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Loyalty
import androidx.compose.material.icons.outlined.RateReview
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.firebase.UiState
import com.example.core.model.CartItem
import com.example.core.model.DesignerCartGroup
import com.example.core.model.Order
import com.example.core.model.OrderItem
import com.example.core.model.OrderStatus
import com.example.core.model.ProductReview
import com.example.core.model.groupCartItemsByDesigner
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
fun CartAndOrdersScreen(
    initialTab: Int = 0,
    customerDisplayName: String = "Pembeli Terverifikasi",
    viewModel: CustomerViewModel,
    onBack: () -> Unit,
    onProceedToCheckout: () -> Unit
) {
    val cartState by viewModel.cartItemsState.collectAsStateWithLifecycle()
    val ordersState by viewModel.ordersState.collectAsStateWithLifecycle()
    val myReviewsMap by viewModel.myReviewsMap.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableIntStateOf(initialTab) }
    var reviewTarget by remember { mutableStateOf<Pair<Order, OrderItem>?>(null) }
    LaunchedEffect(initialTab) {
        if (initialTab in 0..1) selectedTab = initialTab
    }

    val cartItems = (cartState as? UiState.Success)?.data.orEmpty()
    val groupedCart = groupCartItemsByDesigner(cartItems)
    val subtotal = cartItems.sumOf { it.unitPriceIdr * it.quantity }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Kembali"
                        )
                    }
                },
                title = {
                    Text(
                        text = "Tas Belanja & Pesanan",
                        style = MaterialTheme.typography.headlineSmall
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            if (selectedTab == 0 && cartItems.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    shadowElevation = 8.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "SUBTOTAL (${groupedCart.size} ATELIER)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = formatIdr(subtotal),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Button(
                            onClick = onProceedToCheckout,
                            enabled = !isBusy,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("checkout_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Text("Checkout (${cartItems.sumOf { it.quantity }})")
                        }
                    }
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
                    text = { Text("Keranjang (${cartItems.size})") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Pesanan Saya") }
                )
            }

            if (selectedTab == 0) {
                when (val state = cartState) {
                    is UiState.Loading -> EditorialLoadingBox("Memuat keranjang...")
                    is UiState.Error -> EditorialErrorBox(
                        message = state.message,
                        onRetry = viewModel::retry
                    )
                    is UiState.Success -> {
                        if (state.data.isEmpty()) {
                            Column(modifier = Modifier.padding(20.dp)) {
                                EditorialEmptyState(
                                    icon = Icons.Outlined.ShoppingBag,
                                    title = "Tas Belanja Masih Kosong",
                                    subtitle = "Jelajahi karya eksklusif para desainer dan tambahkan pilihan terbaik ke keranjang Anda.",
                                    actionLabel = "Jelajahi Katalog",
                                    onAction = onBack
                                )
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                items(groupedCart, key = { "${it.designerId}_${it.brandName}" }) { group ->
                                    DesignerCartGroupCard(
                                        group = group,
                                        onDecrease = { item ->
                                            viewModel.updateCartQuantity(item.id, item.quantity - 1L)
                                        },
                                        onIncrease = { item ->
                                            viewModel.updateCartQuantity(item.id, item.quantity + 1L)
                                        },
                                        onRemove = { item ->
                                            viewModel.removeCartItem(item.id)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                when (val state = ordersState) {
                    is UiState.Loading -> EditorialLoadingBox("Memuat pesanan...")
                    is UiState.Error -> EditorialErrorBox(
                        message = state.message,
                        onRetry = viewModel::retry
                    )
                    is UiState.Success -> {
                        if (state.data.isEmpty()) {
                            Column(modifier = Modifier.padding(20.dp)) {
                                EditorialEmptyState(
                                    icon = Icons.Outlined.ReceiptLong,
                                    title = "Belum Ada Pesanan",
                                    subtitle = "Pesanan yang Anda buat akan tercatat secara real-time di sini."
                                )
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(state.data, key = { it.id }) { order ->
                                    CustomerOrderCard(
                                        order = order,
                                        isBusy = isBusy,
                                        myReviewsMap = myReviewsMap,
                                        onMarkPaid = { viewModel.updateOrderStatus(order.id, OrderStatus.PAID) },
                                        onConfirmReceived = {
                                            viewModel.updateOrderStatus(order.id, OrderStatus.COMPLETED)
                                        },
                                        onCancel = { viewModel.updateOrderStatus(order.id, OrderStatus.CANCELLED) },
                                        onWriteReview = { item -> reviewTarget = order to item }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val pendingReview = reviewTarget
    if (pendingReview != null) {
        val (targetOrder, targetItem) = pendingReview
        ProductReviewDialog(
            item = targetItem,
            isBusy = isBusy,
            onDismiss = { if (!isBusy) reviewTarget = null },
            onSubmit = { rating, comment ->
                viewModel.submitProductReview(
                    order = targetOrder,
                    item = targetItem,
                    customerName = customerDisplayName,
                    rating = rating,
                    comment = comment,
                    onSuccess = { reviewTarget = null }
                )
            }
        )
    }
}

@Composable
private fun DesignerCartGroupCard(
    group: DesignerCartGroup,
    onDecrease: (CartItem) -> Unit,
    onIncrease: (CartItem) -> Unit,
    onRemove: (CartItem) -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Storefront,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = group.brandName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "${group.items.sumOf { it.quantity }} item",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            HorizontalDivider()
            group.items.forEachIndexed { idx, item ->
                CartItemRow(
                    item = item,
                    onDecrease = { onDecrease(item) },
                    onIncrease = { onIncrease(item) },
                    onRemove = { onRemove(item) }
                )
                if (idx < group.items.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
            HorizontalDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Subtotal ${group.brandName}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = formatIdr(group.subtotalIdr),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun CartItemRow(
    item: CartItem,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    onRemove: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AtelierImage(
            imageSource = item.imageUrl,
            contentDescription = item.title,
            modifier = Modifier
                .size(80.dp)
                .clip(MaterialTheme.shapes.small)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                text = "Ukuran ${item.selectedSize} • ${item.selectedColor}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!item.affiliateCode.isNullOrBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Loyalty,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Kode Affiliator: ${item.affiliateCode}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
            Text(
                text = formatIdr(item.unitPriceIdr * item.quantity),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onDecrease, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Outlined.Remove, contentDescription = "Kurangi")
                }
                Text(
                    text = item.quantity.toString(),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
                IconButton(onClick = onIncrease, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Outlined.Add, contentDescription = "Tambah")
                }
                Spacer(modifier = Modifier.weight(1f))
                IconButton(onClick = onRemove, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Hapus item",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun CustomerOrderCard(
    order: Order,
    isBusy: Boolean,
    myReviewsMap: Map<String, ProductReview>,
    onMarkPaid: () -> Unit,
    onConfirmReceived: () -> Unit,
    onCancel: () -> Unit,
    onWriteReview: (OrderItem) -> Unit
) {
    val status = order.resolvedStatus()
    val tone = when (status) {
        OrderStatus.COMPLETED, OrderStatus.PAID, OrderStatus.CONFIRMED, OrderStatus.SHIPPED -> BadgeTone.POSITIVE
        OrderStatus.PENDING_PAYMENT, OrderStatus.PACKED, OrderStatus.PROCESSING -> BadgeTone.WARNING
        OrderStatus.CANCELLED -> BadgeTone.NEGATIVE
    }
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Order #${order.id.take(10).uppercase()}",
                    style = MaterialTheme.typography.titleMedium
                )
                StatusPill(label = status.labelId, tone = tone)
            }
            order.items.forEach { line ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${line.quantity}x ${line.title} (${line.size}, ${line.color})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = formatIdr(line.unitPriceIdr * line.quantity),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    if (status == OrderStatus.COMPLETED && line.productId.isNotBlank()) {
                        val existingReview = myReviewsMap["${order.id}_${line.productId}"]
                        if (existingReview != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Star,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "${existingReview.rating}/5 • Ulasan Anda sudah terkirim",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        } else {
                            OutlinedButton(
                                onClick = { onWriteReview(line) },
                                enabled = !isBusy,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("write_review_${order.id}_${line.productId}")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.RateReview,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Beri Rating & Ulasan")
                            }
                        }
                    }
                }
            }
            HorizontalDivider()
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = Icons.Outlined.LocalShipping,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "${order.recipientName.ifBlank { order.customerName }} (${order.shippingPhone.ifBlank { "-" }})",
                        style = MaterialTheme.typography.labelLarge
                    )
                    val fullAddress = listOf(order.shippingAddress, order.shippingCity, order.postalCode)
                        .filter { it.isNotBlank() }
                        .joinToString(", ")
                    Text(
                        text = fullAddress,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (order.shippingFeeIdr > 0L || order.serviceFeeIdr > 0L) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Subtotal ${formatIdr(order.subtotalIdr)} • Ongkir ${formatIdr(order.shippingFeeIdr)} • Layanan ${formatIdr(order.serviceFeeIdr)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Total Pembayaran", style = MaterialTheme.typography.bodyMedium)
                Text(
                    text = formatIdr(order.totalIdr),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            if (!order.affiliateCode.isNullOrBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Loyalty,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    val pct = order.affiliateCommissionPercent
                    Text(
                        text = if (pct != null) {
                            "Atribusi Affiliator: ${order.affiliateCode} (Komisi $pct%)"
                        } else {
                            "Atribusi Affiliator: ${order.affiliateCode}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
            if (status == OrderStatus.PENDING_PAYMENT) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onCancel,
                        enabled = !isBusy,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Batalkan")
                    }
                    Button(
                        onClick = onMarkPaid,
                        enabled = !isBusy,
                        modifier = Modifier.weight(1f)
                    ) {
                        BusyButtonContent(
                            isBusy = isBusy,
                            idleText = "Konfirmasi Bayar",
                            busyText = "Memproses..."
                        )
                    }
                }
            } else if (status == OrderStatus.SHIPPED) {
                Button(
                    onClick = onConfirmReceived,
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    BusyButtonContent(
                        isBusy = isBusy,
                        idleText = "Pesanan Diterima (Selesai)",
                        busyText = "Menyelesaikan..."
                    )
                }
            }
        }
    }
}

@Composable
private fun ProductReviewDialog(
    item: OrderItem,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (rating: Int, comment: String) -> Unit
) {
    var selectedRating by remember(item.productId) { mutableIntStateOf(5) }
    var comment by remember(item.productId) { mutableStateOf("") }
    var attemptedSubmit by remember { mutableStateOf(false) }

    val trimmed = comment.trim()
    val commentError = when {
        trimmed.isEmpty() && attemptedSubmit -> "Tuliskan ulasan Anda terlebih dahulu."
        trimmed.isNotEmpty() && trimmed.length < 5 -> "Ulasan minimal 5 karakter (${trimmed.length}/5)."
        trimmed.length > 600 -> "Maksimal 600 karakter."
        else -> null
    }
    val canSubmit = selectedRating in 1..5 && trimmed.length in 5..600 && !isBusy

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ulas Karya Fashion") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "${item.brandName} — ${item.title}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Pilih Rating Bintang ($selectedRating / 5)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    (1..5).forEach { star ->
                        IconButton(
                            onClick = { selectedRating = star },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("review_star_$star")
                        ) {
                            Icon(
                                imageVector = if (star <= selectedRating) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                contentDescription = "$star bintang",
                                tint = if (star <= selectedRating) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = comment,
                    onValueChange = { if (it.length <= 600) comment = it },
                    label = { Text("Ceritakan kualitas bahan, jahitan, & ukuran") },
                    isError = commentError != null,
                    supportingText = {
                        Text(commentError ?: "${trimmed.length}/600 karakter (min. 5 karakter)")
                    },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("review_comment_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    attemptedSubmit = true
                    if (canSubmit) {
                        onSubmit(selectedRating, trimmed)
                    }
                },
                enabled = !isBusy,
                modifier = Modifier.testTag("submit_review_button")
            ) {
                BusyButtonContent(
                    isBusy = isBusy,
                    idleText = "Kirim Ulasan",
                    busyText = "Mengirim..."
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) {
                Text("Batal")
            }
        }
    )
}
