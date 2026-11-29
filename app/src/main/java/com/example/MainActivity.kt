package com.example

import android.app.Application
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.core.data.AdminRepository
import com.example.core.data.AffiliateRepository
import com.example.core.data.AuthRepository
import com.example.core.data.CartAndOrderRepository
import com.example.core.data.CatalogRepository
import com.example.core.data.SellerRepository
import com.example.core.data.authStateFlow
import com.example.core.firebase.StorageService
import com.example.core.firebase.UiState
import com.example.core.model.AccountStatus
import com.example.core.model.UserProfile
import com.example.core.model.UserRole
import com.example.feature.admin.AdminViewModel
import com.example.feature.admin.SuperAdminDashboardScreen
import com.example.feature.affiliator.AffiliatorDashboardScreen
import com.example.feature.affiliator.AffiliatorViewModel
import com.example.feature.auth.AuthScreen
import com.example.feature.auth.RoleOnboardingScreen
import com.example.feature.auth.SessionViewModel
import com.example.feature.customer.CartAndOrdersScreen
import com.example.feature.customer.CheckoutScreen
import com.example.feature.customer.CustomerHomeScreen
import com.example.feature.customer.CustomerViewModel
import com.example.feature.customer.DesignerProfileScreen
import com.example.feature.customer.ProductDetailScreen
import com.example.feature.seller.SellerDashboardScreen
import com.example.feature.seller.SellerViewModel
import com.example.ui.components.AccountInfoDialog
import com.example.ui.components.EditorialEmptyState
import com.example.ui.components.EditorialErrorBox
import com.example.ui.components.EditorialLoadingBox
import com.example.ui.theme.AtelierKurasiTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

sealed interface AppDeepLinkTarget {
    data class Product(val productId: String, val affiliateCode: String?) : AppDeepLinkTarget
    data class Designer(val designerId: String, val affiliateCode: String?) : AppDeepLinkTarget
}

