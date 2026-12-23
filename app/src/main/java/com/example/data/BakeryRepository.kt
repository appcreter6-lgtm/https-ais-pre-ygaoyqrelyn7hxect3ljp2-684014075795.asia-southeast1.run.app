package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.roundToLong

class BakeryRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to continue.")

    private fun currentEmail(): String = auth.currentUser?.email.orEmpty()

    private fun currentEmailVerified(): Boolean = auth.currentUser?.isEmailVerified == true

    private fun isBootstrappedOwner(): Boolean =
        currentEmailVerified() &&
            AppConstants.BOOTSTRAPPED_OWNER_EMAILS.contains(currentEmail().trim().lowercase())

    private fun roundCurrency(value: Double): Double =
        (value * 100.0).roundToLong() / 100.0

    // --- READ STREAMS ---

    fun observeCategories(): Flow<List<Category>> =
        db.collection("categories")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    Category::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedBy { it.sortOrder }
            }
            .catch { error ->
                val root = error.unwrapFirestoreError()
                if (auth.currentUser != null) {
                    handleFirestoreError(root, OperationType.LIST, "categories")
                }
                throw root
            }

    fun observeProducts(): Flow<List<Product>> =
        db.collection("products")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    Product::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedWith(compareByDescending<Product> { it.featured }.thenBy { it.name.lowercase() })
            }
            .catch { error ->
                val root = error.unwrapFirestoreError()
                if (auth.currentUser != null) {
                    handleFirestoreError(root, OperationType.LIST, "products")
                }
                throw root
            }

    fun observeStoreSettings(): Flow<StoreSettings> =
        db.collection("settings").document(AppConstants.STORE_SETTINGS_DOC_ID)
            .snapshots()
            .map { snapshot ->
                val loaded = snapshot.toObject(
                    StoreSettings::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: StoreSettings()
                val normalizedPhone = loaded.phone.trim().let { raw ->
                    if (raw.isBlank() || raw == AppConstants.LEGACY_PLACEHOLDER_PHONE || raw.filter { it.isDigit() }.endsWith("9876543210")) {
                        AppConstants.DEFAULT_PHONE
                    } else raw
                }
                val normalizedAddress = loaded.address.trim().let { raw ->
                    if (raw.isBlank() || raw == AppConstants.LEGACY_PLACEHOLDER_ADDRESS) {
                        AppConstants.DEFAULT_ADDRESS
                    } else raw
                }
                loaded.copy(phone = normalizedPhone, address = normalizedAddress)
            }
            .catch { error ->
                val root = error.unwrapFirestoreError()
                if (auth.currentUser != null) {
                    handleFirestoreError(root, OperationType.GET, "settings/store")
                }
                throw root
            }

    fun observeUserProfile(userId: String): Flow<UserProfile?> =
        db.collection("users").document(userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                val root = error.unwrapFirestoreError()
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(root, OperationType.GET, "users/$userId")
                }
                throw root
            }

    fun observeAddresses(userId: String): Flow<List<DeliveryAddress>> =
        db.collection("addresses")
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    DeliveryAddress::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedWith(compareByDescending<DeliveryAddress> { it.defaultAddress }.thenBy { it.label })
            }
            .catch { error ->
                val root = error.unwrapFirestoreError()
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(root, OperationType.LIST, "addresses")
                }
                throw root
            }

    fun observeCustomerOrders(userId: String): Flow<List<Order>> =
        db.collection("orders")
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    Order::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                val root = error.unwrapFirestoreError()
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(root, OperationType.LIST, "orders")
                }
                throw root
            }

    fun observeAdminAccess(userId: String): Flow<AdminAccess> =
        db.collection("admins").document(userId)
            .snapshots()
            .map { snapshot ->
                if (isBootstrappedOwner()) {
                    AdminAccess(isAdmin = true, isOwner = true, role = AdminRole.OWNER)
                } else {
                    val member = snapshot.toObject(
                        AdminMember::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                    if (member != null && member.active) {
                        val role = member.parsedRole
                        AdminAccess(
                            isAdmin = true,
                            isOwner = role == AdminRole.OWNER,
                            role = role
                        )
                    } else {
                        AdminAccess()
                    }
                }
            }
            .catch { error ->
                error.unwrapFirestoreError()
                if (isBootstrappedOwner()) {
                    emit(AdminAccess(isAdmin = true, isOwner = true, role = AdminRole.OWNER))
                } else {
                    emit(AdminAccess())
                }
            }

    fun observeAllOrders(): Flow<List<Order>> =
        db.collection("orders")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    Order::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                val root = error.unwrapFirestoreError()
                if (auth.currentUser != null) {
                    handleFirestoreError(root, OperationType.LIST, "orders")
                }
                throw root
            }

    fun observeAllPayments(): Flow<List<PaymentRecord>> =
        db.collection("payments")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    PaymentRecord::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                val root = error.unwrapFirestoreError()
                if (auth.currentUser != null) {
                    handleFirestoreError(root, OperationType.LIST, "payments")
                }
                throw root
            }

    fun observeAdmins(): Flow<List<AdminMember>> =
        db.collection("admins")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    AdminMember::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedBy { it.role }
            }
            .catch { error ->
                val root = error.unwrapFirestoreError()
                if (auth.currentUser != null) {
                    handleFirestoreError(root, OperationType.LIST, "admins")
                }
                throw root
            }

    // --- USER PROFILE & ADDRESS MUTATIONS ---

    suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit> = runFirestoreWrite(
        OperationType.WRITE,
        "users/${user.uid}"
    ) {
        val uid = requireUserId()
        check(uid == user.uid) { "Authenticated user mismatch." }
        val docRef = db.collection("users").document(uid)
        val snap = docRef.get().await()
        val displayName = (user.displayName?.takeIf { it.isNotBlank() } ?: "Valued Guest").take(100)
        val email = (user.email?.takeIf { it.isNotBlank() } ?: "$uid@google.local").take(160)
        val photoUrl = user.photoUrl?.toString().orEmpty().take(600)

        if (!snap.exists()) {
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "displayName" to displayName,
                "email" to email,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (photoUrl.isNotBlank()) payload["photoUrl"] = photoUrl
            docRef.set(payload).await()
        } else {
            val updates = mutableMapOf<String, Any>(
                "displayName" to displayName,
                "email" to email,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (photoUrl.isNotBlank()) updates["photoUrl"] = photoUrl
            docRef.update(updates).await()
        }
    }

    suspend fun updateUserProfile(displayName: String, phone: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in."))
        val cleanName = displayName.trim()
        val cleanPhone = phone.trim()
        if (cleanName.isEmpty() || cleanName.length > 100) {
            return Result.failure(IllegalArgumentException("Name must be between 1 and 100 characters."))
        }
        if (cleanPhone.length > 24) {
            return Result.failure(IllegalArgumentException("Phone number is too long."))
        }
        return runFirestoreWrite(OperationType.UPDATE, "users/$uid") {
            requireUserId()
            val payload = mapOf<String, Any?>(
                "displayName" to cleanName,
                "phone" to cleanPhone.ifBlank { null },
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }.mapValues { it.value!! }
            db.collection("users").document(uid).update(payload).await()
        }
    }

    suspend fun saveAddress(address: DeliveryAddress): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in."))
        val label = address.label.trim()
        val recipient = address.recipientName.trim()
        val phone = address.phone.trim()
        val street = address.street.trim()
        val landmark = address.landmark.trim()
        val city = address.city.trim()
        val pincode = address.pincode.trim()

        if (label.isEmpty() || recipient.isEmpty() || street.length < 3 ||
            phone.length < 7 || city.length < 2 || pincode.length < 4
        ) {
            return Result.failure(IllegalArgumentException("Please fill all required address fields."))
        }

        val docRef = if (address.id.isNotBlank()) {
            db.collection("addresses").document(address.id)
        } else {
            db.collection("addresses").document()
        }
        return runFirestoreWrite(
            if (address.id.isBlank()) OperationType.CREATE else OperationType.UPDATE,
            docRef.path
        ) {
            val currentUid = requireUserId()
            check(currentUid == uid) { "User changed during write." }

            if (address.id.isBlank()) {
                val payload = mapOf<String, Any?>(
                    "userId" to currentUid,
                    "label" to label.take(40),
                    "recipientName" to recipient.take(80),
                    "phone" to phone.take(24),
                    "street" to street.take(220),
                    "landmark" to landmark.take(120).ifBlank { null },
                    "city" to city.take(60),
                    "pincode" to pincode.take(12),
                    "defaultAddress" to address.defaultAddress,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }.mapValues { it.value!! }
                docRef.set(payload).await()
            } else {
                val updates = mapOf<String, Any?>(
                    "label" to label.take(40),
                    "recipientName" to recipient.take(80),
                    "phone" to phone.take(24),
                    "street" to street.take(220),
                    "landmark" to landmark.take(120).ifBlank { null },
                    "city" to city.take(60),
                    "pincode" to pincode.take(12),
                    "defaultAddress" to address.defaultAddress,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }.mapValues { it.value!! }
                docRef.update(updates).await()
            }
        }
    }

    suspend fun deleteAddress(addressId: String): Result<Unit> =
        runFirestoreWrite(OperationType.DELETE, "addresses/$addressId") {
            requireUserId()
            require(addressId.isNotBlank()) { "Address ID required." }
            db.collection("addresses").document(addressId).delete().await()
        }

    // --- CUSTOMER ORDER MUTATIONS ---

    suspend fun placeOrder(
        customerName: String,
        customerEmail: String,
        customerPhone: String,
        cartItems: List<CartEntry>,
        orderType: OrderType,
        paymentMethod: PaymentMethod,
        deliveryFee: Double,
        addressSummary: String,
        upiRef: String,
        note: String,
    ): Result<String> {
        if (cartItems.isEmpty() || cartItems.size > 50) {
            return Result.failure(IllegalArgumentException("Cart must contain 1 to 50 items."))
        }
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in."))
        val orderRef = db.collection("orders").document()
        val paymentRef = db.collection("payments").document()

        return try {
            val currentUid = requireUserId()
            check(currentUid == uid) { "User session changed." }

            val itemMaps = cartItems.map { entry ->
                mapOf<String, Any>(
                    "productId" to entry.product.id.ifBlank { "custom" },
                    "name" to entry.product.name.take(100),
                    "unitLabel" to entry.product.unitLabel.take(40),
                    "price" to roundCurrency(entry.product.price),
                    "qty" to entry.qty.coerceIn(1, 99).toLong(),
                )
            }
            val subtotal = roundCurrency(cartItems.sumOf { it.product.price * it.qty })
            val fee = if (orderType == OrderType.DELIVERY) roundCurrency(deliveryFee.coerceAtLeast(0.0)) else 0.0
            val total = roundCurrency(subtotal + fee)

            val orderPayload = mapOf<String, Any?>(
                "userId" to currentUid,
                "customerName" to customerName.trim().ifBlank { "Guest" }.take(100),
                "customerEmail" to customerEmail.trim().take(160).ifBlank { null },
                "customerPhone" to customerPhone.trim().take(24).ifBlank { null },
                "items" to itemMaps,
                "subtotal" to subtotal,
                "deliveryFee" to fee,
                "total" to total,
                "orderType" to orderType.value,
                "paymentMethod" to paymentMethod.value,
                "paymentStatus" to PaymentStatus.PENDING.value,
                "status" to OrderStatus.PENDING.value,
                "addressSummary" to if (orderType == OrderType.DELIVERY) addressSummary.trim().take(360).ifBlank { null } else "Store Pickup",
                "upiRef" to if (paymentMethod == PaymentMethod.UPI) upiRef.trim().take(80).ifBlank { null } else null,
                "note" to note.trim().take(250).ifBlank { null },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }.mapValues { it.value!! }

            val paymentPayload = mapOf<String, Any?>(
                "orderId" to orderRef.id,
                "userId" to currentUid,
                "amount" to total,
                "method" to paymentMethod.value,
                "status" to PaymentStatus.PENDING.value,
                "upiRef" to if (paymentMethod == PaymentMethod.UPI) upiRef.trim().take(80).ifBlank { null } else null,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }.mapValues { it.value!! }

            val batch = db.batch()
            batch.set(orderRef, orderPayload)
            batch.set(paymentRef, paymentPayload)
            batch.commit().await()

            Result.success(orderRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, orderRef.path)
            Result.failure(e)
        }
    }

    suspend fun cancelOrder(orderId: String): Result<Unit> =
        runFirestoreWrite(OperationType.UPDATE, "orders/$orderId") {
            requireUserId()
            require(orderId.isNotBlank()) { "Order ID required." }
            db.collection("orders").document(orderId).update(
                mapOf(
                    "status" to OrderStatus.CANCELLED.value,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        }

    // --- ADMIN MUTATIONS ---

    suspend fun updateOrderStatusAndPayment(
        orderId: String,
        newStatus: OrderStatus,
        newPaymentStatus: PaymentStatus,
        linkedPaymentId: String? = null,
    ): Result<Unit> = runFirestoreWrite(OperationType.UPDATE, "orders/$orderId") {
        requireUserId()
        require(orderId.isNotBlank()) { "Order ID required." }
        val batch = db.batch()
        batch.update(
            db.collection("orders").document(orderId),
            mapOf(
                "status" to newStatus.value,
                "paymentStatus" to newPaymentStatus.value,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        )
        if (!linkedPaymentId.isNullOrBlank()) {
            batch.update(
                db.collection("payments").document(linkedPaymentId),
                mapOf(
                    "status" to newPaymentStatus.value,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
        }
        batch.commit().await()
    }

    suspend fun saveCategory(category: Category): Result<Unit> {
        val cleanName = category.name.trim()
        if (cleanName.isEmpty() || cleanName.length > 60) {
            return Result.failure(IllegalArgumentException("Category name must be 1 to 60 characters."))
        }
        val docRef = if (category.id.isNotBlank()) {
            db.collection("categories").document(category.id)
        } else {
            db.collection("categories").document()
        }
        return runFirestoreWrite(
            if (category.id.isBlank()) OperationType.CREATE else OperationType.UPDATE,
            docRef.path
        ) {
            requireUserId()
            if (category.id.isBlank()) {
                docRef.set(
                    mapOf(
                        "name" to cleanName,
                        "iconKey" to category.iconKey.ifBlank { "bakery" }.take(40),
                        "sortOrder" to category.sortOrder.coerceIn(0L, 1000L),
                        "active" to category.active,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "name" to cleanName,
                        "iconKey" to category.iconKey.ifBlank { "bakery" }.take(40),
                        "sortOrder" to category.sortOrder.coerceIn(0L, 1000L),
                        "active" to category.active,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
        }
    }

    suspend fun deleteCategory(categoryId: String): Result<Unit> =
        runFirestoreWrite(OperationType.DELETE, "categories/$categoryId") {
            requireUserId()
            db.collection("categories").document(categoryId).delete().await()
        }

    suspend fun saveProduct(product: Product): Result<Unit> {
        val name = product.name.trim()
        val desc = product.description.trim()
        val unit = product.unitLabel.trim().ifBlank { "1 pc" }
        val imageUrl = product.imageUrl.trim()
        if (name.isEmpty() || name.length > 100) {
            return Result.failure(IllegalArgumentException("Product name must be 1 to 100 characters."))
        }
        if (product.categoryId.isBlank()) {
            return Result.failure(IllegalArgumentException("Please select a category."))
        }
        if (product.price < 0.0 || product.price > 100000.0) {
            return Result.failure(IllegalArgumentException("Enter a valid price."))
        }
        if (imageUrl.isNotBlank() && !imageUrl.startsWith("https://") && !imageUrl.startsWith("http://")) {
            return Result.failure(IllegalArgumentException("Image URL must start with https://"))
        }

        val docRef = if (product.id.isNotBlank()) {
            db.collection("products").document(product.id)
        } else {
            db.collection("products").document()
        }
        return runFirestoreWrite(
            if (product.id.isBlank()) OperationType.CREATE else OperationType.UPDATE,
            docRef.path
        ) {
            requireUserId()
            val mrpValue = if (product.mrp > 0.0) roundCurrency(product.mrp) else null
            if (product.id.isBlank()) {
                val payload = mapOf<String, Any?>(
                    "name" to name,
                    "description" to desc.take(500),
                    "categoryId" to product.categoryId,
                    "price" to roundCurrency(product.price),
                    "mrp" to mrpValue,
                    "imageUrl" to imageUrl.take(600).ifBlank { null },
                    "unitLabel" to unit.take(40),
                    "veg" to product.veg,
                    "available" to product.available,
                    "stockCount" to product.stockCount.coerceIn(0L, 10000L),
                    "featured" to product.featured,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }.mapValues { it.value!! }
                docRef.set(payload).await()
            } else {
                val updates = mapOf<String, Any?>(
                    "name" to name,
                    "description" to desc.take(500),
                    "categoryId" to product.categoryId,
                    "price" to roundCurrency(product.price),
                    "mrp" to mrpValue,
                    "imageUrl" to imageUrl.take(600).ifBlank { null },
                    "unitLabel" to unit.take(40),
                    "veg" to product.veg,
                    "available" to product.available,
                    "stockCount" to product.stockCount.coerceIn(0L, 10000L),
                    "featured" to product.featured,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }.mapValues { it.value!! }
                docRef.update(updates).await()
            }
        }
    }

    suspend fun updateProductQuick(
        productId: String,
        available: Boolean,
        stockCount: Long,
    ): Result<Unit> = runFirestoreWrite(OperationType.UPDATE, "products/$productId") {
        requireUserId()
        db.collection("products").document(productId).update(
            mapOf(
                "available" to available,
                "stockCount" to stockCount.coerceIn(0L, 10000L),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
    }

    suspend fun deleteProduct(productId: String): Result<Unit> =
        runFirestoreWrite(OperationType.DELETE, "products/$productId") {
            requireUserId()
            db.collection("products").document(productId).delete().await()
        }

    suspend fun saveStoreSettings(settings: StoreSettings): Result<Unit> {
        val cleanDownloadUrl = settings.appDownloadUrl.trim()
        if (cleanDownloadUrl.isNotBlank() && !cleanDownloadUrl.startsWith("https://")) {
            return Result.failure(IllegalArgumentException("App download link must start with https://"))
        }
        return runFirestoreWrite(OperationType.WRITE, "settings/${AppConstants.STORE_SETTINGS_DOC_ID}") {
            requireUserId()
            val payload = mutableMapOf<String, Any>(
                "businessName" to settings.businessName.trim().ifBlank { "Kundan Cafe & Bakery" }.take(100),
                "openTime" to settings.openTime.trim().ifBlank { "9 AM" }.take(30),
                "closeTime" to settings.closeTime.trim().ifBlank { "10 PM" }.take(30),
                "storeOpen" to settings.storeOpen,
                "deliveryFee" to roundCurrency(settings.deliveryFee.coerceIn(0.0, 1000.0)),
                "freeDeliveryAbove" to roundCurrency(settings.freeDeliveryAbove.coerceIn(0.0, 100000.0)),
                "upiId" to settings.upiId.trim().take(100),
                "phone" to settings.phone.trim().take(24),
                "address" to settings.address.trim().take(240),
                "instagram" to settings.instagram.trim().take(80),
                "announcement" to settings.announcement.trim().take(160),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (cleanDownloadUrl.isNotBlank()) {
                payload["appDownloadUrl"] = cleanDownloadUrl.take(400)
            }
            db.collection("settings").document(AppConstants.STORE_SETTINGS_DOC_ID).set(payload).await()
        }
    }

    suspend fun saveAdminMember(member: AdminMember): Result<Unit> {
        val uid = member.userId.trim()
        val email = member.email.trim()
        val name = member.displayName.trim()
        if (!uid.matches(Regex("^[a-zA-Z0-9_\\-]+$"))) {
            return Result.failure(IllegalArgumentException("Enter a valid Firebase User UID."))
        }
        if (email.length < 3 || name.isEmpty()) {
            return Result.failure(IllegalArgumentException("Name and email are required."))
        }
        return runFirestoreWrite(OperationType.WRITE, "admins/$uid") {
            requireUserId()
            val docRef = db.collection("admins").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "email" to email.take(160),
                        "displayName" to name.take(100),
                        "role" to AdminRole.fromRaw(member.role).value,
                        "active" to member.active,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "email" to email.take(160),
                        "displayName" to name.take(100),
                        "role" to AdminRole.fromRaw(member.role).value,
                        "active" to member.active,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
        }
    }

    suspend fun deleteAdminMember(adminId: String): Result<Unit> =
        runFirestoreWrite(OperationType.DELETE, "admins/$adminId") {
            requireUserId()
            db.collection("admins").document(adminId).delete().await()
        }

    suspend fun seedStarterCatalog(): Result<Unit> =
        runFirestoreWrite(OperationType.WRITE, "categories+products+settings") {
            requireUserId()
            val batch = db.batch()
            val categories = listOf(
                Triple("cat_cakes", "Cakes", "cakes"),
                Triple("cat_pastries", "Pastries", "pastries"),
                Triple("cat_cookies", "Cookies", "cookies"),
                Triple("cat_pizza", "Pizza", "pizza"),
                Triple("cat_burgers", "Burgers", "burgers"),
                Triple("cat_sandwiches", "Sandwiches", "sandwiches"),
                Triple("cat_cold_drinks", "Cold Drinks", "drinks"),
                Triple("cat_bakery", "Bakery", "bakery"),
            )
            categories.forEachIndexed { idx, (id, name, iconKey) ->
                batch.set(
                    db.collection("categories").document(id),
                    mapOf(
                        "name" to name,
                        "iconKey" to iconKey,
                        "sortOrder" to idx.toLong(),
                        "active" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }

            data class SeedItem(
                val id: String,
                val name: String,
                val desc: String,
                val catId: String,
                val price: Double,
                val mrp: Double,
                val unit: String,
                val stock: Long,
                val featured: Boolean,
            )

            val items = listOf(
                SeedItem("prod_bento_cake", "Couple Bento Cake", "Special mini celebration bento cake crafted for couples.", "cat_cakes", 249.0, 299.0, "250 g", 15, true),
                SeedItem("prod_anniversary_cake", "Anniversary Heart Cake", "Soft cream celebration cake decorated with heart accents.", "cat_cakes", 599.0, 699.0, "500 g", 10, true),
                SeedItem("prod_oreo_cupcake", "Oreo Cup Cake", "Fresh chocolate cupcake topped with Oreo cream swirl.", "cat_pastries", 79.0, 99.0, "1 pc", 25, true),
                SeedItem("prod_truffle_cake", "Belgian Chocolate Truffle", "Rich eggless dark chocolate ganache celebration cake.", "cat_cakes", 549.0, 649.0, "500 g", 12, true),
                SeedItem("prod_pineapple_cake", "Fresh Pineapple Cream Cake", "Soft vanilla sponge layered with whipped cream and pineapple.", "cat_cakes", 429.0, 499.0, "500 g", 10, true),
                SeedItem("prod_choco_pastry", "Dutch Truffle Pastry", "Single indulgent slice finished with silky chocolate curls.", "cat_pastries", 89.0, 110.0, "1 slice", 24, true),
                SeedItem("prod_red_velvet", "Red Velvet Cream Pastry", "Classic crimson sponge with tangy cream cheese frosting.", "cat_pastries", 99.0, 120.0, "1 slice", 18, false),
                SeedItem("prod_chocochip_cookie", "Choco-Chip Butter Cookies", "Crisp golden cookies packed with dark chocolate chunks.", "cat_cookies", 149.0, 179.0, "200 g", 30, false),
                SeedItem("prod_almond_rusk", "Roasted Almond Biscotti", "Twice-baked crunchy tea-time bakery cookies.", "cat_cookies", 169.0, 199.0, "200 g", 22, false),
                SeedItem("prod_margherita", "Classic Margherita Pizza", "Stone-baked crust with fresh tomato sauce and mozzarella.", "cat_pizza", 219.0, 269.0, "8 inch", 15, true),
                SeedItem("prod_paneer_pizza", "Tandoori Paneer Pizza", "Smoky spiced paneer cubes, capsicum, and gooey cheese.", "cat_pizza", 289.0, 349.0, "8 inch", 14, true),
                SeedItem("prod_crispy_burger", "Crispy Aloo Tikki Burger", "Toasted brioche bun with herb patty and mint mayo.", "cat_burgers", 99.0, 129.0, "1 pc", 25, false),
                SeedItem("prod_paneer_burger", "Grilled Paneer Cheese Burger", "Flame-grilled paneer fillet with melted cheddar slice.", "cat_burgers", 149.0, 179.0, "1 pc", 20, false),
                SeedItem("prod_club_sandwich", "Cafe Club Veg Sandwich", "Triple-layer toasted bread with coleslaw, corn, and cheese.", "cat_sandwiches", 129.0, 159.0, "2 pcs", 20, false),
                SeedItem("prod_cold_coffee", "Signature Cold Coffee", "Thick chilled espresso blend topped with whipped foam.", "cat_cold_drinks", 119.0, 149.0, "300 ml", 30, true),
                SeedItem("prod_orange_cooler", "Fresh Orange Mint Cooler", "Sparkling citrus refresher over crushed ice and mint.", "cat_cold_drinks", 99.0, 129.0, "300 ml", 28, false),
                SeedItem("prod_butter_croissant", "Flaky Butter Croissant", "French-style laminated croissant baked golden every morning.", "cat_bakery", 79.0, 99.0, "1 pc", 18, true),
                SeedItem("prod_garlic_loaf", "Herb Garlic Bread Loaf", "Fresh artisan loaf brushed with roasted garlic butter.", "cat_bakery", 119.0, 139.0, "1 loaf", 16, false),
            )

            items.forEach { item ->
                batch.set(
                    db.collection("products").document(item.id),
                    mapOf(
                        "name" to item.name,
                        "description" to item.desc,
                        "categoryId" to item.catId,
                        "price" to item.price,
                        "mrp" to item.mrp,
                        "unitLabel" to item.unit,
                        "veg" to true,
                        "available" to true,
                        "stockCount" to item.stock,
                        "featured" to item.featured,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }

            batch.set(
                db.collection("settings").document(AppConstants.STORE_SETTINGS_DOC_ID),
                mapOf(
                    "businessName" to "Kundan Cafe & Bakery",
                    "openTime" to "9 AM",
                    "closeTime" to "10 PM",
                    "storeOpen" to true,
                    "deliveryFee" to 30.0,
                    "freeDeliveryAbove" to 399.0,
                    "upiId" to "kundanbakers@upi",
                    "phone" to AppConstants.DEFAULT_PHONE,
                    "address" to AppConstants.DEFAULT_ADDRESS,
                    "instagram" to AppConstants.DEFAULT_INSTAGRAM,
                    "announcement" to "Special Couple & Bento Cakes • Best Quality, Budget Price!",
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
        }

    suspend fun bulkImportProducts(
        rawText: String,
        existingCategories: List<Category>,
    ): Result<Int> {
        val lines = rawText.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .toList()
        if (lines.isEmpty()) {
            return Result.failure(IllegalArgumentException("Paste at least one product line to import."))
        }
        return try {
            requireUserId()
            val catByName = existingCategories.associateBy { it.name.trim().lowercase() }.toMutableMap()
            var nextSort = (existingCategories.maxOfOrNull { it.sortOrder } ?: -1L) + 1L

            // Parse rows: Name | Category | Price | Unit | Stock | Description
            data class ParsedRow(
                val name: String,
                val categoryName: String,
                val price: Double,
                val unit: String,
                val stock: Long,
                val desc: String,
            )

            val parsed = lines.mapNotNull { line ->
                val delim = if (line.contains('|')) '|' else ','
                val parts = line.split(delim).map { it.trim() }
                if (parts.size < 3) return@mapNotNull null
                val name = parts[0].take(100)
                val catName = parts[1].ifBlank { "Bakery" }.take(60)
                val price = parts[2].replace("₹", "").trim().toDoubleOrNull() ?: return@mapNotNull null
                if (name.isEmpty() || price < 0.0 || price > 100000.0) return@mapNotNull null
                val unit = parts.getOrNull(3)?.takeIf { it.isNotBlank() }?.take(40) ?: "1 pc"
                val stock = parts.getOrNull(4)?.toLongOrNull()?.coerceIn(0L, 10000L) ?: 20L
                val desc = parts.getOrNull(5)?.take(500).orEmpty()
                ParsedRow(name, catName, roundCurrency(price), unit, stock, desc)
            }

            if (parsed.isEmpty()) {
                return Result.failure(
                    IllegalArgumentException("No valid lines found. Use: Name | Category | Price | Unit | Stock | Description")
                )
            }

            // Collect write operations and commit in chunks of 350 to stay well under Firestore's 500-write batch limit
            val ops = mutableListOf<Pair<com.google.firebase.firestore.DocumentReference, Map<String, Any>>>()

            parsed.forEach { row ->
                val key = row.categoryName.lowercase()
                val existingCat = catByName[key]
                val categoryId = if (existingCat != null) {
                    existingCat.id
                } else {
                    val safeSlug = row.categoryName.lowercase()
                        .replace(Regex("[^a-z0-9]+"), "_")
                        .trim('_')
                        .take(40)
                        .ifBlank { "cat_${nextSort}" }
                    val newId = "cat_$safeSlug"
                    val newCat = Category(id = newId, name = row.categoryName, iconKey = safeSlug, sortOrder = nextSort++, active = true)
                    catByName[key] = newCat
                    ops.add(
                        db.collection("categories").document(newId) to mapOf(
                            "name" to row.categoryName,
                            "iconKey" to safeSlug,
                            "sortOrder" to newCat.sortOrder,
                            "active" to true,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                    newId
                }

                ops.add(
                    db.collection("products").document() to mapOf(
                        "name" to row.name,
                        "description" to row.desc,
                        "categoryId" to categoryId,
                        "price" to row.price,
                        "unitLabel" to row.unit,
                        "veg" to true,
                        "available" to true,
                        "stockCount" to row.stock,
                        "featured" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }

            ops.chunked(350).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { (ref, payload) -> batch.set(ref, payload) }
                batch.commit().await()
            }

            Result.success(parsed.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "products+categories")
            Result.failure(e)
        }
    }

    private suspend fun runFirestoreWrite(
        operationType: OperationType,
        path: String,
        block: suspend () -> Unit,
    ): Result<Unit> = try {
        block()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, operationType, path)
        Result.failure(e)
    }
}
