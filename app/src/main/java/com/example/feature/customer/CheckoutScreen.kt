package com.example.feature.customer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Loyalty
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.data.ShippingDetailsInput
import com.example.core.firebase.UiState
import com.example.core.model.UserProfile
import com.example.core.model.groupCartItemsByDesigner
import com.example.core.model.resolveCommissionPercent
import com.example.core.model.resolveCommissionRuleLabel
import com.example.core.util.formatIdr
import com.example.ui.components.BusyButtonContent
import com.example.ui.components.EditorialEmptyState
import com.example.ui.components.EditorialLoadingBox

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CheckoutScreen(
    userProfile: UserProfile,
    viewModel: CustomerViewModel,
    onBack: () -> Unit,
    onOrderCreated: () -> Unit
) {
    val cartState by viewModel.cartItemsState.collectAsStateWithLifecycle()
    val productsState by viewModel.productsState.collectAsStateWithLifecycle()
    val designersState by viewModel.designersState.collectAsStateWithLifecycle()
    val platformSettings by viewModel.platformSettings.collectAsStateWithLifecycle()
    val sessionAffiliateCode by viewModel.activeAffiliateCode.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val cartItems = (cartState as? UiState.Success)?.data.orEmpty()
    val productsById = (productsState as? UiState.Success)?.data?.associateBy { it.id }.orEmpty()
    val designersById = (designersState as? UiState.Success)?.data?.associateBy { it.id }.orEmpty()

    val groupedCart = groupCartItemsByDesigner(cartItems)
    val subtotalIdr = cartItems.sumOf { it.unitPriceIdr * it.quantity }
    val shippingFeeIdr = groupedCart.size.coerceAtLeast(1) * 45000L
    val serviceFeeIdr = if (subtotalIdr > 0L) ((subtotalIdr * 15L) / 1000L).coerceIn(25000L, 250000L) else 0L
    val totalIdr = subtotalIdr + shippingFeeIdr + serviceFeeIdr

    val activeAffCode = cartItems.firstNotNullOfOrNull { it.affiliateCode?.takeIf { c -> c.isNotBlank() } }
        ?: sessionAffiliateCode
    val leadItem = cartItems.firstOrNull()
    val leadProduct = leadItem?.let { productsById[it.productId] }
    val leadDesigner = leadItem?.let { designersById[it.designerId] }
    val activeCommissionPercent = resolveCommissionPercent(leadProduct, leadDesigner, platformSettings)
    val commissionRuleLabel = resolveCommissionRuleLabel(leadProduct, leadDesigner)

    var recipientName by remember(userProfile.uid) { mutableStateOf(userProfile.displayName) }
    var shippingPhone by remember(userProfile.uid) { mutableStateOf(userProfile.phone.orEmpty()) }
    var shippingAddress by remember { mutableStateOf("") }
    var shippingCity by remember(userProfile.uid) { mutableStateOf(userProfile.city.orEmpty().ifBlank { "Jakarta" }) }
    var postalCode by remember { mutableStateOf("") }
    var attemptedSubmit by remember { mutableStateOf(false) }

    val recipientError = if ((attemptedSubmit || recipientName.isNotEmpty()) && recipientName.trim().length < 2) {
        "Nama penerima minimal 2 karakter."
    } else null
    val phoneError = if ((attemptedSubmit || shippingPhone.isNotEmpty()) && shippingPhone.trim().length < 5) {
        "Nomor telepon minimal 5 digit."
    } else null
    val addressError = if ((attemptedSubmit || shippingAddress.isNotEmpty()) && shippingAddress.trim().length < 5) {
        "Alamat lengkap minimal 5 karakter."
    } else null
    val cityError = if ((attemptedSubmit || shippingCity.isNotEmpty()) && shippingCity.trim().length < 2) {
        "Kota tujuan minimal 2 karakter."
    } else null
    val postalError = if ((attemptedSubmit || postalCode.isNotEmpty()) && postalCode.trim().length < 3) {
        "Kode pos minimal 3 digit."
    } else null

    val isFormValid = recipientName.trim().length >= 2 &&
        shippingPhone.trim().length >= 5 &&
        shippingAddress.trim().length >= 5 &&
        shippingCity.trim().length >= 2 &&
        postalCode.trim().length >= 3 &&
        cartItems.isNotEmpty()

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("checkout_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Kembali"
                        )
                    }
                },
                title = {
                    Text(
                        text = "Checkout Kurasi",
                        style = MaterialTheme.typography.headlineSmall
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            if (cartItems.isNotEmpty()) {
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
                                text = "TOTAL PEMBAYARAN",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = formatIdr(totalIdr),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Button(
                            onClick = {
                                attemptedSubmit = true
                                if (isFormValid) {
                                    viewModel.checkout(
                                        shipping = ShippingDetailsInput(
                                            customerName = userProfile.displayName,
                                            recipientName = recipientName,
                                            shippingPhone = shippingPhone,
                                            shippingAddress = shippingAddress,
                                            shippingCity = shippingCity,
                                            postalCode = postalCode
                                        ),
                                        cartItems = cartItems,
                                        onSuccess = { onOrderCreated() }
                                    )
                                }
                            },
                            enabled = !isBusy && cartItems.isNotEmpty(),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("place_order_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            BusyButtonContent(
                                isBusy = isBusy,
                                idleText = "Buat Pesanan",
                                busyText = "Memproses..."
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        when (cartState) {
            is UiState.Loading -> EditorialLoadingBox(
                "Menyiapkan ringkasan checkout...",
                modifier = Modifier.padding(innerPadding)
            )
            is UiState.Error -> EditorialEmptyState(
                title = "Gagal Memuat Keranjang",
                subtitle = (cartState as UiState.Error).message,
                actionLabel = "Kembali",
                onAction = onBack,
                modifier = Modifier.padding(innerPadding).padding(20.dp)
            )
            is UiState.Success -> {
                if (cartItems.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .padding(20.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        EditorialEmptyState(
                            title = "Tidak Ada Item untuk Checkout",
                            subtitle = "Tambahkan karya fashion ke keranjang sebelum melanjutkan ke checkout.",
                            actionLabel = "Kembali",
                            onAction = onBack
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Column(
                            modifier = Modifier
                                .widthIn(max = 680.dp)
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            // 1. Shipping Address Form
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Outlined.LocationOn,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Alamat Pengiriman",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                    }
                                    OutlinedTextField(
                                        value = recipientName,
                                        onValueChange = { recipientName = it },
                                        label = { Text("Nama Penerima") },
                                        isError = recipientError != null,
                                        supportingText = recipientError?.let { msg -> { Text(msg) } },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("checkout_recipient_input")
                                    )
                                    OutlinedTextField(
                                        value = shippingPhone,
                                        onValueChange = { shippingPhone = it },
                                        label = { Text("Nomor Telepon / WhatsApp") },
                                        isError = phoneError != null,
                                        supportingText = phoneError?.let { msg -> { Text(msg) } },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("checkout_phone_input")
                                    )
                                    OutlinedTextField(
                                        value = shippingAddress,
                                        onValueChange = { shippingAddress = it },
                                        label = { Text("Alamat Lengkap (Jalan, Nomor, Gedung/Apartemen)") },
                                        isError = addressError != null,
                                        supportingText = addressError?.let { msg -> { Text(msg) } },
                                        minLines = 2,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("checkout_address_input")
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        OutlinedTextField(
                                            value = shippingCity,
                                            onValueChange = { shippingCity = it },
                                            label = { Text("Kota") },
                                            isError = cityError != null,
                                            supportingText = cityError?.let { msg -> { Text(msg) } },
                                            singleLine = true,
                                            modifier = Modifier
                                                .weight(1.3f)
                                                .testTag("checkout_city_input")
                                        )
                                        OutlinedTextField(
                                            value = postalCode,
                                            onValueChange = { postalCode = it.filter(Char::isDigit).take(10) },
                                            label = { Text("Kode Pos") },
                                            isError = postalError != null,
                                            supportingText = postalError?.let { msg -> { Text(msg) } },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            singleLine = true,
                                            modifier = Modifier
                                                .weight(0.9f)
                                                .testTag("checkout_postal_input")
                                        )
                                    }
                                    if (!isFormValid) {
                                        Text(
                                            text = "Lengkapi seluruh kolom alamat (min. 5 karakter jalan & nomor telepon aktif) untuk membuat pesanan.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (attemptedSubmit) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }
                            }

                            // 2. Affiliate Attribution Banner (if active)
                            if (!activeAffCode.isNullOrBlank()) {
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Loyalty,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column {
                                            Text(
                                                text = "Atribusi Affiliator Aktif: $activeAffCode",
                                                style = MaterialTheme.typography.titleSmall
                                            )
                                            Text(
                                                text = "Komisi aktif $activeCommissionPercent% ($commissionRuleLabel) akan tercatat otomatis saat pesanan dibuat.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }

                            // 3. Per-Designer Item Summary
                            groupedCart.forEach { group ->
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
                                            Icon(
                                                imageVector = Icons.Outlined.Storefront,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.secondary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = group.brandName,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        group.items.forEach { item ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = "${item.quantity}x ${item.title} (${item.selectedSize}, ${item.selectedColor})",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = formatIdr(item.unitPriceIdr * item.quantity),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.Medium
                                                )
                                            }
                                        }
                                        HorizontalDivider()
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "Subtotal ${group.brandName}",
                                                style = MaterialTheme.typography.labelLarge
                                            )
                                            Text(
                                                text = formatIdr(group.subtotalIdr),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }

                            // 4. Cost Breakdown
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Outlined.ReceiptLong,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Ringkasan Biaya",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                    }
                                    CostRow("Subtotal Produk", formatIdr(subtotalIdr))
                                    CostRow(
                                        "Pengiriman Kurasi (${groupedCart.size} Atelier)",
                                        formatIdr(shippingFeeIdr)
                                    )
                                    CostRow("Proteksi & Layanan Atelier", formatIdr(serviceFeeIdr))
                                    HorizontalDivider()
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Total Tagihan",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = formatIdr(totalIdr),
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CostRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium
        )
    }
}