class MainActivity : ComponentActivity() {
    private var pendingDeepLink by mutableStateOf<AppDeepLinkTarget?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingDeepLink = parseAppDeepLink(intent?.data)
        setContent {
            AtelierKurasiTheme {
                AtelierApp(
                    deepLinkTarget = pendingDeepLink,
                    onConsumeDeepLink = { pendingDeepLink = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingDeepLink = parseAppDeepLink(intent.data)
    }

    private fun parseAppDeepLink(uri: Uri?): AppDeepLinkTarget? {
        if (uri == null) return null
        val aff = uri.getQueryParameter("aff")
            ?: uri.getQueryParameter("ref")
            ?: uri.getQueryParameter("affiliate_code")

        val productId = when {
            uri.scheme == "atelierkurasi" && uri.host == "product" ->
                uri.pathSegments.firstOrNull()
            uri.host == "atelierkurasi.id" && uri.pathSegments.firstOrNull() == "product" ->
                uri.pathSegments.getOrNull(1)
            else -> null
        }?.takeIf { it.isNotBlank() }
        if (productId != null) {
            return AppDeepLinkTarget.Product(productId = productId, affiliateCode = aff)
        }

        val designerId = when {
            uri.scheme == "atelierkurasi" && uri.host == "designer" ->
                uri.pathSegments.firstOrNull()
            uri.host == "atelierkurasi.id" && uri.pathSegments.firstOrNull() == "designer" ->
                uri.pathSegments.getOrNull(1)
            else -> null
        }?.takeIf { it.isNotBlank() }
        if (designerId != null) {
            return AppDeepLinkTarget.Designer(designerId = designerId, affiliateCode = aff)
        }

        return null
    }
}

private object Routes {
    const val CUSTOMER_HOME = "customer_home"
    const val PRODUCT_DETAIL = "product_detail/{productId}?aff={aff}"
    const val DESIGNER_PROFILE = "designer_profile/{designerId}?aff={aff}"
    const val CART_ORDERS = "cart_orders?tab={tab}"
    const val CHECKOUT = "checkout"
    const val AFFILIATOR_DASHBOARD = "affiliator_dashboard"

    fun productDetail(productId: String, aff: String?): String {
        val encodedAff = Uri.encode(aff.orEmpty())
        return "product_detail/${Uri.encode(productId)}?aff=$encodedAff"
    }

    fun designerProfile(designerId: String, aff: String? = null): String {
        val encodedAff = Uri.encode(aff.orEmpty())
        return "designer_profile/${Uri.encode(designerId)}?aff=$encodedAff"
    }

    fun cartOrders(tab: Int = 0): String = "cart_orders?tab=$tab"
}

@Composable
fun AtelierApp(
    deepLinkTarget: AppDeepLinkTarget?,
    onConsumeDeepLink: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val currentUser by Firebase.auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    LaunchedEffect(Unit) {
        if (Firebase.auth.currentUser == null) {
            AuthRepository.attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {},
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        val uid = user.uid
        key(uid) {
            val sessionViewModel: SessionViewModel = viewModel(
                key = "session_$uid",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) as Application
                        val dbId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(dbId)
                        SessionViewModel(AuthRepository(db), uid)
                    }
                }
            )
            val profileState by sessionViewModel.userProfileState.collectAsStateWithLifecycle()
            val isSubmitting by sessionViewModel.isSubmitting.collectAsStateWithLifecycle()
            val actionError by sessionViewModel.actionError.collectAsStateWithLifecycle()

            val handleSignOut: () -> Unit = {
                AuthRepository.signOut(credentialManager, scope)
            }

            when (val pState = profileState) {
                is UiState.Loading -> EditorialLoadingBox("Memverifikasi sesi Atelier...")
                is UiState.Error -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.safeDrawing),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            EditorialErrorBox(message = pState.message)
                        }
                        Button(
                            onClick = handleSignOut,
                            modifier = Modifier.padding(20.dp)
                        ) {
                            Text("Keluar Akun")
                        }
                    }
                }
                is UiState.Success -> {
                    val profile = pState.data
                    if (profile == null) {
                        RoleOnboardingScreen(
                            defaultDisplayName = user.displayName.orEmpty(),
                            email = user.email.orEmpty(),
                            isEmailVerified = user.isEmailVerified,
                            isSubmitting = isSubmitting,
                            errorMessage = actionError,
                            onRegister = { name, role, city, phone ->
                                sessionViewModel.registerProfile(name, role, city, phone)
                            },
                            onSignOut = handleSignOut
                        )
                    } else if (profile.resolvedStatus() == AccountStatus.SUSPENDED) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .windowInsetsPadding(WindowInsets.safeDrawing)
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                EditorialEmptyState(
                                    title = "Akun Ditangguhkan",
                                    subtitle = "Akses akun ${profile.email} sedang ditangguhkan oleh Super Admin.",
                                    actionLabel = "Keluar Akun",
                                    onAction = handleSignOut
                                )
                            }
                        }
                    } else {
                        AuthenticatedRoleRouter(
                            uid = uid,
                            profile = profile,
                            deepLinkTarget = deepLinkTarget,
                            onConsumeDeepLink = onConsumeDeepLink,
                            onSignOut = handleSignOut
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedRoleRouter(
    uid: String,
    profile: UserProfile,
    deepLinkTarget: AppDeepLinkTarget?,
    onConsumeDeepLink: () -> Unit,
    onSignOut: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showAccountDialog by remember { mutableStateOf(false) }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { outerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(outerPadding)
        ) {
            when (profile.resolvedRole()) {
                UserRole.CUSTOMER -> {
                    CustomerRoleShell(
                        uid = uid,
                        profile = profile,
                        deepLinkTarget = deepLinkTarget,
                        onConsumeDeepLink = onConsumeDeepLink,
                        onOpenAccount = { showAccountDialog = true },
                        onShowMessage = { msg ->
                            scope.launchMessage(snackbarHostState, msg)
                        }
                    )
                }
                UserRole.SELLER -> {
                    val sellerVm: SellerViewModel = viewModel(
                        key = "seller_$uid",
                        factory = viewModelFactory {
                            initializer {
                                val app = checkNotNull(this[APPLICATION_KEY]) as Application
                                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                                SellerViewModel(SellerRepository(db), StorageService(app), uid)
                            }
                        }
                    )
                    val sellerMsg by sellerVm.message.collectAsStateWithLifecycle()
                    LaunchedEffect(sellerMsg) {
                        sellerMsg?.let {
                            snackbarHostState.showSnackbar(it)
                            sellerVm.clearMessage()
                        }
                    }
                    SellerDashboardScreen(
                        defaultDisplayName = profile.displayName,
                        viewModel = sellerVm,
                        onOpenAccount = { showAccountDialog = true }
                    )
                }
                UserRole.AFFILIATOR -> {
                    AffiliatorRoleShell(
                        uid = uid,
                        profile = profile,
                        onOpenAccount = { showAccountDialog = true },
                        onShowMessage = { msg ->
                            scope.launchMessage(snackbarHostState, msg)
                        }
                    )
                }
                UserRole.SUPER_ADMIN -> {
                    val adminVm: AdminViewModel = viewModel(
                        key = "admin_$uid",
                        factory = viewModelFactory {
                            initializer {
                                val app = checkNotNull(this[APPLICATION_KEY]) as Application
                                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                                AdminViewModel(AdminRepository(db), CatalogRepository(db), uid)
                            }
                        }
                    )
                    val adminMsg by adminVm.message.collectAsStateWithLifecycle()
                    LaunchedEffect(adminMsg) {
                        adminMsg?.let {
                            snackbarHostState.showSnackbar(it)
                            adminVm.clearMessage()
                        }
                    }
                    SuperAdminDashboardScreen(
                        viewModel = adminVm,
                        onOpenAccount = { showAccountDialog = true }
                    )
                }
            }
        }
    }

    if (showAccountDialog) {
        AccountInfoDialog(
            profile = profile,
            onDismiss = { showAccountDialog = false },
            onSignOut = {
                showAccountDialog = false
                onSignOut()
            }
        )
    }
}

@Composable
private fun CustomerRoleShell(
    uid: String,
    profile: UserProfile,
    deepLinkTarget: AppDeepLinkTarget?,
    onConsumeDeepLink: () -> Unit,
    onOpenAccount: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val customerVm: CustomerViewModel = viewModel(
        key = "customer_$uid",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) as Application
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                CustomerViewModel(CatalogRepository(db), CartAndOrderRepository(db), uid)
            }
        }
    )
    val vmMessage by customerVm.message.collectAsStateWithLifecycle()
    LaunchedEffect(vmMessage) {
        vmMessage?.let {
            onShowMessage(it)
            customerVm.clearMessage()
        }
    }

    val navController = rememberNavController()
    LaunchedEffect(deepLinkTarget) {
        when (deepLinkTarget) {
            is AppDeepLinkTarget.Product -> {
                navController.navigate(
                    Routes.productDetail(deepLinkTarget.productId, deepLinkTarget.affiliateCode)
                )
                onConsumeDeepLink()
            }
            is AppDeepLinkTarget.Designer -> {
                navController.navigate(
                    Routes.designerProfile(deepLinkTarget.designerId, deepLinkTarget.affiliateCode)
                )
                onConsumeDeepLink()
            }
            null -> Unit
        }
    }

    NavHost(
        navController = navController,
        startDestination = Routes.CUSTOMER_HOME
    ) {
        composable(Routes.CUSTOMER_HOME) {
            CustomerHomeScreen(
                viewModel = customerVm,
                onOpenProduct = { productId, aff ->
                    navController.navigate(Routes.productDetail(productId, aff))
                },
                onOpenDesigner = { designerId ->
                    navController.navigate(Routes.designerProfile(designerId))
                },
                onOpenCart = {
                    navController.navigate(Routes.cartOrders(0))
                },
                onOpenAccount = onOpenAccount
            )
        }
        composable(
            route = Routes.PRODUCT_DETAIL,
            arguments = listOf(
                navArgument("productId") { type = NavType.StringType },
                navArgument("aff") { type = NavType.StringType; defaultValue = "" }
            )
        ) { backStackEntry ->
            val productId = backStackEntry.arguments?.getString("productId").orEmpty()
            val aff = backStackEntry.arguments?.getString("aff")?.takeIf { it.isNotBlank() }
            ProductDetailScreen(
                productId = productId,
                initialAffiliateCode = aff,
                viewModel = customerVm,
                onBack = { navController.popBackStack() },
                onOpenDesigner = { designerId ->
                    navController.navigate(Routes.designerProfile(designerId))
                },
                onOpenCart = {
                    navController.navigate(Routes.cartOrders(0))
                }
            )
        }
        composable(
            route = Routes.DESIGNER_PROFILE,
            arguments = listOf(
                navArgument("designerId") { type = NavType.StringType },
                navArgument("aff") { type = NavType.StringType; defaultValue = "" }
            )
        ) { backStackEntry ->
            val designerId = backStackEntry.arguments?.getString("designerId").orEmpty()
            val aff = backStackEntry.arguments?.getString("aff")?.takeIf { it.isNotBlank() }
            DesignerProfileScreen(
                designerId = designerId,
                initialAffiliateCode = aff,
                viewModel = customerVm,
                onBack = { navController.popBackStack() },
                onOpenProduct = { productId, productAff ->
                    navController.navigate(Routes.productDetail(productId, productAff))
                }
            )
        }
        composable(
            route = Routes.CART_ORDERS,
            arguments = listOf(navArgument("tab") { type = NavType.IntType; defaultValue = 0 })
        ) { backStackEntry ->
            val tab = backStackEntry.arguments?.getInt("tab") ?: 0
            CartAndOrdersScreen(
                initialTab = tab,
                customerDisplayName = profile.displayName,
                viewModel = customerVm,
                onBack = { navController.popBackStack() },
                onProceedToCheckout = { navController.navigate(Routes.CHECKOUT) }
            )
        }
        composable(Routes.CHECKOUT) {
            CheckoutScreen(
                userProfile = profile,
                viewModel = customerVm,
                onBack = { navController.popBackStack() },
                onOrderCreated = {
                    navController.popBackStack()
                    navController.navigate(Routes.cartOrders(1)) {
                        popUpTo(Routes.CART_ORDERS) { inclusive = true }
                    }
                }
            )
        }
    }
}

