package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AdminAccess
import com.example.data.BakeryRepository
import com.example.data.CartEntry
import com.example.data.Category
import com.example.data.DeliveryAddress
import com.example.data.Order
import com.example.data.OrderType
import com.example.data.PaymentMethod
import com.example.data.Product
import com.example.data.StoreSettings
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.friendlyMessage
import com.example.data.unwrapFirestoreError
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ShopViewModel(
    private val repository: BakeryRepository,
    val currentUserId: String,
    initialUser: FirebaseUser,
) : ViewModel() {

    private companion object {
        const val STOP_TIMEOUT_MS = 5000L
    }

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(initialUser)
        }
    }

    val categoriesState: StateFlow<UiState<List<Category>>> =
        repository.observeCategories()
            .map<List<Category>, UiState<List<Category>>> { UiState.Success(it) }
            .catch { emit(UiState.Error(it.unwrapFirestoreError().friendlyMessage("Could not load categories"))) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val productsState: StateFlow<UiState<List<Product>>> =
        repository.observeProducts()
            .map<List<Product>, UiState<List<Product>>> { UiState.Success(it) }
            .catch { emit(UiState.Error(it.unwrapFirestoreError().friendlyMessage("Could not load menu"))) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val storeSettings: StateFlow<StoreSettings> =
        repository.observeStoreSettings()
            .catch { emit(StoreSettings()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), StoreSettings())

    val userProfile: StateFlow<UserProfile?> =
        repository.observeUserProfile(currentUserId)
            .catch { emit(null) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val addressesState: StateFlow<UiState<List<DeliveryAddress>>> =
        repository.observeAddresses(currentUserId)
            .map<List<DeliveryAddress>, UiState<List<DeliveryAddress>>> { UiState.Success(it) }
            .catch { emit(UiState.Error(it.unwrapFirestoreError().friendlyMessage("Could not load addresses"))) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val ordersState: StateFlow<UiState<List<Order>>> =
        repository.observeCustomerOrders(currentUserId)
            .map<List<Order>, UiState<List<Order>>> { UiState.Success(it) }
            .catch { emit(UiState.Error(it.unwrapFirestoreError().friendlyMessage("Could not load orders"))) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val adminAccess: StateFlow<AdminAccess> =
        repository.observeAdminAccess(currentUserId)
            .catch { emit(AdminAccess()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), AdminAccess())

    // Local shopping UI state
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategoryId = MutableStateFlow<String?>(null)
    val selectedCategoryId: StateFlow<String?> = _selectedCategoryId.asStateFlow()

    private val _vegOnly = MutableStateFlow(false)
    val vegOnly: StateFlow<Boolean> = _vegOnly.asStateFlow()

    private val _orderType = MutableStateFlow(OrderType.DELIVERY)
    val orderType: StateFlow<OrderType> = _orderType.asStateFlow()

    private val _cart = MutableStateFlow<Map<String, CartEntry>>(emptyMap())
    val cart: StateFlow<Map<String, CartEntry>> = _cart.asStateFlow()

    private val _isPlacingOrder = MutableStateFlow(false)
    val isPlacingOrder: StateFlow<Boolean> = _isPlacingOrder.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectCategory(categoryId: String?) {
        _selectedCategoryId.value = categoryId
    }

    fun toggleVegOnly() {
        _vegOnly.update { !it }
    }

    fun setOrderType(type: OrderType) {
        _orderType.value = type
    }

    fun addToCart(product: Product) {
        if (!product.inStock) {
            _feedbackMessage.value = "${product.name} is currently out of stock."
            return
        }
        _cart.update { current ->
            val existing = current[product.id]
            val nextQty = (existing?.qty ?: 0) + 1
            if (nextQty > product.stockCount.coerceAtLeast(1L)) {
                _feedbackMessage.value = "Only ${product.stockCount} available in stock."
                current
            } else {
                current + (product.id to CartEntry(product, nextQty))
            }
        }
    }

    fun decrementFromCart(productId: String) {
        _cart.update { current ->
            val existing = current[productId] ?: return@update current
            if (existing.qty <= 1) {
                current - productId
            } else {
                current + (productId to existing.copy(qty = existing.qty - 1))
            }
        }
    }

    fun clearCart() {
        _cart.value = emptyMap()
    }

    fun placeOrder(
        customerName: String,
        customerEmail: String,
        customerPhone: String,
        paymentMethod: PaymentMethod,
        addressSummary: String,
        upiRef: String,
        note: String,
        onSuccess: (String) -> Unit,
    ) {
        val entries = _cart.value.values.toList()
        if (entries.isEmpty()) {
            _feedbackMessage.value = "Your cart is empty."
            return
        }
        val settings = storeSettings.value
        if (!settings.storeOpen) {
            _feedbackMessage.value = "Store is currently closed (${settings.openTime} – ${settings.closeTime})."
            return
        }
        val type = _orderType.value
        if (type == OrderType.DELIVERY && addressSummary.isBlank()) {
            _feedbackMessage.value = "Please select or add a delivery address."
            return
        }
        val subtotal = entries.sumOf { it.lineTotal }
        val fee = if (type == OrderType.DELIVERY && subtotal < settings.freeDeliveryAbove) {
            settings.deliveryFee
        } else {
            0.0
        }

        viewModelScope.launch {
            _isPlacingOrder.value = true
            val result = repository.placeOrder(
                customerName = customerName,
                customerEmail = customerEmail,
                customerPhone = customerPhone,
                cartItems = entries,
                orderType = type,
                paymentMethod = paymentMethod,
                deliveryFee = fee,
                addressSummary = addressSummary,
                upiRef = upiRef,
                note = note,
            )
            _isPlacingOrder.value = false
            result.onSuccess { orderId ->
                clearCart()
                _feedbackMessage.value = "Order placed successfully! (#${orderId.takeLast(5).uppercase()})"
                onSuccess(orderId)
            }.onFailure { err ->
                _feedbackMessage.value = err.friendlyMessage("Could not place order.")
            }
        }
    }

    fun cancelOrder(orderId: String) {
        viewModelScope.launch {
            repository.cancelOrder(orderId)
                .onSuccess { _feedbackMessage.value = "Order cancelled." }
                .onFailure { _feedbackMessage.value = it.friendlyMessage("Only pending orders can be cancelled.") }
        }
    }

    fun saveAddress(address: DeliveryAddress, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveAddress(address)
                .onSuccess {
                    _feedbackMessage.value = "Address saved."
                    onDone()
                }
                .onFailure { _feedbackMessage.value = it.friendlyMessage("Could not save address.") }
        }
    }

    fun deleteAddress(addressId: String) {
        viewModelScope.launch {
            repository.deleteAddress(addressId)
                .onSuccess { _feedbackMessage.value = "Address removed." }
                .onFailure { _feedbackMessage.value = it.friendlyMessage("Could not delete address.") }
        }
    }

    fun updateProfile(displayName: String, phone: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.updateUserProfile(displayName, phone)
                .onSuccess {
                    _feedbackMessage.value = "Profile updated."
                    onDone()
                }
                .onFailure { _feedbackMessage.value = it.friendlyMessage("Could not update profile.") }
        }
    }
}
