package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AdminMember
import com.example.data.BakeryRepository
import com.example.data.Category
import com.example.data.Order
import com.example.data.OrderStatus
import com.example.data.PaymentRecord
import com.example.data.PaymentStatus
import com.example.data.Product
import com.example.data.StoreSettings
import com.example.data.UiState
import com.example.data.friendlyMessage
import com.example.data.unwrapFirestoreError
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AdminViewModel(
    private val repository: BakeryRepository,
) : ViewModel() {

    private companion object {
        const val STOP_TIMEOUT_MS = 5000L
    }

    val ordersState: StateFlow<UiState<List<Order>>> =
        repository.observeAllOrders()
            .map<List<Order>, UiState<List<Order>>> { UiState.Success(it) }
            .catch { emit(UiState.Error(it.unwrapFirestoreError().friendlyMessage("Could not load orders"))) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val paymentsState: StateFlow<UiState<List<PaymentRecord>>> =
        repository.observeAllPayments()
            .map<List<PaymentRecord>, UiState<List<PaymentRecord>>> { UiState.Success(it) }
            .catch { emit(UiState.Error(it.unwrapFirestoreError().friendlyMessage("Could not load payments"))) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val categoriesState: StateFlow<UiState<List<Category>>> =
        repository.observeCategories()
            .map<List<Category>, UiState<List<Category>>> { UiState.Success(it) }
            .catch { emit(UiState.Error(it.unwrapFirestoreError().friendlyMessage("Could not load categories"))) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val productsState: StateFlow<UiState<List<Product>>> =
        repository.observeProducts()
            .map<List<Product>, UiState<List<Product>>> { UiState.Success(it) }
            .catch { emit(UiState.Error(it.unwrapFirestoreError().friendlyMessage("Could not load products"))) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val adminsState: StateFlow<UiState<List<AdminMember>>> =
        repository.observeAdmins()
            .map<List<AdminMember>, UiState<List<AdminMember>>> { UiState.Success(it) }
            .catch { emit(UiState.Error(it.unwrapFirestoreError().friendlyMessage("Could not load staff list"))) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val storeSettings: StateFlow<StoreSettings> =
        repository.observeStoreSettings()
            .catch { emit(StoreSettings()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), StoreSettings())

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    fun clearMessage() {
        _message.value = null
    }

    fun updateOrder(
        orderId: String,
        status: OrderStatus,
        paymentStatus: PaymentStatus,
        linkedPaymentId: String?,
    ) {
        viewModelScope.launch {
            repository.updateOrderStatusAndPayment(orderId, status, paymentStatus, linkedPaymentId)
                .onSuccess { _message.value = "Order updated to ${status.value}." }
                .onFailure { _message.value = it.friendlyMessage("Could not update order.") }
        }
    }

    fun saveProduct(product: Product, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveProduct(product)
                .onSuccess {
                    _message.value = if (product.id.isBlank()) "Product added." else "Product updated."
                    onDone()
                }
                .onFailure { _message.value = it.friendlyMessage("Could not save product.") }
            _isBusy.value = false
        }
    }

    fun quickToggleProduct(product: Product, available: Boolean, stock: Long) {
        viewModelScope.launch {
            repository.updateProductQuick(product.id, available, stock)
                .onFailure { _message.value = it.friendlyMessage("Could not update product.") }
        }
    }

    fun deleteProduct(productId: String) {
        viewModelScope.launch {
            repository.deleteProduct(productId)
                .onSuccess { _message.value = "Product deleted." }
                .onFailure { _message.value = it.friendlyMessage("Could not delete product.") }
        }
    }

    fun saveCategory(category: Category, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveCategory(category)
                .onSuccess {
                    _message.value = if (category.id.isBlank()) "Category added." else "Category updated."
                    onDone()
                }
                .onFailure { _message.value = it.friendlyMessage("Could not save category.") }
        }
    }

    fun deleteCategory(categoryId: String) {
        viewModelScope.launch {
            repository.deleteCategory(categoryId)
                .onSuccess { _message.value = "Category deleted." }
                .onFailure { _message.value = it.friendlyMessage("Could not delete category.") }
        }
    }

    fun saveStoreSettings(settings: StoreSettings) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveStoreSettings(settings)
                .onSuccess { _message.value = "Store settings saved." }
                .onFailure { _message.value = it.friendlyMessage("Could not save settings.") }
            _isBusy.value = false
        }
    }

    fun toggleStoreOpen(open: Boolean) {
        val current = storeSettings.value
        saveStoreSettings(current.copy(storeOpen = open))
    }

    fun saveAdminMember(member: AdminMember, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveAdminMember(member)
                .onSuccess {
                    _message.value = "Staff account saved."
                    onDone()
                }
                .onFailure { _message.value = it.friendlyMessage("Could not save staff account.") }
        }
    }

    fun deleteAdminMember(adminId: String) {
        viewModelScope.launch {
            repository.deleteAdminMember(adminId)
                .onSuccess { _message.value = "Staff access revoked." }
                .onFailure { _message.value = it.friendlyMessage("Could not remove staff account.") }
        }
    }

    fun seedStarterCatalog() {
        viewModelScope.launch {
            _isBusy.value = true
            repository.seedStarterCatalog()
                .onSuccess { _message.value = "Starter bakery menu & categories loaded!" }
                .onFailure { _message.value = it.friendlyMessage("Could not load starter menu.") }
            _isBusy.value = false
        }
    }

    fun bulkImportMenu(rawText: String, onDone: () -> Unit = {}) {
        val currentCategories = (categoriesState.value as? UiState.Success)?.data.orEmpty()
        viewModelScope.launch {
            _isBusy.value = true
            repository.bulkImportProducts(rawText, currentCategories)
                .onSuccess { count ->
                    _message.value = "Imported $count menu items successfully!"
                    onDone()
                }
                .onFailure { _message.value = it.friendlyMessage("Bulk import failed.") }
            _isBusy.value = false
        }
    }
}
