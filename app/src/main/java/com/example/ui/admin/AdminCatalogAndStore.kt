package com.example.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AdminMember
import com.example.data.AdminRole
import com.example.data.Category
import com.example.data.Product
import com.example.data.StoreSettings
import com.example.data.UiState
import com.example.ui.components.ProductThumbnail
import com.example.ui.components.formatInr
import com.example.viewmodel.AdminViewModel

@Composable
fun AdminCatalogTab(viewModel: AdminViewModel) {
    val productsState by viewModel.productsState.collectAsStateWithLifecycle()
    val categoriesState by viewModel.categoriesState.collectAsStateWithLifecycle()

    val products = (productsState as? UiState.Success)?.data.orEmpty()
    val categories = (categoriesState as? UiState.Success)?.data.orEmpty()
    val catMap = remember(categories) { categories.associateBy { it.id } }

    var showCategories by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var editingCategory by remember { mutableStateOf<Category?>(null) }
    var showBulkImport by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategoryId by remember { mutableStateOf<String?>(null) }
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val filteredProducts = remember(products, searchQuery, selectedCategoryId) {
        val q = searchQuery.trim().lowercase()
        products.filter { prod ->
            val matchCat = selectedCategoryId == null || prod.categoryId == selectedCategoryId
            val matchQuery = q.isEmpty() ||
                prod.name.lowercase().contains(q) ||
                prod.description.lowercase().contains(q)
            matchCat && matchQuery
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Menu Manager",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "${products.size} items • Scales smoothly for 300+ items",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!showCategories) {
                            OutlinedButton(
                                onClick = { showBulkImport = true },
                                modifier = Modifier.testTag("admin_bulk_import_button")
                            ) {
                                Icon(Icons.Rounded.PlaylistAdd, contentDescription = "Bulk import", modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Bulk")
                            }
                        }
                        Button(
                            onClick = {
                                if (showCategories) {
                                    editingCategory = Category(sortOrder = categories.size.toLong())
                                } else {
                                    editingProduct = Product(categoryId = categories.firstOrNull()?.id.orEmpty())
                                }
                            },
                            modifier = Modifier.testTag("admin_add_catalog_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add")
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !showCategories,
                        onClick = { showCategories = false },
                        label = { Text("Products (${products.size})") }
                    )
                    FilterChip(
                        selected = showCategories,
                        onClick = { showCategories = true },
                        label = { Text("Categories (${categories.size})") }
                    )
                }

                if (!showCategories) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search 300+ menu items…") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Search menu") },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("admin_catalog_search")
                    )
                    if (categories.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                FilterChip(
                                    selected = selectedCategoryId == null,
                                    onClick = { selectedCategoryId = null },
                                    label = { Text("All") }
                                )
                            }
                            items(categories, key = { it.id }) { cat ->
                                FilterChip(
                                    selected = selectedCategoryId == cat.id,
                                    onClick = {
                                        selectedCategoryId = if (selectedCategoryId == cat.id) null else cat.id
                                    },
                                    label = { Text(cat.name) }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (!showCategories) {
            items(filteredProducts, key = { it.id }) { prod ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ProductThumbnail(
                                imageUrl = prod.imageUrl,
                                categoryId = prod.categoryId,
                                contentDescription = prod.name,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(prod.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${catMap[prod.categoryId]?.name ?: "Uncategorized"} • ${formatInr(prod.price)} • Stock: ${prod.stockCount}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { editingProduct = prod }) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit product")
                            }
                            IconButton(onClick = { viewModel.deleteProduct(prod.id) }) {
                                Icon(
                                    Icons.Rounded.Delete,
                                    contentDescription = "Delete product",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Available", style = MaterialTheme.typography.bodySmall)
                                Switch(
                                    checked = prod.available,
                                    onCheckedChange = { viewModel.quickToggleProduct(prod, it, prod.stockCount) }
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = { viewModel.quickToggleProduct(prod, prod.available, (prod.stockCount - 1).coerceAtLeast(0)) }
                                ) { Text("-1") }
                                OutlinedButton(
                                    onClick = { viewModel.quickToggleProduct(prod, prod.available, prod.stockCount + 5) }
                                ) { Text("+5") }
                            }
                        }
                    }
                }
            }
        } else {
            items(categories, key = { it.id }) { cat ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(cat.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Order: ${cat.sortOrder} • ${if (cat.active) "Visible" else "Hidden"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { editingCategory = cat }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit category")
                        }
                        IconButton(onClick = { viewModel.deleteCategory(cat.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete category", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }

    val prodTarget = editingProduct
    if (prodTarget != null) {
        ProductEditorDialog(
            initial = prodTarget,
            categories = categories,
            onDismiss = { editingProduct = null },
            onSave = { updated -> viewModel.saveProduct(updated) { editingProduct = null } }
        )
    }

    val catTarget = editingCategory
    if (catTarget != null) {
        CategoryEditorDialog(
            initial = catTarget,
            onDismiss = { editingCategory = null },
            onSave = { updated -> viewModel.saveCategory(updated) { editingCategory = null } }
        )
    }

    if (showBulkImport) {
        BulkImportMenuDialog(
            isBusy = isBusy,
            onDismiss = { showBulkImport = false },
            onImport = { rawText ->
                viewModel.bulkImportMenu(rawText) { showBulkImport = false }
            }
        )
    }
}

@Composable
private fun BulkImportMenuDialog(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onImport: (String) -> Unit,
) {
    var rawText by remember { mutableStateOf("") }
    val lineCount = remember(rawText) {
        rawText.lineSequence().map { it.trim() }.count { it.isNotEmpty() && !it.startsWith("#") }
    }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = { Text("Bulk Add Menu Items") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Paste unlimited items (e.g. 300+ in batches). Missing categories are created automatically.\nFormat per line:\nName | Category | Price | Unit | Stock | Description",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = rawText,
                    onValueChange = { rawText = it },
                    placeholder = {
                        Text(
                            "Black Forest Cake | Cakes | 499 | 500 g | 10 | Fresh cherry cake\nVeg Cheese Puff | Bakery | 45 | 1 pc | 40 | Crispy baked puff"
                        )
                    },
                    minLines = 6,
                    maxLines = 12,
                    modifier = Modifier.fillMaxWidth().testTag("bulk_import_input")
                )
                Text(
                    text = "$lineCount line${if (lineCount == 1) "" else "s"} ready to import",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onImport(rawText) },
                enabled = !isBusy && lineCount > 0,
                modifier = Modifier.testTag("bulk_import_confirm")
            ) {
                Text(if (isBusy) "Importing…" else "Import Items")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun ProductEditorDialog(
    initial: Product,
    categories: List<Category>,
    onDismiss: () -> Unit,
    onSave: (Product) -> Unit,
) {
    var name by remember { mutableStateOf(initial.name) }
    var desc by remember { mutableStateOf(initial.description) }
    var price by remember { mutableStateOf(if (initial.price > 0) initial.price.toString() else "") }
    var mrp by remember { mutableStateOf(if (initial.mrp > 0) initial.mrp.toString() else "") }
    var unit by remember { mutableStateOf(initial.unitLabel.ifBlank { "1 pc" }) }
    var stock by remember { mutableStateOf(initial.stockCount.toString()) }
    var imageUrl by remember { mutableStateOf(initial.imageUrl) }
    var categoryId by remember { mutableStateOf(initial.categoryId.ifBlank { categories.firstOrNull()?.id.orEmpty() }) }
    var veg by remember { mutableStateOf(initial.veg) }
    var available by remember { mutableStateOf(initial.available) }
    var featured by remember { mutableStateOf(initial.featured) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id.isBlank()) "Add Product" else "Edit Product") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Product Name") }, singleLine = true)
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, maxLines = 2)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = price,
                        onValueChange = { price = it },
                        label = { Text("Price (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = mrp,
                        onValueChange = { mrp = it },
                        label = { Text("MRP (opt)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = unit,
                        onValueChange = { unit = it },
                        label = { Text("Unit (500 g)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = stock,
                        onValueChange = { stock = it },
                        label = { Text("Stock") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(value = imageUrl, onValueChange = { imageUrl = it }, label = { Text("Image HTTPS URL (optional)") }, singleLine = true)
                Text("Category", style = MaterialTheme.typography.labelMedium)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    categories.chunked(2).forEach { rowCats ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            rowCats.forEach { cat ->
                                FilterChip(
                                    selected = categoryId == cat.id,
                                    onClick = { categoryId = cat.id },
                                    label = { Text(cat.name, maxLines = 1) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = veg, onCheckedChange = { veg = it })
                    Text("Veg")
                    Checkbox(checked = available, onCheckedChange = { available = it })
                    Text("Live")
                    Checkbox(checked = featured, onCheckedChange = { featured = it })
                    Text("Star")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        initial.copy(
                            name = name,
                            description = desc,
                            categoryId = categoryId,
                            price = price.toDoubleOrNull() ?: 0.0,
                            mrp = mrp.toDoubleOrNull() ?: 0.0,
                            unitLabel = unit,
                            stockCount = stock.toLongOrNull() ?: 0L,
                            imageUrl = imageUrl,
                            veg = veg,
                            available = available,
                            featured = featured
                        )
                    )
                }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun CategoryEditorDialog(
    initial: Category,
    onDismiss: () -> Unit,
    onSave: (Category) -> Unit,
) {
    var name by remember { mutableStateOf(initial.name) }
    var iconKey by remember { mutableStateOf(initial.iconKey.ifBlank { "bakery" }) }
    var sortOrder by remember { mutableStateOf(initial.sortOrder.toString()) }
    var active by remember { mutableStateOf(initial.active) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id.isBlank()) "Add Category" else "Edit Category") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Category Name") }, singleLine = true)
                OutlinedTextField(value = iconKey, onValueChange = { iconKey = it }, label = { Text("Icon Key (cakes, pizza, drinks…)") }, singleLine = true)
                OutlinedTextField(
                    value = sortOrder,
                    onValueChange = { sortOrder = it },
                    label = { Text("Sort Order") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = active, onCheckedChange = { active = it })
                    Text("Visible to customers")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        initial.copy(
                            name = name,
                            iconKey = iconKey,
                            sortOrder = sortOrder.toLongOrNull() ?: 0L,
                            active = active
                        )
                    )
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun AdminStoreTab(
    viewModel: AdminViewModel,
    isOwner: Boolean,
) {
    val settings by viewModel.storeSettings.collectAsStateWithLifecycle()
    val adminsState by viewModel.adminsState.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    var businessName by remember(settings) { mutableStateOf(settings.businessName) }
    var openTime by remember(settings) { mutableStateOf(settings.openTime) }
    var closeTime by remember(settings) { mutableStateOf(settings.closeTime) }
    var deliveryFee by remember(settings) { mutableStateOf(settings.deliveryFee.toString()) }
    var freeAbove by remember(settings) { mutableStateOf(settings.freeDeliveryAbove.toString()) }
    var upiId by remember(settings) { mutableStateOf(settings.upiId) }
    var phone by remember(settings) { mutableStateOf(settings.phone) }
    var address by remember(settings) { mutableStateOf(settings.address) }
    var instagram by remember(settings) { mutableStateOf(settings.instagram) }
    var announcement by remember(settings) { mutableStateOf(settings.announcement) }
    var appDownloadUrl by remember(settings) { mutableStateOf(settings.appDownloadUrl) }
    var showAddStaff by remember { mutableStateOf(false) }

    val staffList = (adminsState as? UiState.Success)?.data.orEmpty()

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Text("Store Settings", style = MaterialTheme.typography.titleLarge)
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = businessName, onValueChange = { businessName = it }, label = { Text("Business Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = announcement, onValueChange = { announcement = it }, label = { Text("Hero Banner Headline") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = openTime, onValueChange = { openTime = it }, label = { Text("Open Time") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = closeTime, onValueChange = { closeTime = it }, label = { Text("Close Time") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = deliveryFee, onValueChange = { deliveryFee = it }, label = { Text("Delivery Fee (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = freeAbove, onValueChange = { freeAbove = it }, label = { Text("Free Above (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = upiId, onValueChange = { upiId = it }, label = { Text("Store UPI ID") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Owner WhatsApp / Support Phone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Store Address") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = instagram, onValueChange = { instagram = it }, label = { Text("Instagram Handle (no @)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = appDownloadUrl,
                        onValueChange = { appDownloadUrl = it },
                        label = { Text("App Install / APK Link (HTTPS, optional)") },
                        placeholder = { Text("https://play.google.com/store/apps/...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("admin_app_download_url_input")
                    )
                    Button(
                        onClick = {
                            viewModel.saveStoreSettings(
                                StoreSettings(
                                    businessName = businessName,
                                    openTime = openTime,
                                    closeTime = closeTime,
                                    storeOpen = settings.storeOpen,
                                    deliveryFee = deliveryFee.toDoubleOrNull() ?: 30.0,
                                    freeDeliveryAbove = freeAbove.toDoubleOrNull() ?: 399.0,
                                    upiId = upiId,
                                    phone = phone,
                                    address = address,
                                    instagram = instagram,
                                    announcement = announcement,
                                    appDownloadUrl = appDownloadUrl
                                )
                            )
                        },
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (isBusy) "Saving…" else "Save Store Settings")
                    }
                }
            }
        }

        if (isOwner) {
            item {
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Staff & Admin Roles", style = MaterialTheme.typography.titleLarge)
                    TextButton(onClick = { showAddStaff = true }) {
                        Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Staff")
                    }
                }
            }

            if (staffList.isEmpty()) {
                item {
                    Text(
                        "Bootstrapped Owner active. Add additional MANAGER or STAFF accounts using their Firebase UID.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(staffList, key = { it.id }) { member ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(member.displayName, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${member.email} • ${member.parsedRole.label} • ${if (member.active) "Active" else "Paused"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { viewModel.deleteAdminMember(member.id) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Revoke staff access", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddStaff) {
        var uid by remember { mutableStateOf("") }
        var name by remember { mutableStateOf("") }
        var email by remember { mutableStateOf("") }
        var role by remember { mutableStateOf(AdminRole.STAFF) }
        AlertDialog(
            onDismissRequest = { showAddStaff = false },
            title = { Text("Add Staff Account") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = uid, onValueChange = { uid = it }, label = { Text("Firebase Auth UID") }, singleLine = true)
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Display Name") }, singleLine = true)
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(AdminRole.MANAGER, AdminRole.STAFF).forEach { r ->
                            FilterChip(
                                selected = role == r,
                                onClick = { role = r },
                                label = { Text(r.label) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveAdminMember(
                            AdminMember(
                                userId = uid,
                                email = email,
                                displayName = name,
                                role = role.value,
                                active = true
                            )
                        ) { showAddStaff = false }
                    }
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddStaff = false }) { Text("Cancel") } }
        )
    }
}
