package com.mystore.manager.data.repository

import androidx.paging.PagingSource
import androidx.room.withTransaction
import com.mystore.manager.core.util.AppResult
import com.mystore.manager.core.util.MoneyUtils
import com.mystore.manager.data.local.AppDatabase
import com.mystore.manager.data.local.DatabaseSeeder
import com.mystore.manager.data.local.entity.AuditLogEntity
import com.mystore.manager.data.local.entity.CashAccountEntity
import com.mystore.manager.data.local.entity.CashSource
import com.mystore.manager.data.local.entity.CashTransactionEntity
import com.mystore.manager.data.local.entity.CashTransactionType
import com.mystore.manager.data.local.entity.ExpenseCategoryEntity
import com.mystore.manager.data.local.entity.ExpenseEntity
import com.mystore.manager.data.local.entity.IncomeEntity
import com.mystore.manager.domain.repository.CashRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

@Singleton
class CashRepositoryImpl @Inject constructor(
    private val db: AppDatabase
) : CashRepository {

    private val cashDao = db.cashDao()
    private val expenseDao = db.expenseDao()
    private val incomeDao = db.incomeDao()
    private val auditDao = db.auditDao()

    override fun getAllAccounts(): Flow<List<CashAccountEntity>> = cashDao.getAllAccounts()

    override suspend fun getDefaultAccount(): CashAccountEntity? =
        cashDao.getDefaultAccount() ?: cashDao.getAccountById(DatabaseSeeder.DEFAULT_CASH_ACCOUNT_ID)

    override fun getTotalCashBalance(): Flow<Long?> = cashDao.getTotalCashBalance()

    override suspend fun saveAccount(account: CashAccountEntity): AppResult<Long> {
        val cleanName = account.name.trim()
        if (cleanName.isEmpty()) return AppResult.Error("اسم الحساب مطلوب")
        return try {
            val savedId = db.withTransaction {
                val now = System.currentTimeMillis()
                if (account.id == 0L) {
                    val newId = cashDao.insertAccount(
                        account.copy(name = cleanName, createdAt = now, updatedAt = now)
                    )
                    if (account.balance != 0L) {
                        cashDao.insertTransaction(
                            CashTransactionEntity(
                                cashAccountId = newId,
                                type = if (account.balance > 0) CashTransactionType.IN else CashTransactionType.OUT,
                                source = CashSource.INITIAL,
                                amount = abs(account.balance),
                                date = now,
                                balanceAfter = account.balance,
                                notes = "رصيد افتتاحي للحساب"
                            )
                        )
                    }
                    newId
                } else {
                    val existing = cashDao.getAccountById(account.id)
                        ?: throw IllegalArgumentException("الحساب غير موجود")
                    cashDao.updateAccount(
                        account.copy(
                            name = cleanName,
                            balance = existing.balance,
                            isDefault = existing.isDefault,
                            updatedAt = now
                        )
                    )
                    account.id
                }
            }
            AppResult.Success(savedId)
        } catch (e: Exception) {
            AppResult.Error(e.message ?: "فشل حفظ الحساب", e)
        }
    }

    override suspend fun setDefaultAccount(id: Long): AppResult<Unit> {
        return try {
            db.withTransaction {
                cashDao.getAccountById(id) ?: throw IllegalArgumentException("الحساب غير موجود")
                cashDao.clearDefaultFlag()
                cashDao.setDefaultFlag(id)
            }
            AppResult.Success(Unit)
        } catch (e: Exception) {
            AppResult.Error(e.message ?: "فشل تعيين الحساب الافتراضي", e)
        }
    }

    override suspend fun deleteAccount(id: Long): AppResult<Unit> {
        return try {
            db.withTransaction {
                val account = cashDao.getAccountById(id)
                    ?: throw IllegalArgumentException("الحساب غير موجود")
                if (account.isDefault || id == DatabaseSeeder.DEFAULT_CASH_ACCOUNT_ID) {
                    throw IllegalStateException("لا يمكن حذف الحساب النقدي الافتراضي")
                }
                if (account.balance != 0L) {
                    throw IllegalStateException("لا يمكن حذف حساب رصيده غير صفري")
                }
                cashDao.softDeleteAccount(id)
            }
            AppResult.Success(Unit)
        } catch (e: Exception) {
            AppResult.Error(e.message ?: "فشل حذف الحساب", e)
        }
    }

    override suspend fun adjustAccountBalance(
        accountId: Long,
        actualBalance: Long,
        notes: String
    ): AppResult<Unit> {
        return try {
            db.withTransaction {
                val account = cashDao.getAccountById(accountId)
                    ?: throw IllegalArgumentException("الحساب غير موجود")
                val diff = actualBalance - account.balance
                if (diff == 0L) return@withTransaction

                val now = System.currentTimeMillis()
                cashDao.updateBalance(accountId, diff, now)
                cashDao.insertTransaction(
                    CashTransactionEntity(
                        cashAccountId = accountId,
                        type = if (diff > 0L) CashTransactionType.IN else CashTransactionType.OUT,
                        source = CashSource.ADJUSTMENT,
                        amount = abs(diff),
                        date = now,
                        balanceAfter = actualBalance,
                        notes = notes.trim().ifEmpty { "إقفال يومي / تسوية فرق صندوق" }
                    )
                )
                auditDao.insertLog(
                    AuditLogEntity(
                        action = "تسوية صندوق",
                        entityName = "الصندوق",
                        entityId = accountId,
                        details = "تسوية ${account.name} من ${MoneyUtils.format(account.balance)} إلى ${MoneyUtils.format(actualBalance)}",
                        timestamp = now
                    )
                )
            }
            AppResult.Success(Unit)
        } catch (e: Exception) {
            AppResult.Error(e.message ?: "فشل تسوية الصندوق", e)
        }
    }

    override suspend fun transferBetweenAccounts(
        fromId: Long,
        toId: Long,
        amount: Long,
        notes: String
    ): AppResult<Unit> {
        if (fromId == toId) return AppResult.Error("لا يمكن التحويل لنفس الحساب")
        if (amount <= 0L) return AppResult.Error("مبلغ التحويل يجب أن يكون أكبر من صفر")

        return try {
            db.withTransaction {
                val fromAccount = cashDao.getAccountById(fromId)
                    ?: throw IllegalArgumentException("الحساب المحوَّل منه غير موجود")
                val toAccount = cashDao.getAccountById(toId)
                    ?: throw IllegalArgumentException("الحساب المحوَّل إليه غير موجود")

                if (fromAccount.balance < amount) {
                    throw IllegalStateException("رصيد (${fromAccount.name}) لا يكفي للتحويل")
                }

                val now = System.currentTimeMillis()
                val newFromBalance = fromAccount.balance - amount
                val newToBalance = toAccount.balance + amount

                cashDao.updateBalance(fromId, -amount, now)
                cashDao.insertTransaction(
                    CashTransactionEntity(
                        cashAccountId = fromId,
                        type = CashTransactionType.TRANSFER_OUT,
                        source = CashSource.TRANSFER,
                        refId = toId,
                        amount = amount,
                        date = now,
                        balanceAfter = newFromBalance,
                        notes = "تحويل إلى ${toAccount.name}${if (notes.isNotBlank()) " - $notes" else ""}"
                    )
                )

                cashDao.updateBalance(toId, amount, now)
                cashDao.insertTransaction(
                    CashTransactionEntity(
                        cashAccountId = toId,
                        type = CashTransactionType.TRANSFER_IN,
                        source = CashSource.TRANSFER,
                        refId = fromId,
                        amount = amount,
                        date = now,
                        balanceAfter = newToBalance,
                        notes = "تحويل من ${fromAccount.name}${if (notes.isNotBlank()) " - $notes" else ""}"
                    )
                )

                auditDao.insertLog(
                    AuditLogEntity(
                        action = "تحويل أموال",
                        entityName = "الصندوق",
                        details = "تحويل ${MoneyUtils.format(amount)} من ${fromAccount.name} إلى ${toAccount.name}",
                        timestamp = now
                    )
                )
            }
            AppResult.Success(Unit)
        } catch (e: Exception) {
            AppResult.Error(e.message ?: "فشل التحويل", e)
        }
    }

    override fun getTransactionsPaged(accountId: Long?): PagingSource<Int, CashTransactionEntity> =
        if (accountId == null || accountId <= 0L) {
            cashDao.getAllTransactionsPaged()
        } else {
            cashDao.getTransactionsPaged(accountId)
        }

    override fun getTransactionsBetween(
        startDate: Long,
        endDate: Long,
        accountId: Long?
    ): Flow<List<CashTransactionEntity>> =
        if (accountId == null || accountId <= 0L) {
            cashDao.getTransactionsBetween(startDate, endDate)
        } else {
            cashDao.getTransactionsBetweenForAccount(accountId, startDate, endDate)
        }

    override fun getTotalInBetween(startDate: Long, endDate: Long, accountId: Long?): Flow<Long?> =
        cashDao.getTotalInBetween(startDate, endDate, accountId?.takeIf { it > 0L })

    override fun getTotalOutBetween(startDate: Long, endDate: Long, accountId: Long?): Flow<Long?> =
        cashDao.getTotalOutBetween(startDate, endDate, accountId?.takeIf { it > 0L })

    override suspend fun getOpeningBalance(accountId: Long, startOfDay: Long): Long {
        return cashDao.getLastTransactionBefore(accountId, startOfDay)?.balanceAfter ?: 0L
    }

    override fun getAllExpenseCategories(): Flow<List<ExpenseCategoryEntity>> =
        expenseDao.getAllCategories()

    override suspend fun saveExpenseCategory(category: ExpenseCategoryEntity): AppResult<Long> {
        val cleanName = category.name.trim()
        if (cleanName.isEmpty()) return AppResult.Error("اسم التصنيف مطلوب")
        return try {
            val id = if (category.id == 0L) {
                expenseDao.insertCategory(category.copy(name = cleanName))
            } else {
                expenseDao.updateCategory(category.copy(name = cleanName))
                category.id
            }
            AppResult.Success(id)
        } catch (e: Exception) {
            AppResult.Error(e.message ?: "فشل حفظ تصنيف المصروف", e)
        }
    }

    override suspend fun deleteExpenseCategory(id: Long): AppResult<Unit> {
        return try {
            expenseDao.softDeleteCategory(id)
            AppResult.Success(Unit)
        } catch (e: Exception) {
            AppResult.Error(e.message ?: "فشل حذف التصنيف", e)
        }
    }

    override fun getExpensesPaged(
        categoryId: Long?,
        startDate: Long?,
        endDate: Long?
    ): PagingSource<Int, ExpenseEntity> =
        expenseDao.getExpensesPaged(categoryId?.takeIf { it > 0L }, startDate, endDate)

    override suspend fun recordExpense(
        categoryId: Long,
        title: String,
        amount: Long,
        cashAccountId: Long,
        date: Long,
        notes: String
    ): AppResult<Long> {
        if (amount <= 0L) return AppResult.Error("مبلغ المصروف يجب أن يكون أكبر من صفر")
        return try {
            val id = db.withTransaction {
                val account = cashDao.getAccountById(cashAccountId)
                    ?: throw IllegalArgumentException("الحساب النقدي غير موجود")
                val category = expenseDao.getCategoryById(categoryId)
                    ?: throw IllegalArgumentException("تصنيف المصروف غير موجود")

                val cleanTitle = title.trim().ifEmpty { category.name }
                val expenseId = expenseDao.insertExpense(
                    ExpenseEntity(
                        categoryId = categoryId,
                        title = cleanTitle,
                        amount = amount,
                        date = date,
                        cashAccountId = cashAccountId,
                        notes = notes.trim()
                    )
                )

                val newBalance = account.balance - amount
                cashDao.updateBalance(cashAccountId, -amount)
                cashDao.insertTransaction(
                    CashTransactionEntity(
                        cashAccountId = cashAccountId,
                        type = CashTransactionType.OUT,
                        source = CashSource.EXPENSE,
                        refId = expenseId,
                        amount = amount,
                        date = date,
                        balanceAfter = newBalance,
                        notes = "$cleanTitle${if (notes.isNotBlank()) " - $notes" else ""}"
                    )
                )

                auditDao.insertLog(
                    AuditLogEntity(
                        action = "تسجيل مصروف",
                        entityName = "المصروفات",
                        entityId = expenseId,
                        details = "مصروف ($cleanTitle): ${MoneyUtils.format(amount)} من ${account.name}"
                    )
                )
                expenseId
            }
            AppResult.Success(id)
        } catch (e: Exception) {
            AppResult.Error(e.message ?: "فشل تسجيل المصروف", e)
        }
    }

    override suspend fun deleteExpense(expenseId: Long): AppResult<Unit> {
        return try {
            db.withTransaction {
                val expense = expenseDao.getExpenseById(expenseId)
                    ?: throw IllegalArgumentException("المصروف غير موجود")
                if (expense.isDeleted) return@withTransaction

                val account = cashDao.getAccountById(expense.cashAccountId)
                    ?: throw IllegalArgumentException("الحساب النقدي غير موجود")

                expenseDao.softDeleteExpense(expenseId)
                val newBalance = account.balance + expense.amount
                cashDao.updateBalance(expense.cashAccountId, expense.amount)
                cashDao.insertTransaction(
                    CashTransactionEntity(
                        cashAccountId = expense.cashAccountId,
                        type = CashTransactionType.IN,
                        source = CashSource.ADJUSTMENT,
                        refId = expenseId,
                        amount = expense.amount,
                        balanceAfter = newBalance,
                        notes = "إلغاء مصروف: ${expense.title}"
                    )
                )
                auditDao.insertLog(
                    AuditLogEntity(
                        action = "حذف مصروف",
                        entityName = "المصروفات",
                        entityId = expenseId,
                        details = "إلغاء مصروف (${expense.title}): ${MoneyUtils.format(expense.amount)}"
                    )
                )
            }
            AppResult.Success(Unit)
        } catch (e: Exception) {
            AppResult.Error(e.message ?: "فشل حذف المصروف", e)
        }
    }

    override fun getIncomesPaged(startDate: Long?, endDate: Long?): PagingSource<Int, IncomeEntity> =
        incomeDao.getIncomesPaged(startDate, endDate)

    override suspend fun recordIncome(
        title: String,
        amount: Long,
        cashAccountId: Long,
        date: Long,
        notes: String
    ): AppResult<Long> {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return AppResult.Error("عنوان الدخل مطلوب")
        if (amount <= 0L) return AppResult.Error("المبلغ يجب أن يكون أكبر من صفر")

        return try {
            val id = db.withTransaction {
                val account = cashDao.getAccountById(cashAccountId)
                    ?: throw IllegalArgumentException("الحساب النقدي غير موجود")

                val incomeId = incomeDao.insertIncome(
                    IncomeEntity(
                        title = cleanTitle,
                        amount = amount,
                        date = date,
                        cashAccountId = cashAccountId,
                        notes = notes.trim()
                    )
                )

                val newBalance = account.balance + amount
                cashDao.updateBalance(cashAccountId, amount)
                cashDao.insertTransaction(
                    CashTransactionEntity(
                        cashAccountId = cashAccountId,
                        type = CashTransactionType.IN,
                        source = CashSource.INCOME,
                        refId = incomeId,
                        amount = amount,
                        date = date,
                        balanceAfter = newBalance,
                        notes = "$cleanTitle${if (notes.isNotBlank()) " - $notes" else ""}"
                    )
                )

                auditDao.insertLog(
                    AuditLogEntity(
                        action = "تسجيل دخل",
                        entityName = "المدخولات",
                        entityId = incomeId,
                        details = "دخل إضافي ($cleanTitle): ${MoneyUtils.format(amount)} إلى ${account.name}"
                    )
                )
                incomeId
            }
            AppResult.Success(id)
        } catch (e: Exception) {
            AppResult.Error(e.message ?: "فشل تسجيل الدخل", e)
        }
    }

    override suspend fun deleteIncome(incomeId: Long): AppResult<Unit> {
        return try {
            db.withTransaction {
                val income = incomeDao.getIncomeById(incomeId)
                    ?: throw IllegalArgumentException("السجل غير موجود")
                if (income.isDeleted) return@withTransaction

                val account = cashDao.getAccountById(income.cashAccountId)
                    ?: throw IllegalArgumentException("الحساب النقدي غير موجود")

                incomeDao.softDeleteIncome(incomeId)
                val newBalance = account.balance - income.amount
                cashDao.updateBalance(income.cashAccountId, -income.amount)
                cashDao.insertTransaction(
                    CashTransactionEntity(
                        cashAccountId = income.cashAccountId,
                        type = CashTransactionType.OUT,
                        source = CashSource.ADJUSTMENT,
                        refId = incomeId,
                        amount = income.amount,
                        balanceAfter = newBalance,
                        notes = "إلغاء دخل إضافي: ${income.title}"
                    )
                )
                auditDao.insertLog(
                    AuditLogEntity(
                        action = "حذف دخل",
                        entityName = "المدخولات",
                        entityId = incomeId,
                        details = "إلغاء دخل (${income.title}): ${MoneyUtils.format(income.amount)}"
                    )
                )
            }
            AppResult.Success(Unit)
        } catch (e: Exception) {
            AppResult.Error(e.message ?: "فشل حذف الدخل", e)
        }
    }
}
