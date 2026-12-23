package com.example.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.Order
import com.example.data.OrderStatus
import com.example.data.UiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.OrderProgressBar
import com.example.ui.components.PaymentBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.formatInr
import com.example.ui.components.formatOrderTime
import com.example.util.WhatsAppHelper
import com.example.viewmodel.ShopViewModel

@Composable
fun OrdersScreen(
    viewModel: ShopViewModel,
    onBrowseShop: () -> Unit,
) {
    val ordersState by viewModel.ordersState.collectAsStateWithLifecycle()
    val settings by viewModel.storeSettings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var orderToCancel by remember { mutableStateOf<Order?>(null) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Column(modifier = Modifier.padding(bottom = 4.dp)) {
                Text("My Orders", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "Live status updates straight from the bakery kitchen.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        when (ordersState) {
            is UiState.Loading -> {
                item {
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
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.ReceiptLong,
                        title = "Could not load orders",
                        subtitle = (ordersState as UiState.Error).message
                    )
                }
            }
            is UiState.Success -> {
                val orders = (ordersState as UiState.Success).data
                if (orders.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.ReceiptLong,
                            title = "No orders yet",
                            subtitle = "Your fresh cake, pastry, and cafe orders will appear here with live tracking.",
                            actionLabel = "Browse Menu",
                            onAction = onBrowseShop
                        )
                    }
                } else {
                    items(orders, key = { it.id }) { order ->
                        CustomerOrderCard(
                            order = order,
                            onSendWhatsApp = {
                                val msg = WhatsAppHelper.buildOrderMessageFromOrder(settings.businessName, order)
                                WhatsAppHelper.openOwnerWhatsApp(context, settings.phone, msg)
                            },
                            onCancelClick = { orderToCancel = order }
                        )
                    }
                }
            }
        }
    }

    val pendingCancel = orderToCancel
    if (pendingCancel != null) {
        AlertDialog(
            onDismissRequest = { orderToCancel = null },
            title = { Text("Cancel Order?") },
            text = {
                Text("Are you sure you want to cancel order #${pendingCancel.id.takeLast(5).uppercase()}? Orders can only be cancelled while Pending.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.cancelOrder(pendingCancel.id)
                        orderToCancel = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Cancel Order")
                }
            },
            dismissButton = {
                TextButton(onClick = { orderToCancel = null }) {
                    Text("Keep")
                }
            }
        )
    }
}

@Composable
private fun CustomerOrderCard(
    order: Order,
    onSendWhatsApp: () -> Unit,
    onCancelClick: () -> Unit,
) {
    val parsedStatus = order.parsedStatus
    val items = order.parsedItems

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("order_card_${order.id}"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Order #${order.id.takeLast(5).uppercase()}",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "${formatOrderTime(order.createdAt?.toDate()?.time)} • ${order.orderType}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusPill(status = parsedStatus)
            }

            OrderProgressBar(status = parsedStatus)

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                items.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${item.qty}× ${item.name}",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = formatInr(item.lineTotal),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            if (order.addressSummary.isNotBlank()) {
                Text(
                    text = order.addressSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (order.note.isNotBlank()) {
                Text(
                    text = "Note: ${order.note}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PaymentBadge(
                    method = order.paymentMethod,
                    status = order.parsedPaymentStatus
                )
                Text(
                    text = "Total ${formatInr(order.total)}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onSendWhatsApp,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("whatsapp_order_${order.id}"),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.tertiary),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Chat,
                        contentDescription = "Send order on WhatsApp",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("WhatsApp Owner")
                }
                if (parsedStatus == OrderStatus.PENDING) {
                    OutlinedButton(
                        onClick = onCancelClick,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("cancel_order_${order.id}"),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f))
                    ) {
                        Text("Cancel")
                    }
                }
            }
        }
    }
}
