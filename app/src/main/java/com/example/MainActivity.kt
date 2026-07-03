package com.example

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.*
import com.example.ui.theme.AtiswiniTheme
import com.example.ui.theme.Gold
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.SteelBlue
import com.example.viewmodel.AppViewModel
import com.example.viewmodel.AppViewModelFactory
import com.example.service.LocalThemeSwitcher
import com.example.service.LocalToastNotification
import com.example.service.ToastSeverity
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val appViewModel: AppViewModel = viewModel(
                factory = AppViewModelFactory(application)
            )

            CompositionLocalProvider(
                LocalThemeSwitcher provides appViewModel.themeSwitcher,
                LocalToastNotification provides appViewModel.toastNotification
            ) {
                AtiswiniTheme(darkTheme = appViewModel.isDarkMode, theme = appViewModel.currentTheme) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        AtiswiniAppContent(appViewModel)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AtiswiniAppContent(viewModel: AppViewModel) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isTablet = configuration.screenWidthDp >= 800

    // Navigation and UI state
    var isSidebarCollapsed by remember { mutableStateOf(false) }
    var notificationMessage by remember { mutableStateOf<String?>(null) }

    // Read Room data flows as state
    val productsList by viewModel.products.collectAsState()
    val customersList by viewModel.customers.collectAsState()
    val momoList by viewModel.momoTxs.collectAsState()
    val expensesList by viewModel.expenses.collectAsState()
    val debtorsList by viewModel.debtors.collectAsState()
    val auditList by viewModel.auditLogs.collectAsState()
    val currentStats by viewModel.stats.collectAsState()

    // Real-time digital clock state
    var currentTimeString by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        while (true) {
            val sdf = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
            currentTimeString = sdf.format(Date())
            kotlinx.coroutines.delay(1000)
        }
    }

    // Sidebar items mapping
    val navigationItems = listOf(
        NavigationItem("Dashboard", Icons.Default.Dashboard, "Dashboard"),
        NavigationItem("POS Sales", Icons.Default.ShoppingCart, "POS"),
        NavigationItem("Inventory", Icons.Default.Inventory, "Inventory"),
        NavigationItem("Mobile Money", Icons.Default.Payments, "Mobile Money"),
        NavigationItem("Customers", Icons.Default.People, "Customers"),
        NavigationItem("Debtors", Icons.Default.HourglassEmpty, "Debtors"),
        NavigationItem("Expenses", Icons.Default.ReceiptLong, "Expenses"),
        NavigationItem("Audit Trail", Icons.Default.VerifiedUser, "Audit"),
        NavigationItem("Settings", Icons.Default.Settings, "Settings")
    )

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = !isTablet,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = DeepNavy,
                modifier = Modifier.width(280.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .background(DeepNavy)
                        .padding(vertical = 16.dp, horizontal = 12.dp)
                ) {
                    Text(
                        text = "ATISWINI ENTERPRISE",
                        color = Gold,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        letterSpacing = 1.sp,
                        modifier = Modifier.padding(16.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        navigationItems.forEach { item ->
                            SidebarItem(
                                title = item.title,
                                icon = item.icon,
                                isSelected = viewModel.currentModule == item.targetModule,
                                collapsed = false,
                                onClick = {
                                    viewModel.currentModule = item.targetModule
                                    scope.launch { drawerState.close() }
                                }
                            )
                        }
                    }
                    Card(
                        colors = CardDefaults.cardColors(containerColor = SteelBlue),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = viewModel.currentCashierName,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = viewModel.currentUserRole,
                                color = Gold,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Row(modifier = Modifier.fillMaxSize()) {
                // Left Side Navigation Panel (Only on Expanded screens)
            if (isTablet) {
                val sidebarWidth by animateDpAsState(
                    targetValue = if (isSidebarCollapsed) 72.dp else 240.dp,
                    label = "Sidebar Width"
                )
                Column(
                    modifier = Modifier
                        .width(sidebarWidth)
                        .fillMaxHeight()
                        .background(DeepNavy)
                        .padding(vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Header Logo / Sidebar toggle
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = if (isSidebarCollapsed) Arrangement.Center else Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!isSidebarCollapsed) {
                            Text(
                                text = "ATISWINI",
                                color = Gold,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp,
                                letterSpacing = 1.sp
                            )
                        }
                        IconButton(onClick = { isSidebarCollapsed = !isSidebarCollapsed }) {
                            Icon(
                                imageVector = if (isSidebarCollapsed) Icons.Default.ChevronRight else Icons.Default.ChevronLeft,
                                contentDescription = "Toggle Sidebar",
                                tint = Gold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    // Navigation Items
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        navigationItems.forEach { item ->
                            SidebarItem(
                                title = item.title,
                                icon = item.icon,
                                isSelected = viewModel.currentModule == item.targetModule,
                                collapsed = isSidebarCollapsed,
                                onClick = { viewModel.currentModule = item.targetModule }
                            )
                        }
                    }

                    // Footer role indicator
                    if (!isSidebarCollapsed) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = SteelBlue),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp)
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text(
                                    text = viewModel.currentCashierName,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Text(
                                    text = viewModel.currentUserRole,
                                    color = Gold,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
            }

            // Right Main Content Panel
            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                // High Fidelity Header Topbar
                TopAppBar(
                    navigationIcon = {
                        if (!isTablet) {
                            IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                Icon(Icons.Default.Menu, contentDescription = "Open Navigation Menu")
                            }
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = "Atiswini Enterprise",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .background(Gold, RoundedCornerShape(50))
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Bulinga Terminal • Cashier: ${viewModel.currentCashierName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                                )
                            }
                        }
                    },
                    actions = {
                        // Quick theme switcher toggle between Sophisticated Dark and Clean Light
                        IconButton(
                            onClick = { viewModel.isDarkMode = !viewModel.isDarkMode },
                            modifier = Modifier.padding(end = 4.dp)
                        ) {
                            Icon(
                                imageVector = if (viewModel.isDarkMode) Icons.Default.LightMode else Icons.Default.DarkMode,
                                contentDescription = if (viewModel.isDarkMode) "Switch to Clean Light" else "Switch to Sophisticated Dark",
                                tint = if (viewModel.isDarkMode) Gold else MaterialTheme.colorScheme.primary
                            )
                        }

                        // Digital clock and indicator widget
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.padding(end = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.AccessTime,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = currentTimeString,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        // Low Stock Alert badge shortcut
                        if (currentStats.lowStockCount > 0) {
                            IconButton(onClick = { viewModel.currentModule = "Inventory" }) {
                                BadgedBox(
                                    badge = { Badge { Text(currentStats.lowStockCount.toString()) } }
                                ) {
                                    Icon(Icons.Default.Notifications, contentDescription = "Low Stock Notifications")
                                }
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                )

                // Dynamic Main Window Panel Router
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    when (viewModel.currentModule) {
                        "Dashboard" -> DashboardScreen(
                            stats = currentStats,
                            onNavigate = { module -> viewModel.currentModule = module }
                        )
                        "POS" -> PosSalesScreen(
                            viewModel = viewModel,
                            productsList = productsList,
                            onCompleteCheckout = { invoiceNo ->
                                Toast.makeText(context, "Invoice $invoiceNo successfully finalized!", Toast.LENGTH_LONG).show()
                                notificationMessage = "Transaction Completed! Receipt #$invoiceNo has been stored in database and is ready for customer print."
                            }
                        )
                        "Inventory" -> InventoryScreen(
                            viewModel = viewModel,
                            productsList = productsList
                        )
                        "Mobile Money" -> MobileMoneyScreen(
                            viewModel = viewModel,
                            momoList = momoList
                        )
                        "Customers" -> CustomerScreen(
                            viewModel = viewModel,
                            customersList = customersList
                        )
                        "Debtors" -> DebtorsScreen(
                            viewModel = viewModel,
                            debtorsList = debtorsList
                        )
                        "Expenses" -> ExpensesScreen(
                            viewModel = viewModel,
                            expensesList = expensesList
                        )
                        "Audit" -> AuditScreen(
                            auditList = auditList
                        )
                        "Settings" -> SettingsScreen(
                            viewModel = viewModel
                        )
                    }
                }

                // Bottom Navigation Panel (Only on compact screen sizes, i.e. mobile)
                if (!isTablet) {
                    val bottomItems = navigationItems.take(5) // Limit to major screens for fit
                    NavigationBar {
                        bottomItems.forEach { item ->
                            val isSel = viewModel.currentModule == item.targetModule
                            NavigationBarItem(
                                selected = isSel,
                                onClick = { viewModel.currentModule = item.targetModule },
                                icon = { Icon(item.icon, contentDescription = item.title) },
                                label = { Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            )
                        }
                    }
                }
            }
        }
        CentralToastContainer()
    } }

    // Success invoice popup notification helper
    if (notificationMessage != null) {
        AlertDialog(
            onDismissRequest = { notificationMessage = null },
            title = { Text("Counter Transaction Alert") },
            text = { Text(notificationMessage ?: "") },
            confirmButton = {
                Button(
                    onClick = { notificationMessage = null },
                    colors = ButtonDefaults.buttonColors(containerColor = DeepNavy)
                ) {
                    Text("OK", color = Color.White)
                }
            }
        )
    }
}

data class NavigationItem(
    val title: String,
    val icon: ImageVector,
    val targetModule: String
)
