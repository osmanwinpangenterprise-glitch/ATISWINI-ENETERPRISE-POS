package com.example.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.ui.theme.*
import com.example.viewmodel.AppViewModel
import com.example.viewmodel.DashboardStats
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*

// --- Formatters ---
fun formatGHS(amount: Double): String {
    return "GHS " + String.format(Locale.US, "%,.2f", amount)
}

fun formatDate(timestamp: Long): String {
    return SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(Date(timestamp))
}

// --- Signature Element: MoMo Pulse Glow Ring ---
@Composable
fun MoMoPulseRing(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val scale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "scale"
    )
    val alpha by infiniteTransition.animateFloat(
        initialValue = 0.6f,
        targetValue = 0.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "alpha"
    )

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .drawBehind {
                    drawCircle(
                        color = Gold.copy(alpha = alpha),
                        radius = (size.minDimension / 2) * scale,
                        style = Stroke(width = 3.dp.toPx())
                    )
                }
        )
        content()
    }
}

// --- KPI Card ---
@Composable
fun KpiCard(
    title: String,
    value: String,
    icon: ImageVector,
    iconBgColor: Color,
    iconColor: Color,
    modifier: Modifier = Modifier,
    trend: String? = null,
    isNegativeTrend: Boolean = false,
    hasPulse: Boolean = false,
    valueColor: Color = Color.Unspecified,
    onClick: () -> Unit = {}
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag("kpi_card_${title.lowercase().replace(" ", "_")}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (hasPulse) {
                MoMoPulseRing(modifier = Modifier.padding(end = 12.dp)) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(iconBgColor, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(icon, contentDescription = title, tint = iconColor, modifier = Modifier.size(20.dp))
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .padding(end = 12.dp)
                        .size(40.dp)
                        .background(iconBgColor, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = title, tint = iconColor, modifier = Modifier.size(20.dp))
                }
            }

            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = value,
                    style = BigNumberMonoStyle,
                    color = if (valueColor != Color.Unspecified) valueColor else MaterialTheme.colorScheme.onSurface
                )
                if (trend != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (isNegativeTrend) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward,
                            contentDescription = null,
                            tint = if (isNegativeTrend) AlertRed else MomoGreen,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = trend,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isNegativeTrend) AlertRed else MomoGreen
                        )
                    }
                }
            }
        }
    }
}

// --- Custom Draw Line Chart ---
@Composable
fun CustomLineChart(
    points: List<Float>,
    modifier: Modifier = Modifier,
    lineColor: Color = Gold,
    gradientColors: List<Color> = listOf(Gold.copy(alpha = 0.3f), Color.Transparent)
) {
    Canvas(modifier = modifier) {
        if (points.isEmpty()) return@Canvas

        val width = size.width
        val height = size.height
        val maxVal = points.maxOrNull()?.coerceAtLeast(1f) ?: 1f
        val minVal = points.minOrNull() ?: 0f
        val range = maxVal - minVal

        val stepX = width / (points.size - 1).coerceAtLeast(1)

        val path = Path()
        val fillPath = Path()

        points.forEachIndexed { i, pt ->
            val x = i * stepX
            val fraction = if (range == 0f) 0.5f else (pt - minVal) / range
            val y = height - (fraction * height * 0.8f) - (height * 0.1f) // padding top/bottom

            if (i == 0) {
                path.moveTo(x, y)
                fillPath.moveTo(x, height)
                fillPath.lineTo(x, y)
            } else {
                path.lineTo(x, y)
                fillPath.lineTo(x, y)
            }

            if (i == points.size - 1) {
                fillPath.lineTo(x, height)
                fillPath.close()
            }
        }

        // Draw background gradient
        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(colors = gradientColors)
        )

        // Draw trend line
        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
        )

        // Draw indicator nodes
        points.forEachIndexed { i, pt ->
            val x = i * stepX
            val fraction = if (range == 0f) 0.5f else (pt - minVal) / range
            val y = height - (fraction * height * 0.8f) - (height * 0.1f)

            drawCircle(
                color = lineColor,
                radius = 4.dp.toPx(),
                center = Offset(x, y)
            )
            drawCircle(
                color = Color.White,
                radius = 2.dp.toPx(),
                center = Offset(x, y)
            )
        }
    }
}

