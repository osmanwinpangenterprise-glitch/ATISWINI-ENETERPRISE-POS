package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "products")
data class Product(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val barcode: String = "",
    val category: String = "Accessories", // Phones, Accessories, Appliances, MoMo
    val currentStock: Int = 0,
    val minStock: Int = 5,
    val costPrice: Double = 0.0,
    val sellingPrice: Double = 0.0,
    val supplierName: String = "",
    val imageUrl: String? = null,
    val imeiRequired: Boolean = false
)

@Entity(tableName = "customers")
data class Customer(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val phone: String = "",
    val email: String = "",
    val address: String = "",
    val loyaltyPoints: Int = 0,
    val outstandingBalance: Double = 0.0
)

@Entity(tableName = "suppliers")
data class Supplier(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val phone: String = "",
    val email: String = "",
    val address: String = ""
)

@Entity(tableName = "sales")
data class Sale(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val invoiceNumber: String,
    val timestamp: Long = System.currentTimeMillis(),
    val totalAmount: Double,
    val discount: Double = 0.0,
    val paymentMethod: String = "Cash", // Cash, MTN MoMo, Telecel Cash, AirtelTigo, Bank, Credit
    val cashierName: String = "Cashier",
    val customerName: String = "General Customer",
    val customerPhone: String = ""
)

@Entity(tableName = "sale_items")
data class SaleItem(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val saleId: Int,
    val productId: Int,
    val productName: String,
    val quantity: Int,
    val unitPrice: Double,
    val imei: String? = null // Warranty tracking
)

@Entity(tableName = "momo_transactions")
data class MoMoTx(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val type: String, // CASH_IN, CASH_OUT
    val provider: String, // MTN, Telecel, AirtelTigo
    val amount: Double,
    val commission: Double = 0.0,
    val customerPhone: String = "",
    val agentPin: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val notes: String = ""
)

@Entity(tableName = "expenses")
data class Expense(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val category: String, // Rent, Utilities, Transport, Salaries, Others
    val amount: Double,
    val description: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "debtors")
data class Debtor(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val customerName: String,
    val customerPhone: String = "",
    val totalDebt: Double,
    val remainingDebt: Double,
    val dueDate: Long,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "audit_logs")
data class AuditLog(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val user: String,
    val action: String,
    val details: String
)
