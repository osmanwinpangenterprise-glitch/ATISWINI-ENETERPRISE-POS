package com.example.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers

class AppRepository(private val db: AppDatabase) {
    val productDao = db.productDao()
    val customerDao = db.customerDao()
    val supplierDao = db.supplierDao()
    val saleDao = db.saleDao()
    val momoTxDao = db.momoTxDao()
    val expenseDao = db.expenseDao()
    val debtorDao = db.debtorDao()
    val auditLogDao = db.auditLogDao()

    // Products
    val allProducts: Flow<List<Product>> = productDao.getAllProducts()
    suspend fun insertProduct(product: Product) = productDao.insertProduct(product)
    suspend fun deleteProduct(product: Product) = productDao.deleteProduct(product)
    suspend fun getProductById(id: Int) = productDao.getProductById(id)
    suspend fun getProductByBarcode(barcode: String) = productDao.getProductByBarcode(barcode)
    suspend fun updateProductStock(productId: Int, stock: Int) = productDao.updateStock(productId, stock)

    // Customers
    val allCustomers: Flow<List<Customer>> = customerDao.getAllCustomers()
    suspend fun insertCustomer(customer: Customer) = customerDao.insertCustomer(customer)
    suspend fun deleteCustomer(customer: Customer) = customerDao.deleteCustomer(customer)

    // Suppliers
    val allSuppliers: Flow<List<Supplier>> = supplierDao.getAllSuppliers()
    suspend fun insertSupplier(supplier: Supplier) = supplierDao.insertSupplier(supplier)
    suspend fun deleteSupplier(supplier: Supplier) = supplierDao.deleteSupplier(supplier)

    // Sales
    val allSales: Flow<List<Sale>> = saleDao.getAllSales()
    fun getSaleItems(saleId: Int): Flow<List<SaleItem>> = saleDao.getSaleItems(saleId)

    suspend fun completeSale(
        sale: Sale,
        items: List<SaleItem>,
        updateStock: Boolean = true,
        userName: String = "Cashier"
    ): Long {
        val saleId = saleDao.insertSale(sale).toInt()
        for (item in items) {
            val saleItemWithId = item.copy(saleId = saleId)
            saleDao.insertSaleItem(saleItemWithId)

            if (updateStock) {
                val product = productDao.getProductById(item.productId)
                if (product != null) {
                    val newStock = (product.currentStock - item.quantity).coerceAtLeast(0)
                    productDao.updateStock(product.id, newStock)
                }
            }
        }

        // Add to audit trail
        val details = "Invoice #${sale.invoiceNumber}, Total: GHS ${sale.totalAmount}, Pmt: ${sale.paymentMethod}"
        insertAuditLog(AuditLog(user = userName, action = "POS_SALE", details = details))

        // If credit payment, also insert into Debtors
        if (sale.paymentMethod.equals("Credit Sale", ignoreCase = true) || sale.paymentMethod.equals("Credit", ignoreCase = true)) {
            val debtor = Debtor(
                customerName = sale.customerName,
                customerPhone = sale.customerPhone,
                totalDebt = sale.totalAmount - sale.discount,
                remainingDebt = sale.totalAmount - sale.discount,
                dueDate = System.currentTimeMillis() + (30 * 24 * 60 * 60 * 1000L) // Default 30 days
            )
            debtorDao.insertDebtor(debtor)
        }

        return saleId.toLong()
    }

    suspend fun voidSale(saleId: Int, invoiceNumber: String, userName: String = "Manager") {
        saleDao.deleteSale(saleId)
        saleDao.deleteSaleItems(saleId)
        insertAuditLog(AuditLog(user = userName, action = "VOID_SALE", details = "Voided Sale Invoice #$invoiceNumber"))
    }

    // MoMo Transactions
    val allMoMoTxs: Flow<List<MoMoTx>> = momoTxDao.getAllTransactions()
    suspend fun insertMoMoTx(tx: MoMoTx) {
        momoTxDao.insertTransaction(tx)
        val details = "${tx.type} | ${tx.provider} | GHS ${tx.amount} | Phone: ${tx.customerPhone} | Comm: GHS ${tx.commission}"
        insertAuditLog(AuditLog(user = "MoMo Agent", action = "MOMO_${tx.type}", details = details))
    }
    suspend fun deleteMoMoTx(tx: MoMoTx) = momoTxDao.deleteTransaction(tx)

    // Expenses
    val allExpenses: Flow<List<Expense>> = expenseDao.getAllExpenses()
    suspend fun insertExpense(expense: Expense) {
        expenseDao.insertExpense(expense)
        insertAuditLog(AuditLog(user = "Admin", action = "EXPENSE_LOGGED", details = "${expense.category}: GHS ${expense.amount} - ${expense.description}"))
    }
    suspend fun deleteExpense(expense: Expense) = expenseDao.deleteExpense(expense)

    // Debtors
    val allDebtors: Flow<List<Debtor>> = debtorDao.getAllDebtors()
    suspend fun insertDebtor(debtor: Debtor) = debtorDao.insertDebtor(debtor)
    suspend fun deleteDebtor(debtor: Debtor) = debtorDao.deleteDebtor(debtor)
    suspend fun payDebt(debtorId: Int, amountPaid: Double, remaining: Double, customerName: String) {
        debtorDao.updateRemainingDebt(debtorId, remaining)
        insertAuditLog(AuditLog(user = "Cashier", action = "DEBT_PAYMENT", details = "GHS $amountPaid paid by $customerName. Remaining: GHS $remaining"))
    }

    // Audit logs
    val allAuditLogs: Flow<List<AuditLog>> = auditLogDao.getAllLogs()
    suspend fun insertAuditLog(log: AuditLog) = auditLogDao.insertLog(log)

    suspend fun clearAllData() {
        withContext(Dispatchers.IO) {
            db.clearAllTables()
        }
    }
}
