package com.mystore.manager.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

data class TopProductSale(
    val productId: Long,
    val productName: String,
    val totalQuantitySold: Long,
    val totalRevenue: Long
)

data class ProductProfit(
    val productId: Long,
    val productName: String,
    val quantitySold: Long,
    val revenue: Long,
    val cost: Long,
    val profit: Long
)

data class CategorySales(
    val categoryId: Long,
    val categoryName: String,
    val revenue: Long,
    val cost: Long,
    val profit: Long
)

data class CustomerSales(
    val customerId: Long,
    val customerName: String,
    val invoicesCount: Int,
    val revenue: Long,
    val profit: Long
)

data class CategoryExpense(
    val categoryId: Long,
    val categoryName: String,
    val totalAmount: Long
)

data class DailyTotal(
    val day: String,
    val total: Long
)

@Dao
interface ReportDao {

    @Query("SELECT SUM(totalAmount) FROM sale_invoices WHERE date >= :startDate AND date <= :endDate AND isDeleted = 0")
    fun getTotalSalesBetween(startDate: Long, endDate: Long): Flow<Long?>

    @Query("SELECT SUM(totalCost) FROM sale_invoices WHERE date >= :startDate AND date <= :endDate AND isDeleted = 0")
    fun getCostOfGoodsSoldBetween(startDate: Long, endDate: Long): Flow<Long?>

    @Query("SELECT SUM(discountAmount) FROM sale_invoices WHERE date >= :startDate AND date <= :endDate AND isDeleted = 0")
    fun getTotalSaleDiscountsBetween(startDate: Long, endDate: Long): Flow<Long?>

    @Query("SELECT SUM(totalAmount) FROM purchase_invoices WHERE date >= :startDate AND date <= :endDate AND isDeleted = 0")
    fun getTotalPurchasesBetween(startDate: Long, endDate: Long): Flow<Long?>

    @Query(
        """
        SELECT si.productId AS productId,
               si.productName AS productName,
               SUM(si.quantity - si.returnedQuantity) AS totalQuantitySold,
               SUM(si.totalAmount) AS totalRevenue
        FROM sale_items si
        INNER JOIN sale_invoices s ON si.saleInvoiceId = s.id
        WHERE s.date >= :startDate AND s.date <= :endDate AND s.isDeleted = 0
        GROUP BY si.productId
        ORDER BY totalRevenue DESC
        LIMIT :limit
        """
    )
    fun getTopSellingProducts(startDate: Long, endDate: Long, limit: Int = 10): Flow<List<TopProductSale>>

    @Query(
        """
        SELECT si.productId AS productId,
               si.productName AS productName,
               SUM(si.quantity - si.returnedQuantity) AS totalQuantitySold,
               SUM(si.totalAmount) AS totalRevenue
        FROM sale_items si
        INNER JOIN sale_invoices s ON si.saleInvoiceId = s.id
        WHERE s.date >= :startDate AND s.date <= :endDate AND s.isDeleted = 0
        GROUP BY si.productId
        ORDER BY totalRevenue ASC
        LIMIT :limit
        """
    )
    fun getLeastSellingProducts(startDate: Long, endDate: Long, limit: Int = 10): Flow<List<TopProductSale>>

    @Query(
        """
        SELECT si.productId AS productId,
               si.productName AS productName,
               SUM(si.quantity) AS quantitySold,
               SUM(si.totalAmount) AS revenue,
               SUM((si.quantity * si.costPrice) / 1000) AS cost,
               SUM(si.totalAmount) - SUM((si.quantity * si.costPrice) / 1000) AS profit
        FROM sale_items si
        INNER JOIN sale_invoices s ON si.saleInvoiceId = s.id
        WHERE s.date >= :startDate AND s.date <= :endDate AND s.isDeleted = 0
        GROUP BY si.productId
        ORDER BY profit DESC
        """
    )
    fun getProductProfitability(startDate: Long, endDate: Long): Flow<List<ProductProfit>>

    @Query(
        """
        SELECT c.id AS categoryId,
               c.name AS categoryName,
               SUM(si.totalAmount) AS revenue,
               SUM((si.quantity * si.costPrice) / 1000) AS cost,
               SUM(si.totalAmount) - SUM((si.quantity * si.costPrice) / 1000) AS profit
        FROM sale_items si
        INNER JOIN sale_invoices s ON si.saleInvoiceId = s.id
        INNER JOIN products p ON si.productId = p.id
        INNER JOIN categories c ON p.categoryId = c.id
        WHERE s.date >= :startDate AND s.date <= :endDate AND s.isDeleted = 0
        GROUP BY c.id
        ORDER BY revenue DESC
        """
    )
    fun getCategorySales(startDate: Long, endDate: Long): Flow<List<CategorySales>>

    @Query(
        """
        SELECT s.customerId AS customerId,
               cu.name AS customerName,
               COUNT(s.id) AS invoicesCount,
               SUM(s.totalAmount) AS revenue,
               SUM(s.totalAmount - s.totalCost) AS profit
        FROM sale_invoices s
        INNER JOIN customers cu ON s.customerId = cu.id
        WHERE s.date >= :startDate AND s.date <= :endDate AND s.isDeleted = 0
        GROUP BY s.customerId
        ORDER BY revenue DESC
        LIMIT :limit
        """
    )
    fun getTopCustomers(startDate: Long, endDate: Long, limit: Int = 20): Flow<List<CustomerSales>>

    @Query(
        """
        SELECT e.categoryId AS categoryId,
               c.name AS categoryName,
               SUM(e.amount) AS totalAmount
        FROM expenses e
        INNER JOIN expense_categories c ON e.categoryId = c.id
        WHERE e.date >= :startDate AND e.date <= :endDate AND e.isDeleted = 0
        GROUP BY e.categoryId
        ORDER BY totalAmount DESC
        """
    )
    fun getExpensesByCategory(startDate: Long, endDate: Long): Flow<List<CategoryExpense>>

    @Query(
        """
        SELECT strftime('%Y-%m-%d', date / 1000, 'unixepoch', 'localtime') AS day,
               SUM(totalAmount) AS total
        FROM sale_invoices
        WHERE date >= :startDate AND date <= :endDate AND isDeleted = 0
        GROUP BY day
        ORDER BY day ASC
        """
    )
    fun getDailySales(startDate: Long, endDate: Long): Flow<List<DailyTotal>>

    @Query(
        """
        SELECT strftime('%Y-%m-%d', date / 1000, 'unixepoch', 'localtime') AS day,
               SUM(totalAmount - totalCost) AS total
        FROM sale_invoices
        WHERE date >= :startDate AND date <= :endDate AND isDeleted = 0
        GROUP BY day
        ORDER BY day ASC
        """
    )
    fun getDailyGrossProfit(startDate: Long, endDate: Long): Flow<List<DailyTotal>>

    @Query(
        """
        SELECT strftime('%Y-%m-%d', date / 1000, 'unixepoch', 'localtime') AS day,
               SUM(amount) AS total
        FROM expenses
        WHERE date >= :startDate AND date <= :endDate AND isDeleted = 0
        GROUP BY day
        ORDER BY day ASC
        """
    )
    fun getDailyExpenses(startDate: Long, endDate: Long): Flow<List<DailyTotal>>
}
