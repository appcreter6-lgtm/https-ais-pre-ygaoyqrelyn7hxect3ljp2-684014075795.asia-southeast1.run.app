package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.BakeryDining
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeliveryDining
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.AdminAccess
import com.example.data.CartEntry
import com.example.data.Category
import com.example.data.DeliveryAddress
import com.example.data.OrderType
import com.example.data.PaymentMethod
import com.example.data.Product
import com.example.data.StoreSettings
import com.example.data.UiState
import com.example.util.WhatsAppHelper
import com.example.ui.components.BlinkitAddButton
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PriceDisplay
import com.example.ui.components.ProductThumbnail
import com.example.ui.components.VegIndicator
import com.example.ui.components.categoryIcon
import com.example.ui.components.formatInr
import com.example.ui.theme.EspressoInk
import com.example.ui.theme.FreshGreen
import com.example.viewmodel.ShopViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShopScreen(
    viewModel: ShopViewModel,
    customerName: String,
    customerEmail: String,
    adminAccess: AdminAccess,
    onOpenAdmin: () -> Unit,
    onOpenOrders: () -> Unit,
    onOpenAddresses: () -> Unit,
    onOpenSideMenu: () -> Unit = {},
) {
    val categoriesState by viewModel.categoriesState.collectAsStateWithLifecycle()
    val productsState by viewModel.productsState.collectAsStateWithLifecycle()
    val settings by viewModel.storeSettings.collectAsStateWithLifecycle()
    val addressesState by viewModel.addressesState.collectAsStateWithLifecycle()
    val profile by viewModel.userProfile.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategoryId by viewModel.selectedCategoryId.collectAsStateWithLifecycle()
    val vegOnly by viewModel.vegOnly.collectAsStateWithLifecycle()
    val orderType by viewModel.orderType.collectAsStateWithLifecycle()
    val cart by viewModel.cart.collectAsStateWithLifecycle()
    val isPlacingOrder by viewModel.isPlacingOrder.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var showCartSheet by remember { mutableStateOf(false) }
    var selectedProduct by remember { mutableStateOf<Product?>(null) }
    var sortMode by remember { mutableStateOf("Featured") }

    val categories = (categoriesState as? UiState.Success)?.data.orEmpty().filter { it.active }
    val allProducts = (productsState as? UiState.Success)?.data.orEmpty()
    val addresses = (addressesState as? UiState.Success)?.data.orEmpty()

    val filteredProducts = remember(allProducts, searchQuery, selectedCategoryId, vegOnly, sortMode) {
        val q = searchQuery.trim().lowercase()
        val matched = allProducts.filter { p ->
            val matchCat = selectedCategoryId == null || p.categoryId == selectedCategoryId
            val matchVeg = !vegOnly || p.veg
            val matchQuery = q.isEmpty() ||
                p.name.lowercase().contains(q) ||
                p.description.lowercase().contains(q)
            matchCat && matchVeg && matchQuery
        }
        when (sortMode) {
            "Low ₹" -> matched.sortedBy { it.price }
            "High ₹" -> matched.sortedByDescending { it.price }
            "A–Z" -> matched.sortedBy { it.name.lowercase() }
            else -> matched.sortedWith(compareByDescending<Product> { it.featured }.thenBy { it.name.lowercase() })
        }
    }

    val totalItems = remember(cart) { cart.values.sumOf { it.qty } }
    val cartSubtotal = remember(cart) { cart.values.sumOf { it.lineTotal } }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 158.dp),
            contentPadding = PaddingValues(
                start = 14.dp,
                end = 14.dp,
                top = 10.dp,
                bottom = if (totalItems > 0) 96.dp else 24.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // 1. Header bar
            item(span = { GridItemSpan(maxLineSpan) }) {
                ShopHeaderBar(
                    settings = settings,
                    orderType = orderType,
                    isAdmin = adminAccess.isAdmin,
                    onToggleOrderType = {
                        viewModel.setOrderType(
                            if (orderType == OrderType.DELIVERY) OrderType.PICKUP else OrderType.DELIVERY
                        )
                    },
                    onOpenAdmin = onOpenAdmin,
                    onOpenSideMenu = onOpenSideMenu
                )
            }

            // 2. Search Bar
            item(span = { GridItemSpan(maxLineSpan) }) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = viewModel::setSearchQuery,
                    placeholder = { Text("Search cakes, pizza, cold coffee…") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Search menu"
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search_products_input")
                )
            }

            // 3. Hero Banner
            item(span = { GridItemSpan(maxLineSpan) }) {
                HeroBakeryBanner(settings = settings)
            }

            // 4. Category Row + Veg filter
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Browse Menu",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = "${filteredProducts.size} of ${allProducts.size} items",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilterChip(
                            selected = vegOnly,
                            onClick = viewModel::toggleVegOnly,
                            label = { Text("Pure Veg") },
                            leadingIcon = { VegIndicator(isVeg = true) },
                            modifier = Modifier.testTag("veg_filter_chip")
                        )
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf("Featured", "Low ₹", "High ₹", "A–Z")) { mode ->
                            FilterChip(
                                selected = sortMode == mode,
                                onClick = { sortMode = mode },
                                label = { Text(mode) },
                                modifier = Modifier.testTag("sort_${mode.lowercase().replace(" ", "_")}")
                            )
                        }
                    }
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            CategoryChipItem(
                                label = "All",
                                iconKey = "bakery",
                                selected = selectedCategoryId == null,
                                onClick = { viewModel.selectCategory(null) }
                            )
                        }
                        items(categories, key = { it.id }) { category ->
                            CategoryChipItem(
                                label = category.name,
                                iconKey = category.iconKey,
                                selected = selectedCategoryId == category.id,
                                onClick = {
                                    viewModel.selectCategory(
                                        if (selectedCategoryId == category.id) null else category.id
                                    )
                                }
                            )
                        }
                    }
                }
            }

            // 5. Products Grid Content
            when (productsState) {
                is UiState.Loading -> {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }
                is UiState.Error -> {
                    val err = (productsState as UiState.Error).message
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        EmptyStateCard(
                            icon = Icons.Rounded.BakeryDining,
                            title = "Could not load menu",
                            subtitle = err
                        )
                    }
                }
                is UiState.Success -> {
                    if (filteredProducts.isEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            EmptyStateCard(
                                icon = Icons.Rounded.BakeryDining,
                                title = if (allProducts.isEmpty()) "Fresh bakes coming soon!" else "No matching treats",
                                subtitle = if (allProducts.isEmpty() && adminAccess.isAdmin) {
                                    "Open Admin Console to load the starter bakery menu or add products."
                                } else if (allProducts.isEmpty()) {
                                    "Kundan Cafe & Bakery is updating today's oven menu."
                                } else {
                                    "Try clearing your search or choosing another category."
                                },
                                actionLabel = if (allProducts.isEmpty() && adminAccess.isAdmin) "Open Admin" else null,
                                onAction = if (allProducts.isEmpty() && adminAccess.isAdmin) onOpenAdmin else null
                            )
                        }
                    } else {
                        items(filteredProducts, key = { it.id }) { product ->
                            val qty = cart[product.id]?.qty ?: 0
                            ProductGridCard(
                                product = product,
                                qty = qty,
                                onCardClick = { selectedProduct = product },
                                onAdd = { viewModel.addToCart(product) },
                                onDecrement = { viewModel.decrementFromCart(product.id) }
                            )
                        }
                    }
                }
            }
        }

        // Sticky Blinkit-Style Floating Cart Bar
        AnimatedVisibility(
            visible = totalItems > 0,
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .widthIn(max = 560.dp)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { showCartSheet = true }
                    .testTag("floating_cart_bar"),
                color = MaterialTheme.colorScheme.tertiary,
                shadowElevation = 8.dp,
                shape = RoundedCornerShape(18.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ShoppingBag,
                                contentDescription = "Cart",
                                tint = MaterialTheme.colorScheme.onTertiary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "$totalItems item${if (totalItems == 1) "" else "s"} • ${formatInr(cartSubtotal)}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onTertiary
                            )
                            Text(
                                text = if (orderType == OrderType.DELIVERY && cartSubtotal < settings.freeDeliveryAbove) {
                                    "Add ${formatInr(settings.freeDeliveryAbove - cartSubtotal)} for free delivery"
                                } else {
                                    "Ready for checkout"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiary.copy(alpha = 0.88f)
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "View Cart",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onTertiary
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = "Open cart",
                            tint = MaterialTheme.colorScheme.onTertiary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }

    // Product Detail Bottom Sheet
    val detailProduct = selectedProduct
    if (detailProduct != null) {
        ModalBottomSheet(
            onDismissRequest = { selectedProduct = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .padding(bottom = 24.dp)
            ) {
                ProductThumbnail(
                    imageUrl = detailProduct.imageUrl,
                    categoryId = detailProduct.categoryId,
                    contentDescription = detailProduct.name,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(RoundedCornerShape(20.dp))
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VegIndicator(isVeg = detailProduct.veg)
                    Text(
                        text = detailProduct.unitLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (detailProduct.stockCount in 1..5) {
                        Text(
                            text = "• Only ${detailProduct.stockCount} left",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = detailProduct.name,
                    style = MaterialTheme.typography.headlineMedium
                )
                if (detailProduct.description.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = detailProduct.description,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PriceDisplay(price = detailProduct.price, mrp = detailProduct.mrp)
                    BlinkitAddButton(
                        qty = cart[detailProduct.id]?.qty ?: 0,
                        inStock = detailProduct.inStock,
                        onAdd = { viewModel.addToCart(detailProduct) },
                        onDecrement = { viewModel.decrementFromCart(detailProduct.id) },
                        testTagPrefix = "detail_add"
                    )
                }
            }
        }
    }

    // Cart & Checkout Bottom Sheet
    if (showCartSheet) {
        CheckoutCartSheet(
            cartEntries = cart.values.toList(),
            settings = settings,
            orderType = orderType,
            addresses = addresses,
            initialCustomerName = profile?.displayName?.ifBlank { customerName } ?: customerName,
            initialCustomerPhone = profile?.phone.orEmpty(),
            isPlacingOrder = isPlacingOrder,
            onDismiss = { showCartSheet = false },
            onToggleOrderType = viewModel::setOrderType,
            onIncrement = { viewModel.addToCart(it) },
            onDecrement = { viewModel.decrementFromCart(it) },
            onManageAddresses = {
                showCartSheet = false
                onOpenAddresses()
            },
            onPlaceOrder = { enteredName, enteredPhone, paymentMethod, addressSummary, upiRef, note ->
                val snapshotItems = cart.values.toList()
                val snapshotSubtotal = snapshotItems.sumOf { it.lineTotal }
                val snapshotFee = if (orderType == OrderType.DELIVERY && snapshotSubtotal < settings.freeDeliveryAbove) {
                    settings.deliveryFee
                } else {
                    0.0
                }
                val resolvedName = enteredName.trim().ifBlank { customerName }
                val resolvedPhone = enteredPhone.trim()
                viewModel.placeOrder(
                    customerName = resolvedName,
                    customerEmail = profile?.email?.ifBlank { customerEmail } ?: customerEmail,
                    customerPhone = resolvedPhone,
                    paymentMethod = paymentMethod,
                    addressSummary = addressSummary,
                    upiRef = upiRef,
                    note = note,
                    onSuccess = { orderId ->
                        showCartSheet = false
                        val waMessage = WhatsAppHelper.buildOrderMessageFromCart(
                            storeName = settings.businessName,
                            orderId = orderId,
                            customerName = resolvedName,
                            customerPhone = resolvedPhone,
                            items = snapshotItems,
                            orderType = orderType,
                            paymentMethod = paymentMethod,
                            subtotal = snapshotSubtotal,
                            deliveryFee = snapshotFee,
                            addressSummary = addressSummary,
                            upiRef = upiRef,
                            note = note,
                        )
                        WhatsAppHelper.openOwnerWhatsApp(
                            context = context,
                            ownerPhone = settings.phone,
                            message = waMessage,
                        )
                        onOpenOrders()
                    }
                )
            }
        )
    }
}

@Composable
private fun ShopHeaderBar(
    settings: StoreSettings,
    orderType: OrderType,
    isAdmin: Boolean,
    onToggleOrderType: () -> Unit,
    onOpenAdmin: () -> Unit,
    onOpenSideMenu: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            IconButton(
                onClick = onOpenSideMenu,
                modifier = Modifier.testTag("open_side_menu_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Menu,
                    contentDescription = "Open side menu",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            Image(
                painter = painterResource(id = R.drawable.ic_kundan_logo),
                contentDescription = "Kundan Cafe & Bakery logo",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
            )
            Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = settings.businessName,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (settings.storeOpen) FreshGreen.copy(alpha = 0.14f)
                    else MaterialTheme.colorScheme.error.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = if (settings.storeOpen) "OPEN" else "CLOSED",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (settings.storeOpen) FreshGreen else MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            Text(
                text = "${settings.openTime} – ${settings.closeTime} • ${if (orderType == OrderType.DELIVERY) "Express Delivery" else "Store Pickup"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onToggleOrderType)
                    .testTag("order_type_toggle"),
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (orderType == OrderType.DELIVERY) Icons.Rounded.DeliveryDining else Icons.Rounded.Storefront,
                        contentDescription = orderType.value,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = orderType.value,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
            if (isAdmin) {
                IconButton(
                    onClick = onOpenAdmin,
                    modifier = Modifier.testTag("header_admin_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AdminPanelSettings,
                        contentDescription = "Open Admin Console",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroBakeryBanner(settings: StoreSettings) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(166.dp)
            .clip(RoundedCornerShape(22.dp))
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_hero_bakery),
            contentDescription = "Freshly baked cakes, croissants, and iced coffee",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            EspressoInk.copy(alpha = 0.88f),
                            EspressoInk.copy(alpha = 0.45f),
                            Color.Transparent
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxWidth(0.72f)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.primary
            ) {
                Text(
                    text = "FRESH FROM THE OVEN",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                )
            }
            Text(
                text = settings.announcement.ifBlank { "Fresh Bakery Delivered To Your Door!" },
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Free delivery above ${formatInr(settings.freeDeliveryAbove)} • Cash & UPI",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.9f)
            )
        }
    }
}

@Composable
private fun CategoryChipItem(
    label: String,
    iconKey: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("category_${label.lowercase().replace(" ", "_")}"),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = categoryIcon(iconKey),
                contentDescription = label,
                tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun ProductGridCard(
    product: Product,
    qty: Int,
    onCardClick: () -> Unit,
    onAdd: () -> Unit,
    onDecrement: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onCardClick)
            .testTag("product_card_${product.id}"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 1.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp)
            ) {
                ProductThumbnail(
                    imageUrl = product.imageUrl,
                    categoryId = product.categoryId,
                    contentDescription = product.name,
                    modifier = Modifier.fillMaxSize()
                )
                VegIndicator(
                    isVeg = product.veg,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                )
                if (product.hasDiscount) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                    ) {
                        Text(
                            text = "${product.discountPercent}% OFF",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = product.unitLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = product.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    minLines = 2
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PriceDisplay(price = product.price, mrp = product.mrp)
                    BlinkitAddButton(
                        qty = qty,
                        inStock = product.inStock,
                        onAdd = onAdd,
                        onDecrement = onDecrement,
                        testTagPrefix = "prod_${product.id}"
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CheckoutCartSheet(
    cartEntries: List<CartEntry>,
    settings: StoreSettings,
    orderType: OrderType,
    addresses: List<DeliveryAddress>,
    initialCustomerName: String,
    initialCustomerPhone: String,
    isPlacingOrder: Boolean,
    onDismiss: () -> Unit,
    onToggleOrderType: (OrderType) -> Unit,
    onIncrement: (Product) -> Unit,
    onDecrement: (String) -> Unit,
    onManageAddresses: () -> Unit,
    onPlaceOrder: (String, String, PaymentMethod, String, String, String) -> Unit,
) {
    var paymentMethod by remember { mutableStateOf(PaymentMethod.CASH) }
    var selectedAddressId by remember(addresses) {
        mutableStateOf(addresses.firstOrNull { it.defaultAddress }?.id ?: addresses.firstOrNull()?.id)
    }
    var contactName by remember(initialCustomerName) { mutableStateOf(initialCustomerName) }
    var contactPhone by remember(initialCustomerPhone) { mutableStateOf(initialCustomerPhone) }
    var customAddress by remember { mutableStateOf("") }
    var upiRef by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    val subtotal = remember(cartEntries) { cartEntries.sumOf { it.lineTotal } }
    val deliveryFee = if (orderType == OrderType.DELIVERY && subtotal < settings.freeDeliveryAbove) {
        settings.deliveryFee
    } else 0.0
    val grandTotal = subtotal + deliveryFee
    val selectedAddressObj = addresses.firstOrNull { it.id == selectedAddressId }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Your Cart", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "${cartEntries.sumOf { it.qty }} items",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            // Delivery / Pickup selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OrderType.entries.forEach { type ->
                    val selected = orderType == type
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onToggleOrderType(type) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(
                            1.2.dp,
                            if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (type == OrderType.DELIVERY) Icons.Rounded.DeliveryDining else Icons.Rounded.Storefront,
                                contentDescription = type.value,
                                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = type.value,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Cart items
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    cartEntries.forEachIndexed { idx, entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                Text(
                                    text = entry.product.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${formatInr(entry.product.price)} × ${entry.qty} = ${formatInr(entry.lineTotal)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            BlinkitAddButton(
                                qty = entry.qty,
                                inStock = true,
                                onAdd = { onIncrement(entry.product) },
                                onDecrement = { onDecrement(entry.product.id) },
                                testTagPrefix = "cart_${entry.product.id}"
                            )
                        }
                        if (idx < cartEntries.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }

            // Customer Contact Details
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Customer Details", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = contactName,
                        onValueChange = { contactName = it },
                        label = { Text("Your Name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("checkout_name_input")
                    )
                    OutlinedTextField(
                        value = contactPhone,
                        onValueChange = { contactPhone = it },
                        label = { Text("Phone / WhatsApp") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("checkout_phone_input")
                    )
                }
            }

            // Delivery Address
            if (orderType == OrderType.DELIVERY) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.LocationOn,
                                contentDescription = "Address",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Delivery Address", style = MaterialTheme.typography.titleSmall)
                        }
                        TextButton(onClick = onManageAddresses) {
                            Text(if (addresses.isEmpty()) "Add Saved" else "Manage")
                        }
                    }
                    if (addresses.isNotEmpty()) {
                        addresses.forEach { addr ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { selectedAddressId = addr.id },
                                shape = RoundedCornerShape(12.dp),
                                color = if (selectedAddressId == addr.id) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                else MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(
                                    1.dp,
                                    if (selectedAddressId == addr.id) MaterialTheme.colorScheme.primary else Color.Transparent
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = selectedAddressId == addr.id,
                                        onClick = { selectedAddressId = addr.id }
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(addr.label, style = MaterialTheme.typography.labelLarge)
                                        Text(
                                            text = "${addr.street}, ${addr.city} - ${addr.pincode}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = customAddress,
                            onValueChange = { customAddress = it },
                            label = { Text("Enter delivery address & phone") },
                            placeholder = { Text("Flat/House, Street, Landmark, Phone") },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 2,
                            maxLines = 3
                        )
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                ) {
                    Text(
                        text = "Pickup from: ${settings.address} (${settings.openTime} – ${settings.closeTime})",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // Payment Method
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Payment Method", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PaymentMethod.entries.forEach { method ->
                        val selected = paymentMethod == method
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { paymentMethod = method }
                                .testTag("payment_${method.value.lowercase()}"),
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(
                                1.2.dp,
                                if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = if (method == PaymentMethod.CASH) Icons.Rounded.Payments else Icons.Rounded.QrCode2,
                                    contentDescription = method.value,
                                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (method == PaymentMethod.CASH) "Cash" else "UPI",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
                if (paymentMethod == PaymentMethod.UPI) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "Store UPI ID: ${settings.upiId}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = "Payment status will be verified by Kundan Cafe & Bakery staff.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                    OutlinedTextField(
                        value = upiRef,
                        onValueChange = { upiRef = it },
                        label = { Text("UPI Reference ID (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Cake message or note (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // Bill Summary
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BillRow("Item Total", formatInr(subtotal))
                    BillRow(
                        if (orderType == OrderType.DELIVERY) "Delivery Fee" else "Pickup Fee",
                        if (deliveryFee == 0.0) "FREE" else formatInr(deliveryFee)
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Grand Total", style = MaterialTheme.typography.titleMedium)
                        Text(
                            formatInr(grandTotal),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Button(
                onClick = {
                    val addrSummary = if (orderType == OrderType.DELIVERY) {
                        selectedAddressObj?.formattedSummary() ?: customAddress.trim()
                    } else {
                        "Store Pickup"
                    }
                    onPlaceOrder(contactName, contactPhone, paymentMethod, addrSummary, upiRef, note)
                },
                enabled = !isPlacingOrder && cartEntries.isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("place_order_button"),
                shape = RoundedCornerShape(16.dp)
            ) {
                if (isPlacingOrder) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Placing Order…")
                } else {
                    Text(
                        text = "Place Order • ${formatInr(grandTotal)} (${paymentMethod.value})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Text(
                text = "Opens WhatsApp (${settings.phone}) after ordering to send your order message to the owner.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun BillRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}
