package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOut
import com.example.data.BakeryRepository
import com.example.ui.AuthScreen
import com.example.ui.OrdersScreen
import com.example.ui.ProfileScreen
import com.example.ui.ShopScreen
import com.example.ui.admin.AdminScreen
import com.example.ui.components.InstallAppDialog
import com.example.ui.theme.KundanBakersTheme
import com.example.util.WhatsAppHelper
import com.example.viewmodel.AdminViewModel
import com.example.viewmodel.ShopViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KundanBakersTheme {
                AppContent()
            }
        }
    }
}

private data class NavDestination(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String,
)

@Composable
private fun AppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        key(user.uid) {
            AuthenticatedShell(user = user)
        }
    }
}

@Composable
private fun AuthenticatedShell(user: FirebaseUser) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val shopViewModel: ShopViewModel = viewModel(
        key = "shop_${user.uid}",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                ShopViewModel(BakeryRepository(db), user.uid, user)
            }
        }
    )

    val adminAccess by shopViewModel.adminAccess.collectAsStateWithLifecycle()
    val settings by shopViewModel.storeSettings.collectAsStateWithLifecycle()
    val cart by shopViewModel.cart.collectAsStateWithLifecycle()
    val feedback by shopViewModel.feedbackMessage.collectAsStateWithLifecycle()

    LaunchedEffect(feedback) {
        if (feedback != null) {
            snackbarHostState.showSnackbar(feedback!!)
            shopViewModel.clearFeedback()
        }
    }

    var currentTab by remember { mutableIntStateOf(0) }
    var showAdminConsole by remember { mutableStateOf(false) }
    var showInstallDialog by remember { mutableStateOf(false) }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    val destinations = remember {
        listOf(
            NavDestination("Shop", Icons.Rounded.Storefront, Icons.Outlined.Storefront, "nav_shop"),
            NavDestination("Orders", Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong, "nav_orders"),
            NavDestination("Profile", Icons.Rounded.Person, Icons.Outlined.Person, "nav_profile"),
        )
    }
    val cartCount = cart.values.sumOf { it.qty }

    val notify: (String) -> Unit = { msg ->
        scope.launch { snackbarHostState.showSnackbar(msg) }
    }

    if (showAdminConsole && adminAccess.isAdmin) {
        val adminViewModel: AdminViewModel = viewModel(
            key = "admin_${user.uid}",
            factory = viewModelFactory {
                initializer {
                    val app = checkNotNull(this[APPLICATION_KEY])
                    val dbId = app.getString(R.string.firestore_database_id)
                    val db = FirebaseFirestore.getInstance(dbId)
                    AdminViewModel(BakeryRepository(db))
                }
            }
        )
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing
        ) { innerPadding ->
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                AdminScreen(
                    viewModel = adminViewModel,
                    adminAccess = adminAccess,
                    onBack = { showAdminConsole = false },
                    onNotify = notify
                )
            }
        }
    } else {
        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 20.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_kundan_logo),
                                contentDescription = "Kundan Cafe & Bakery logo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = settings.businessName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = settings.phone,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = settings.address,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
                    destinations.forEachIndexed { idx, dest ->
                        NavigationDrawerItem(
                            label = { Text(dest.label) },
                            selected = currentTab == idx,
                            icon = {
                                Icon(
                                    if (currentTab == idx) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = dest.label
                                )
                            },
                            onClick = {
                                currentTab = idx
                                scope.launch { drawerState.close() }
                            },
                            modifier = Modifier
                                .padding(NavigationDrawerItemDefaults.ItemPadding)
                                .testTag("drawer_${dest.tag}")
                        )
                    }
                    if (adminAccess.isAdmin) {
                        NavigationDrawerItem(
                            label = { Text("Admin Console") },
                            selected = false,
                            icon = {
                                Icon(Icons.Rounded.AdminPanelSettings, contentDescription = "Admin Console")
                            },
                            onClick = {
                                scope.launch { drawerState.close() }
                                showAdminConsole = true
                            },
                            modifier = Modifier
                                .padding(NavigationDrawerItemDefaults.ItemPadding)
                                .testTag("drawer_admin_console")
                        )
                    }
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                    NavigationDrawerItem(
                        label = { Text("Install & Share App", fontWeight = FontWeight.SemiBold) },
                        selected = false,
                        icon = {
                            Icon(
                                Icons.Rounded.Download,
                                contentDescription = "Install & Share App",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        onClick = {
                            scope.launch { drawerState.close() }
                            showInstallDialog = true
                        },
                        modifier = Modifier
                            .padding(NavigationDrawerItemDefaults.ItemPadding)
                            .testTag("drawer_install_app")
                    )
                    NavigationDrawerItem(
                        label = { Text("WhatsApp Owner") },
                        selected = false,
                        icon = {
                            Icon(
                                Icons.Rounded.Chat,
                                contentDescription = "WhatsApp Owner",
                                tint = MaterialTheme.colorScheme.tertiary
                            )
                        },
                        onClick = {
                            scope.launch { drawerState.close() }
                            WhatsAppHelper.openOwnerWhatsApp(
                                context = context,
                                ownerPhone = settings.phone,
                                message = WhatsAppHelper.buildStoreInquiryMessage(settings.businessName)
                            )
                        },
                        modifier = Modifier
                            .padding(NavigationDrawerItemDefaults.ItemPadding)
                            .testTag("drawer_whatsapp_owner")
                    )
                }
            }
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 600.dp

                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    contentWindowInsets = WindowInsets.safeDrawing,
                    bottomBar = {
                        if (!useRail) {
                            NavigationBar(
                                windowInsets = WindowInsets.navigationBars
                            ) {
                                destinations.forEachIndexed { idx, dest ->
                                    NavigationBarItem(
                                        selected = currentTab == idx,
                                        onClick = { currentTab = idx },
                                        icon = {
                                            if (idx == 0 && cartCount > 0) {
                                                BadgedBox(badge = { Badge { Text("$cartCount") } }) {
                                                    Icon(
                                                        if (currentTab == idx) dest.selectedIcon else dest.unselectedIcon,
                                                        contentDescription = dest.label
                                                    )
                                                }
                                            } else {
                                                Icon(
                                                    if (currentTab == idx) dest.selectedIcon else dest.unselectedIcon,
                                                    contentDescription = dest.label
                                                )
                                            }
                                        },
                                        label = { Text(dest.label) },
                                        modifier = Modifier.testTag(dest.tag)
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (useRail) {
                            NavigationRail(
                                modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                            ) {
                                destinations.forEachIndexed { idx, dest ->
                                    NavigationRailItem(
                                        selected = currentTab == idx,
                                        onClick = { currentTab = idx },
                                        icon = {
                                            Icon(
                                                if (currentTab == idx) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = dest.label
                                            )
                                        },
                                        label = { Text(dest.label) },
                                        modifier = Modifier.testTag(dest.tag)
                                    )
                                }
                                Spacer(modifier = Modifier.weight(1f))
                                NavigationRailItem(
                                    selected = false,
                                    onClick = { showInstallDialog = true },
                                    icon = {
                                        Icon(
                                            Icons.Rounded.Download,
                                            contentDescription = "Install App"
                                        )
                                    },
                                    label = { Text("Install") },
                                    modifier = Modifier.testTag("rail_install_app")
                                )
                            }
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                            when (currentTab) {
                                0 -> ShopScreen(
                                    viewModel = shopViewModel,
                                    customerName = user.displayName ?: "Valued Guest",
                                    customerEmail = user.email.orEmpty(),
                                    adminAccess = adminAccess,
                                    onOpenAdmin = { if (adminAccess.isAdmin) showAdminConsole = true },
                                    onOpenOrders = { currentTab = 1 },
                                    onOpenAddresses = { currentTab = 2 },
                                    onOpenSideMenu = { scope.launch { drawerState.open() } }
                                )
                                1 -> OrdersScreen(
                                    viewModel = shopViewModel,
                                    onBrowseShop = { currentTab = 0 }
                                )
                                2 -> ProfileScreen(
                                    viewModel = shopViewModel,
                                    fallbackName = user.displayName ?: "Valued Guest",
                                    fallbackEmail = user.email.orEmpty(),
                                    adminAccess = adminAccess,
                                    onOpenAdmin = { if (adminAccess.isAdmin) showAdminConsole = true },
                                    onOpenInstallApp = { showInstallDialog = true },
                                    onSignOut = {
                                        signOut(credentialManager, scope)
                                    },
                                    onNotify = notify
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showInstallDialog) {
        InstallAppDialog(
            settings = settings,
            isAdmin = adminAccess.isAdmin,
            onDismiss = { showInstallDialog = false },
            onOpenAdminStore = {
                if (adminAccess.isAdmin) {
                    showAdminConsole = true
                    notify("Open Store tab to paste your App Install Link.")
                }
            },
            onNotify = notify
        )
    }
}
