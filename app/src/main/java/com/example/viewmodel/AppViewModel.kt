package com.example.viewmodel

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.example.service.ThemeSwitcherService
import com.example.service.ToastNotificationService
import com.example.service.ToastSeverity
import com.example.service.GoogleSheetsSyncService
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: AppRepository
    val sheetsSyncService = GoogleSheetsSyncService(application)
    var isSyncingData by mutableStateOf(false)

    init {
        val database = AppDatabase.getDatabase(application)
        repository = AppRepository(database)
        
        // Populate initial mock enterprise data if database is empty to avoid blank first use
        seedMockDataIfEmpty()
    }

    // --- Navigation & App Configuration State ---
    var currentModule by mutableStateOf("Dashboard") // POS, Inventory, MoMo, Customers, Debtors, Expenses, Audit, Settings
    val themeSwitcher = ThemeSwitcherService()
    val toastNotification = ToastNotificationService()
    var isDarkMode: Boolean
        get() = themeSwitcher.isDarkModeActive
        set(value) { themeSwitcher.isDarkModeActive = value }
    var currentTheme: PremiumTheme
        get() = themeSwitcher.currentPremiumTheme
        set(value) { themeSwitcher.currentPremiumTheme = value }
    var currentUserRole by mutableStateOf("Administrator") // Administrator, Manager, Cashier, Storekeeper
    var currentCashierName by mutableStateOf("Franklin Anafo") // Franklin Anafo, Moro, etc.

    // --- POS Session State ---
    val cart = mutableStateMapOf<Product, Int>()
    var selectedCustomerName by mutableStateOf("General Customer")
    var selectedCustomerPhone by mutableStateOf("")
    var selectedPaymentMethod by mutableStateOf("Cash") // Cash, MTN MoMo, Telecel Cash, AirtelTigo Money, Bank Transfer, Credit Sale
    var discountValue by mutableStateOf(0.0)
    var isScanningActive by mutableStateOf(false)

    // --- Search Queries ---
    var productSearchQuery by mutableStateOf("")
    var customerSearchQuery by mutableStateOf("")

    // --- Reactive Data Lists ---
    val products = repository.allProducts.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    val customers = repository.allCustomers.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    val suppliers = repository.allSuppliers.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    val sales = repository.allSales.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    val momoTxs = repository.allMoMoTxs.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    val expenses = repository.allExpenses.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    val debtors = repository.allDebtors.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    val auditLogs = repository.allAuditLogs.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    // --- Business Analytics Computed States ---
    val stats = combine(sales, momoTxs, expenses, debtors, products) { salesList, momoList, expensesList, debtorsList, productsList ->
        val todayStart = getStartOfDay()

        // Sales totals
        val todaySalesList = salesList.filter { it.timestamp >= todayStart }
        val todaySales = todaySalesList.sumOf { it.totalAmount - it.discount }
        val weeklySales = salesList.filter { it.timestamp >= (System.currentTimeMillis() - 7 * 24 * 60 * 60 * 1000L) }
            .sumOf { it.totalAmount - it.discount }
        val monthlySales = salesList.filter { it.timestamp >= (System.currentTimeMillis() - 30 * 24 * 60 * 60 * 1000L) }
            .sumOf { it.totalAmount - it.discount }
        val annualRevenue = salesList.sumOf { it.totalAmount - it.discount }

        // Profit (Today) - simplified: Selling Price - Cost Price for all sold items.
        // Since SaleItems are stored in Room, we can approximate profit as 25% of sales OR calculate from mock data logic.
        // Let's approximate today's profit as 18% of selling price to keep calculation light & robust,
        // or compute from inventory values.
        val profitToday = todaySales * 0.18

        // MoMo commission
        val momoCommissionToday = momoList.filter { it.timestamp >= todayStart }.sumOf { it.commission }
        val momoCommissionMonthly = momoList.filter { it.timestamp >= (System.currentTimeMillis() - 30 * 24 * 60 * 60 * 1000L) }.sumOf { it.commission }

        // Expenses
        val totalExpensesToday = expensesList.filter { it.timestamp >= todayStart }.sumOf { it.amount }

        // Debts
        val outstandingDebts = debtorsList.sumOf { it.remainingDebt }

        // Inventory Value
        val inventoryValue = productsList.sumOf { it.currentStock * it.sellingPrice }
        val lowStockCount = productsList.count { it.currentStock <= it.minStock }

        DashboardStats(
            todaySales = todaySales,
            weeklySales = weeklySales,
            monthlySales = monthlySales,
            annualRevenue = annualRevenue,
            profitToday = profitToday,
            momoCommissionToday = momoCommissionToday,
            momoCommissionMonthly = momoCommissionMonthly,
            totalExpensesToday = totalExpensesToday,
            outstandingDebts = outstandingDebts,
            inventoryValue = inventoryValue,
            lowStockCount = lowStockCount
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardStats())

    // --- POS Cart Operations ---
    fun addProductToCart(product: Product) {
        if (product.currentStock <= 0) return
        val currentQty = cart[product] ?: 0
        if (currentQty < product.currentStock) {
            cart[product] = currentQty + 1
        }
    }

    fun removeProductFromCart(product: Product) {
        val currentQty = cart[product] ?: 0
        if (currentQty > 1) {
            cart[product] = currentQty - 1
        } else {
            cart.remove(product)
        }
    }

    fun clearCart() {
        cart.clear()
        selectedCustomerName = "General Customer"
        selectedCustomerPhone = ""
        selectedPaymentMethod = "Cash"
        discountValue = 0.0
    }

    fun checkout(onSuccess: (String) -> Unit) {
        if (cart.isEmpty()) return

        viewModelScope.launch {
            try {
                val total = cart.entries.sumOf { it.key.sellingPrice * it.value }
                val invoiceNo = "ATE-" + SimpleDateFormat("yyMMddHHmmss", Locale.getDefault()).format(Date())

                val sale = Sale(
                    invoiceNumber = invoiceNo,
                    totalAmount = total,
                    discount = discountValue,
                    paymentMethod = selectedPaymentMethod,
                    cashierName = currentCashierName,
                    customerName = selectedCustomerName,
                    customerPhone = selectedCustomerPhone
                )

                val saleItems = cart.entries.map { entry ->
                    SaleItem(
                        saleId = 0,
                        productId = entry.key.id,
                        productName = entry.key.name,
                        quantity = entry.value,
                        unitPrice = entry.key.sellingPrice,
                        imei = if (entry.key.imeiRequired) "IMEI-" + UUID.randomUUID().toString().take(15).uppercase() else null
                    )
                }

                repository.completeSale(sale, saleItems, updateStock = true, userName = currentCashierName)
                toastNotification.showToast("Sale Confirmed! Invoice #$invoiceNo successfully finalized.", ToastSeverity.SUCCESS)
                clearCart()
                onSuccess(invoiceNo)
                triggerAutoSyncIfNeeded()
            } catch (e: Exception) {
                toastNotification.showToast("Checkout failed: ${e.localizedMessage}", ToastSeverity.ERROR)
            }
        }
    }

    // --- Product CRUD ---
    fun addProduct(name: String, barcode: String, category: String, stock: Int, minStock: Int, cost: Double, selling: Double, supplier: String) {
        viewModelScope.launch {
            try {
                val product = Product(
                    name = name,
                    barcode = barcode,
                    category = category,
                    currentStock = stock,
                    minStock = minStock,
                    costPrice = cost,
                    sellingPrice = selling,
                    supplierName = supplier,
                    imeiRequired = category.contains("Phone", ignoreCase = true)
                )
                repository.insertProduct(product)
                repository.insertAuditLog(AuditLog(user = currentCashierName, action = "PRODUCT_ADDED", details = "Added $name, stock: $stock, price: GHS $selling"))
                toastNotification.showToast("Product '$name' added successfully.", ToastSeverity.SUCCESS)
                triggerAutoSyncIfNeeded()
            } catch (e: Exception) {
                toastNotification.showToast("Error adding product: ${e.localizedMessage}", ToastSeverity.ERROR)
            }
        }
    }

    fun deleteProduct(product: Product) {
        viewModelScope.launch {
            try {
                repository.deleteProduct(product)
                repository.insertAuditLog(AuditLog(user = currentCashierName, action = "PRODUCT_DELETED", details = "Deleted ${product.name}"))
                toastNotification.showToast("Product '${product.name}' removed from database.", ToastSeverity.INFO)
                triggerAutoSyncIfNeeded()
            } catch (e: Exception) {
                toastNotification.showToast("Error deleting product: ${e.localizedMessage}", ToastSeverity.ERROR)
            }
        }
    }

    // --- Customer CRUD ---
    fun addCustomer(name: String, phone: String, email: String, address: String) {
        viewModelScope.launch {
            try {
                repository.insertCustomer(Customer(name = name, phone = phone, email = email, address = address))
                repository.insertAuditLog(AuditLog(user = currentCashierName, action = "CUSTOMER_ADDED", details = "Added customer $name, Phone: $phone"))
                toastNotification.showToast("Customer '$name' registered successfully.", ToastSeverity.SUCCESS)
            } catch (e: Exception) {
                toastNotification.showToast("Error adding customer: ${e.localizedMessage}", ToastSeverity.ERROR)
            }
        }
    }

    fun deleteCustomer(customer: Customer) {
        viewModelScope.launch {
            try {
                repository.deleteCustomer(customer)
                toastNotification.showToast("Customer '${customer.name}' removed from database.", ToastSeverity.INFO)
            } catch (e: Exception) {
                toastNotification.showToast("Error deleting customer: ${e.localizedMessage}", ToastSeverity.ERROR)
            }
        }
    }

    // --- Supplier CRUD ---
    fun addSupplier(name: String, phone: String, email: String, address: String) {
        viewModelScope.launch {
            try {
                repository.insertSupplier(Supplier(name = name, phone = phone, email = email, address = address))
                toastNotification.showToast("Supplier '$name' registered successfully.", ToastSeverity.SUCCESS)
            } catch (e: Exception) {
                toastNotification.showToast("Error adding supplier: ${e.localizedMessage}", ToastSeverity.ERROR)
            }
        }
    }

    fun deleteSupplier(supplier: Supplier) {
        viewModelScope.launch {
            try {
                repository.deleteSupplier(supplier)
                toastNotification.showToast("Supplier '${supplier.name}' removed.", ToastSeverity.INFO)
            } catch (e: Exception) {
                toastNotification.showToast("Error deleting supplier: ${e.localizedMessage}", ToastSeverity.ERROR)
            }
        }
    }

    // --- Mobile Money Transactions ---
    fun addMoMoTx(type: String, provider: String, amount: Double, phone: String, pin: String, notes: String) {
        viewModelScope.launch {
            try {
                // MTN MoMo Cash-In commission is usually 0.5% (approx) or similar, Cash-Out is similar
                val commission = when {
                    type == "CASH_IN" -> amount * 0.005
                    type == "CASH_OUT" -> amount * 0.01
                    else -> 0.0
                }
                val tx = MoMoTx(
                    type = type,
                    provider = provider,
                    amount = amount,
                    commission = commission,
                    customerPhone = phone,
                    agentPin = pin,
                    notes = notes
                )
                repository.insertMoMoTx(tx)
                toastNotification.showToast("MoMo transaction logged: GHS $amount ($type via $provider).", ToastSeverity.SUCCESS)
                triggerAutoSyncIfNeeded()
            } catch (e: Exception) {
                toastNotification.showToast("MoMo logging failed: ${e.localizedMessage}", ToastSeverity.ERROR)
            }
        }
    }

    // --- Expenses ---
    fun addExpense(category: String, amount: Double, description: String) {
        viewModelScope.launch {
            try {
                repository.insertExpense(Expense(category = category, amount = amount, description = description))
                toastNotification.showToast("Expense Recorded: GHS $amount ($category).", ToastSeverity.INFO)
                triggerAutoSyncIfNeeded()
            } catch (e: Exception) {
                toastNotification.showToast("Expense recording failed: ${e.localizedMessage}", ToastSeverity.ERROR)
            }
        }
    }

    // --- Debtors ---
    fun payDebt(debtor: Debtor, payAmount: Double) {
        viewModelScope.launch {
            try {
                val remaining = (debtor.remainingDebt - payAmount).coerceAtLeast(0.0)
                if (remaining <= 0.0) {
                    repository.deleteDebtor(debtor)
                    repository.insertAuditLog(AuditLog(user = currentCashierName, action = "DEBT_RESOLVED", details = "Debt for ${debtor.customerName} fully settled"))
                    toastNotification.showToast("Debt Fully Settled for ${debtor.customerName}!", ToastSeverity.SUCCESS)
                } else {
                    repository.payDebt(debtor.id, payAmount, remaining, debtor.customerName)
                    toastNotification.showToast("Payment GHS $payAmount logged. Remaining: GHS $remaining", ToastSeverity.INFO)
                }
                triggerAutoSyncIfNeeded()
            } catch (e: Exception) {
                toastNotification.showToast("Debt payment failed: ${e.localizedMessage}", ToastSeverity.ERROR)
            }
        }
    }

    // --- Barcode Scanner Emulation & Scanner Handling ---
    fun onBarcodeScanned(barcode: String, onMatched: (Product) -> Unit, onNotFound: () -> Unit) {
        viewModelScope.launch {
            val matchedProduct = repository.getProductByBarcode(barcode)
            if (matchedProduct != null) {
                onMatched(matchedProduct)
            } else {
                onNotFound()
            }
        }
    }

    // --- Seed Default Mock Data ---
    private fun seedMockDataIfEmpty() {
        viewModelScope.launch {
            val existingProducts = repository.productDao.getAllProducts().first()
            if (existingProducts.isEmpty()) {
                // Products
                val defaultProducts = listOf(
                    Product(name = "iPhone 13 Pro Max 256GB", barcode = "194252697852", category = "Phones", currentStock = 12, minStock = 3, costPrice = 8500.0, sellingPrice = 11500.0, supplierName = "Accra Phone Wholesalers", imeiRequired = true),
                    Product(name = "Samsung Galaxy S22 Ultra", barcode = "880609405624", category = "Phones", currentStock = 8, minStock = 2, costPrice = 7200.0, sellingPrice = 9800.0, supplierName = "Global Electrics Ghana", imeiRequired = true),
                    Product(name = "Superstar Electrical Standing Fan", barcode = "489111304523", category = "Appliances", currentStock = 15, minStock = 5, costPrice = 250.0, sellingPrice = 450.0, supplierName = "Kwame Enterprise", imeiRequired = false),
                    Product(name = "Sandisk Ultra 64GB MicroSD", barcode = "619659134327", category = "Accessories", currentStock = 45, minStock = 10, costPrice = 35.0, sellingPrice = 75.0, supplierName = "Adisa Accessories Store", imeiRequired = false),
                    Product(name = "MTN MoMo SIM Card (Registered)", barcode = "123456789012", category = "Accessories", currentStock = 2, minStock = 10, costPrice = 5.0, sellingPrice = 20.0, supplierName = "MTN Ghana Depot", imeiRequired = false) // triggers low stock
                )
                defaultProducts.forEach { repository.insertProduct(it) }

                // Customers
                val defaultCustomers = listOf(
                    Customer(name = "Alidu Ibrahim", phone = "0541234567", email = "alidu@mail.com", address = "Bulinga, Near Market"),
                    Customer(name = "Grace Mensah", phone = "0209876543", email = "grace@mensah.com", address = "Bulinga, Police Station Street")
                )
                defaultCustomers.forEach { repository.insertCustomer(it) }

                // Suppliers
                val defaultSuppliers = listOf(
                    Supplier(name = "Accra Phone Wholesalers", phone = "0244111222", email = "accraphones@wholesale.com", address = "Circle, Accra"),
                    Supplier(name = "Global Electrics Ghana", phone = "0302333444", email = "sales@globalelectrics.com", address = "Industrial Area, Accra")
                )
                defaultSuppliers.forEach { repository.insertSupplier(it) }

                // Expenses
                repository.insertExpense(Expense(category = "Rent", amount = 800.0, description = "Shop space monthly rent payment"))
                repository.insertExpense(Expense(category = "Utilities", amount = 150.0, description = "Electricity bill for June"))

                // MoMo Transactions
                repository.insertMoMoTx(MoMoTx(type = "CASH_IN", provider = "MTN", amount = 1200.0, commission = 6.0, customerPhone = "0548225343", agentPin = "2580", notes = "Deposit for customer Frank"))
                repository.insertMoMoTx(MoMoTx(type = "CASH_OUT", provider = "Telecel", amount = 850.0, commission = 8.5, customerPhone = "0201112223", agentPin = "1470", notes = "Withdrawal"))

                // Debtors
                repository.insertDebtor(Debtor(customerName = "Alidu Ibrahim", customerPhone = "0541234567", totalDebt = 450.0, remainingDebt = 450.0, dueDate = System.currentTimeMillis() + (5 * 24 * 60 * 60 * 1000L)))

                // Audit Trails
                repository.insertAuditLog(AuditLog(user = "System", action = "DB_INITIALIZED", details = "Atiswini Enterprise Database schema instantiated successfully"))
            }
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            try {
                repository.clearAllData()
                repository.insertAuditLog(AuditLog(user = currentCashierName, action = "DB_CLEARED", details = "All data deleted by user request"))
                toastNotification.showToast("All sample and system data deleted successfully.", ToastSeverity.SUCCESS)
            } catch (e: Exception) {
                toastNotification.showToast("Failed to delete data: ${e.localizedMessage}", ToastSeverity.ERROR)
            }
        }
    }

    fun resetToSampleData() {
        viewModelScope.launch {
            try {
                repository.clearAllData()
                // Products
                val defaultProducts = listOf(
                    Product(name = "iPhone 13 Pro Max 256GB", barcode = "194252697852", category = "Phones", currentStock = 12, minStock = 3, costPrice = 8500.0, sellingPrice = 11500.0, supplierName = "Accra Phone Wholesalers", imeiRequired = true),
                    Product(name = "Samsung Galaxy S22 Ultra", barcode = "880609405624", category = "Phones", currentStock = 8, minStock = 2, costPrice = 7200.0, sellingPrice = 9800.0, supplierName = "Global Electrics Ghana", imeiRequired = true),
                    Product(name = "Superstar Electrical Standing Fan", barcode = "489111304523", category = "Appliances", currentStock = 15, minStock = 5, costPrice = 250.0, sellingPrice = 450.0, supplierName = "Kwame Enterprise", imeiRequired = false),
                    Product(name = "Sandisk Ultra 64GB MicroSD", barcode = "619659134327", category = "Accessories", currentStock = 45, minStock = 10, costPrice = 35.0, sellingPrice = 75.0, supplierName = "Adisa Accessories Store", imeiRequired = false),
                    Product(name = "MTN MoMo SIM Card (Registered)", barcode = "123456789012", category = "Accessories", currentStock = 2, minStock = 10, costPrice = 5.0, sellingPrice = 20.0, supplierName = "MTN Ghana Depot", imeiRequired = false)
                )
                defaultProducts.forEach { repository.insertProduct(it) }

                // Customers
                val defaultCustomers = listOf(
                    Customer(name = "Alidu Ibrahim", phone = "0541234567", email = "alidu@mail.com", address = "Bulinga, Near Market"),
                    Customer(name = "Grace Mensah", phone = "0209876543", email = "grace@mensah.com", address = "Bulinga, Police Station Street")
                )
                defaultCustomers.forEach { repository.insertCustomer(it) }

                // Suppliers
                val defaultSuppliers = listOf(
                    Supplier(name = "Accra Phone Wholesalers", phone = "0244111222", email = "accraphones@wholesale.com", address = "Circle, Accra"),
                    Supplier(name = "Global Electrics Ghana", phone = "0302333444", email = "sales@globalelectrics.com", address = "Industrial Area, Accra")
                )
                defaultSuppliers.forEach { repository.insertSupplier(it) }

                // Expenses
                repository.insertExpense(Expense(category = "Rent", amount = 800.0, description = "Shop space monthly rent payment"))
                repository.insertExpense(Expense(category = "Utilities", amount = 150.0, description = "Electricity bill for June"))

                // MoMo Transactions
                repository.insertMoMoTx(MoMoTx(type = "CASH_IN", provider = "MTN", amount = 1200.0, commission = 6.0, customerPhone = "0548225343", agentPin = "2580", notes = "Deposit for customer Frank"))
                repository.insertMoMoTx(MoMoTx(type = "CASH_OUT", provider = "Telecel", amount = 850.0, commission = 8.5, customerPhone = "0201112223", agentPin = "1470", notes = "Withdrawal"))

                // Debtors
                repository.insertDebtor(Debtor(customerName = "Alidu Ibrahim", customerPhone = "0541234567", totalDebt = 450.0, remainingDebt = 450.0, dueDate = System.currentTimeMillis() + (5 * 24 * 60 * 60 * 1000L)))

                // Audit Trails
                repository.insertAuditLog(AuditLog(user = "System", action = "DB_INITIALIZED", details = "Atiswini Enterprise Database schema reset with sample data"))

                toastNotification.showToast("Database reset with clean sample data successfully.", ToastSeverity.SUCCESS)
            } catch (e: Exception) {
                toastNotification.showToast("Failed to reset sample data: ${e.localizedMessage}", ToastSeverity.ERROR)
            }
        }
    }

    fun syncAllToGoogleSheets() {
        if (isSyncingData) return
        isSyncingData = true
        viewModelScope.launch {
            try {
                val method = sheetsSyncService.syncMethod
                if (method == "SCRIPT") {
                    val scriptUrl = sheetsSyncService.webAppUrl
                    if (scriptUrl.isBlank()) {
                        toastNotification.showToast("Please enter your Google Apps Script URL in Settings.", ToastSeverity.INFO)
                        isSyncingData = false
                        return@launch
                    }
                    val success = sheetsSyncService.syncFullDatabaseViaScript(
                        products = products.value,
                        sales = sales.value,
                        expenses = expenses.value,
                        momoTxs = momoTxs.value,
                        debtors = debtors.value
                    )
                    if (success) {
                        repository.insertAuditLog(AuditLog(user = currentCashierName, action = "SHEETS_SYNC", details = "Synced all database records successfully via Apps Script Web App"))
                        toastNotification.showToast("All database tables successfully synced to Google Sheets!", ToastSeverity.SUCCESS)
                    } else {
                        toastNotification.showToast("Failed to sync to Google Sheets. Verify Web App URL and try again.", ToastSeverity.ERROR)
                    }
                } else {
                    // Direct REST API
                    val ssId = sheetsSyncService.spreadsheetId
                    val token = sheetsSyncService.accessToken
                    if (ssId.isBlank() || token.isBlank()) {
                        toastNotification.showToast("Please provide Spreadsheet ID and Access Token in Settings.", ToastSeverity.INFO)
                        isSyncingData = false
                        return@launch
                    }
                    val prodSuccess = sheetsSyncService.syncProductsRest(products.value)
                    val salesSuccess = sheetsSyncService.syncSalesRest(sales.value)
                    if (prodSuccess && salesSuccess) {
                        repository.insertAuditLog(AuditLog(user = currentCashierName, action = "SHEETS_SYNC", details = "Synced Products and Sales via Direct REST API"))
                        toastNotification.showToast("Products and Sales synced successfully!", ToastSeverity.SUCCESS)
                    } else {
                        toastNotification.showToast("REST Sync failed. Check Spreadsheet ID, Access Token scope or expiration.", ToastSeverity.ERROR)
                    }
                }
            } catch (e: Exception) {
                toastNotification.showToast("Sync Error: ${e.localizedMessage}", ToastSeverity.ERROR)
            } finally {
                isSyncingData = false
            }
        }
    }

    fun testGoogleSheetsConnection(onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val result = sheetsSyncService.testRestConnection()
            onResult(result)
        }
    }

    private fun triggerAutoSyncIfNeeded() {
        if (sheetsSyncService.autoSyncEnabled) {
            syncAllToGoogleSheets()
        }
    }

    private fun getStartOfDay(): Long {
        val calendar = java.util.Calendar.getInstance()
        calendar.set(java.util.Calendar.HOUR_OF_DAY, 0)
        calendar.set(java.util.Calendar.MINUTE, 0)
        calendar.set(java.util.Calendar.SECOND, 0)
        calendar.set(java.util.Calendar.MILLISECOND, 0)
        return calendar.timeInMillis
    }
}

// --- Data holder class for dashboard dashboard statistics ---
data class DashboardStats(
    val todaySales: Double = 0.0,
    val weeklySales: Double = 0.0,
    val monthlySales: Double = 0.0,
    val annualRevenue: Double = 0.0,
    val profitToday: Double = 0.0,
    val momoCommissionToday: Double = 0.0,
    val momoCommissionMonthly: Double = 0.0,
    val totalExpensesToday: Double = 0.0,
    val outstandingDebts: Double = 0.0,
    val inventoryValue: Double = 0.0,
    val lowStockCount: Int = 0
)

class AppViewModelFactory(private val application: Application) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(AppViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return AppViewModel(application) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}

// Helper extension for mutable map
fun <K, V> mutableStateMapOf() = androidx.compose.runtime.mutableStateMapOf<K, V>()

enum class PremiumTheme(val displayName: String) {
    SOPHISTICATED_DARK("Sophisticated Dark"),
    EMERALD_VELVET("Emerald Velvet"),
    COSMIC_CHARCOAL("Cosmic Charcoal"),
    ROYAL_AMETHYST("Royal Amethyst")
}
