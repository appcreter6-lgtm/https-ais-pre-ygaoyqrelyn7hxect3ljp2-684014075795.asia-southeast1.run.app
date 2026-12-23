package com.example.ui.admin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CurrencyRupee
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PendingActions
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AdminAccess
import com.example.data.Order
import com.example.data.OrderStatus
import com.example.data.PaymentRecord
import com.example.data.PaymentStatus
import com.example.data.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PaymentBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.formatCompactInr
import com.example.ui.components.formatInr
import com.example.ui.components.formatOrderTime
import com.example.ui.theme.FreshGreen
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusBlue
import com.example.viewmodel.AdminViewModel
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminScreen(
    viewModel: AdminViewModel,
    adminAccess: AdminAccess,
    onBack: () -> Unit,
    onNotify: (String) -> Unit,
) {
    BackHandler(onBack = onBack)

    val message by viewModel.message.collectAsStateWithLifecycle()
    LaunchedEffect(message) {
        if (message != null) {
            onNotify(message!!)
            viewModel.clearMessage()
        }
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Dashboard", "Orders", "Catalog", "Store")

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Column {
                    Text("Kundan Admin", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "${adminAccess.role?.label ?: "Staff"} Access",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            },
            navigationIcon = {
                IconButton(onClick = onBack, modifier = Modifier.testTag("admin_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to shop")
                }
            }
        )

        PrimaryTabRow(selectedTabIndex = selectedTab) {
            tabs.forEachIndexed { idx, title ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(title, maxLines = 1) },
                    modifier = Modifier.testTag("admin_tab_${title.lowercase()}")
                )
            }
        }

        when (selectedTab) {
            0 -> AdminDashboardTab(viewModel = viewModel)
            1 -> AdminOrdersTab(viewModel = viewModel, isOwner = adminAccess.isOwner)
            2 -> AdminCatalogTab(viewModel = viewModel)
            3 -> AdminStoreTab(viewModel = viewModel, isOwner = adminAccess.isOwner)
        }
    }
}