// --- Custom Draw Donut Chart ---
@Composable
fun CustomDonutChart(
    slices: List<Pair<String, Double>>,
    colors: List<Color>,
    modifier: Modifier = Modifier
) {
    val total = slices.sumOf { it.second }.coerceAtLeast(1.0)
    Canvas(modifier = modifier) {
        var startAngle = -90f
        val center = Offset(size.width / 2, size.height / 2)
        val radius = size.minDimension / 2.5f
        val strokeWidth = 14.dp.toPx()

        // Draw default background ring
        drawCircle(
            color = Color.LightGray.copy(alpha = 0.2f),
            radius = radius,
            center = center,
            style = Stroke(width = strokeWidth)
        )

        slices.forEachIndexed { idx, slice ->
            val angle = ((slice.second / total) * 360f).toFloat()
            val color = colors.getOrElse(idx) { Color.Gray }
            drawArc(
                color = color,
                startAngle = startAngle,
                sweepAngle = angle,
                useCenter = false,
                topLeft = Offset(center.x - radius, center.y - radius),
                size = Size(radius * 2, radius * 2),
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            startAngle += angle
        }
    }
}

// --- Sidebar Item ---
@Composable
fun SidebarItem(
    title: String,
    icon: ImageVector,
    isSelected: Boolean,
    collapsed: Boolean,
    onClick: () -> Unit
) {
    val bg = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f) else Color.Transparent
    val tint = if (isSelected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.7f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp, horizontal = 8.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .clickable { onClick() }
            .padding(vertical = 12.dp, horizontal = 10.dp)
            .testTag("sidebar_item_${title.lowercase()}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Gold active-item indicator bar on the left edge
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(24.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent)
        )
        
        Spacer(modifier = Modifier.width(10.dp))

        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = tint,
            modifier = Modifier.size(24.dp)
        )
        if (!collapsed) {
            Spacer(modifier = Modifier.width(16.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = tint,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// ==========================================
// SCREEN 1: DASHBOARD SCREEN
// ==========================================
@Composable
fun DashboardScreen(
    stats: DashboardStats,
    onNavigate: (String) -> Unit
) {
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(16.dp)
    ) {
        Text(
            text = "Counter Dashboard",
            style = MaterialTheme.typography.displayMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "Atiswini Enterprise • Bulinga counter terminal",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
        )

        Spacer(modifier = Modifier.height(24.dp))

        // Grid of KPI Cards
        val kpis = listOf(
            Triple("Today's Sales", formatGHS(stats.todaySales), Icons.Default.Today),
            Triple("Weekly Revenue", formatGHS(stats.weeklySales), Icons.Default.Timeline),
            Triple("Monthly Revenue", formatGHS(stats.monthlySales), Icons.Default.TrendingUp),
            Triple("Today's Profit (Est.)", formatGHS(stats.profitToday), Icons.Default.Payments),
            Triple("Outstanding Debts", formatGHS(stats.outstandingDebts), Icons.Default.Warning),
            Triple("Inventory Asset Value", formatGHS(stats.inventoryValue), Icons.Default.Inventory),
            Triple("MoMo Commission (Mo)", formatGHS(stats.momoCommissionMonthly), Icons.Default.AccountBalanceWallet)
        )

        // Low stock warning (always visible at top if > 0)
        if (stats.lowStockCount > 0) {
            Card(
                colors = CardDefaults.cardColors(containerColor = AlertRed.copy(alpha = 0.1f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
                    .clickable { onNavigate("Inventory") }
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Error, contentDescription = null, tint = AlertRed)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Low Stock Alert",
                            fontWeight = FontWeight.Bold,
                            color = AlertRed
                        )
                        Text(
                            text = "${stats.lowStockCount} items have reached or fallen below minimum thresholds. Click to view.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f)
                        )
                    }
                    Icon(Icons.Default.ArrowForward, contentDescription = null, tint = AlertRed)
                }
            }
        }

        // Display KPI cards in a responsive flow
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Mobile Money card first with the pulse ring!
            KpiCard(
                title = "Mobile Money Today",
                value = formatGHS(stats.momoCommissionToday),
                icon = Icons.Default.AccountBalanceWallet,
                iconBgColor = WarmSand.copy(alpha = 0.15f),
                iconColor = Gold,
                trend = "+0.5% Commission earned",
                hasPulse = true,
                valueColor = Gold,
                onClick = { onNavigate("Mobile Money") }
            )

            // Split card row for other major items
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                KpiCard(
                    title = "Today's Sales",
                    value = formatGHS(stats.todaySales),
                    icon = Icons.Default.Receipt,
                    iconBgColor = MomoGreen.copy(alpha = 0.15f),
                    iconColor = MomoGreen,
                    modifier = Modifier.weight(1f),
                    valueColor = WarmSand,
                    onClick = { onNavigate("POS") }
                )
                KpiCard(
                    title = "Profit Today",
                    value = formatGHS(stats.profitToday),
                    icon = Icons.Default.AttachMoney,
                    iconBgColor = Gold.copy(alpha = 0.15f),
                    iconColor = Gold,
                    valueColor = Gold,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                KpiCard(
                    title = "Outstanding Debts",
                    value = formatGHS(stats.outstandingDebts),
                    icon = Icons.Default.HourglassBottom,
                    iconBgColor = AlertRed.copy(alpha = 0.15f),
                    iconColor = AlertRed,
                    modifier = Modifier.weight(1f),
                    valueColor = AlertRed,
                    onClick = { onNavigate("Debtors") }
                )
                KpiCard(
                    title = "Total Inventory Value",
                    value = formatGHS(stats.inventoryValue),
                    icon = Icons.Default.Inventory2,
                    iconBgColor = SteelBlue.copy(alpha = 0.15f),
                    iconColor = SteelBlue,
                    modifier = Modifier.weight(1f),
                    valueColor = Gold,
                    onClick = { onNavigate("Inventory") }
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Visual charts section
        Text(
            text = "Business Intelligence & Forecasts",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(12.dp))

        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Weekly Revenue Trend (GHS)",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Hour-by-hour visual aggregate",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                )
                Spacer(modifier = Modifier.height(16.dp))

                // Line chart with custom coordinates
                CustomLineChart(
                    points = listOf(400f, 650f, 450f, 950f, 1200f, 1500f, 2100f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    lineColor = Gold
                )

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEach { day ->
                        Text(day, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Category donut split card
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .padding(16.dp)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1.2f)) {
                    Text(
                        text = "Sales Category Share",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    val categories = listOf(
                        Triple("Mobile Phones", 55.0, SteelBlue),
                        Triple("Accessories", 25.0, Gold),
                        Triple("Appliances", 15.0, MomoGreen),
                        Triple("MoMo Tx Fee", 5.0, WarmSand)
                    )

                    categories.forEach { (cat, pct, col) ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(vertical = 4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .background(col, CircleShape)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "$cat ($pct%)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CustomDonutChart(
                        slices = listOf(
                            "Phones" to 55.0,
                            "Accessories" to 25.0,
                            "Appliances" to 15.0,
                            "MoMo" to 5.0
                        ),
                        colors = listOf(SteelBlue, Gold, MomoGreen, WarmSand),
                        modifier = Modifier.size(120.dp)
                    )
                }
            }
        }
    }
}

// ==========================================
// SCREEN 2: POS SALES MODULE
// ==========================================
@Composable
fun PosSalesScreen(
    viewModel: AppViewModel,
    productsList: List<Product>,
    onCompleteCheckout: (String) -> Unit
) {
    var searchBox by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var scanSimulationOpen by remember { mutableStateOf(false) }
    var scanBarcodeField by remember { mutableStateOf("") }

    val filteredProducts = productsList.filter {
        (selectedCategory == "All" || it.category.equals(selectedCategory, ignoreCase = true)) &&
                it.name.contains(searchBox, ignoreCase = true)
    }

    Row(modifier = Modifier.fillMaxSize()) {
        // Product Grid Left Panel (70%)
        Column(
            modifier = Modifier
                .weight(1.8f)
                .fillMaxHeight()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = searchBox,
                    onValueChange = { searchBox = it },
                    placeholder = { Text("Search products by name or barcode...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SteelBlue,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pos_product_search")
                )
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = { scanSimulationOpen = true },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Gold),
                    modifier = Modifier.testTag("pos_scan_trigger_button")
                ) {
                    Icon(Icons.Default.QrCodeScanner, contentDescription = "Scan")
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Scan", color = Color.Black)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Categories Filter Bar
            val categories = listOf("All", "Phones", "Accessories", "Appliances")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                categories.forEach { cat ->
                    val isCatSelected = selectedCategory == cat
                    FilterChip(
                        selected = isCatSelected,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = DeepNavy,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Products Catalog
            if (filteredProducts.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.Inbox,
                            contentDescription = null,
                            tint = Color.LightGray,
                            modifier = Modifier.size(64.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "No products found",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                        )
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(140.dp),
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredProducts) { prod ->
                        val isLowStock = prod.currentStock <= prod.minStock
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.addProductToCart(prod) }
                                .testTag("product_card_${prod.name.lowercase().replace(" ", "_")}"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                width = if (isLowStock) 1.5.dp else 1.dp,
                                color = if (isLowStock) AlertRed else MaterialTheme.colorScheme.outlineVariant
                            ),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(80.dp)
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(
                                                    SteelBlue.copy(alpha = 0.1f),
                                                    Color.Transparent
                                                )
                                            )
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (prod.category.equals("Phones", ignoreCase = true)) Icons.Default.PhoneAndroid else Icons.Default.Devices,
                                        contentDescription = null,
                                        tint = SteelBlue,
                                        modifier = Modifier.size(36.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = prod.name,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = formatGHS(prod.sellingPrice),
                                    style = TabularMonoStyle,
                                    color = SteelBlue,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${prod.currentStock} in stock",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isLowStock) AlertRed else MomoGreen
                                    )
                                    if (prod.imeiRequired) {
                                        Badge(containerColor = WarmSand) {
                                            Text(
                                                "IMEI",
                                                color = DeepNavy,
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Checkout Cart Right Panel (30%)
        Column(
            modifier = Modifier
                .weight(1.2f)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.surface)
                .padding(16.dp)
                .drawBehind {
                    drawLine(
                        color = Color.LightGray.copy(alpha = 0.5f),
                        start = Offset(0f, 0f),
                        end = Offset(0f, size.height),
                        strokeWidth = 1.dp.toPx()
                    )
                }
        ) {
            Text(
                "Current Invoice Basket",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = DeepNavy
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Cart Items
            if (viewModel.cart.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.ShoppingCart,
                            contentDescription = null,
                            tint = Color.LightGray,
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "Cart is empty. Tap items to load.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(viewModel.cart.entries.toList()) { entry ->
                        val product = entry.key
                        val quantity = entry.value
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    product.name,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    formatGHS(product.sellingPrice),
                                    style = TabularMonoStyle,
                                    color = SteelBlue
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                IconButton(onClick = { viewModel.removeProductFromCart(product) }) {
                                    Icon(Icons.Default.RemoveCircleOutline, contentDescription = "Reduce")
                                }
                                Text(
                                    text = quantity.toString(),
                                    fontWeight = FontWeight.Bold,
                                    style = TabularMonoStyle
                                )
                                IconButton(onClick = { viewModel.addProductToCart(product) }) {
                                    Icon(Icons.Default.AddCircleOutline, contentDescription = "Increase")
                                }
                            }
                        }
                        HorizontalDivider(color = Color.LightGray.copy(alpha = 0.3f))
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Checkout Configurations
            Column(modifier = Modifier.fillMaxWidth()) {
                // Customer Name input
                OutlinedTextField(
                    value = viewModel.selectedCustomerName,
                    onValueChange = { viewModel.selectedCustomerName = it },
                    label = { Text("Customer Name") },
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth().testTag("pos_customer_name")
                )
                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = viewModel.selectedCustomerPhone,
                    onValueChange = { viewModel.selectedCustomerPhone = it },
                    label = { Text("Customer Phone / WhatsApp") },
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth().testTag("pos_customer_phone")
                )
                Spacer(modifier = Modifier.height(8.dp))

                // Payment Dropdown
                var expandedPayment by remember { mutableStateOf(false) }
                Box {
                    OutlinedButton(
                        onClick = { expandedPayment = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Payment: " + viewModel.selectedPaymentMethod, color = DeepNavy)
                            Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = DeepNavy)
                        }
                    }
                    DropdownMenu(
                        expanded = expandedPayment,
                        onDismissRequest = { expandedPayment = false }
                    ) {
                        val methods = listOf("Cash", "MTN MoMo", "Telecel Cash", "AirtelTigo Money", "Bank Transfer", "Credit Sale")
                        methods.forEach { method ->
                            DropdownMenuItem(
                                text = { Text(method) },
                                onClick = {
                                    viewModel.selectedPaymentMethod = method
                                    expandedPayment = false
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Pricing Summary
                val baseSubtotal = viewModel.cart.entries.sumOf { it.key.sellingPrice * it.value }
                val finalTotal = (baseSubtotal - viewModel.discountValue).coerceAtLeast(0.0)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Subtotal", style = MaterialTheme.typography.bodyMedium)
                    Text(formatGHS(baseSubtotal), style = TabularMonoStyle)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Discount (GHS)", style = MaterialTheme.typography.bodyMedium)
                    OutlinedTextField(
                        value = if (viewModel.discountValue == 0.0) "" else viewModel.discountValue.toString(),
                        onValueChange = { viewModel.discountValue = it.toDoubleOrNull() ?: 0.0 },
                        modifier = Modifier.width(100.dp).height(48.dp),
                        shape = RoundedCornerShape(4.dp),
                        textStyle = TabularMonoStyle
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Grand Total", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(formatGHS(finalTotal), style = BigNumberMonoStyle, color = SteelBlue)
                }

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = {
                        viewModel.checkout(onSuccess = { invoiceNo ->
                            onCompleteCheckout(invoiceNo)
                        })
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("checkout_commit_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = DeepNavy),
                    shape = RoundedCornerShape(12.dp),
                    enabled = viewModel.cart.isNotEmpty()
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Gold)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Process Sale Receipt", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    // QR Code / Barcode Scanner Dialog Emulation
    if (scanSimulationOpen) {
        AlertDialog(
            onDismissRequest = { scanSimulationOpen = false },
            title = { Text("Atiswini Barcode Terminal Scanner") },
            text = {
                Column {
                    Text("Scanning via high contrast terminal camera. Emulate a QR scan or barcode entry below:")
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = scanBarcodeField,
                        onValueChange = { scanBarcodeField = it },
                        placeholder = { Text("E.g. 194252697852 (iPhone 13 Barcode)") },
                        modifier = Modifier.fillMaxWidth().testTag("scan_barcode_input")
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        "Supported Barcodes in inventory:\n" +
                                "- iPhone 13 Barcode: 194252697852\n" +
                                "- Samsung Galaxy Barcode: 880609405624\n" +
                                "- Fan Barcode: 489111304523\n" +
                                "- MicroSD Card: 619659134327",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                    )
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = Gold),
                    onClick = {
                        viewModel.onBarcodeScanned(
                            barcode = scanBarcodeField,
                            onMatched = { prod ->
                                viewModel.addProductToCart(prod)
                                scanBarcodeField = ""
                                scanSimulationOpen = false
                            },
                            onNotFound = {
                                // Add log or toast
                                scanBarcodeField = ""
                            }
                        )
                    }
                ) {
                    Text("Simulate Scan", color = Color.Black)
                }
            },
            dismissButton = {
                TextButton(onClick = { scanSimulationOpen = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

// ==========================================
// SCREEN 3: INVENTORY MANAGEMENT
// ==========================================
@Composable
fun InventoryScreen(
    viewModel: AppViewModel,
    productsList: List<Product>
) {
    var isAddingProduct by remember { mutableStateOf(false) }

    // Add Product Inputs
    var name by remember { mutableStateOf("") }
    var barcode by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Accessories") }
    var stock by remember { mutableStateOf("10") }
    var minStock by remember { mutableStateOf("3") }
    var costPrice by remember { mutableStateOf("20") }
    var sellingPrice by remember { mutableStateOf("35") }
    var supplier by remember { mutableStateOf("Accra Wholesalers") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Inventory Control",
                    style = MaterialTheme.typography.displayMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Real-time stock valuation and QR assignment",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                )
            }
            Button(
                onClick = { isAddingProduct = true },
                colors = ButtonDefaults.buttonColors(containerColor = DeepNavy),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("add_product_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, tint = Gold)
                Spacer(modifier = Modifier.width(4.dp))
                Text("Add Product")
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Inventory table list
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(productsList) { prod ->
                val isLowStock = prod.currentStock <= prod.minStock
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .padding(16.dp)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1.5f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    prod.name,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                if (isLowStock) {
                                    Badge(containerColor = AlertRed) {
                                        Text("LOW STOCK", color = Color.White, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "Category: ${prod.category} | Supplier: ${prod.supplierName}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                            )
                            if (prod.barcode.isNotEmpty()) {
                                Text(
                                    "Barcode / QR: ${prod.barcode}",
                                    style = TabularMonoStyle.copy(fontSize = 12.sp),
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                )
                            }
                        }

                        Column(
                            horizontalAlignment = Alignment.End,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                "Qty: ${prod.currentStock}",
                                fontWeight = FontWeight.Bold,
                                color = if (isLowStock) AlertRed else MomoGreen,
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "Sale: " + formatGHS(prod.sellingPrice),
                                style = TabularMonoStyle,
                                color = SteelBlue
                            )
                            Text(
                                "Cost: " + formatGHS(prod.costPrice),
                                style = TabularMonoStyle.copy(fontSize = 12.sp),
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                            )
                        }

                        IconButton(onClick = { viewModel.deleteProduct(prod) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = AlertRed)
                        }
                    }
                }
            }
        }
    }

    // Add Product Dialog
    if (isAddingProduct) {
        AlertDialog(
            onDismissRequest = { isAddingProduct = false },
            title = { Text("Register New Product") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Product Name") },
                        modifier = Modifier.fillMaxWidth().testTag("add_product_name")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = barcode,
                        onValueChange = { barcode = it },
                        label = { Text("Barcode / IMEI QR") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    // Category dropdown emulator
                    var categoryExpanded by remember { mutableStateOf(false) }
                    Box {
                        OutlinedButton(
                            onClick = { categoryExpanded = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Category: $category")
                        }
                        DropdownMenu(
                            expanded = categoryExpanded,
                            onDismissRequest = { categoryExpanded = false }
                        ) {
                            listOf("Phones", "Accessories", "Appliances").forEach { cat ->
                                DropdownMenuItem(
                                    text = { Text(cat) },
                                    onClick = {
                                        category = cat
                                        categoryExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = stock,
                            onValueChange = { stock = it },
                            label = { Text("Stock Qty") },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = minStock,
                            onValueChange = { minStock = it },
                            label = { Text("Min Level") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = costPrice,
                            onValueChange = { costPrice = it },
                            label = { Text("Cost Price") },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = sellingPrice,
                            onValueChange = { sellingPrice = it },
                            label = { Text("Selling Price") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = supplier,
                        onValueChange = { supplier = it },
                        label = { Text("Supplier Name") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = DeepNavy),
                    onClick = {
                        viewModel.addProduct(
                            name = name,
                            barcode = barcode,
                            category = category,
                            stock = stock.toIntOrNull() ?: 1,
                            minStock = minStock.toIntOrNull() ?: 3,
                            cost = costPrice.toDoubleOrNull() ?: 0.0,
                            selling = sellingPrice.toDoubleOrNull() ?: 0.0,
                            supplier = supplier
                        )
                        isAddingProduct = false
                        // Reset inputs
                        name = ""
                        barcode = ""
                        category = "Accessories"
                        stock = "10"
                        minStock = "3"
                        costPrice = "20"
                        sellingPrice = "35"
                    }
                ) {
                    Text("Add", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { isAddingProduct = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

// ==========================================
// SCREEN 4: MOBILE MONEY MANAGEMENT
// ==========================================
@Composable
fun MobileMoneyScreen(
    viewModel: AppViewModel,
    momoList: List<MoMoTx>
) {
    var openTxDialog by remember { mutableStateOf(false) }

    // Inputs
    var type by remember { mutableStateOf("CASH_IN") } // CASH_IN, CASH_OUT
    var provider by remember { mutableStateOf("MTN") } // MTN, Telecel, AirtelTigo
    var amount by remember { mutableStateOf("") }
    var customerPhone by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "MoMo Agent Ledger",
                    style = MaterialTheme.typography.displayMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "MTN MoMo, Telecel Cash & AirtelTigo Commission Tracker",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                )
            }
            Button(
                onClick = { openTxDialog = true },
                colors = ButtonDefaults.buttonColors(containerColor = DeepNavy),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, tint = Gold)
                Spacer(modifier = Modifier.width(4.dp))
                Text("Log Cash In/Out")
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Float Summary Cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(
                modifier = Modifier.weight(1f),
                colors = CardDefaults.cardColors(containerColor = DeepNavy),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Aggregated Volume", color = Color.White.copy(alpha = 0.6f))
                    Text(
                        formatGHS(momoList.sumOf { it.amount }),
                        style = BigNumberMonoStyle,
                        color = Gold
                    )
                }
            }
            Card(
                modifier = Modifier.weight(1f),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Total Commissions", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                    Text(
                        formatGHS(momoList.sumOf { it.commission }),
                        style = BigNumberMonoStyle,
                        color = MomoGreen
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Transaction history
        Text(
            text = "Ledger Audit",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(8.dp))

        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(momoList) { tx ->
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .padding(16.dp)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(
                                        if (tx.type == "CASH_IN") MomoGreen.copy(alpha = 0.15f) else AlertRed.copy(alpha = 0.15f),
                                        CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (tx.type == "CASH_IN") Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                                    contentDescription = null,
                                    tint = if (tx.type == "CASH_IN") MomoGreen else AlertRed
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "${tx.type} • ${tx.provider}",
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Client: ${tx.customerPhone} | PIN: ${tx.agentPin}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                )
                                if (tx.notes.isNotEmpty()) {
                                    Text(
                                        text = tx.notes,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                                    )
                                }
                            }
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = formatGHS(tx.amount),
                                style = TabularMonoStyle,
                                fontWeight = FontWeight.Bold,
                                color = if (tx.type == "CASH_IN") MomoGreen else AlertRed
                            )
                            Text(
                                text = "Comm: " + formatGHS(tx.commission),
                                style = TabularMonoStyle.copy(fontSize = 12.sp),
                                color = Gold
                            )
                            Text(
                                text = formatDate(tx.timestamp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                            )
                        }
                    }
                }
            }
        }
    }

    // New MoMo Ledger Entry
    if (openTxDialog) {
        AlertDialog(
            onDismissRequest = { openTxDialog = false },
            title = { Text("New Agent Ledger Entry") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    // Type Selector
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { type = "CASH_IN" },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (type == "CASH_IN") MomoGreen else Color.LightGray.copy(alpha = 0.3f)
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("CASH IN", color = if (type == "CASH_IN") Color.White else Color.Black)
                        }
                        Button(
                            onClick = { type = "CASH_OUT" },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (type == "CASH_OUT") AlertRed else Color.LightGray.copy(alpha = 0.3f)
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("CASH OUT", color = if (type == "CASH_OUT") Color.White else Color.Black)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Provider Selector
                    var provExpanded by remember { mutableStateOf(false) }
                    Box {
                        OutlinedButton(
                            onClick = { provExpanded = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Provider: $provider")
                        }
                        DropdownMenu(
                            expanded = provExpanded,
                            onDismissRequest = { provExpanded = false }
                        ) {
                            listOf("MTN", "Telecel", "AirtelTigo").forEach { prov ->
                                DropdownMenuItem(
                                    text = { Text(prov) },
                                    onClick = {
                                        provider = prov
                                        provExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = amount,
                        onValueChange = { amount = it },
                        label = { Text("Transfer Amount (GHS)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = customerPhone,
                        onValueChange = { customerPhone = it },
                        label = { Text("Recipient/Sender Phone") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = pin,
                        onValueChange = { pin = it },
                        label = { Text("Counter Agent Authorized PIN") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Transaction Notes (Optional)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = DeepNavy),
                    onClick = {
                        viewModel.addMoMoTx(
                            type = type,
                            provider = provider,
                            amount = amount.toDoubleOrNull() ?: 0.0,
                            phone = customerPhone,
                            pin = pin,
                            notes = notes
                        )
                        openTxDialog = false
                        amount = ""
                        customerPhone = ""
                        pin = ""
                        notes = ""
                    }
                ) {
                    Text("Record", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { openTxDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

// ==========================================
// SCREEN 5: CUSTOMER MANAGEMENT
// ==========================================
@Composable
fun CustomerScreen(
    viewModel: AppViewModel,
    customersList: List<Customer>
) {
    var isAddingCustomer by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Customer Ledger & Loyalty",
                    style = MaterialTheme.typography.displayMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Manage loyalty rewards and outstanding statements",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                )
            }
            Button(
                onClick = { isAddingCustomer = true },
                colors = ButtonDefaults.buttonColors(containerColor = DeepNavy),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, tint = Gold)
                Spacer(modifier = Modifier.width(4.dp))
                Text("New Customer")
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Customers list
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(customersList) { cust ->
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .padding(16.dp)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(cust.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge)
                            Text("Phone: ${cust.phone} | Email: ${cust.email}", style = MaterialTheme.typography.bodyMedium)
                            Text("Address: ${cust.address}", style = MaterialTheme.typography.bodyMedium, color = Color.Gray)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(horizontalAlignment = Alignment.End) {
                                Badge(containerColor = Gold) {
                                    Text("${cust.loyaltyPoints} pts", color = Color.Black)
                                }
                                if (cust.outstandingBalance > 0.0) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        formatGHS(cust.outstandingBalance),
                                        color = AlertRed,
                                        fontWeight = FontWeight.Bold,
                                        style = TabularMonoStyle
                                    )
                                }
                            }
                            IconButton(onClick = { viewModel.deleteCustomer(cust) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = AlertRed)
                            }
                        }
                    }
                }
            }
        }
    }

    if (isAddingCustomer) {
        AlertDialog(
            onDismissRequest = { isAddingCustomer = false },
            title = { Text("Register New Profile") },
            text = {
                Column {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Customer Full Name") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("WhatsApp Phone") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email Address") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text("Location Address") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = DeepNavy),
                    onClick = {
                        viewModel.addCustomer(name, phone, email, address)
                        isAddingCustomer = false
                        name = ""
                        phone = ""
                        email = ""
                        address = ""
                    }
                ) {
                    Text("Register", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { isAddingCustomer = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

// ==========================================
// SCREEN 6: DEBTORS MANAGEMENT
// ==========================================
@Composable
fun DebtorsScreen(
    viewModel: AppViewModel,
    debtorsList: List<Debtor>
) {
    var payingDebtor by remember { mutableStateOf<Debtor?>(null) }
    var payAmount by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            text = "Outstanding Debtors",
            style = MaterialTheme.typography.displayMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "Track and pay outstanding client credits",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
        )

        Spacer(modifier = Modifier.height(16.dp))

        if (debtorsList.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.Celebration, contentDescription = null, tint = MomoGreen, modifier = Modifier.size(64.dp))
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("All debts cleared! No active debtors found.", style = MaterialTheme.typography.titleMedium, color = MomoGreen)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(debtorsList) { debtor ->
                    val isPastDue = debtor.dueDate < System.currentTimeMillis()
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .padding(16.dp)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(debtor.customerName, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge)
                                Text("Phone: ${debtor.customerPhone}", style = MaterialTheme.typography.bodyMedium)
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Event,
                                        contentDescription = null,
                                        tint = if (isPastDue) AlertRed else SteelBlue,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Due: " + SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(debtor.dueDate)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isPastDue) AlertRed else SteelBlue
                                    )
                                }
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = formatGHS(debtor.remainingDebt),
                                    style = TabularMonoStyle,
                                    fontWeight = FontWeight.Bold,
                                    color = AlertRed
                                )
                                Text(
                                    text = "Original: " + formatGHS(debtor.totalDebt),
                                    style = TabularMonoStyle.copy(fontSize = 12.sp),
                                    color = Color.Gray
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Button(
                                    onClick = { payingDebtor = debtor },
                                    colors = ButtonDefaults.buttonColors(containerColor = MomoGreen),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    modifier = Modifier.height(32.dp)
                                ) {
                                    Text("Pay", color = Color.White)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (payingDebtor != null) {
        AlertDialog(
            onDismissRequest = { payingDebtor = null },
            title = { Text("Log Debt Repayment") },
            text = {
                Column {
                    Text("Customer: ${payingDebtor?.customerName}")
                    Text("Outstanding balance: ${payingDebtor?.remainingDebt?.let { formatGHS(it) }}")
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = payAmount,
                        onValueChange = { payAmount = it },
                        label = { Text("Amount Paid (GHS)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = DeepNavy),
                    onClick = {
                        val amt = payAmount.toDoubleOrNull() ?: 0.0
                        payingDebtor?.let { d ->
                            viewModel.payDebt(d, amt)
                        }
                        payingDebtor = null
                        payAmount = ""
                    }
                ) {
                    Text("Complete Payment", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { payingDebtor = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

// ==========================================
// SCREEN 7: EXPENSES MANAGEMENT
// ==========================================
@Composable
fun ExpensesScreen(
    viewModel: AppViewModel,
    expensesList: List<Expense>
) {
    var openExpenseDialog by remember { mutableStateOf(false) }
    var category by remember { mutableStateOf("Rent") }
    var amount by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Shop Expenses",
                    style = MaterialTheme.typography.displayMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Track utilities, transport, and other cost outlays",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                )
            }
            Button(
                onClick = { openExpenseDialog = true },
                colors = ButtonDefaults.buttonColors(containerColor = DeepNavy),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, tint = Gold)
                Spacer(modifier = Modifier.width(4.dp))
                Text("Log Expense")
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Total Expenses KPI card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(12.dp)
        ) {
            Row(
                modifier = Modifier
                    .padding(16.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Total Aggregated Expenses", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                    Text(
                        formatGHS(expensesList.sumOf { it.amount }),
                        style = BigNumberMonoStyle,
                        color = AlertRed
                    )
                }
                Icon(Icons.Default.ReceiptLong, contentDescription = null, tint = AlertRed, modifier = Modifier.size(48.dp))
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Expenses list
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(expensesList) { exp ->
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .padding(16.dp)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(exp.category, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge)
                            Text(exp.description, style = MaterialTheme.typography.bodyMedium, color = Color.Gray)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                formatGHS(exp.amount),
                                style = TabularMonoStyle,
                                fontWeight = FontWeight.Bold,
                                color = AlertRed
                            )
                            Text(
                                formatDate(exp.timestamp),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.Gray
                            )
                        }
                    }
                }
            }
        }
    }

    if (openExpenseDialog) {
        AlertDialog(
            onDismissRequest = { openExpenseDialog = false },
            title = { Text("Log New Operational Expense") },
            text = {
                Column {
                    var expenseCatExpanded by remember { mutableStateOf(false) }
                    Box {
                        OutlinedButton(
                            onClick = { expenseCatExpanded = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Category: $category")
                        }
                        DropdownMenu(
                            expanded = expenseCatExpanded,
                            onDismissRequest = { expenseCatExpanded = false }
                        ) {
                            listOf("Rent", "Utilities", "Transport", "Salaries", "Others").forEach { cat ->
                                DropdownMenuItem(
                                    text = { Text(cat) },
                                    onClick = {
                                        category = cat
                                        expenseCatExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = amount,
                        onValueChange = { amount = it },
                        label = { Text("Cost Amount (GHS)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Expense Details / Comments") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = DeepNavy),
                    onClick = {
                        viewModel.addExpense(category, amount.toDoubleOrNull() ?: 0.0, description)
                        openExpenseDialog = false
                        amount = ""
                        description = ""
                        category = "Rent"
                    }
                ) {
                    Text("Save Expense", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { openExpenseDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

// ==========================================
// SCREEN 8: AUDIT LOGS
// ==========================================
@Composable
fun AuditScreen(
    auditList: List<AuditLog>
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            text = "Counter Audit Trail",
            style = MaterialTheme.typography.displayMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "System log of every checkout, cash-in, and inventory change",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
        )

        Spacer(modifier = Modifier.height(16.dp))

        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(auditList) { log ->
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .padding(16.dp)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1.5f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Badge(
                                    containerColor = when (log.action) {
                                        "POS_SALE" -> MomoGreen
                                        "MOMO_CASH_IN" -> WarmSand
                                        "MOMO_CASH_OUT" -> AlertRed
                                        else -> SteelBlue
                                    }
                                ) {
                                    Text(
                                        log.action,
                                        color = if (log.action == "MOMO_CASH_IN") Color.Black else Color.White,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("By: ${log.user}", fontWeight = FontWeight.Bold)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(log.details, style = MaterialTheme.typography.bodyMedium)
                        }

                        Text(
                            text = formatDate(log.timestamp),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.Gray,
                            modifier = Modifier.weight(0.8f),
                            textAlign = TextAlign.End
                        )
                    }
                }
            }
        }
    }
}

// ==========================================
// SCREEN 9: SETTINGS SCREEN
// ==========================================
@Composable
fun SettingsScreen(
    viewModel: AppViewModel
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            text = "Terminal Configurations",
            style = MaterialTheme.typography.displayMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "Configure terminal preferences and system settings",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
        )

        Spacer(modifier = Modifier.height(24.dp))

        // Role & Account
        Text("Staff Profile & Authorization", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))
        Card(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                OutlinedTextField(
                    value = viewModel.currentCashierName,
                    onValueChange = { viewModel.currentCashierName = it },
                    label = { Text("Active Terminal Clerk / Cashier Name") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(12.dp))

                var expandedRole by remember { mutableStateOf(false) }
                Box {
                    OutlinedButton(
                        onClick = { expandedRole = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Active Authorization Role: ${viewModel.currentUserRole}")
                    }
                    DropdownMenu(
                        expanded = expandedRole,
                        onDismissRequest = { expandedRole = false }
                    ) {
                        listOf("Administrator", "Manager", "Cashier", "Storekeeper").forEach { role ->
                            DropdownMenuItem(
                                text = { Text(role) },
                                onClick = {
                                    viewModel.currentUserRole = role
                                    expandedRole = false
                                }
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // UI Customization
        Text("Aesthetics & Accessibility", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))
        Card(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Dynamic Theme Mode", fontWeight = FontWeight.Bold)
                        Text("Toggle between Dark Canvas and Clean Light Canvas", style = MaterialTheme.typography.bodyMedium, color = Color.Gray)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (viewModel.isDarkMode) "Dark" else "Light",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Switch(
                            checked = viewModel.isDarkMode,
                            onCheckedChange = { viewModel.isDarkMode = it }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = Color.LightGray.copy(alpha = 0.3f))
                Spacer(modifier = Modifier.height(16.dp))

                if (viewModel.isDarkMode) {
                    Text("Select Premium Dark Theme", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val themes = listOf(
                            Triple(com.example.viewmodel.PremiumTheme.SOPHISTICATED_DARK, Color(0xFFD4A017), Color(0xFF134074)),
                            Triple(com.example.viewmodel.PremiumTheme.EMERALD_VELVET, Color(0xFFD4A017), Color(0xFF1E8E5A)),
                            Triple(com.example.viewmodel.PremiumTheme.COSMIC_CHARCOAL, Color(0xFFFFBF00), Color(0xFF333333)),
                            Triple(com.example.viewmodel.PremiumTheme.ROYAL_AMETHYST, Color(0xFFDFB5FF), Color(0xFF2B1A40))
                        )

                        themes.forEach { (theme, primary, secondary) ->
                            val isSelected = viewModel.currentTheme == theme
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f) else Color.Transparent)
                                    .border(
                                        width = if (isSelected) 2.dp else 1.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else Color.LightGray.copy(alpha = 0.3f),
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .clickable { viewModel.currentTheme = theme }
                                    .padding(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(secondary)
                                        .padding(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .align(Alignment.BottomEnd)
                                            .clip(RoundedCornerShape(50))
                                            .background(primary)
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = theme.displayName,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                } else {
                    Text("Active Light Theme", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f))
                            .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color(0xFFFFFFFF))
                                .border(1.dp, Color.LightGray, RoundedCornerShape(50))
                                .padding(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .align(Alignment.BottomEnd)
                                    .clip(RoundedCornerShape(50))
                                    .background(Color(0xFF0B2545))
                            )
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Column {
                            Text("Clean Light Theme", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                            Text("High-contrast typography paired with eye-safe paper-white surfaces.", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // --- Google Sheets Integration Section ---
        val syncService = viewModel.sheetsSyncService
        var spreadsheetIdState by remember { mutableStateOf(syncService.spreadsheetId) }
        var accessTokenState by remember { mutableStateOf(syncService.accessToken) }
        var webAppUrlState by remember { mutableStateOf(syncService.webAppUrl) }
        var syncMethodState by remember { mutableStateOf(syncService.syncMethod) }
        var autoSyncEnabledState by remember { mutableStateOf(syncService.autoSyncEnabled) }
        var showScriptTemplate by remember { mutableStateOf(false) }
        val clipboardManager = LocalClipboardManager.current

        Text("Google Sheets Online Sync", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))
        Card(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.CloudDone,
                        contentDescription = null,
                        tint = Color(0xFF1E7E34), // Sheets Green
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Google Sheets Sync", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = if (viewModel.isSyncingData) "Synchronizing now..." else "Keep your Bulinga terminal synced in real time.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Gray
                        )
                    }
                    if (viewModel.isSyncingData) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Sync Method Selector
                Text("Sync Method", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            syncMethodState = "SCRIPT"
                            syncService.syncMethod = "SCRIPT"
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (syncMethodState == "SCRIPT") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (syncMethodState == "SCRIPT") MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Text("Apps Script (Rec.)", fontSize = 12.sp, maxLines = 1)
                    }

                    Button(
                        onClick = {
                            syncMethodState = "REST"
                            syncService.syncMethod = "REST"
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (syncMethodState == "REST") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (syncMethodState == "REST") MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Text("Direct Sheets API", fontSize = 12.sp, maxLines = 1)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Inputs based on selected method
                if (syncMethodState == "SCRIPT") {
                    Text("Google Apps Script Deployment URL", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = webAppUrlState,
                        onValueChange = {
                            webAppUrlState = it
                            syncService.webAppUrl = it
                        },
                        placeholder = { Text("https://script.google.com/macros/s/.../exec") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Default.Link, contentDescription = null) }
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Toggle script deployment instructions
                    Card(
                        shape = RoundedCornerShape(8.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.clickable { showScriptTemplate = !showScriptTemplate }
                            ) {
                                Icon(Icons.Default.Code, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    "Setup Instructions & Code Snippet",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = if (showScriptTemplate) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                    contentDescription = null
                                )
                            }

                            if (showScriptTemplate) {
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    "1. Create a Google Spreadsheet.\n" +
                                    "2. Click 'Extensions' -> 'Apps Script'.\n" +
                                    "3. Clear code, paste snippet below, and Save.\n" +
                                    "4. Click 'Deploy' -> 'New deployment'. Select 'Web app'. Set 'Execute as' to Me, and 'Who has access' to 'Anyone'.\n" +
                                    "5. Deploy, authorize, and copy the Web App URL here.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.Gray
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(4.dp))
                                        .padding(8.dp)
                                ) {
                                    Text(
                                        text = "Apps Script Code Template",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.align(Alignment.CenterStart)
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            clipboardManager?.setText(AnnotatedString(syncService.getAppsScriptTemplate()))
                                            viewModel.toastNotification.showToast("Apps Script code copied to clipboard!", com.example.service.ToastSeverity.SUCCESS)
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        modifier = Modifier.align(Alignment.TopEnd).height(28.dp)
                                    ) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy", modifier = Modifier.size(12.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Copy Code", fontSize = 10.sp)
                                    }
                                }
                            }
                        }
                    }

                } else {
                    Text("Spreadsheet ID", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = spreadsheetIdState,
                        onValueChange = {
                            spreadsheetIdState = it
                            syncService.spreadsheetId = it
                        },
                        placeholder = { Text("Enter Google Spreadsheet ID") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Default.Description, contentDescription = null) }
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Text("OAuth Access Token", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = accessTokenState,
                        onValueChange = {
                            accessTokenState = it
                            syncService.accessToken = it
                        },
                        placeholder = { Text("Enter Bearer Token") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Default.Key, contentDescription = null) }
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Real-time Auto-Sync Switch
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Auto-Sync on Changes", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                        Text("Upload transactions, inventory, and expenses automatically.", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    }
                    Switch(
                        checked = autoSyncEnabledState,
                        onCheckedChange = {
                            autoSyncEnabledState = it
                            syncService.autoSyncEnabled = it
                        }
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Sync Action Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { viewModel.syncAllToGoogleSheets() },
                        enabled = !viewModel.isSyncingData,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.CloudSync, contentDescription = "Sync Now")
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Sync Data Now")
                    }
                }

                if (syncService.lastSyncTime > 0L) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Last synced: " + SimpleDateFormat("dd MMM yyyy, HH:mm:ss", Locale.getDefault()).format(Date(syncService.lastSyncTime)),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Data Management & Troubleshooting
        Text("Data Management", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))
        Card(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    "Manage your local sandbox database. You can delete all entries (including pre-seeded sample data) to start with a completely empty catalog, or reset/re-seed the default items.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.Gray
                )
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = { viewModel.clearAllData() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.DeleteForever, contentDescription = "Delete All Data", modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Delete All Data", maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = { viewModel.resetToSampleData() },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Reset Sample Data", modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reset Sample Data", maxLines = 1)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Business Info
        Text("Bulinga Outlet Profile", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))
        Card(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Enterprise: Atiswini Enterprise", fontWeight = FontWeight.Bold)
                Text("Bulinga, Upper West Region, Ghana", color = Color.Gray)
                Text("Email: franklinanafo206@gmail.com", color = Color.Gray)
                Text("Phone/WhatsApp: 0548225343", color = Color.Gray)
                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = Color.LightGray.copy(alpha = 0.3f))
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "Database Ledger: SQLite (Offline-encrypted Local Storage)",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
