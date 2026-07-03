package com.example.service

import android.content.Context
import android.util.Log
import com.example.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class GoogleSheetsSyncService(private val context: Context) {
    private val client = OkHttpClient()
    private val prefs = context.getSharedPreferences("atiswini_sheets_sync_prefs", Context.MODE_PRIVATE)

    var spreadsheetId: String
        get() = prefs.getString("spreadsheet_id", "") ?: ""
        set(value) = prefs.edit().putString("spreadsheet_id", value).apply()

    var accessToken: String
        get() = prefs.getString("access_token", "") ?: ""
        set(value) = prefs.edit().putString("access_token", value).apply()

    var webAppUrl: String
        get() = prefs.getString("web_app_url", "") ?: ""
        set(value) = prefs.edit().putString("web_app_url", value).apply()

    var syncMethod: String
        get() = prefs.getString("sync_method", "SCRIPT") ?: "SCRIPT" // "REST" or "SCRIPT"
        set(value) = prefs.edit().putString("sync_method", value).apply()

    var autoSyncEnabled: Boolean
        get() = prefs.getBoolean("auto_sync_enabled", false)
        set(value) = prefs.edit().putBoolean("auto_sync_enabled", value).apply()

    var lastSyncTime: Long
        get() = prefs.getLong("last_sync_time", 0L)
        set(value) = prefs.edit().putLong("last_sync_time", value).apply()

    // Test the direct REST connection using the Spreadsheet ID and Access Token
    suspend fun testRestConnection(): Boolean {
        if (spreadsheetId.isBlank() || accessToken.isBlank()) return false
        return withContext(Dispatchers.IO) {
            try {
                val request = Request.Builder()
                    .url("https://sheets.googleapis.com/v4/spreadsheets/$spreadsheetId")
                    .addHeader("Authorization", "Bearer $accessToken")
                    .build()
                client.newCall(request).execute().use { response ->
                    response.isSuccessful
                }
            } catch (e: Exception) {
                Log.e("SheetsSync", "REST test failed", e)
                false
            }
        }
    }

    // Direct REST API Sync of Products
    suspend fun syncProductsRest(products: List<Product>): Boolean {
        if (spreadsheetId.isBlank() || accessToken.isBlank()) return false
        return withContext(Dispatchers.IO) {
            try {
                // First clear Products sheet or create it
                val range = "Products!A1:J1000"
                
                // Prepare Headers and Data
                val valuesArray = JSONArray()
                valuesArray.put(JSONArray(listOf(
                    "Product ID", "Name", "Barcode", "Category", 
                    "Stock", "Min Stock", "Cost Price (GHS)", 
                    "Selling Price (GHS)", "Supplier", "IMEI Required"
                )))
                
                products.forEach { p ->
                    valuesArray.put(JSONArray(listOf(
                        p.id.toString(),
                        p.name,
                        p.barcode,
                        p.category,
                        p.currentStock.toString(),
                        p.minStock.toString(),
                        p.costPrice.toString(),
                        p.sellingPrice.toString(),
                        p.supplierName,
                        if (p.imeiRequired) "Yes" else "No"
                    )))
                }

                // Update range
                val bodyJson = JSONObject()
                bodyJson.put("values", valuesArray)

                val mediaType = "application/json; charset=utf-8".toMediaType()
                val requestBody = bodyJson.toString().toRequestBody(mediaType)

                val request = Request.Builder()
                    .url("https://sheets.googleapis.com/v4/spreadsheets/$spreadsheetId/values/$range?valueInputOption=USER_ENTERED")
                    .put(requestBody)
                    .addHeader("Authorization", "Bearer $accessToken")
                    .build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        Log.e("SheetsSync", "Failed to sync products: ${response.code} ${response.message}")
                    }
                    response.isSuccessful
                }
            } catch (e: Exception) {
                Log.e("SheetsSync", "Error in syncProductsRest", e)
                false
            }
        }
    }

    // Direct REST API Sync of Sales
    suspend fun syncSalesRest(sales: List<Sale>): Boolean {
        if (spreadsheetId.isBlank() || accessToken.isBlank()) return false
        return withContext(Dispatchers.IO) {
            try {
                val range = "Sales!A1:H1000"
                val valuesArray = JSONArray()
                valuesArray.put(JSONArray(listOf(
                    "Invoice #", "Date", "Customer Name", "Customer Phone", 
                    "Total Amount (GHS)", "Discount (GHS)", "Payment Method", "Cashier"
                )))
                
                val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
                sales.forEach { s ->
                    valuesArray.put(JSONArray(listOf(
                        s.invoiceNumber,
                        sdf.format(Date(s.timestamp)),
                        s.customerName,
                        s.customerPhone ?: "N/A",
                        s.totalAmount.toString(),
                        s.discount.toString(),
                        s.paymentMethod,
                        s.cashierName
                    )))
                }

                val bodyJson = JSONObject()
                bodyJson.put("values", valuesArray)

                val mediaType = "application/json; charset=utf-8".toMediaType()
                val requestBody = bodyJson.toString().toRequestBody(mediaType)

                val request = Request.Builder()
                    .url("https://sheets.googleapis.com/v4/spreadsheets/$spreadsheetId/values/$range?valueInputOption=USER_ENTERED")
                    .put(requestBody)
                    .addHeader("Authorization", "Bearer $accessToken")
                    .build()

                client.newCall(request).execute().use { response ->
                    response.isSuccessful
                }
            } catch (e: Exception) {
                Log.e("SheetsSync", "Error in syncSalesRest", e)
                false
            }
        }
    }

    // Universal full sync using Google Apps Script Web App (Most robust)
    suspend fun syncFullDatabaseViaScript(
        products: List<Product>,
        sales: List<Sale>,
        expenses: List<Expense>,
        momoTxs: List<MoMoTx>,
        debtors: List<Debtor>
    ): Boolean {
        if (webAppUrl.isBlank()) return false
        return withContext(Dispatchers.IO) {
            try {
                val dataObj = JSONObject()
                
                // Products Array
                val productsArr = JSONArray()
                products.forEach { p ->
                    productsArr.put(JSONObject().apply {
                        put("id", p.id)
                        put("name", p.name)
                        put("barcode", p.barcode)
                        put("category", p.category)
                        put("stock", p.currentStock)
                        put("minStock", p.minStock)
                        put("cost", p.costPrice)
                        put("selling", p.sellingPrice)
                        put("supplier", p.supplierName)
                        put("imeiRequired", p.imeiRequired)
                    })
                }
                dataObj.put("products", productsArr)

                // Sales Array
                val salesArr = JSONArray()
                val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
                sales.forEach { s ->
                    salesArr.put(JSONObject().apply {
                        put("invoice", s.invoiceNumber)
                        put("date", sdf.format(Date(s.timestamp)))
                        put("customer", s.customerName)
                        put("phone", s.customerPhone ?: "N/A")
                        put("total", s.totalAmount)
                        put("discount", s.discount)
                        put("payment", s.paymentMethod)
                        put("cashier", s.cashierName)
                    })
                }
                dataObj.put("sales", salesArr)

                // Expenses Array
                val expensesArr = JSONArray()
                expenses.forEach { e ->
                    expensesArr.put(JSONObject().apply {
                        put("id", e.id)
                        put("date", sdf.format(Date(e.timestamp)))
                        put("category", e.category)
                        put("amount", e.amount)
                        put("description", e.description)
                    })
                }
                dataObj.put("expenses", expensesArr)

                // MoMo Transactions Array
                val momoArr = JSONArray()
                momoTxs.forEach { m ->
                    momoArr.put(JSONObject().apply {
                        put("id", m.id)
                        put("date", sdf.format(Date(m.timestamp)))
                        put("type", m.type)
                        put("provider", m.provider)
                        put("amount", m.amount)
                        put("commission", m.commission)
                        put("phone", m.customerPhone)
                        put("notes", m.notes)
                    })
                }
                dataObj.put("momoTxs", momoArr)

                // Debtors Array
                val debtorsArr = JSONArray()
                debtors.forEach { d ->
                    debtorsArr.put(JSONObject().apply {
                        put("id", d.id)
                        put("customerName", d.customerName)
                        put("customerPhone", d.customerPhone)
                        put("totalDebt", d.totalDebt)
                        put("remainingDebt", d.remainingDebt)
                        put("dueDate", sdf.format(Date(d.dueDate)))
                    })
                }
                dataObj.put("debtors", debtorsArr)

                val mediaType = "application/json; charset=utf-8".toMediaType()
                val requestBody = dataObj.toString().toRequestBody(mediaType)

                val request = Request.Builder()
                    .url(webAppUrl)
                    .post(requestBody)
                    .build()

                client.newCall(request).execute().use { response ->
                    val isOK = response.isSuccessful
                    if (isOK) {
                        lastSyncTime = System.currentTimeMillis()
                    } else {
                        Log.e("SheetsSync", "Script Sync returned code: ${response.code} body: ${response.body?.string()}")
                    }
                    isOK
                }
            } catch (e: Exception) {
                Log.e("SheetsSync", "Apps script sync failed", e)
                false
            }
        }
    }

    // Returns a copyable Google Apps Script block that sets up custom worksheets perfectly
    fun getAppsScriptTemplate(): String {
        return """
function doPost(e) {
  try {
    var payload = JSON.parse(e.postData.contents);
    var ss = SpreadsheetApp.getActiveSpreadsheet();
    
    // Helper function to prepare sheets with headers & styling
    function setupSheet(sheetName, headers, color) {
      var sheet = ss.getSheetByName(sheetName);
      if (!sheet) {
        sheet = ss.insertSheet(sheetName);
      }
      sheet.clear();
      
      // Add and style headers
      sheet.appendRow(headers);
      var headerRange = sheet.getRange(1, 1, 1, headers.length);
      headerRange.setBackground(color);
      headerRange.setFontColor('#FFFFFF');
      headerRange.setFontWeight('bold');
      headerRange.setHorizontalAlignment('center');
      sheet.setFrozenRows(1);
      
      return sheet;
    }

    // 1. Products Sheet
    if (payload.products) {
      var sheet = setupSheet('Products', [
        'Product ID', 'Name', 'Barcode', 'Category', 
        'Stock', 'Min Stock', 'Cost Price (GHS)', 
        'Selling Price (GHS)', 'Supplier', 'IMEI Required'
      ], '#0F5132'); // Forest Green
      
      payload.products.forEach(function(p) {
        sheet.appendRow([
          p.id, p.name, p.barcode, p.category, 
          p.stock, p.minStock, p.cost, p.selling, 
          p.supplier, p.imeiRequired ? 'Yes' : 'No'
        ]);
      });
      sheet.autoResizeColumns(1, 10);
    }

    // 2. Sales Sheet
    if (payload.sales) {
      var sheet = setupSheet('Sales', [
        'Invoice Number', 'Date', 'Customer Name', 'Customer Phone', 
        'Total (GHS)', 'Discount (GHS)', 'Payment Method', 'Cashier Name'
      ], '#0D6EFD'); // Royal Blue
      
      payload.sales.forEach(function(s) {
        sheet.appendRow([
          s.invoice, s.date, s.customer, s.phone, 
          s.total, s.discount, s.payment, s.cashier
        ]);
      });
      sheet.autoResizeColumns(1, 8);
    }

    // 3. Expenses Sheet
    if (payload.expenses) {
      var sheet = setupSheet('Expenses', [
        'Expense ID', 'Date', 'Category', 'Amount (GHS)', 'Description'
      ], '#DC3545'); // Crimson Red
      
      payload.expenses.forEach(function(ex) {
        sheet.appendRow([
          ex.id, ex.date, ex.category, ex.amount, ex.description
        ]);
      });
      sheet.autoResizeColumns(1, 5);
    }

    // 4. MoMo Transactions Sheet
    if (payload.momoTxs) {
      var sheet = setupSheet('MobileMoney', [
        'Transaction ID', 'Date', 'Type', 'Provider', 
        'Amount (GHS)', 'Commission (GHS)', 'Customer Phone', 'Notes'
      ], '#FFC107'); // Amber/Gold (Need dark text)
      
      var headerRange = sheet.getRange(1, 1, 1, 8);
      headerRange.setFontColor('#000000'); // black text for gold bg
      
      payload.momoTxs.forEach(function(m) {
        sheet.appendRow([
          m.id, m.date, m.type, m.provider, 
          m.amount, m.commission, m.phone, m.notes
        ]);
      });
      sheet.autoResizeColumns(1, 8);
    }

    // 5. Debtors Sheet
    if (payload.debtors) {
      var sheet = setupSheet('Debtors', [
        'Debtor ID', 'Customer Name', 'Customer Phone', 
        'Total Debt (GHS)', 'Remaining (GHS)', 'Due Date'
      ], '#6C757D'); // Cool Slate Gray
      
      payload.debtors.forEach(function(d) {
        sheet.appendRow([
          d.id, d.customerName, d.customerPhone, 
          d.totalDebt, d.remainingDebt, d.dueDate
        ]);
      });
      sheet.autoResizeColumns(1, 6);
    }

    return ContentService.createTextOutput(JSON.stringify({ status: 'success', message: 'Full sync completed successfully.' }))
      .setMimeType(ContentService.MimeType.JSON);
      
  } catch (err) {
    return ContentService.createTextOutput(JSON.stringify({ status: 'error', message: err.toString() }))
      .setMimeType(ContentService.MimeType.JSON);
  }
}
        """.trimIndent()
    }
}