@Composable
private fun AdminDashboardTab(viewModel: AdminViewModel) {
    val ordersState by viewModel.ordersState.collectAsStateWithLifecycle()
    val productsState by viewModel.productsState.collectAsStateWithLifecycle()
    val settings by viewModel.storeSettings.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val orders = (ordersState as? UiState.Success)?.data.orEmpty()
    val products = (productsState as? UiState.Success)?.data.orEmpty()

    val todayStartMs = remember {
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    val validOrders = remember(orders) {
        orders.filter { it.parsedStatus != OrderStatus.CANCELLED && it.parsedStatus != OrderStatus.REJECTED }
    }
    val todaySales = remember(validOrders, todayStartMs) {
        validOrders.filter { (it.createdAt?.toDate()?.time ?: 0L) >= todayStartMs }.sumOf { it.total }
    }
    val totalRevenue = remember(validOrders) { validOrders.sumOf { it.total } }
    val pendingCount = remember(orders) { orders.count { it.parsedStatus == OrderStatus.PENDING } }
    val paidCount = remember(validOrders) { validOrders.count { it.parsedPaymentStatus == PaymentStatus.PAID } }

    // 7-day sales buckets for Canvas bar chart
    val dailyBuckets = remember(validOrders, todayStartMs) {
        val dayMs = 86_400_000L
        (6 downTo 0).map { daysAgo ->
            val start = todayStartMs - daysAgo * dayMs
            val end = start + dayMs
            val sum = validOrders.filter {
                val t = it.createdAt?.toDate()?.time ?: 0L
                t in start until end
            }.sumOf { it.total }
            val cal = Calendar.getInstance().apply { timeInMillis = start }
            val label = when (cal.get(Calendar.DAY_OF_WEEK)) {
                Calendar.SUNDAY -> "S"
                Calendar.MONDAY -> "M"
                Calendar.TUESDAY -> "T"
                Calendar.WEDNESDAY -> "W"
                Calendar.THURSDAY -> "T"
                Calendar.FRIDAY -> "F"
                else -> "S"
            }
            label to sum
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Store Open/Close switch card
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (settings.storeOpen) MaterialTheme.colorScheme.tertiaryContainer
                else MaterialTheme.colorScheme.error.copy(alpha = 0.1f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(
                            Icons.Rounded.Storefront,
                            contentDescription = "Store status",
                            tint = if (settings.storeOpen) FreshGreen else MaterialTheme.colorScheme.error
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = if (settings.storeOpen) "Accepting Orders" else "Store Paused",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Hours: ${settings.openTime} – ${settings.closeTime}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = settings.storeOpen,
                        onCheckedChange = viewModel::toggleStoreOpen,
                        modifier = Modifier.testTag("admin_store_open_switch")
                    )
                }
            }
        }

        // KPI 2x2 grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiCard(
                        icon = Icons.Rounded.CurrencyRupee,
                        label = "Today's Sales",
                        value = formatCompactInr(todaySales),
                        sub = "Total: ${formatCompactInr(totalRevenue)}",
                        accent = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        icon = Icons.Rounded.PendingActions,
                        label = "Pending Orders",
                        value = pendingCount.toString(),
                        sub = "Needs action",
                        accent = StatusAmber,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiCard(
                        icon = Icons.Rounded.ReceiptLong,
                        label = "Total Orders",
                        value = orders.size.toString(),
                        sub = "$paidCount paid",
                        accent = StatusBlue,
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        icon = Icons.Rounded.Inventory2,
                        label = "Menu Items",
                        value = products.size.toString(),
                        sub = "${products.count { it.available }} available",
                        accent = FreshGreen,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Sales Report Chart
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("7-Day Sales Report", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Daily valid order totals in INR",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    SalesBarChart(
                        buckets = dailyBuckets,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                    )
                }
            }
        }

        // Starter Menu Seeder Card (visible cleanly so owner can populate real Firestore docs immediately)
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            contentDescription = "Quick setup",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            "Quick Catalog Setup",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Text(
                        text = "Load all 8 bakery categories (Cakes, Pastries, Cookies, Pizza, Burgers, Sandwiches, Cold Drinks, Bakery), 15 starter items, and store hours into Firestore.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                    )
                    Button(
                        onClick = viewModel::seedStarterCatalog,
                        enabled = !isBusy,
                        modifier = Modifier.testTag("seed_catalog_button")
                    ) {
                        Text(if (isBusy) "Loading…" else "Load Starter Bakery Menu")
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    sub: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(accent.copy(alpha = 0.14f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(18.dp))
            }
            Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(sub, style = MaterialTheme.typography.labelSmall, color = accent)
        }
    }
}

