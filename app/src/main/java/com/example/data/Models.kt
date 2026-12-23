package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class AdminRole(val value: String, val label: String) {
    OWNER("OWNER", "Owner"),
    MANAGER("MANAGER", "Manager"),
    STAFF("STAFF", "Staff");

    companion object {
        fun fromRaw(raw: String?): AdminRole =
            entries.firstOrNull { it.value.equals(raw, ignoreCase = true) } ?: STAFF
    }
}

enum class OrderType(val value: String) {
    DELIVERY("Delivery"),
    PICKUP("Pickup");

    companion object {
        fun fromRaw(raw: String?): OrderType =
            entries.firstOrNull { it.value.equals(raw, ignoreCase = true) } ?: DELIVERY
    }
}

enum class PaymentMethod(val value: String) {
    CASH("Cash"),
    UPI("UPI");

    companion object {
        fun fromRaw(raw: String?): PaymentMethod =
            entries.firstOrNull { it.value.equals(raw, ignoreCase = true) } ?: CASH
    }
}

enum class PaymentStatus(val value: String) {
    PENDING("Pending"),
    PAID("Paid"),
    REFUNDED("Refunded");

    companion object {
        fun fromRaw(raw: String?): PaymentStatus =
            entries.firstOrNull { it.value.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

enum class OrderStatus(val value: String, val stepIndex: Int) {
    PENDING("Pending", 0),
    ACCEPTED("Accepted", 1),
    PREPARING("Preparing", 2),
    OUT_FOR_DELIVERY("Out for Delivery", 3),
    DELIVERED("Delivered", 4),
    CANCELLED("Cancelled", -1),
    REJECTED("Rejected", -1);

    fun terminal(): Boolean = this == DELIVERED || this == CANCELLED || this == REJECTED

    companion object {
        fun fromRaw(raw: String?): OrderStatus =
            entries.firstOrNull { it.value.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val phone: String = "",
    val photoUrl: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AdminMember(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val role: String = AdminRole.STAFF.value,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedRole: AdminRole get() = AdminRole.fromRaw(role)
}

@Keep
@IgnoreExtraProperties
data class Category(
    @DocumentId val id: String = "",
    val name: String = "",
    val iconKey: String = "bakery",
    val sortOrder: Long = 0L,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val name: String = "",
    val description: String = "",
    val categoryId: String = "",
    val price: Double = 0.0,
    val mrp: Double = 0.0,
    val imageUrl: String = "",
    val unitLabel: String = "1 pc",
    val veg: Boolean = true,
    val available: Boolean = true,
    val stockCount: Long = 20L,
    val featured: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val hasDiscount: Boolean get() = mrp > price && mrp > 0.0
    val discountPercent: Int
        get() = if (hasDiscount) (((mrp - price) / mrp) * 100.0).toInt() else 0
    val inStock: Boolean get() = available && stockCount > 0L
}

@Keep
@IgnoreExtraProperties
data class DeliveryAddress(
    @DocumentId val id: String = "",
    val userId: String = "",
    val label: String = "Home",
    val recipientName: String = "",
    val phone: String = "",
    val street: String = "",
    val landmark: String = "",
    val city: String = "",
    val pincode: String = "",
    val defaultAddress: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun formattedSummary(): String = buildString {
        append(label).append(": ").append(recipientName).append(", ").append(street)
        if (landmark.isNotBlank()) append(", ").append(landmark)
        append(", ").append(city).append(" - ").append(pincode)
        if (phone.isNotBlank()) append(" (").append(phone).append(")")
    }.take(350)
}

@Keep
@IgnoreExtraProperties
data class OrderItem(
    val productId: String = "",
    val name: String = "",
    val unitLabel: String = "",
    val price: Double = 0.0,
    val qty: Long = 1L,
) {
    val lineTotal: Double get() = price * qty
}

@Keep
@IgnoreExtraProperties
data class Order(
    @DocumentId val id: String = "",
    val userId: String = "",
    val customerName: String = "",
    val customerEmail: String = "",
    val customerPhone: String = "",
    val items: List<Map<String, Any>> = emptyList(),
    val subtotal: Double = 0.0,
    val deliveryFee: Double = 0.0,
    val total: Double = 0.0,
    val orderType: String = OrderType.DELIVERY.value,
    val paymentMethod: String = PaymentMethod.CASH.value,
    val paymentStatus: String = PaymentStatus.PENDING.value,
    val status: String = OrderStatus.PENDING.value,
    val addressSummary: String = "",
    val upiRef: String = "",
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedOrderType: OrderType get() = OrderType.fromRaw(orderType)
    val parsedPaymentMethod: PaymentMethod get() = PaymentMethod.fromRaw(paymentMethod)
    val parsedPaymentStatus: PaymentStatus get() = PaymentStatus.fromRaw(paymentStatus)
    val parsedStatus: OrderStatus get() = OrderStatus.fromRaw(status)

    val parsedItems: List<OrderItem>
        get() = items.map { map ->
            OrderItem(
                productId = map["productId"] as? String ?: "",
                name = map["name"] as? String ?: "Item",
                unitLabel = map["unitLabel"] as? String ?: "",
                price = (map["price"] as? Number)?.toDouble() ?: 0.0,
                qty = (map["qty"] as? Number)?.toLong() ?: 1L,
            )
        }
}

@Keep
@IgnoreExtraProperties
data class PaymentRecord(
    @DocumentId val id: String = "",
    val orderId: String = "",
    val userId: String = "",
    val amount: Double = 0.0,
    val method: String = PaymentMethod.CASH.value,
    val status: String = PaymentStatus.PENDING.value,
    val upiRef: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StoreSettings(
    @DocumentId val id: String = "store",
    val businessName: String = "Kundan Cafe & Bakery",
    val openTime: String = "9 AM",
    val closeTime: String = "10 PM",
    val storeOpen: Boolean = true,
    val deliveryFee: Double = 30.0,
    val freeDeliveryAbove: Double = 399.0,
    val upiId: String = "kundanbakers@upi",
    val phone: String = AppConstants.DEFAULT_PHONE,
    val address: String = AppConstants.DEFAULT_ADDRESS,
    val instagram: String = "kundan_bakers_and_cafe",
    val announcement: String = "Special Couple & Bento Cakes • Best Quality, Budget Price!",
    val appDownloadUrl: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class CartEntry(
    val product: Product,
    val qty: Int,
) {
    val lineTotal: Double get() = product.price * qty
}

data class AdminAccess(
    val isAdmin: Boolean = false,
    val isOwner: Boolean = false,
    val role: AdminRole? = null,
)

object AppConstants {
    val BOOTSTRAPPED_OWNER_EMAILS = setOf(
        "appcreter6@gmail.com",
        "ks1204489@gmail.com",
    )
    const val STORE_SETTINGS_DOC_ID = "store"
    const val DEFAULT_INSTAGRAM = "kundan_bakers_and_cafe"
    const val DEFAULT_PHONE = "+91 93368 98423"
    const val DEFAULT_ADDRESS = "Lok Nagar, near by crossing, Unnao"
    const val LEGACY_PLACEHOLDER_PHONE = "+91 98765 43210"
    const val LEGACY_PLACEHOLDER_ADDRESS = "Main Market Road, Near City Square"
}
