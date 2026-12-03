package com.mystore.manager.ui.screens.products

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mystore.manager.core.util.QuantityUtils
import com.mystore.manager.ui.components.EmptyStateView
import com.mystore.manager.ui.components.StoreTopBar
import com.mystore.manager.ui.theme.DebtOrange
import com.mystore.manager.ui.theme.LossRed
import com.mystore.manager.ui.viewmodel.ProductsViewModel

@Composable
fun LowStockScreen(
    onEditProduct: (Long) -> Unit,
    onBack: () -> Unit,
    viewModel: ProductsViewModel = hiltViewModel()
) {
    val lowStockProducts by viewModel.lowStockProducts.collectAsStateWithLifecycle()

    Scaffold(
        topBar = { StoreTopBar(title = "تنبيهات النواقص", onBack = onBack) }
    ) { padding ->
        if (lowStockProducts.isEmpty()) {
            EmptyStateView(
                icon = Icons.Filled.CheckCircle,
                title = "المخزون مكتمل",
                subtitle = "لا توجد منتجات تحت حد التنبيه حالياً",
                modifier = Modifier.padding(padding)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(lowStockProducts, key = { it.id }) { product ->
                    val isOut = product.stockQuantity <= 0L
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onEditProduct(product.id) },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(product.name, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "حد التنبيه: ${QuantityUtils.toDisplay(product.minAlertQuantity, product.unit.title)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = (if (isOut) LossRed else DebtOrange).copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = QuantityUtils.toDisplay(product.stockQuantity, product.unit.title),
                                    color = if (isOut) LossRed else DebtOrange,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