@Composable
private fun SalesBarChart(
    buckets: List<Pair<String, Double>>,
    modifier: Modifier = Modifier,
) {
    val barColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val maxVal = (buckets.maxOfOrNull { it.second } ?: 0.0).coerceAtLeast(100.0)

    Column(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val count = buckets.size.coerceAtLeast(1)
            val gap = size.width * 0.05f
            val barWidth = (size.width - gap * (count - 1)) / count

            buckets.forEachIndexed { idx, (_, value) ->
                val x = idx * (barWidth + gap)
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(x, 0f),
                    size = Size(barWidth, size.height),
                    cornerRadius = CornerRadius(12f, 12f)
                )
                val barHeight = ((value / maxVal) * size.height).toFloat().coerceAtLeast(if (value > 0) 8f else 0f)
                if (barHeight > 0f) {
                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(x, size.height - barHeight),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(12f, 12f)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            buckets.forEach { (label, _) ->
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun AdminOrdersTab(
    viewModel: AdminViewModel,
    isOwner: Boolean,
) {
    val ordersState by viewModel.ordersState.collectAsStateWithLifecycle()
    val paymentsState by viewModel.paymentsState.collectAsStateWithLifecycle()
    var filter by remember { mutableStateOf("All") }

    val orders = (ordersState as? UiState.Success)?.data.orEmpty()
    val payments = (paymentsState as? UiState.Success)?.data.orEmpty()
    val paymentByOrder = remember(payments) { payments.associateBy { it.orderId } }

    val filtered = remember(orders, filter) {
        when (filter) {
            "Pending" -> orders.filter { it.parsedStatus == OrderStatus.PENDING }
            "Active" -> orders.filter { it.parsedStatus in listOf(OrderStatus.ACCEPTED, OrderStatus.PREPARING, OrderStatus.OUT_FOR_DELIVERY) }
            "Done" -> orders.filter { it.parsedStatus.terminal() }
            else -> orders
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("All", "Pending", "Active", "Done")) { label ->
                    FilterChip(
                        selected = filter == label,
                        onClick = { filter = label },
                        label = { Text(label) }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.ReceiptLong,
                    title = "No orders in \"$filter\"",
                    subtitle = "New customer orders appear here in real time."
                )
            }
        } else {
            items(filtered, key = { it.id }) { order ->
                AdminOrderCard(
                    order = order,
                    linkedPayment = paymentByOrder[order.id],
                    isOwner = isOwner,
                    onUpdate = { status, paymentStatus ->
                        viewModel.updateOrder(order.id, status, paymentStatus, paymentByOrder[order.id]?.id)
                    }
                )
            }
        }
    }
}

@Composable
private fun AdminOrderCard(
    order: Order,
    linkedPayment: PaymentRecord?,
    isOwner: Boolean,
    onUpdate: (OrderStatus, PaymentStatus) -> Unit,
) {
    val parsedStatus = order.parsedStatus
    val parsedPayment = order.parsedPaymentStatus
    var statusMenuOpen by remember { mutableStateOf(false) }
    val locked = parsedStatus.terminal() && !isOwner

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "#${order.id.takeLast(5).uppercase()} • ${order.customerName}",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "${formatOrderTime(order.createdAt?.toDate()?.time)} • ${order.orderType}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusPill(status = parsedStatus)
                Box {
                    IconButton(onClick = { statusMenuOpen = true }, enabled = !locked) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "Update order status")
                    }
                    DropdownMenu(
                        expanded = statusMenuOpen,
                        onDismissRequest = { statusMenuOpen = false }
                    ) {
                        listOf(
                            OrderStatus.ACCEPTED to "Accept Order",
                            OrderStatus.PREPARING to "Preparing",
                            OrderStatus.OUT_FOR_DELIVERY to "Out for Delivery",
                            OrderStatus.DELIVERED to "Delivered",
                            OrderStatus.REJECTED to "Reject Order",
                        ).forEach { (st, label) ->
                            DropdownMenuItem(
                                text = { Text(label) },
                                onClick = {
                                    statusMenuOpen = false
                                    onUpdate(st, parsedPayment)
                                }
                            )
                        }
                    }
                }
            }

            if (order.customerPhone.isNotBlank()) {
                Text("Phone: ${order.customerPhone}", style = MaterialTheme.typography.bodySmall)
            }
            if (order.addressSummary.isNotBlank()) {
                Text(
                    order.addressSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (order.upiRef.isNotBlank()) {
                Text(
                    "UPI Ref: ${order.upiRef}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            order.parsedItems.forEach { item ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("${item.qty}× ${item.name}", style = MaterialTheme.typography.bodySmall)
                    Text(formatInr(item.lineTotal), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PaymentBadge(method = order.paymentMethod, status = parsedPayment)
                Text(formatInr(order.total), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }

            if (!locked) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (parsedStatus == OrderStatus.PENDING) {
                        Button(
                            onClick = { onUpdate(OrderStatus.ACCEPTED, parsedPayment) },
                            modifier = Modifier.weight(1f)
                        ) { Text("Accept") }
                        OutlinedButton(
                            onClick = { onUpdate(OrderStatus.REJECTED, parsedPayment) },
                            modifier = Modifier.weight(1f)
                        ) { Text("Reject") }
                    } else if (parsedPayment != PaymentStatus.PAID) {
                        OutlinedButton(
                            onClick = { onUpdate(parsedStatus, PaymentStatus.PAID) },
                            modifier = Modifier.weight(1f)
                        ) { Text("Mark Paid (${linkedPayment?.method ?: order.paymentMethod})") }
                    }
                }
            }
        }
    }
}
