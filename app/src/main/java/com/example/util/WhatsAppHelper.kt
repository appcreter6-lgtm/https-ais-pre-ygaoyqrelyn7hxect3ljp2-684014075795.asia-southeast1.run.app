package com.example.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.example.data.AppConstants
import com.example.data.CartEntry
import com.example.data.Order
import com.example.data.OrderType
import com.example.data.PaymentMethod
import com.example.ui.components.formatInr

object WhatsAppHelper {

    fun normalizeWhatsAppPhone(rawPhone: String): String {
        val digits = rawPhone.filter { it.isDigit() }
        val safeDigits = if (digits.isBlank() || digits.endsWith("9876543210")) {
            AppConstants.DEFAULT_PHONE.filter { it.isDigit() }
        } else {
            digits
        }
        return when {
            safeDigits.length == 10 -> "91$safeDigits"
            safeDigits.startsWith("0") && safeDigits.length == 11 -> "91${safeDigits.drop(1)}"
            else -> safeDigits
        }
    }

    fun buildStoreInquiryMessage(storeName: String): String =
        "Hello $storeName! I would like to ask about placing an order."

    fun buildOrderMessageFromCart(
        storeName: String,
        orderId: String,
        customerName: String,
        customerPhone: String,
        items: List<CartEntry>,
        orderType: OrderType,
        paymentMethod: PaymentMethod,
        subtotal: Double,
        deliveryFee: Double,
        addressSummary: String,
        upiRef: String,
        note: String,
    ): String = buildString {
        appendLine("New Order - $storeName")
        appendLine("Order ID: #${orderId.takeLast(5).uppercase()}")
        appendLine("Customer: $customerName")
        if (customerPhone.isNotBlank()) {
            appendLine("Phone: $customerPhone")
        }
        appendLine("Type: ${orderType.value}")
        if (orderType == OrderType.DELIVERY && addressSummary.isNotBlank()) {
            appendLine("Address: $addressSummary")
        }
        appendLine()
        appendLine("Items:")
        items.forEach { entry ->
            appendLine("- ${entry.qty}x ${entry.product.name} (${formatInr(entry.lineTotal)})")
        }
        appendLine()
        appendLine("Subtotal: ${formatInr(subtotal)}")
        appendLine(
            if (deliveryFee > 0.0) "Delivery Fee: ${formatInr(deliveryFee)}"
            else "Delivery Fee: FREE"
        )
        appendLine("Grand Total: ${formatInr(subtotal + deliveryFee)}")
        appendLine("Payment: ${paymentMethod.value}")
        if (paymentMethod == PaymentMethod.UPI && upiRef.isNotBlank()) {
            appendLine("UPI Ref: $upiRef")
        }
        if (note.isNotBlank()) {
            appendLine("Note: $note")
        }
    }.trim()

    fun buildOrderMessageFromOrder(storeName: String, order: Order): String = buildString {
        appendLine("Order Update - $storeName")
        appendLine("Order ID: #${order.id.takeLast(5).uppercase()}")
        appendLine("Customer: ${order.customerName}")
        if (order.customerPhone.isNotBlank()) {
            appendLine("Phone: ${order.customerPhone}")
        }
        appendLine("Status: ${order.status}")
        appendLine("Type: ${order.orderType}")
        if (order.addressSummary.isNotBlank() && order.parsedOrderType == OrderType.DELIVERY) {
            appendLine("Address: ${order.addressSummary}")
        }
        appendLine()
        appendLine("Items:")
        order.parsedItems.forEach { item ->
            appendLine("- ${item.qty}x ${item.name} (${formatInr(item.lineTotal)})")
        }
        appendLine()
        appendLine("Total: ${formatInr(order.total)}")
        appendLine("Payment: ${order.paymentMethod} (${order.paymentStatus})")
        if (order.upiRef.isNotBlank()) {
            appendLine("UPI Ref: ${order.upiRef}")
        }
        if (order.note.isNotBlank()) {
            appendLine("Note: ${order.note}")
        }
    }.trim()

    /**
     * Opens WhatsApp with a pre-filled order message to the store owner.
     * Returns true if an app handled the intent, false otherwise.
     */
    fun openOwnerWhatsApp(
        context: Context,
        ownerPhone: String,
        message: String,
    ): Boolean {
        val phoneDigits = normalizeWhatsAppPhone(ownerPhone)
        val encodedText = Uri.encode(message)
        val uri = Uri.parse("https://wa.me/$phoneDigits?text=$encodedText")
        val candidates = listOf("com.whatsapp", "com.whatsapp.w4b", null)

        for (pkg in candidates) {
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                if (pkg != null) setPackage(pkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(intent)
                return true
            } catch (_: ActivityNotFoundException) {
                // Try next handler
            }
        }
        val displayPhone = ownerPhone.trim().takeUnless {
            it.isBlank() || it == AppConstants.LEGACY_PLACEHOLDER_PHONE
        } ?: AppConstants.DEFAULT_PHONE
        Toast.makeText(
            context,
            "WhatsApp not found. Contact owner at $displayPhone",
            Toast.LENGTH_LONG
        ).show()
        return false
    }
}
