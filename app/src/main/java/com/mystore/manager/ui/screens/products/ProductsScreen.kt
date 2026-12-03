package com.mystore.manager.ui.screens.products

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import coil.compose.AsyncImage
import com.mystore.manager.core.util.MoneyUtils
import com.mystore.manager.core.util.QuantityUtils
import com.mystore.manager.data.local.DatabaseSeeder
import com.mystore.manager.data.local.entity.CategoryEntity
import com.mystore.manager.data.local.entity.ProductEntity
import com.mystore.manager.ui.components.EmptyStateView
import com.mystore.manager.ui.components.SearchBarField
import com.mystore.manager.ui.components.StoreTopBar
import com.mystore.manager.ui.theme.DebtOrange
import com.mystore.manager.ui.theme.LossRed
import com.mystore.manager.ui.theme.ProfitGreen
import com.mystore.manager.ui.viewmodel.ProductsViewModel
import java.io.File

@Composable
fun ProductsScreen(
    currencySymbol: String = "ل.س",
    scannedBarcode: String? = null,
    onConsumeScannedBarcode: () -> Unit = {},
    onOpenScanner: () -> Unit,
    onAddProduct: () -> Unit,
    onEditProduct: (Long) -> Unit,
    onOpenLowStock: () -> Unit,
    viewModel: ProductsViewModel = hiltViewModel()
) {
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategoryId by viewModel.selectedCategoryId.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val lowStockProducts by viewModel.lowStockProducts.collectAsStateWithLifecycle()
    val totalInventoryCost by viewModel.totalInventoryCost.collectAsStateWithLifecycle()
    val uiMessage by viewModel.uiMessage.collectAsStateWithLifecycle()

    val products = viewModel.productsPaged.collectAsLazyPagingItems()
    val snackbarHostState = remember { SnackbarHostState() }
    var showCategoriesDialog by remember { mutableStateOf(false) }

    LaunchedEffect(scannedBarcode) {
        if (!scannedBarcode.isNullOrBlank()) {
            viewModel.setSearchQuery(scannedBarcode)
            onConsumeScannedBarcode()
        }
    }

    LaunchedEffect(uiMessage) {
        uiMessage.message?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    Scaffold(
        topBar = {
            StoreTopBar(
                title = "المنتجات والمخزون",
                actions = {
                    if (lowStockProducts.isNotEmpty()) {
                        IconButton(onClick = onOpenLowStock) {
                            Icon(
                                imageVector = Icons.Filled.Warning,
                                contentDescription = "النواقص",
                                tint = DebtOrange
                            )
                        }
                    }
                    IconButton(onClick = { showCategoriesDialog = true }) {
                        Icon(Icons.Filled.Category, contentDescription = "التصنيفات")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddProduct) {
                Icon(Icons.Filled.Add, contentDescription = "إضافة منتج")
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // شريط ملخص سريع
            Surface(
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "قيمة المخزون (تكلفة): ${MoneyUtils.format(totalInventoryCost, currencySymbol)}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (lowStockProducts.isNotEmpty()) {
                        TextButton(onClick = onOpenLowStock) {
                            Text("نواقص: ${lowStockProducts.size}", color = DebtOrange)
                        }
                    }
                }
            }

            // بحث + باركود
            SearchBarField(
                query = searchQuery,
                onQueryChange = viewModel::setSearchQuery,
                placeholder = "ابحث بالاسم أو الباركود...",
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                trailingExtra = {
                    IconButton(onClick = onOpenScanner) {
                        Icon(Icons.Filled.QrCodeScanner, contentDescription = "مسح الباركود")
                    }
                }
            )

            // شرائط التصنيفات
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedCategoryId == null,
                        onClick = { viewModel.selectCategory(null) },
                        label = { Text("الكل") }
                    )
                }
                items(categories, key = { it.id }) { category ->
                    FilterChip(
                        selected = selectedCategoryId == category.id,
                        onClick = {
                            viewModel.selectCategory(
                                if (selectedCategoryId == category.id) null else category.id
                            )
                        },
                        label = { Text(category.name) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // قائمة المنتجات
            if (products.loadState.refresh is LoadState.NotLoading && products.itemCount == 0) {
                EmptyStateView(
                    icon = Icons.Filled.Inventory2,
                    title = "لا توجد منتجات",
                    subtitle = "أضف منتجاتك لتبدأ البيع وإدارة المخزون",
                    actionLabel = "إضافة منتج",
                    onAction = onAddProduct
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(count = products.itemCount) { index ->
                        val product = products[index]
                        if (product != null) {
                            ProductRowCard(
                                product = product,
                                currencySymbol = currencySymbol,
                                onClick = { onEditProduct(product.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCategoriesDialog) {
        ManageCategoriesDialog(
            categories = categories,
            onSave = { viewModel.saveCategory(it) },
            onDelete = { viewModel.deleteCategory(it) },
            onDismiss = { showCategoriesDialog = false }
        )
    }
}

@Composable
private fun ProductRowCard(
    product: ProductEntity,
    currencySymbol: String,
    onClick: () -> Unit
) {
    val isLow = product.stockQuantity <= product.minAlertQuantity
    val isOut = product.stockQuantity <= 0L

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!product.imagePath.isNullOrBlank() && File(product.imagePath).exists()) {
                AsyncImage(
                    model = File(product.imagePath),
                    contentDescription = product.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
            } else {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(54.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Inventory2,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = product.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!product.barcode.isNullOrBlank()) {
                    Text(
                        text = "باركود: ${product.barcode}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "بيع: ${MoneyUtils.format(product.sellPrice, currencySymbol)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = ProfitGreen,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "شراء: ${MoneyUtils.formatNumberOnly(product.buyPrice)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = when {
                    isOut -> LossRed.copy(alpha = 0.14f)
                    isLow -> DebtOrange.copy(alpha = 0.14f)
                    else -> ProfitGreen.copy(alpha = 0.12f)
                }
            ) {
                Text(
                    text = QuantityUtils.toDisplay(product.stockQuantity, product.unit.title),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = when {
                        isOut -> LossRed
                        isLow -> DebtOrange
                        else -> ProfitGreen
                    },
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun ManageCategoriesDialog(
    categories: List<CategoryEntity>,
    onSave: (CategoryEntity) -> Unit,
    onDelete: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    var editingCategory by remember { mutableStateOf<CategoryEntity?>(null) }
    var nameInput by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تصنيفات المنتجات", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text(if (editingCategory == null) "تصنيف جديد" else "تعديل التصنيف") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (nameInput.isNotBlank()) {
                                val target = editingCategory?.copy(name = nameInput.trim())
                                    ?: CategoryEntity(name = nameInput.trim())
                                onSave(target)
                                editingCategory = null
                                nameInput = ""
                            }
                        }
                    ) {
                        Text(if (editingCategory == null) "إضافة" else "حفظ")
                    }
                }
                if (editingCategory != null) {
                    TextButton(onClick = {
                        editingCategory = null
                        nameInput = ""
                    }) {
                        Text("إلغاء التعديل")
                    }
                }
                HorizontalDivider()
                LazyColumn(modifier = Modifier.height(220.dp)) {
                    items(categories, key = { it.id }) { cat ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(cat.name, modifier = Modifier.weight(1f))
                            IconButton(onClick = {
                                editingCategory = cat
                                nameInput = cat.name
                            }) {
                                Icon(Icons.Filled.Edit, contentDescription = "تعديل")
                            }
                            if (cat.id != DatabaseSeeder.DEFAULT_CATEGORY_ID) {
                                IconButton(onClick = { onDelete(cat.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "حذف", tint = LossRed)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("إغلاق")
            }
        }
    )
}