@Composable
private fun AffiliatorRoleShell(
    uid: String,
    profile: UserProfile,
    onOpenAccount: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val affiliatorVm: AffiliatorViewModel = viewModel(
        key = "affiliator_$uid",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) as Application
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                AffiliatorViewModel(AffiliateRepository(db), CatalogRepository(db), uid)
            }
        }
    )
    val customerPreviewVm: CustomerViewModel = viewModel(
        key = "aff_preview_$uid",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) as Application
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                CustomerViewModel(CatalogRepository(db), CartAndOrderRepository(db), uid)
            }
        }
    )
    val affMsg by affiliatorVm.message.collectAsStateWithLifecycle()
    val custMsg by customerPreviewVm.message.collectAsStateWithLifecycle()
    LaunchedEffect(affMsg) {
        affMsg?.let { onShowMessage(it); affiliatorVm.clearMessage() }
    }
    LaunchedEffect(custMsg) {
        custMsg?.let { onShowMessage(it); customerPreviewVm.clearMessage() }
    }

    val navController = rememberNavController()
    NavHost(
        navController = navController,
        startDestination = Routes.AFFILIATOR_DASHBOARD
    ) {
        composable(Routes.AFFILIATOR_DASHBOARD) {
            AffiliatorDashboardScreen(
                viewModel = affiliatorVm,
                onPreviewProductWithAffiliate = { productId, code ->
                    navController.navigate(Routes.productDetail(productId, code))
                },
                onPreviewDesignerWithAffiliate = { designerId, code ->
                    navController.navigate(Routes.designerProfile(designerId, code))
                },
                onOpenAccount = onOpenAccount,
                onNotify = onShowMessage
            )
        }
        composable(
            route = Routes.PRODUCT_DETAIL,
            arguments = listOf(
                navArgument("productId") { type = NavType.StringType },
                navArgument("aff") { type = NavType.StringType; defaultValue = "" }
            )
        ) { backStackEntry ->
            val productId = backStackEntry.arguments?.getString("productId").orEmpty()
            val aff = backStackEntry.arguments?.getString("aff")?.takeIf { it.isNotBlank() }
            ProductDetailScreen(
                productId = productId,
                initialAffiliateCode = aff,
                viewModel = customerPreviewVm,
                onBack = { navController.popBackStack() },
                onOpenDesigner = { designerId ->
                    navController.navigate(Routes.designerProfile(designerId))
                },
                onOpenCart = { navController.navigate(Routes.cartOrders(0)) }
            )
        }
        composable(
            route = Routes.DESIGNER_PROFILE,
            arguments = listOf(
                navArgument("designerId") { type = NavType.StringType },
                navArgument("aff") { type = NavType.StringType; defaultValue = "" }
            )
        ) { backStackEntry ->
            val designerId = backStackEntry.arguments?.getString("designerId").orEmpty()
            val aff = backStackEntry.arguments?.getString("aff")?.takeIf { it.isNotBlank() }
            DesignerProfileScreen(
                designerId = designerId,
                initialAffiliateCode = aff,
                viewModel = customerPreviewVm,
                onBack = { navController.popBackStack() },
                onOpenProduct = { productId, productAff ->
                    navController.navigate(Routes.productDetail(productId, productAff))
                }
            )
        }
        composable(
            route = Routes.CART_ORDERS,
            arguments = listOf(navArgument("tab") { type = NavType.IntType; defaultValue = 0 })
        ) { backStackEntry ->
            val tab = backStackEntry.arguments?.getInt("tab") ?: 0
            CartAndOrdersScreen(
                initialTab = tab,
                customerDisplayName = profile.displayName,
                viewModel = customerPreviewVm,
                onBack = { navController.popBackStack() },
                onProceedToCheckout = { navController.navigate(Routes.CHECKOUT) }
            )
        }
        composable(Routes.CHECKOUT) {
            CheckoutScreen(
                userProfile = profile,
                viewModel = customerPreviewVm,
                onBack = { navController.popBackStack() },
                onOrderCreated = {
                    navController.popBackStack()
                    navController.navigate(Routes.cartOrders(1)) {
                        popUpTo(Routes.CART_ORDERS) { inclusive = true }
                    }
                }
            )
        }
    }
}

private fun CoroutineScope.launchMessage(
    snackbarHostState: SnackbarHostState,
    message: String
) {
    launch {
        snackbarHostState.showSnackbar(message)
    }
}
