package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BakeryDining
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.Cookie
import androidx.compose.material.icons.rounded.Fastfood
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.LocalPizza
import androidx.compose.material.icons.rounded.LunchDining
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import com.example.R
import com.example.data.OrderStatus
import com.example.data.PaymentStatus
import com.example.ui.theme.FreshGreen
import com.example.ui.theme.NonVegDotRed
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusBlue
import com.example.ui.theme.StatusRed
import com.example.ui.theme.VegDotGreen
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

fun formatInr(amount: Double): String {
    val rounded = amount.roundToLong()
    return if (amount - rounded == 0.0) {
        "₹$rounded"
    } else {
        String.format(Locale.US, "₹%.2f", amount)
    }
}

fun formatCompactInr(amount: Double): String {
    val formatter = NumberFormat.getNumberInstance(Locale("en", "IN"))
    formatter.maximumFractionDigits = 0
    return "₹${formatter.format(amount.roundToLong())}"
}

fun formatOrderTime(millis: Long?): String {
    if (millis == null || millis <= 0L) return "Just now"
    return SimpleDateFormat("d MMM, h:mm a", Locale.getDefault()).format(Date(millis))
}

fun categoryIcon(iconKey: String): ImageVector = when (iconKey.lowercase()) {
    "cakes", "cake" -> Icons.Rounded.Cake
    "pastries", "pastry" -> Icons.Rounded.BakeryDining
    "cookies", "cookie" -> Icons.Rounded.Cookie
    "pizza" -> Icons.Rounded.LocalPizza
    "burgers", "burger" -> Icons.Rounded.LunchDining
    "sandwiches", "sandwich" -> Icons.Rounded.Fastfood
    "drinks", "cold drinks", "coffee" -> Icons.Rounded.LocalCafe
    else -> Icons.Rounded.BakeryDining
}

fun categoryFallbackDrawable(categoryId: String): Int {
    val key = categoryId.lowercase()
    return when {
        key.contains("cake") || key.contains("pastry") || key.contains("pastries") -> R.drawable.img_cat_cakes
        key.contains("drink") || key.contains("coffee") -> R.drawable.img_cat_drinks
        key.contains("pizza") || key.contains("burger") || key.contains("sandwich") -> R.drawable.img_cat_snacks
        else -> R.drawable.img_hero_bakery
    }
}

@Composable
fun ProductThumbnail(
    imageUrl: String,
    categoryId: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    val fallbackRes = categoryFallbackDrawable(categoryId)
    if (imageUrl.isNotBlank()) {
        SubcomposeAsyncImage(
            model = imageUrl,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier,
            loading = {
                Image(
                    painter = painterResource(id = fallbackRes),
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            },
            error = {
                Image(
                    painter = painterResource(id = fallbackRes),
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        )
    } else {
        Image(
            painter = painterResource(id = fallbackRes),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    }
}

@Composable
fun VegIndicator(isVeg: Boolean, modifier: Modifier = Modifier) {
    val color = if (isVeg) VegDotGreen else NonVegDotRed
    Box(
        modifier = modifier
            .size(14.dp)
            .border(1.2.dp, color, RoundedCornerShape(3.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.9f), RoundedCornerShape(3.dp)),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color)
        )
    }
}

@Composable
fun PriceDisplay(
    price: Double,
    mrp: Double,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = formatInr(price),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (mrp > price && mrp > 0.0) {
            Text(
                text = formatInr(mrp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textDecoration = TextDecoration.LineThrough
            )
        }
    }
}

@Composable
fun BlinkitAddButton(
    qty: Int,
    inStock: Boolean,
    onAdd: () -> Unit,
    onDecrement: () -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "add",
) {
    if (!inStock) {
        Surface(
            modifier = modifier,
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Text(
                text = "Sold out",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
            )
        }
    } else if (qty <= 0) {
        Surface(
            modifier = modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onAdd)
                .testTag("${testTagPrefix}_button"),
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.4.dp, MaterialTheme.colorScheme.tertiary)
        ) {
            Text(
                text = "ADD",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.tertiary,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
    } else {
        Surface(
            modifier = modifier,
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.tertiary,
            shadowElevation = 2.dp
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(width = 34.dp, height = 36.dp)
                        .clickable(onClick = onDecrement)
                        .testTag("${testTagPrefix}_minus"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Remove,
                        contentDescription = "Decrease quantity",
                        tint = MaterialTheme.colorScheme.onTertiary,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = qty.toString(),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onTertiary
                )
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(width = 34.dp, height = 36.dp)
                        .clickable(onClick = onAdd)
                        .testTag("${testTagPrefix}_plus"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Increase quantity",
                        tint = MaterialTheme.colorScheme.onTertiary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun StatusPill(status: OrderStatus, modifier: Modifier = Modifier) {
    val (bg, fg) = when (status) {
        OrderStatus.PENDING -> StatusAmber.copy(alpha = 0.14f) to StatusAmber
        OrderStatus.ACCEPTED, OrderStatus.PREPARING -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary
        OrderStatus.OUT_FOR_DELIVERY -> StatusBlue.copy(alpha = 0.14f) to StatusBlue
        OrderStatus.DELIVERED -> FreshGreen.copy(alpha = 0.14f) to FreshGreen
        OrderStatus.CANCELLED, OrderStatus.REJECTED -> StatusRed.copy(alpha = 0.14f) to StatusRed
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = bg
    ) {
        Text(
            text = status.value,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = fg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun PaymentBadge(method: String, status: PaymentStatus, modifier: Modifier = Modifier) {
    val tint = when (status) {
        PaymentStatus.PAID -> FreshGreen
        PaymentStatus.REFUNDED -> StatusBlue
        PaymentStatus.PENDING -> StatusAmber
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = tint.copy(alpha = 0.12f)
    ) {
        Text(
            text = "$method • ${status.value}",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = tint,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun OrderProgressBar(status: OrderStatus, modifier: Modifier = Modifier) {
    if (status == OrderStatus.CANCELLED || status == OrderStatus.REJECTED) {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            color = StatusRed.copy(alpha = 0.1f)
        ) {
            Text(
                text = "Order ${status.value.lowercase()}. Contact support if you need help.",
                style = MaterialTheme.typography.bodySmall,
                color = StatusRed,
                modifier = Modifier.padding(10.dp)
            )
        }
        return
    }
    val steps = listOf("Pending", "Accepted", "Preparing", "On the way", "Delivered")
    val activeIdx = status.stepIndex.coerceIn(0, 4)
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            steps.forEachIndexed { idx, _ ->
                val done = idx <= activeIdx
                Box(
                    modifier = Modifier
                        .size(if (idx == activeIdx) 12.dp else 9.dp)
                        .clip(CircleShape)
                        .background(
                            if (done) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant
                        )
                )
                if (idx < steps.lastIndex) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(3.dp)
                            .background(
                                if (idx < activeIdx) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant
                            )
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            steps.forEachIndexed { idx, label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (idx == activeIdx) FontWeight.Bold else FontWeight.Normal,
                    color = if (idx <= activeIdx) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(16.dp))
                Button(onClick = onAction) {
                    Text(actionLabel)
                }
            }
        }
    }
}
