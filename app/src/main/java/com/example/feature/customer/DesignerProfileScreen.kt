package com.example.feature.customer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.firebase.UiState
import com.example.ui.components.AtelierImage
import com.example.ui.components.BadgeTone
import com.example.ui.components.EditorialEmptyState
import com.example.ui.components.EditorialErrorBox
import com.example.ui.components.EditorialLoadingBox
import com.example.ui.components.EditorialSectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.Obsidian

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DesignerProfileScreen(
    designerId: String,
    initialAffiliateCode: String? = null,
    viewModel: CustomerViewModel,
    onBack: () -> Unit,
    onOpenProduct: (productId: String, affiliateCode: String?) -> Unit
) {
    androidx.compose.runtime.LaunchedEffect(designerId, initialAffiliateCode) {
        if (!initialAffiliateCode.isNullOrBlank()) {
            viewModel.applyAffiliateCode(initialAffiliateCode, designerId = designerId)
        }
    }

    val designersState by viewModel.designersState.collectAsStateWithLifecycle()
    val productsState by viewModel.productsState.collectAsStateWithLifecycle()
    val productRatingsMap by viewModel.productRatingsMap.collectAsStateWithLifecycle()
    val activeAffCode by viewModel.activeAffiliateCode.collectAsStateWithLifecycle()

    val designer = (designersState as? UiState.Success)?.data?.firstOrNull { it.id == designerId }
    val designerProducts = (productsState as? UiState.Success)?.data?.filter {
        it.designerId == designerId
    }.orEmpty()

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("designer_profile_back")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Kembali"
                        )
                    }
                },
                title = {
                    Text(
                        text = designer?.brandName ?: "Profil Desainer",
                        style = MaterialTheme.typography.headlineSmall
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        when (val state = designersState) {
            is UiState.Loading -> EditorialLoadingBox(
                "Memuat profil desainer...",
                modifier = Modifier.padding(innerPadding)
            )
            is UiState.Error -> EditorialErrorBox(
                message = state.message,
                onRetry = viewModel::retry,
                modifier = Modifier.padding(innerPadding)
            )
            is UiState.Success -> {
                if (designer == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        EditorialEmptyState(
                            title = "Profil Desainer Belum Tersedia",
                            subtitle = "Rumah mode ini belum disetujui kurasi atau sedang tidak aktif.",
                            actionLabel = "Kembali",
                            onAction = onBack
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        contentPadding = PaddingValues(bottom = 32.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(230.dp)
                            ) {
                                AtelierImage(
                                    imageSource = designer.bannerUrl,
                                    contentDescription = designer.brandName,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(
                                                    Obsidian.copy(alpha = 0.2f),
                                                    Obsidian.copy(alpha = 0.85f)
                                                )
                                            )
                                        )
                                )
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(20.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        modifier = Modifier.size(68.dp),
                                        shape = CircleShape,
                                        border = BorderStroke(2.dp, MaterialTheme.colorScheme.secondary)
                                    ) {
                                        AtelierImage(
                                            imageSource = designer.avatarUrl,
                                            contentDescription = designer.designerName,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = designer.brandName,
                                                style = MaterialTheme.typography.headlineMedium,
                                                color = Color.White
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Icon(
                                                imageVector = Icons.Outlined.Verified,
                                                contentDescription = "Terkurasi",
                                                tint = MaterialTheme.colorScheme.secondary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Text(
                                            text = "Oleh ${designer.designerName}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = Color.White.copy(alpha = 0.85f)
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            Column(
                                modifier = Modifier.padding(horizontal = 20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StatusPill(label = designer.specialty, tone = BadgeTone.POSITIVE)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Outlined.LocationOn,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = designer.originCity,
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                }

                                if (designer.tagline.isNotBlank()) {
                                    Text(
                                        text = "\"${designer.tagline}\"",
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }

                                Text(
                                    text = designer.bio,
                                    style = MaterialTheme.typography.bodyLarge
                                )

                                if (!designer.curatedNote.isNullOrBlank()) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        shape = MaterialTheme.shapes.medium,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                    ) {
                                        Text(
                                            text = "Catatan Kurator: ${designer.curatedNote}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.padding(12.dp)
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            EditorialSectionHeader(
                                eyebrow = "KOLEKSI RUMAH MODE",
                                title = "Karya oleh ${designer.brandName}",
                                modifier = Modifier.padding(horizontal = 20.dp)
                            )
                        }

                        if (designerProducts.isEmpty()) {
                            item {
                                EditorialEmptyState(
                                    title = "Belum Ada Karya Aktif",
                                    subtitle = "Desainer ini belum mempublikasikan produk aktif.",
                                    modifier = Modifier.padding(horizontal = 20.dp)
                                )
                            }
                        } else {
                            items(designerProducts.chunked(2)) { pair ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    pair.forEach { prod ->
                                        ProductCatalogCard(
                                            product = prod,
                                            ratingSummary = productRatingsMap[prod.id],
                                            onClick = { onOpenProduct(prod.id, activeAffCode) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (pair.size == 1) {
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
