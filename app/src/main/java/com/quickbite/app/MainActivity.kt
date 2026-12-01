package com.quickbite.app

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Divider
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.zxing.BarcodeFormat
import com.journeyapps.barcodescanner.BarcodeEncoder
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import com.quickbite.app.data.AppUiState
import com.quickbite.app.data.AuthUser
import com.quickbite.app.data.CartLine
import com.quickbite.app.data.CartCustomization
import com.quickbite.app.data.Canteen
import com.quickbite.app.data.FoodItem
import com.quickbite.app.data.FoodOrder
import com.quickbite.app.data.DiscountOffer
import com.quickbite.app.data.MealCombo
import com.quickbite.app.data.PeakHourInfo
import com.quickbite.app.data.OrderStatus
import com.quickbite.app.data.QuickBiteViewModel
import com.quickbite.app.data.UserRole
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// QuickBite visual identity: acid-lime, electric violet, warm paper and deep aubergine.
private val Ink = Color(0xFF1D1930)
private val Muted = Color(0xFF777287)
private val Green = Color(0xFFD8FF62)          // acid-lime accent
private val GreenDark = Color(0xFF7657F6)      // electric violet
private val Mint = Color(0xFFF0F8D9)           // lime wash
private val Canvas = Color(0xFFF8F6F0)         // warm paper background
private val Line = Color(0xFFE9E5DC)
private val Orange = Color(0xFFFF795F)          // punchy coral
private val White = Color(0xFFFFFFFF)
private val Navy = Color(0xFF1D1930)            // deep aubergine
private val SoftBlue = Color(0xFFF0EDFF)        // lavender wash
private val Pink = Color(0xFFFF78A8)

class MainActivity : ComponentActivity() {
    private val quickBiteViewModel: QuickBiteViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            QuickBiteTheme {
                QuickBiteApp(quickBiteViewModel)
            }
        }
    }
}

private enum class AppTab { HOME, FAVORITES, ORDERS, CANTEEN, MENU, ACCOUNT }

private data class FavoriteFoodEntry(
    val food: FoodItem,
    val canteen: Canteen,
    val available: Boolean,
    val canteenOpen: Boolean
)

@Composable
private fun QuickBiteTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MaterialTheme.colorScheme.copy(
            primary = GreenDark,
            onPrimary = White,
            secondary = Green,
            tertiary = Orange,
            background = Canvas,
            surface = White,
            onSurface = Ink,
            onBackground = Ink
        ),
        content = content
    )
}

@Composable
private fun QuickBiteApp(viewModel: QuickBiteViewModel) {
    val user by viewModel.authState.collectAsState()
    val state by viewModel.state.collectAsState()
    var splashVisible by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        delay(1450)
        splashVisible = false
    }
    if (splashVisible) {
        QuickBiteSplashScreen()
    } else if (user == null) {
        AuthScreen(onLogin = viewModel::login, onRegister = viewModel::register)
    } else {
        AuthenticatedApp(user = user!!, state = state, viewModel = viewModel)
    }
}

@Composable
private fun QuickBiteSplashScreen() {
    Box(Modifier.fillMaxSize().background(Navy), contentAlignment = Alignment.Center) {
        Box(Modifier.align(Alignment.TopEnd).padding(top = 54.dp, end = 18.dp).size(210.dp).clip(CircleShape).background(Color(0x247657F6)))
        Box(Modifier.align(Alignment.BottomStart).padding(start = 14.dp, bottom = 64.dp).size(235.dp).clip(CircleShape).background(Color(0x22D8FF62)))
        Box(Modifier.align(Alignment.CenterEnd).padding(end = 22.dp).size(82.dp).clip(CircleShape).background(Color(0x20FF78A8)))
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Box(Modifier.size(100.dp).clip(RoundedCornerShape(31.dp)).background(Green), contentAlignment = Alignment.Center) {
                Text("q.", color = Ink, fontSize = 58.sp, fontWeight = FontWeight.Black, letterSpacing = (-5).sp)
            }
            Spacer(Modifier.height(22.dp))
            Text("quickbite", color = White, fontSize = 38.sp, fontWeight = FontWeight.Black, letterSpacing = (-1.8).sp)
            Spacer(Modifier.height(7.dp))
            Text("CAMPUS EATS. ZERO QUEUE ENERGY.", color = Color(0xFFD9D4E7), fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.8.sp)
            Spacer(Modifier.height(34.dp))
            androidx.compose.material3.CircularProgressIndicator(color = Green, strokeWidth = 3.dp, modifier = Modifier.size(23.dp))
        }
        Surface(color = Color(0x247657F6), shape = RoundedCornerShape(50), modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 30.dp)) {
            Text("MADE FOR THE BETWEEN-CLASS RUSH", modifier = Modifier.padding(horizontal = 15.dp, vertical = 9.dp), color = Color(0xFFE4DFFF), fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
        }
    }
}

@Composable
private fun AuthenticatedApp(
    user: AuthUser,
    state: AppUiState,
    viewModel: QuickBiteViewModel
) {
    val context = LocalContext.current
    var selectedTab by remember(user.email) {
        mutableStateOf(if (user.role == UserRole.CANTEEN_MANAGER) AppTab.CANTEEN else AppTab.HOME)
    }
    var showCart by remember { mutableStateOf(false) }
    var pendingPaymentOrderId by remember { mutableStateOf<String?>(null) }
    var scanMessage by remember { mutableStateOf("") }
    var placedOrderConfirmation by remember { mutableStateOf<FoodOrder?>(null) }
    var pendingFavoriteAdd by remember { mutableStateOf<Pair<FavoriteFoodEntry, List<CartCustomization>>?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) Toast.makeText(context, "Order updates will remain visible inside QuickBite. Enable notifications for alerts.", Toast.LENGTH_LONG).show()
    }

    LaunchedEffect(user.email, user.role) {
        if (user.role == UserRole.STUDENT && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    var knownOrderStatuses by remember { mutableStateOf<Map<String, OrderStatus>?>(null) }
    LaunchedEffect(state.orders) {
        val currentStatuses = state.orders.associate { it.id to it.status }
        val previousStatuses = knownOrderStatuses
        if (previousStatuses != null) {
            state.orders.forEach { order ->
                val previous = previousStatuses[order.id]
                if (previous == null || previous != order.status) {
                    postOrderStatusNotification(context, order)
                }
            }
        }
        knownOrderStatuses = currentStatuses
    }

    val scanner = rememberLauncherForActivityResult(ScanContract()) { result ->
        scanMessage = viewModel.validatePickupQr(result.contents)
        Toast.makeText(context, scanMessage, Toast.LENGTH_LONG).show()
    }
    val upiLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val orderId = pendingPaymentOrderId
        if (orderId != null) {
            val response = result.data?.getStringExtra("response")
                ?: result.data?.dataString.orEmpty()
            val normalized = response.uppercase()
            when {
                normalized.contains("SUCCESS") -> {
                    val reference = extractTransactionReference(response)
                    viewModel.updatePaymentResult(orderId, "PAID", reference)
                    Toast.makeText(context, "UPI payment successful", Toast.LENGTH_LONG).show()
                }
                normalized.contains("FAILURE") || normalized.contains("FAILED") -> {
                    viewModel.updatePaymentResult(orderId, "FAILED", response)
                    Toast.makeText(context, "Payment failed. You can retry or pay at pickup.", Toast.LENGTH_LONG).show()
                }
                else -> {
                    viewModel.updatePaymentResult(orderId, "PENDING", response)
                    Toast.makeText(context, "Payment response not confirmed. Check with your UPI app.", Toast.LENGTH_LONG).show()
                }
            }
            pendingPaymentOrderId = null
        }
    }

    fun startUpiPayment(order: FoodOrder) {
        val vpa = state.merchantUpiId.trim()
        if (!vpa.contains("@")) {
            viewModel.updatePaymentResult(order.id, "PENDING", "Merchant UPI ID not configured")
            Toast.makeText(context, "Canteen has not configured its UPI ID. Please pay at pickup.", Toast.LENGTH_LONG).show()
            return
        }
        val uri = Uri.parse(
            "upi://pay?pa=${Uri.encode(vpa)}&pn=${Uri.encode("QuickBite Canteen")}" +
                    "&am=${order.payableTotal}.00&cu=INR&tn=${Uri.encode("QuickBite ${order.id}")}&tr=${Uri.encode(order.id)}"
        )
        pendingPaymentOrderId = order.id
        try {
            upiLauncher.launch(Intent(Intent.ACTION_VIEW, uri))
        } catch (_: Exception) {
            pendingPaymentOrderId = null
            viewModel.updatePaymentResult(order.id, "FAILED", "No UPI application found")
            Toast.makeText(context, "No UPI app found on this device. Use Pay at pickup.", Toast.LENGTH_LONG).show()
        }
    }

    Scaffold(
        containerColor = Canvas,
        bottomBar = {
            if (!showCart) {
                NavigationBar(
                    containerColor = Navy,
                    tonalElevation = 0.dp
                ) {
                    val navColors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Ink,
                        selectedTextColor = Green,
                        indicatorColor = Green,
                        unselectedIconColor = Color(0xFFB7B1C8),
                        unselectedTextColor = Color(0xFFB7B1C8)
                    )
                    if (user.role == UserRole.STUDENT) {
                        NavigationBarItem(
                            selected = selectedTab == AppTab.HOME,
                            onClick = { selectedTab = AppTab.HOME },
                            icon = { Text("⌂", fontSize = 22.sp, fontWeight = FontWeight.Bold) },
                            label = { Text("Explore", fontWeight = FontWeight.Bold) },
                            colors = navColors
                        )
                        NavigationBarItem(
                            selected = selectedTab == AppTab.FAVORITES,
                            onClick = { selectedTab = AppTab.FAVORITES },
                            icon = { Text("♥", fontSize = 18.sp, fontWeight = FontWeight.Black, color = if (selectedTab == AppTab.FAVORITES) Orange else Color.Unspecified) },
                            label = { Text("Favorites", fontWeight = FontWeight.Bold) },
                            colors = navColors
                        )
                        NavigationBarItem(
                            selected = selectedTab == AppTab.ORDERS,
                            onClick = { selectedTab = AppTab.ORDERS },
                            icon = { Text("▤", fontSize = 19.sp, fontWeight = FontWeight.Bold) },
                            label = { Text("Orders", fontWeight = FontWeight.Bold) },
                            colors = navColors
                        )
                    } else {
                        NavigationBarItem(
                            selected = selectedTab == AppTab.CANTEEN,
                            onClick = { selectedTab = AppTab.CANTEEN },
                            icon = { Text("▦", fontSize = 19.sp, fontWeight = FontWeight.Bold) },
                            label = { Text("Orders", fontWeight = FontWeight.SemiBold) },
                            colors = navColors
                        )
                        NavigationBarItem(
                            selected = selectedTab == AppTab.MENU,
                            onClick = { selectedTab = AppTab.MENU },
                            icon = { Text("☷", fontSize = 19.sp, fontWeight = FontWeight.Bold) },
                            label = { Text("Menu", fontWeight = FontWeight.Bold) },
                            colors = navColors
                        )
                    }
                    NavigationBarItem(
                        selected = selectedTab == AppTab.ACCOUNT,
                        onClick = { selectedTab = AppTab.ACCOUNT },
                        icon = { Text("◉", fontSize = 19.sp, fontWeight = FontWeight.Bold) },
                        label = { Text("Account", fontWeight = FontWeight.SemiBold) },
                        colors = navColors
                    )
                }
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            if (showCart) {
                CartScreen(
                    state = state,
                    onBack = { showCart = false },
                    onQuantityChange = viewModel::changeQuantity,
                    isItemAvailableForOrder = viewModel::isItemAvailableForOrder,
                    isCanteenAcceptingOrders = { id, now -> viewModel.isCanteenAcceptingOrders(id, now) },
                    checkoutStockProblem = viewModel::checkoutStockProblem,
                    onApplyDiscount = viewModel::applyDiscountCode,
                    onClearDiscount = viewModel::clearAppliedDiscount,
                    discountAmount = viewModel.appliedDiscountAmount(),
                    onPlaceOrder = { preorder, slot, payment, pickupAtMillis ->
                        val order = viewModel.placeOrder(preorder, slot, payment, pickupAtMillis)
                        if (order != null) {
                            showCart = false
                            selectedTab = AppTab.ORDERS
                            placedOrderConfirmation = order
                            if (payment == "UPI payment") startUpiPayment(order)
                        }
                        order
                    }
                )
            } else {
                when (selectedTab) {
                    AppTab.HOME -> HomeScreen(
                        user = user,
                        state = state,
                        menu = viewModel.menuFor(state.selectedCanteenId),
                        onSelectCanteen = viewModel::selectCanteen,
                        onAddItem = viewModel::addItem,
                        onToggleFavorite = viewModel::toggleFavorite,
                        onOpenCart = { showCart = true },
                        isItemAvailableForOrder = viewModel::isItemAvailableForOrder,
                        isCanteenAcceptingOrders = { id, now -> viewModel.isCanteenAcceptingOrders(id, now) },
                        groupMembers = state.groupMembers,
                        activeGroupMember = state.activeGroupMember,
                        onSetGroupMembers = viewModel::setGroupMembers,
                        onSelectGroupMember = viewModel::setActiveGroupMember,
                        mealCombos = state.mealCombos,
                        discountOffers = state.discountOffers,
                        onAddCombo = viewModel::addMealCombo,
                        peakHourInfo = viewModel::peakHourInfo
                    )
                    AppTab.FAVORITES -> {
                        val favoriteEntries = remember(
                            state.customMenu,
                            state.favoriteItemIds,
                            state.canteens,
                            state.availableItemKeys,
                            state.openCanteenIds,
                            state.temporarilyPausedCanteenIds,
                            state.stockQuantities,
                            state.lowStockThresholds,
                            state.priceOverrides
                        ) {
                            val canteensById = state.canteens.associateBy { it.id }
                            state.customMenu
                                .filter { it.id in state.favoriteItemIds }
                                .flatMap { item ->
                                    item.canteens.sorted().mapNotNull { canteenId ->
                                        val canteen = canteensById[canteenId] ?: return@mapNotNull null
                                        val pricedItem = state.priceOverrides[item.id]?.let { item.copy(price = it) } ?: item
                                        FavoriteFoodEntry(
                                            food = pricedItem,
                                            canteen = canteen,
                                            available = viewModel.isItemAvailableForOrder(canteenId, item.id),
                                            canteenOpen = viewModel.isCanteenAcceptingOrders(canteenId)
                                        )
                                    }
                                }.sortedWith(compareBy<FavoriteFoodEntry> { it.canteen.name.lowercase() }.thenBy { it.food.name.lowercase() })
                        }
                        FavoritesScreen(
                            entries = favoriteEntries,
                            cart = state.cart,
                            onToggleFavorite = viewModel::toggleFavorite,
                            onExplore = { selectedTab = AppTab.HOME },
                            onOpenCart = { showCart = true },
                            onAddItem = { entry, customizations ->
                                if (state.cart.isNotEmpty() && state.selectedCanteenId != entry.canteen.id) {
                                    pendingFavoriteAdd = entry to customizations
                                } else {
                                    viewModel.selectCanteen(entry.canteen.id)
                                    viewModel.addItem(entry.food, customizations)
                                    Toast.makeText(context, "Added to your bag", Toast.LENGTH_SHORT).show()
                                }
                            }
                        )
                    }
                    AppTab.ORDERS -> OrdersScreen(
                        state = state,
                        user = user,
                        onCancel = viewModel::cancelOrder,
                        onRetryPayment = ::startUpiPayment,
                        onReorder = { order ->
                            val result = viewModel.reorder(order.id)
                            Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
                            if (result.success) {
                                selectedTab = AppTab.HOME
                                showCart = true
                            }
                        }
                    )
                    AppTab.CANTEEN -> CanteenOrdersScreen(
                        state = state,
                        onSelectCanteen = viewModel::selectCanteen,
                        onAdvance = viewModel::advanceOrder,
                        onReject = viewModel::rejectOrder,
                        onScan = {
                            val options = ScanOptions().apply {
                                setPrompt("Scan the student's QuickBite pickup QR")
                                setBeepEnabled(false)
                                setOrientationLocked(true)
                                setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                            }
                            scanner.launch(options)
                        },
                        onManualPickup = viewModel::validatePickupCode,
                        scanMessage = scanMessage,
                        onToggleCanteen = viewModel::toggleCanteenOpen,
                        onTogglePause = viewModel::toggleTemporaryPause,
                        onSaveOperatingHours = viewModel::setOperatingHours,
                        isCanteenAcceptingOrders = { id, now -> viewModel.isCanteenAcceptingOrders(id, now) }
                    )
                    AppTab.MENU -> MenuManagementScreen(
                        state = state,
                        menu = viewModel.menuFor(state.selectedCanteenId),
                        onSelectCanteen = viewModel::selectCanteen,
                        onToggleAvailability = viewModel::setItemAvailability,
                        onAddItem = { item, stock, threshold -> viewModel.addMenuItem(item, stock, threshold) },
                        onUpdateItem = viewModel::updateMenuItem,
                        onSetStock = viewModel::setStockQuantity,
                        onTogglePause = viewModel::toggleTemporaryPause,
                        onSaveOperatingHours = viewModel::setOperatingHours,
                        isCanteenAcceptingOrders = { id, now -> viewModel.isCanteenAcceptingOrders(id, now) },
                        onDeleteItem = viewModel::deleteMenuItem,
                        onSaveVpa = viewModel::setMerchantUpiId,
                        onToggleCanteen = viewModel::toggleCanteenOpen,
                        onAddCanteen = viewModel::addCanteen,
                        discountOffers = state.discountOffers,
                        mealCombos = state.mealCombos,
                        onSaveDiscountOffer = viewModel::saveDiscountOffer,
                        onToggleDiscountOffer = viewModel::setDiscountOfferActive,
                        onDeleteDiscountOffer = viewModel::deleteDiscountOffer,
                        onSaveMealCombo = viewModel::saveMealCombo,
                        onToggleMealCombo = viewModel::setMealComboActive,
                        onDeleteMealCombo = viewModel::deleteMealCombo
                    )
                    AppTab.ACCOUNT -> AccountScreen(
                        user = user,
                        state = state,
                        onLogout = viewModel::logout,
                        onSaveName = viewModel::updateProfileName,
                        onOpenOrders = { selectedTab = if (user.role == UserRole.CANTEEN_MANAGER) AppTab.CANTEEN else AppTab.ORDERS },
                        onOpenMenu = { selectedTab = AppTab.MENU }
                    )
                }
            }
        }
    }

    pendingFavoriteAdd?.let { pending ->
        val currentCanteenName = state.canteens.firstOrNull { it.id == state.selectedCanteenId }?.name ?: "your current canteen"
        AlertDialog(
            onDismissRequest = { pendingFavoriteAdd = null },
            containerColor = White,
            title = { Text("Switch canteen?", color = Ink, fontWeight = FontWeight.Black) },
            text = {
                Text(
                    "Your bag contains items from $currentCanteenName. Switching to ${pending.first.canteen.name} will clear that bag because one order can come from only one canteen.",
                    color = Muted,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.selectCanteen(pending.first.canteen.id)
                        viewModel.addItem(pending.first.food, pending.second)
                        pendingFavoriteAdd = null
                        Toast.makeText(context, "Switched canteen and added to your bag", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GreenDark),
                    shape = RoundedCornerShape(12.dp)
                ) { Text("Switch & add", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { pendingFavoriteAdd = null }) { Text("Keep current bag", color = Muted) }
            }
        )
    }

    placedOrderConfirmation?.let { order ->
        AlertDialog(
            onDismissRequest = { placedOrderConfirmation = null },
            containerColor = White,
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("You're on the list! ✦", color = Ink, fontWeight = FontWeight.Black, fontSize = 21.sp)
                    Text("Order placed successfully", color = Muted, fontSize = 11.sp)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text("ORDER NUMBER", color = Muted, fontWeight = FontWeight.ExtraBold, fontSize = 9.sp, letterSpacing = 1.sp)
                    Text(order.id, color = GreenDark, fontWeight = FontWeight.Black, fontSize = 22.sp)
                    Text("${order.canteenName} · ${order.scheduledLabel}", color = Ink, fontSize = 11.sp)
                    if (order.estimatedPickupAtMillis > 0L) {
                        Text("Estimated pickup · ${formatPickupDateTime(order.estimatedPickupAtMillis)}", color = GreenDark, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    Text("You can cancel within 2 minutes while the order is still Pending.", color = Muted, fontSize = 9.sp, lineHeight = 14.sp)
                    Surface(color = Mint, shape = RoundedCornerShape(13.dp)) {
                        Column(Modifier.fillMaxWidth().padding(11.dp)) {
                            Text("PICKUP CODE", color = GreenDark, fontWeight = FontWeight.ExtraBold, fontSize = 8.sp, letterSpacing = 1.sp)
                            Text(order.pickupCode, color = Ink, fontWeight = FontWeight.Black, fontSize = 22.sp, letterSpacing = 3.sp)
                            Text("Keep this code handy. The pickup QR unlocks when your order is ready.", color = Muted, fontSize = 9.sp, lineHeight = 13.sp)
                        }
                    }
                    Text("We'll update your order status here and notify you when the canteen accepts it and when it's ready.", color = Muted, fontSize = 10.sp, lineHeight = 15.sp)
                }
            },
            confirmButton = {
                Button(onClick = { placedOrderConfirmation = null }, colors = ButtonDefaults.buttonColors(containerColor = GreenDark)) {
                    Text("Track my order", color = White, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

private const val ORDER_NOTIFICATION_CHANNEL = "quickbite_order_updates"

private fun postOrderStatusNotification(context: Context, order: FoodOrder) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    ) return

    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val channel = NotificationChannel(
            ORDER_NOTIFICATION_CHANNEL,
            "Order updates",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "QuickBite order acceptance, preparation and pickup updates"
            enableVibration(true)
        }
        manager.createNotificationChannel(channel)
    }

    val (title, message) = when (order.status) {
        OrderStatus.PLACED -> "Order placed" to "${order.id} is placed with ${order.canteenName}. Waiting for the canteen to accept it."
        OrderStatus.ACCEPTED -> "Order accepted ✦" to "${order.canteenName} accepted ${order.id}. Pickup: ${order.scheduledLabel}."
        OrderStatus.PREPARING -> "Kitchen is on it 👨‍🍳" to "Your food for ${order.id} is now being prepared."
        OrderStatus.READY -> "Your order is ready!" to "${order.id} is ready at ${order.canteenName}. Show your pickup QR or code ${order.pickupCode}."
        OrderStatus.COMPLETED -> "Picked up. Enjoy!" to "${order.id} has been handed over. Thanks for ordering with QuickBite."
        OrderStatus.REJECTED -> "Order couldn't be accepted" to "${order.id}: ${order.rejectionReason.ifBlank { "The canteen cannot fulfil this order." }}"
        OrderStatus.CANCELLED -> "Order cancelled" to "${order.id} was cancelled."
    }

    val openAppIntent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
    }
    val pendingIntent = PendingIntent.getActivity(
        context,
        (order.id + order.status.name).hashCode(),
        openAppIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    val notification = NotificationCompat.Builder(context, ORDER_NOTIFICATION_CHANNEL)
        .setSmallIcon(android.R.drawable.ic_dialog_info)
        .setContentTitle("$title · ${order.id}")
        .setContentText(message)
        .setStyle(NotificationCompat.BigTextStyle().bigText("$message\nPickup code: ${order.pickupCode}"))
        .setContentIntent(pendingIntent)
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setCategory(NotificationCompat.CATEGORY_STATUS)
        .setAutoCancel(true)
        .build()

    runCatching {
        NotificationManagerCompat.from(context).notify((order.id + order.status.name).hashCode(), notification)
    }
}

private fun extractTransactionReference(response: String): String {
    val parts = response.split('&')
    return parts.firstOrNull { it.startsWith("txnRef=", true) || it.startsWith("txnId=", true) }
        ?.substringAfter('=') ?: "UPI response received"
}

@Composable
private fun AuthScreen(
    onLogin: (String, String) -> String?,
    onRegister: (String, String, String, UserRole) -> String?
) {
    var isRegister by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var role by remember { mutableStateOf(UserRole.STUDENT) }
    var message by remember { mutableStateOf("") }

    Box(Modifier.fillMaxSize().background(Canvas)) {
        Box(
            Modifier.fillMaxWidth().height(310.dp)
                .background(Brush.linearGradient(listOf(Color(0xFF7657F6), Navy, Color(0xFF30224B))))
        )
        Box(Modifier.align(Alignment.TopEnd).padding(top = 64.dp, end = 18.dp).size(170.dp).clip(CircleShape).background(Color(0x14FFFFFF)))
        Box(Modifier.align(Alignment.TopStart).padding(top = 180.dp, start = 210.dp).size(78.dp).clip(CircleShape).background(Color(0x20FF78A8)))

        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(48.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(46.dp).clip(RoundedCornerShape(16.dp)).background(Green), contentAlignment = Alignment.Center) {
                    Text("q.", color = Ink, fontSize = 29.sp, fontWeight = FontWeight.Black, letterSpacing = (-2).sp)
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("quickbite", color = White, fontSize = 23.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.9).sp)
                    Text("CAMPUS EATS, NO QUEUE", color = Color(0xFFE2DFFF), fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                }
                Spacer(Modifier.weight(1f))
                Surface(color = Color(0x20FFFFFF), shape = RoundedCornerShape(50)) {
                    Text("GOOD TASTE CLUB", color = Green, fontSize = 8.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp))
                }
            }
            Spacer(Modifier.height(30.dp))
            Column(Modifier.fillMaxWidth()) {
                Text(if (isRegister) "Your campus.\nYour cravings." else "Hungry?\nYou are in the right place.", color = White, fontSize = 31.sp, fontWeight = FontWeight.Black, lineHeight = 35.sp)
                Spacer(Modifier.height(6.dp))
                Text(
                    if (isRegister) "Create your account and make every campus break count." else "Good food, fewer queues and more time with your people.",
                    color = Color(0xFFE0DCEC), fontSize = 13.sp, lineHeight = 19.sp
                )
            }
            Spacer(Modifier.height(28.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = White),
                shape = RoundedCornerShape(30.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 10.dp)
            ) {
                Column(Modifier.fillMaxWidth().padding(21.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(if (isRegister) "Create your account" else "Welcome back", fontSize = 23.sp, fontWeight = FontWeight.ExtraBold, color = Ink)
                        Text(if (isRegister) "A faster campus food run starts here." else "Sign in to order from your campus favourites.", fontSize = 12.sp, color = Muted)
                    }
                    if (isRegister) OutlinedTextField(
                        value = name, onValueChange = { name = it; message = "" }, label = { Text("Full name") },
                        singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(15.dp)
                    )
                    OutlinedTextField(
                        value = email, onValueChange = { email = it; message = "" }, label = { Text("College / email address") },
                        singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(15.dp)
                    )
                    OutlinedTextField(
                        value = password, onValueChange = { password = it; message = "" }, label = { Text("Password") },
                        singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(15.dp)
                    )
                    if (isRegister) {
                        Text("ACCOUNT TYPE", color = Muted, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = role == UserRole.STUDENT, onClick = { role = UserRole.STUDENT }, label = { Text("Student") })
                            FilterChip(selected = role == UserRole.CANTEEN_MANAGER, onClick = { role = UserRole.CANTEEN_MANAGER }, label = { Text("Canteen manager") })
                        }
                    }
                    if (message.isNotBlank()) {
                        Surface(color = Color(0xFFFFF0EE), shape = RoundedCornerShape(12.dp)) {
                            Text(message, color = Color(0xFFB64C45), fontSize = 11.sp, modifier = Modifier.fillMaxWidth().padding(11.dp))
                        }
                    }
                    Button(
                        onClick = { message = if (isRegister) onRegister(name, email, password, role).orEmpty() else onLogin(email, password).orEmpty() },
                        modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = GreenDark)
                    ) {
                        Text(if (isRegister) "Create account" else "Sign in", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Spacer(Modifier.width(8.dp)); Text("→", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        Text(if (isRegister) "Already part of QuickBite?" else "New to QuickBite?", color = Muted, fontSize = 11.sp)
                        TextButton(onClick = { isRegister = !isRegister; message = "" }) {
                            Text(if (isRegister) "Sign in" else "Join now", color = GreenDark, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("✦", color = Orange, fontSize = 13.sp)
                Spacer(Modifier.width(7.dp))
                Text("Made for your campus era", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Medium)
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun HomeScreen(
    user: AuthUser,
    state: AppUiState,
    menu: List<FoodItem>,
    onSelectCanteen: (String) -> Unit,
    onAddItem: (FoodItem, List<CartCustomization>) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onOpenCart: () -> Unit,
    isItemAvailableForOrder: (String, String) -> Boolean,
    isCanteenAcceptingOrders: (String, Long) -> Boolean,
    groupMembers: List<String>,
    activeGroupMember: String,
    onSetGroupMembers: (List<String>) -> String?,
    onSelectGroupMember: (String) -> Unit,
    mealCombos: List<MealCombo>,
    discountOffers: List<DiscountOffer>,
    onAddCombo: (String) -> String?,
    peakHourInfo: (String, Long) -> PeakHourInfo
) {
    var expanded by remember { mutableStateOf(false) }
    var nowTick by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            nowTick = System.currentTimeMillis()
        }
    }
    var search by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var dietaryFilter by remember { mutableStateOf("All") }
    var availableOnly by remember { mutableStateOf(false) }
    var under100Only by remember { mutableStateOf(false) }
    var sortMode by remember { mutableStateOf("Recommended") }
    var sortExpanded by remember { mutableStateOf(false) }
    var customizationItem by remember { mutableStateOf<FoodItem?>(null) }
    val context = LocalContext.current

    val canteen = state.canteens.firstOrNull { it.id == state.selectedCanteenId }
    val cartCount = state.cart.sumOf { it.quantity }
    val categories = listOf("All") + menu.map { it.category }.distinct().sorted()
    val filteredMenu = menu.filter { food ->
        val available = canteen != null && isItemAvailableForOrder(canteen.id, food.id)
        (selectedCategory == "All" || food.category.equals(selectedCategory, ignoreCase = true)) &&
                (dietaryFilter == "All" || (dietaryFilter == "Veg" && food.isVegetarian) || (dietaryFilter == "Non-veg" && !food.isVegetarian)) &&
                (!availableOnly || available) &&
                (!under100Only || food.price < 100) &&
                (search.isBlank() || food.name.contains(search, ignoreCase = true) || food.description.contains(search, ignoreCase = true))
    }.let { filtered ->
        when (sortMode) {
            "Price: low to high" -> filtered.sortedBy { it.price }
            "Price: high to low" -> filtered.sortedByDescending { it.price }
            "Quickest prep" -> filtered.sortedBy { it.prepMinutes }
            else -> filtered
        }
    }

    Column(Modifier.fillMaxSize().background(Canvas)) {
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = 18.dp, top = 19.dp, end = 18.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(15.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(27.dp).clip(RoundedCornerShape(9.dp)).background(Green), contentAlignment = Alignment.Center) {
                                Text("q.", color = Ink, fontWeight = FontWeight.Black, fontSize = 18.sp, letterSpacing = (-2).sp)
                            }
                            Spacer(Modifier.width(7.dp))
                            Text("QUICKBITE CLUB", color = GreenDark, fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = 1.4.sp)
                            Spacer(Modifier.width(6.dp))
                            Text("✦", color = Orange, fontSize = 12.sp)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("What's good, ${user.name.substringBefore(' ')}?", fontSize = 26.sp, lineHeight = 30.sp, fontWeight = FontWeight.Black, color = Ink, letterSpacing = (-0.8).sp)
                        Text("Let's make this break delicious.", fontSize = 12.sp, color = Muted)
                    }
                    Box(Modifier.size(48.dp).clip(RoundedCornerShape(18.dp)).background(Green), contentAlignment = Alignment.Center) {
                        Text(user.name.take(1).uppercase(), color = Ink, fontWeight = FontWeight.Black, fontSize = 20.sp)
                    }
                }
            }
            item {
                Card(colors = CardDefaults.cardColors(containerColor = Navy), shape = RoundedCornerShape(29.dp), elevation = CardDefaults.cardElevation(0.dp)) {
                    Box(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFF7657F6), Color(0xFF3C2C67), Navy)))) {
                        Box(Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = 8.dp).size(135.dp).clip(CircleShape).background(Color(0x25D8FF62)))
                        Box(Modifier.align(Alignment.BottomEnd).padding(end = 62.dp, bottom = 12.dp).size(52.dp).clip(CircleShape).background(Color(0x25FF78A8)))
                        Row(Modifier.fillMaxWidth().padding(19.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Surface(color = Green, shape = RoundedCornerShape(50)) {
                                    Text("THE CAMPUS FOOD DROP", color = Ink, fontSize = 8.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp))
                                }
                                Spacer(Modifier.height(12.dp))
                                Text("Big cravings.\nTiny wait.", color = White, fontSize = 27.sp, lineHeight = 29.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.8).sp)
                                Spacer(Modifier.height(8.dp))
                                Text("Order now. Grab later. Get back to your day.", color = Color(0xFFE4DFFF), fontSize = 10.sp, lineHeight = 15.sp)
                            }
                            Box(Modifier.size(92.dp).clip(RoundedCornerShape(26.dp)).background(Color(0x26FFFFFF)), contentAlignment = Alignment.Center) {
                                Text("🍜", fontSize = 48.sp)
                            }
                        }
                    }
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Find your food spot", color = Ink, fontSize = 19.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.4).sp)
                        Text("Pick a canteen and see what's fresh", color = Muted, fontSize = 10.sp)
                    }
                    Surface(color = SoftBlue, shape = RoundedCornerShape(50)) {
                        Text("${state.canteens.size} SPOTS", color = GreenDark, fontSize = 8.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp))
                    }
                }
            }
            if (canteen == null) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFEDE9FF)), shape = RoundedCornerShape(25.dp), elevation = CardDefaults.cardElevation(0.dp)) {
                        Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(60.dp).clip(RoundedCornerShape(20.dp)).background(Green), contentAlignment = Alignment.Center) { Text("🏪", fontSize = 30.sp) }
                            Spacer(Modifier.width(13.dp))
                            Column(Modifier.weight(1f)) {
                                Text("No food spots yet", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Black)
                                Spacer(Modifier.height(4.dp))
                                Text("Your campus canteens will show up here once they join QuickBite.", color = Muted, fontSize = 10.sp, lineHeight = 15.sp)
                            }
                        }
                    }
                }
            } else {
                val isOpen = isCanteenAcceptingOrders(canteen.id, nowTick)
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = White), shape = RoundedCornerShape(24.dp), elevation = CardDefaults.cardElevation(0.dp)) {
                        Column(Modifier.fillMaxWidth().padding(13.dp)) {
                            Box {
                                Row(
                                    Modifier.fillMaxWidth().clip(RoundedCornerShape(17.dp)).background(Canvas).clickable { expanded = true }.padding(horizontal = 12.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(Green), contentAlignment = Alignment.Center) { Text("⌖", color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Black) }
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text("YOUR PICK", color = Muted, fontSize = 8.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                                        Text(canteen.name, color = Ink, fontWeight = FontWeight.Black, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(canteen.location, color = Muted, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Text("⌄", color = GreenDark, fontSize = 23.sp, fontWeight = FontWeight.Black)
                                }
                                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                    state.canteens.forEach { option ->
                                        DropdownMenuItem(
                                            text = { Column { Text(option.name, fontWeight = FontWeight.Bold, color = Ink); Text(option.location, fontSize = 10.sp, color = Muted) } },
                                            onClick = { onSelectCanteen(option.id); expanded = false }
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(11.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(color = if (isOpen) Mint else Color(0xFFFFECE9), shape = RoundedCornerShape(50)) {
                                    Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Box(Modifier.size(6.dp).clip(CircleShape).background(if (isOpen) Color(0xFF4F9A42) else Color(0xFFD65B53)))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            if (isOpen) "OPEN NOW" else if (canteen.operatingHoursEnabled) "CLOSED · ${canteen.openingTime}–${canteen.closingTime}" else "CLOSED",
                                            color = if (isOpen) Color(0xFF3F7D35) else Color(0xFFB64C45),
                                            fontSize = 8.sp, fontWeight = FontWeight.Black, letterSpacing = 0.3.sp, maxLines = 1
                                        )
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                if (isOpen) {
                                    val pulse = peakHourInfo(canteen.id, nowTick)
                                    Surface(
                                        color = when (pulse.label) { "Busy" -> Color(0xFFFFECE9); "Moderate" -> Color(0xFFFFF3D7); else -> Mint },
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Text(
                                            "${pulse.label.uppercase(Locale.ROOT)} · ~${pulse.estimatedWaitMinutes} MIN",
                                            color = when (pulse.label) { "Busy" -> Color(0xFFB64C45); "Moderate" -> Color(0xFF9A6900); else -> Color(0xFF3F7D35) },
                                            fontSize = 8.sp, fontWeight = FontWeight.Black,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                        )
                                    }
                                } else Text("Orders paused for now", color = Muted, fontSize = 9.sp)
                            }
                        }
                    }
                }
                item {
                    GroupOrderCard(
                        members = groupMembers,
                        activeMember = activeGroupMember,
                        onSaveMembers = onSetGroupMembers,
                        onSelectMember = onSelectGroupMember
                    )
                }
                val currentOffers = discountOffers.filter { it.canteenId == canteen.id && it.active }
                if (currentOffers.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text("STUDENT PERKS ✦", color = GreenDark, fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(currentOffers, key = { it.id }) { offer -> DiscountOfferCard(offer, compact = true) }
                            }
                        }
                    }
                }
                val currentCombos = mealCombos.filter { combo ->
                    combo.canteenId == canteen.id && combo.active && combo.components.keys.all { itemId ->
                        menu.any { it.id == itemId } && isItemAvailableForOrder(canteen.id, itemId)
                    }
                }
                if (currentCombos.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Combo drops 🍱", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.Black)
                                    Text("More food, better value", color = Muted, fontSize = 9.sp)
                                }
                                Surface(color = Mint, shape = RoundedCornerShape(50)) {
                                    Text("SAVE ON SETS", color = GreenDark, fontSize = 8.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp))
                                }
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                items(currentCombos, key = { it.id }) { combo ->
                                    val componentNames = combo.components.keys.mapNotNull { id -> menu.firstOrNull { it.id == id }?.name }
                                    val regularPrice = combo.components.keys.sumOf { id -> menu.firstOrNull { it.id == id }?.price ?: 0 }
                                    MealComboCard(
                                        combo = combo,
                                        componentNames = componentNames,
                                        saving = (regularPrice - combo.comboPrice).coerceAtLeast(0),
                                        onAdd = {
                                            val error = onAddCombo(combo.id)
                                            Toast.makeText(context, error ?: "${combo.name} added to your bag", Toast.LENGTH_SHORT).show()
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
                item {
                    OutlinedTextField(
                        value = search, onValueChange = { search = it }, modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Find your next favourite...", fontSize = 12.sp, color = Muted) },
                        leadingIcon = { Text("⌕", fontSize = 23.sp, color = GreenDark) }, singleLine = true,
                        shape = RoundedCornerShape(18.dp)
                    )
                }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 1.dp)) {
                        items(categories) { category ->
                            val selected = selectedCategory == category
                            Box(
                                Modifier.clip(RoundedCornerShape(50)).background(if (selected) Green else White)
                                    .clickable { selectedCategory = category }
                                    .padding(horizontal = 16.dp, vertical = 10.dp)
                            ) {
                                Text(category, color = if (selected) Ink else Muted, fontSize = 10.sp, fontWeight = FontWeight.Black)
                            }
                        }
                    }
                }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp), contentPadding = PaddingValues(vertical = 1.dp)) {
                        item { FilterChip(selected = dietaryFilter == "Veg", onClick = { dietaryFilter = if (dietaryFilter == "Veg") "All" else "Veg" }, label = { Text("● Veg", fontSize = 9.sp) }) }
                        item { FilterChip(selected = dietaryFilter == "Non-veg", onClick = { dietaryFilter = if (dietaryFilter == "Non-veg") "All" else "Non-veg" }, label = { Text("■ Non-veg", fontSize = 9.sp) }) }
                        item { FilterChip(selected = availableOnly, onClick = { availableOnly = !availableOnly }, label = { Text("Available", fontSize = 9.sp) }) }
                        item { FilterChip(selected = under100Only, onClick = { under100Only = !under100Only }, label = { Text("Under ₹100", fontSize = 9.sp) }) }
                    }
                }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("The good stuff", color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.5).sp)
                            Text("${filteredMenu.size} dishes match your filters", color = Muted, fontSize = 10.sp)
                        }
                        Box {
                            TextButton(onClick = { sortExpanded = true }) { Text("↕ $sortMode", color = GreenDark, fontSize = 9.sp, fontWeight = FontWeight.Bold) }
                            DropdownMenu(expanded = sortExpanded, onDismissRequest = { sortExpanded = false }) {
                                listOf("Recommended", "Price: low to high", "Price: high to low", "Quickest prep").forEach { option ->
                                    DropdownMenuItem(text = { Text(option) }, onClick = { sortMode = option; sortExpanded = false })
                                }
                            }
                        }
                    }
                }
                if (filteredMenu.isEmpty()) {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = White), shape = RoundedCornerShape(24.dp), elevation = CardDefaults.cardElevation(0.dp)) {
                            EmptyState(
                                if (menu.isEmpty()) "The menu is warming up" else "Nothing on this filter",
                                if (menu.isEmpty()) "This canteen hasn't added its dishes yet. Check back soon." else "Try changing your filters or search for something else.",
                                "🍽️"
                            )
                        }
                    }
                } else {
                    items(filteredMenu, key = { it.id }) { food ->
                        val available = isItemAvailableForOrder(canteen.id, food.id)
                        FoodItemCard(
                            food = food,
                            available = available,
                            canteenOpen = isOpen,
                            isFavorite = food.id in state.favoriteItemIds,
                            onToggleFavorite = { onToggleFavorite(food.id) },
                            onAdd = { options -> onAddItem(food, options) }
                        )
                    }
                }
            }
            item { Spacer(Modifier.height(5.dp)) }
        }
        if (cartCount > 0) {
            CartSummaryBar(state.cart, onOpenCart, modifier = Modifier.padding(start = 15.dp, end = 15.dp, top = 7.dp, bottom = 9.dp))
        }
    }
}

@Composable
private fun FavoritesScreen(
    entries: List<FavoriteFoodEntry>,
    cart: List<CartLine>,
    onToggleFavorite: (String) -> Unit,
    onExplore: () -> Unit,
    onOpenCart: () -> Unit,
    onAddItem: (FavoriteFoodEntry, List<CartCustomization>) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf("All") }

    val visibleEntries = entries.filter { entry ->
        val matchesSearch = search.isBlank() ||
                entry.food.name.contains(search, ignoreCase = true) ||
                entry.food.description.contains(search, ignoreCase = true) ||
                entry.canteen.name.contains(search, ignoreCase = true) ||
                entry.canteen.location.contains(search, ignoreCase = true)
        val matchesFilter = when (activeFilter) {
            "Available" -> entry.available && entry.canteenOpen
            "Veg" -> entry.food.isVegetarian
            "Non-veg" -> !entry.food.isVegetarian
            else -> true
        }
        matchesSearch && matchesFilter
    }
    val groupedEntries: Map<String, List<FavoriteFoodEntry>> = visibleEntries
        .groupBy { it.canteen.id }
        .toSortedMap(compareBy<String> { id ->
            entries.firstOrNull { it.canteen.id == id }?.canteen?.name?.lowercase().orEmpty()
        })
    val savedDishCount = entries.map { it.food.id }.distinct().size

    Column(Modifier.fillMaxSize().background(Canvas)) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(start = 18.dp, top = 20.dp, end = 18.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("YOUR LITTLE BLACK BOOK", color = GreenDark, fontSize = 8.sp, fontWeight = FontWeight.Black, letterSpacing = 1.5.sp)
                        Spacer(Modifier.height(6.dp))
                        Text("Saved bites. ♥", color = Ink, fontSize = 27.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.8).sp)
                        Text("All your go-to cravings, in one place.", color = Muted, fontSize = 11.sp)
                    }
                    Box(Modifier.size(48.dp).clip(RoundedCornerShape(17.dp)).background(Color(0xFFFFE7EE)), contentAlignment = Alignment.Center) {
                        Text("♥", color = Orange, fontSize = 24.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Navy),
                    shape = RoundedCornerShape(23.dp),
                    elevation = CardDefaults.cardElevation(0.dp)
                ) {
                    Box(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFF7657F6), Navy)))) {
                        Box(Modifier.align(Alignment.TopEnd).padding(9.dp).size(92.dp).clip(CircleShape).background(Color(0x22D8FF62)))
                        Column(Modifier.fillMaxWidth().padding(17.dp)) {
                            Text("THE CRAVING LIST ✦", color = Green, fontSize = 8.sp, fontWeight = FontWeight.Black, letterSpacing = 1.2.sp)
                            Spacer(Modifier.height(5.dp))
                            Text("${savedDishCount} ${if (savedDishCount == 1) "dish" else "dishes"} saved", color = White, fontSize = 22.sp, fontWeight = FontWeight.Black)
                            Text("Saved from ${entries.map { it.canteen.id }.distinct().size} ${if (entries.map { it.canteen.id }.distinct().size == 1) "canteen" else "canteens"}", color = Color(0xFFDAD4EC), fontSize = 10.sp)
                        }
                    }
                }
            }
            item {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Search saved food or canteen...", fontSize = 11.sp, color = Muted) },
                    leadingIcon = { Text("⌕", fontSize = 22.sp, color = GreenDark) },
                    singleLine = true,
                    shape = RoundedCornerShape(17.dp)
                )
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    items(listOf("All", "Available", "Veg", "Non-veg")) { filter ->
                        FilterChip(
                            selected = activeFilter == filter,
                            onClick = { activeFilter = filter },
                            label = { Text(if (filter == "Veg") "● Veg" else if (filter == "Non-veg") "■ Non-veg" else filter, fontSize = 9.sp) }
                        )
                    }
                }
            }

            if (entries.isEmpty()) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = White), shape = RoundedCornerShape(23.dp), elevation = CardDefaults.cardElevation(0.dp)) {
                        Column(Modifier.fillMaxWidth().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            EmptyState("Your saved list is waiting", "Tap the heart on any dish in Explore and it will show up here — even across different canteens.", "♡")
                            Button(onClick = onExplore, colors = ButtonDefaults.buttonColors(containerColor = Green), shape = RoundedCornerShape(14.dp)) {
                                Text("Explore food", color = Ink, fontWeight = FontWeight.Black)
                            }
                            Spacer(Modifier.height(5.dp))
                        }
                    }
                }
            } else if (visibleEntries.isEmpty()) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = White), shape = RoundedCornerShape(23.dp), elevation = CardDefaults.cardElevation(0.dp)) {
                        EmptyState("No matches right now", "Try another filter or search term. Your saved dishes are still here.", "🔎")
                    }
                }
            } else {
                item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("YOUR SAVED MENU", color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Black, letterSpacing = 0.6.sp)
                        Spacer(Modifier.weight(1f))
                        Text("${visibleEntries.size} ${if (visibleEntries.size == 1) "listing" else "listings"}", color = Muted, fontSize = 9.sp)
                    }
                }
                groupedEntries.forEach { (_, canteenEntries) ->
                    val canteen = canteenEntries.first().canteen
                    item(key = "favorites_canteen_${canteen.id}") {
                        Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(Green), contentAlignment = Alignment.Center) {
                                Text("⌖", color = Ink, fontSize = 19.sp, fontWeight = FontWeight.Black)
                            }
                            Spacer(Modifier.width(9.dp))
                            Column(Modifier.weight(1f)) {
                                Text(canteen.name, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Black)
                                Text(canteen.location, color = Muted, fontSize = 9.sp)
                            }
                            Surface(
                                color = if (canteenEntries.first().canteenOpen) Mint else Color(0xFFFFF1DA),
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    if (canteenEntries.first().canteenOpen) "OPEN" else "CLOSED",
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                    color = if (canteenEntries.first().canteenOpen) Color(0xFF3F7D35) else Color(0xFF9A641B),
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }
                        }
                    }
                    items(canteenEntries, key = { "favorite_${it.canteen.id}_${it.food.id}" }) { entry ->
                        FoodItemCard(
                            food = entry.food,
                            available = entry.available,
                            canteenOpen = entry.canteenOpen,
                            isFavorite = true,
                            onToggleFavorite = { onToggleFavorite(entry.food.id) },
                            onAdd = { customizations -> onAddItem(entry, customizations) }
                        )
                    }
                }
            }
            item { Spacer(Modifier.height(5.dp)) }
        }
        if (cart.sumOf { it.quantity } > 0) {
            CartSummaryBar(
                cart = cart,
                onClick = onOpenCart,
                modifier = Modifier.padding(start = 15.dp, end = 15.dp, top = 7.dp, bottom = 9.dp)
            )
        }
    }
}

@Composable
private fun FoodItemCard(
    food: FoodItem,
    available: Boolean,
    canteenOpen: Boolean,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onAdd: (List<CartCustomization>) -> Unit
) {
    var showCustomization by remember(food.id) { mutableStateOf(false) }
    val artColor = when (food.category.lowercase()) {
        "drinks" -> Color(0xFFE4DFFF)
        "meals" -> Color(0xFFFFE3D8)
        else -> Color(0xFFEAF5C9)
    }
    Card(
        modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp),
        colors = CardDefaults.cardColors(containerColor = White),
        shape = RoundedCornerShape(25.dp),
        elevation = CardDefaults.cardElevation(0.dp)
    ) {
        Row(Modifier.fillMaxWidth().padding(11.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(91.dp).clip(RoundedCornerShape(20.dp)).background(Brush.linearGradient(listOf(artColor, Canvas))), contentAlignment = Alignment.Center) {
                Text(food.emoji, fontSize = 43.sp)
                Box(
                    Modifier.align(Alignment.TopEnd).padding(5.dp).size(25.dp).clip(CircleShape).background(White.copy(alpha = 0.92f))
                        .clickable(onClick = onToggleFavorite),
                    contentAlignment = Alignment.Center
                ) { Text(if (isFavorite) "♥" else "♡", color = if (isFavorite) Orange else Ink, fontSize = 15.sp, fontWeight = FontWeight.Black) }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(food.name, fontWeight = FontWeight.Black, fontSize = 14.sp, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    DietaryBadge(isVegetarian = food.isVegetarian)
                }
                Spacer(Modifier.height(4.dp))
                Text(food.description, color = Muted, fontSize = 9.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 13.sp)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("₹${food.price}", fontSize = 17.sp, color = Ink, fontWeight = FontWeight.Black)
                    Spacer(Modifier.width(8.dp))
                    Surface(color = SoftBlue, shape = RoundedCornerShape(50)) {
                        Text("${food.prepMinutes} min", color = GreenDark, fontSize = 8.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp))
                    }
                }
                if (!available) {
                    Spacer(Modifier.height(7.dp))
                    Surface(color = Color(0xFFFFE8E5), shape = RoundedCornerShape(50)) {
                        Row(Modifier.padding(horizontal = 9.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0xFFB64C45)))
                            Spacer(Modifier.width(6.dp))
                            Text("Currently unavailable", color = Color(0xFFB64C45), fontSize = 8.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                } else if (!canteenOpen) {
                    Spacer(Modifier.height(7.dp))
                    Surface(color = Color(0xFFFFF1DA), shape = RoundedCornerShape(50)) {
                        Text("Canteen currently closed", color = Color(0xFF9A641B), fontSize = 8.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp), maxLines = 1)
                    }
                }
            }
            if (available && canteenOpen) {
                Spacer(Modifier.width(7.dp))
                Box(
                    Modifier.size(39.dp).clip(RoundedCornerShape(14.dp)).background(Green)
                        .clickable { showCustomization = true },
                    contentAlignment = Alignment.Center
                ) { Text("+", color = Ink, fontSize = 25.sp, fontWeight = FontWeight.Black) }
            }
        }
    }
    if (showCustomization) {
        FoodCustomizationDialog(
            food = food,
            onDismiss = { showCustomization = false },
            onConfirm = { choices -> onAdd(choices); showCustomization = false }
        )
    }
}

@Composable
private fun FoodCustomizationDialog(
    food: FoodItem,
    onDismiss: () -> Unit,
    onConfirm: (List<CartCustomization>) -> Unit
) {
    val options = if (food.category.equals("Drinks", ignoreCase = true)) {
        listOf(
            CartCustomization("Less ice"),
            CartCustomization("No sugar"),
            CartCustomization("Extra ice"),
            CartCustomization("Extra syrup", 15)
        )
    } else {
        listOf(
            CartCustomization("Extra cheese", 20),
            CartCustomization("Extra sauce", 10),
            CartCustomization("Extra spicy"),
            CartCustomization("No onion"),
            CartCustomization("No mayo")
        )
    }
    var selectedNames by remember(food.id) { mutableStateOf(emptySet<String>()) }
    val selectedOptions = options.filter { it.name in selectedNames }
    val totalPrice = food.price + selectedOptions.sumOf { it.additionalPrice }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = White,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("Make it yours ✦", color = Ink, fontWeight = FontWeight.Black, fontSize = 19.sp)
                Text(food.name, color = Muted, fontSize = 11.sp)
            }
        },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Add-ons & preferences", color = Ink, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                options.forEach { option ->
                    Row(Modifier.fillMaxWidth().clickable {
                        selectedNames = if (option.name in selectedNames) selectedNames - option.name else selectedNames + option.name
                    }.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = option.name in selectedNames, onCheckedChange = { checked ->
                            selectedNames = if (checked) selectedNames + option.name else selectedNames - option.name
                        })
                        Column(Modifier.weight(1f)) {
                            Text(option.name, color = Ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Text(if (option.additionalPrice > 0) "+₹${option.additionalPrice}" else "No extra charge", color = Muted, fontSize = 9.sp)
                    }
                }
                Divider(color = Line)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Price per item", color = Muted, fontSize = 10.sp)
                    Text("₹$totalPrice", color = Ink, fontWeight = FontWeight.Black, fontSize = 15.sp)
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(selectedOptions) }, colors = ButtonDefaults.buttonColors(containerColor = GreenDark), shape = RoundedCornerShape(12.dp)) {
                Text("Add to bag · ₹$totalPrice", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Skip customizations", color = Muted) } }
    )
}

@Composable
private fun CartSummaryBar(cart: List<CartLine>, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val count = cart.sumOf { it.quantity }
    val total = cart.sumOf { it.price * it.quantity }
    Card(modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(23.dp), colors = CardDefaults.cardColors(containerColor = Green), elevation = CardDefaults.cardElevation(7.dp)) {
        Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(39.dp).clip(RoundedCornerShape(13.dp)).background(Color(0x35FFFFFF)), contentAlignment = Alignment.Center) { Text("🛍️", fontSize = 19.sp) }
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text("$count item${if (count == 1) "" else "s"} in your bag", color = Ink, fontWeight = FontWeight.Black, fontSize = 12.sp)
                Text("CHECK OUT YOUR PICKS  ↗", color = Color(0xFF49435F), fontSize = 8.sp, fontWeight = FontWeight.Black, letterSpacing = 0.8.sp)
            }
            Surface(color = Navy, shape = RoundedCornerShape(13.dp)) {
                Text("₹$total  →", color = Green, fontSize = 13.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp))
            }
        }
    }
}

private data class PickupSlotChoice(val atMillis: Long, val label: String)

private fun buildUpcomingPickupSlots(nowMillis: Long = System.currentTimeMillis(), count: Int = 8): List<PickupSlotChoice> {
    val first = Calendar.getInstance().apply {
        timeInMillis = nowMillis
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        val nextQuarter = ((get(Calendar.MINUTE) / 15) + 1) * 15
        set(Calendar.MINUTE, 0)
        add(Calendar.MINUTE, nextQuarter)
    }
    return List(count) { index ->
        val slot = (first.clone() as Calendar).apply { add(Calendar.MINUTE, index * 15) }
        val atMillis = slot.timeInMillis
        val day = when {
            isSameCalendarDay(slot, Calendar.getInstance().apply { timeInMillis = nowMillis }) -> "Today"
            isSameCalendarDay(slot, Calendar.getInstance().apply { timeInMillis = nowMillis }.apply { add(Calendar.DAY_OF_YEAR, 1) }) -> "Tomorrow"
            else -> SimpleDateFormat("EEE, dd MMM", Locale.getDefault()).format(Date(atMillis))
        }
        PickupSlotChoice(atMillis, "$day · ${SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(atMillis))}")
    }
}

private fun isSameCalendarDay(first: Calendar, second: Calendar): Boolean =
    first.get(Calendar.YEAR) == second.get(Calendar.YEAR) && first.get(Calendar.DAY_OF_YEAR) == second.get(Calendar.DAY_OF_YEAR)

private fun formatPickupDateTime(timestampMillis: Long): String =
    SimpleDateFormat("EEE, dd MMM · hh:mm a", Locale.getDefault()).format(Date(timestampMillis))

private fun formatCountdown(remainingMillis: Long): String {
    val totalSeconds = ((remainingMillis.coerceAtLeast(0L) + 999L) / 1000L).toInt()
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) "%d hr %02d min".format(Locale.ROOT, hours, minutes)
    else "%02d:%02d".format(Locale.ROOT, minutes, seconds)
}

@Composable
private fun CartScreen(
    state: AppUiState,
    onBack: () -> Unit,
    onQuantityChange: (String, Int) -> Unit,
    isItemAvailableForOrder: (String, String) -> Boolean,
    isCanteenAcceptingOrders: (String, Long) -> Boolean,
    checkoutStockProblem: (String, List<CartLine>) -> String?,
    onApplyDiscount: (String) -> String?,
    onClearDiscount: () -> Unit,
    discountAmount: Int,
    onPlaceOrder: (Boolean, String, String, Long?) -> FoodOrder?
) {
    var preorder by remember { mutableStateOf(false) }
    var slotClockMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000)
            slotClockMillis = System.currentTimeMillis()
        }
    }
    val slots = remember(slotClockMillis / 15_000L) { buildUpcomingPickupSlots(slotClockMillis) }
    var selectedSlotAt by remember { mutableStateOf(0L) }
    LaunchedEffect(slots) {
        if (slots.none { it.atMillis == selectedSlotAt && it.atMillis > System.currentTimeMillis() }) {
            selectedSlotAt = slots.firstOrNull()?.atMillis ?: 0L
        }
    }
    var payment by remember { mutableStateOf("Pay at pickup") }
    var isPlacingOrder by remember { mutableStateOf(false) }
    var submitError by remember { mutableStateOf("") }
    var promoInput by remember(state.appliedDiscountCode) { mutableStateOf(state.appliedDiscountCode) }
    var promoMessage by remember { mutableStateOf("") }
    val canteen = state.canteens.firstOrNull { it.id == state.selectedCanteenId }
        ?: Canteen(state.selectedCanteenId, "Selected canteen", "", 5)
    val isOpen = isCanteenAcceptingOrders(canteen.id, slotClockMillis)
    val subtotal = state.cart.sumOf { it.price * it.quantity }
    val safeDiscount = discountAmount.coerceIn(0, subtotal)
    val total = subtotal - safeDiscount
    val selectedSlot = slots.firstOrNull { it.atMillis == selectedSlotAt } ?: slots.firstOrNull()
    val invalidLines = state.cart.filter { line ->
        if (line.comboComponents.isNotEmpty()) line.comboComponents.keys.any { !isItemAvailableForOrder(canteen.id, it) }
        else !isItemAvailableForOrder(canteen.id, line.itemId)
    }
    val stockProblem = checkoutStockProblem(canteen.id, state.cart)
    val canPayUpi = state.merchantUpiId.contains("@")
    val pickupEstimateMinutes = canteen.queueMinutes + (state.cart.maxOfOrNull { it.prepMinutes } ?: 5)

    Column(Modifier.fillMaxSize().background(Canvas).padding(horizontal = 18.dp)) {
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("‹", fontSize = 32.sp, color = Ink, modifier = Modifier.clickable(onClick = onBack).padding(end = 13.dp))
            Column(Modifier.weight(1f)) {
                Text("Your bag ✦", fontSize = 27.sp, fontWeight = FontWeight.Black, color = Ink, letterSpacing = (-0.7).sp)
                Text("A few taps away from your food", fontSize = 11.sp, color = Muted)
            }
            Surface(color = Mint, shape = RoundedCornerShape(50)) { Text("${state.cart.sumOf { it.quantity }} items", color = GreenDark, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) }
        }
        Spacer(Modifier.height(13.dp))
        Card(colors = CardDefaults.cardColors(containerColor = White), shape = RoundedCornerShape(17.dp)) {
            Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(Mint), contentAlignment = Alignment.Center) { Text("🏪", fontSize = 21.sp) }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(canteen.name, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                    Text("Pickup from ${canteen.location}", color = Muted, fontSize = 10.sp)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        if (state.cart.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Card(colors = CardDefaults.cardColors(containerColor = White), shape = RoundedCornerShape(22.dp)) {
                    EmptyState("Your bag is empty", "Head back to Discover and add something delicious.", "🛍️")
                }
            }
        } else {
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Your picks", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = Ink, modifier = Modifier.weight(1f))
                        Text("${state.cart.size} different dishes", color = Muted, fontSize = 9.sp)
                    }
                }
                items(state.cart, key = { it.lineId }) { line -> CartLineCard(line) { onQuantityChange(line.lineId, it) } }
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = White), shape = RoundedCornerShape(19.dp)) {
                        Column(Modifier.fillMaxWidth().padding(15.dp)) {
                            Text("PICKUP TIME", color = Muted, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.1.sp)
                            Spacer(Modifier.height(9.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = !preorder, onClick = { preorder = false }, label = { Text("⚡  ASAP pickup", fontSize = 10.sp) })
                                FilterChip(selected = preorder, onClick = { preorder = true }, label = { Text("◷  Pre-order", fontSize = 10.sp) })
                            }
                            if (preorder) {
                                Spacer(Modifier.height(9.dp))
                                Text("Choose a future pickup slot", fontSize = 11.sp, color = Ink, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.height(7.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                    items(slots, key = { it.atMillis }) { slot ->
                                        FilterChip(selected = selectedSlotAt == slot.atMillis, onClick = { selectedSlotAt = slot.atMillis }, label = { Text(slot.label, fontSize = 9.sp) })
                                    }
                                }
                                Text("Only upcoming slots are shown. Your order will be prepared for the selected time.", fontSize = 9.sp, color = Muted)
                            } else {
                                Spacer(Modifier.height(4.dp))
                                Text("Estimated pickup: about $pickupEstimateMinutes minutes from now, based on the outlet queue and preparation estimate.", fontSize = 10.sp, color = Muted, lineHeight = 15.sp)
                            }
                        }
                    }
                }
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = White), shape = RoundedCornerShape(19.dp)) {
                        Column(Modifier.fillMaxWidth().padding(15.dp)) {
                            Text("PAYMENT", color = Muted, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.1.sp)
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = payment == "Pay at pickup", onClick = { payment = "Pay at pickup" }, label = { Text("Pay at counter", fontSize = 10.sp) })
                                FilterChip(selected = payment == "UPI payment", onClick = { payment = "UPI payment" }, label = { Text("UPI payment", fontSize = 10.sp) }, enabled = canPayUpi)
                            }
                            Text(
                                if (payment == "UPI payment") "Continue to your UPI app to complete payment. Payment confirmation is based on the app response in this local version." else if (!canPayUpi) "UPI checkout will be available once the outlet configures its UPI ID." else "Pay at the canteen counter when you collect your order.",
                                color = Muted, fontSize = 9.sp, lineHeight = 14.sp
                            )
                        }
                    }
                }
                item {
                    val offers = state.discountOffers.filter { it.canteenId == canteen.id && it.active }
                    Card(colors = CardDefaults.cardColors(containerColor = White), shape = RoundedCornerShape(19.dp)) {
                        Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("STUDENT OFFER", color = Muted, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.1.sp)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = promoInput,
                                    onValueChange = { promoInput = it.uppercase(Locale.ROOT).take(15); promoMessage = "" },
                                    modifier = Modifier.weight(1f), singleLine = true,
                                    label = { Text("Promo code") }, placeholder = { Text("e.g. CAMPUS10") },
                                    shape = RoundedCornerShape(13.dp)
                                )
                                Spacer(Modifier.width(7.dp))
                                if (state.appliedDiscountCode.isNotBlank()) {
                                    OutlinedButton(onClick = { onClearDiscount(); promoInput = ""; promoMessage = "Offer removed" }, shape = RoundedCornerShape(12.dp)) { Text("Remove", fontSize = 9.sp) }
                                } else {
                                    Button(onClick = {
                                        promoMessage = onApplyDiscount(promoInput) ?: "${promoInput} applied successfully!"
                                    }, enabled = promoInput.isNotBlank(), shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = GreenDark)) { Text("Apply", fontSize = 10.sp) }
                                }
                            }
                            if (state.appliedDiscountCode.isNotBlank()) {
                                Text(
                                    if (safeDiscount > 0) "${state.appliedDiscountCode} applied · You save ₹$safeDiscount" else "${state.appliedDiscountCode} no longer meets the offer conditions. Remove it or update your bag.",
                                    color = if (safeDiscount > 0) Color(0xFF147A57) else Orange, fontSize = 9.sp, fontWeight = FontWeight.Bold
                                )
                            } else if (promoMessage.isNotBlank()) Text(promoMessage, color = if (promoMessage.contains("applied", true)) Color(0xFF147A57) else Orange, fontSize = 9.sp)
                            if (offers.isNotEmpty()) Text("Available: ${offers.joinToString { it.code }}", color = Muted, fontSize = 8.sp)
                        }
                    }
                }
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = White), shape = RoundedCornerShape(19.dp)) {
                        Column(Modifier.fillMaxWidth().padding(15.dp)) {
                            Text("BILL DETAILS", color = Muted, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.1.sp)
                            Spacer(Modifier.height(9.dp))
                            BillRow("Item subtotal", "₹$subtotal")
                            Spacer(Modifier.height(7.dp))
                            BillRow("Platform fee", "₹0")
                            if (safeDiscount > 0) {
                                Spacer(Modifier.height(7.dp))
                                BillRow("Student discount", "−₹$safeDiscount")
                            }
                            Divider(Modifier.padding(vertical = 10.dp), color = Line)
                            BillRow("Total to pay", "₹$total", bold = true)
                        }
                    }
                }
            }
            if (!isOpen) Text(
                if (canteen.operatingHoursEnabled) "This canteen is not accepting orders now. Scheduled hours: ${canteen.openingTime}–${canteen.closingTime}." else "This canteen is closed. New orders are paused.",
                color = Color(0xFFB64C45), fontSize = 10.sp, modifier = Modifier.padding(bottom = 5.dp)
            )
            if (invalidLines.isNotEmpty()) Text("${invalidLines.joinToString { it.name }} is currently unavailable or out of stock. Remove it to continue.", color = Color(0xFFB64C45), fontSize = 10.sp, modifier = Modifier.padding(bottom = 5.dp))
            if (stockProblem != null) Text(stockProblem, color = Color(0xFFB64C45), fontSize = 10.sp, modifier = Modifier.padding(bottom = 5.dp))
            if (submitError.isNotBlank()) Text(submitError, color = Color(0xFFB64C45), fontSize = 10.sp, modifier = Modifier.padding(bottom = 5.dp))
            Button(
                onClick = {
                    if (!isPlacingOrder) {
                        isPlacingOrder = true
                        submitError = ""
                        val order = onPlaceOrder(preorder, selectedSlot?.label.orEmpty(), payment, if (preorder) selectedSlotAt else null)
                        if (order == null) {
                            isPlacingOrder = false
                            submitError = "We couldn't place this order. Check your canteen, items and pickup time, then try again."
                        }
                    }
                },
                enabled = state.cart.isNotEmpty() && isOpen && invalidLines.isEmpty() && stockProblem == null && (payment != "UPI payment" || canPayUpi) && !isPlacingOrder && (!preorder || (selectedSlotAt > System.currentTimeMillis() && selectedSlot != null)),
                modifier = Modifier.fillMaxWidth().height(55.dp), shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = GreenDark)
            ) {
                Text(if (isPlacingOrder) "Placing order…" else if (payment == "UPI payment") "Continue to UPI" else "Place order", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(Modifier.width(10.dp)); Text("· ₹$total", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
            }
            Spacer(Modifier.height(9.dp))
        }
    }
}

@Composable
private fun CartLineCard(line: CartLine, onChange: (Int) -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = White), shape = RoundedCornerShape(17.dp), elevation = CardDefaults.cardElevation(1.dp)) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(58.dp).clip(RoundedCornerShape(15.dp)).background(Mint), contentAlignment = Alignment.Center) { Text(line.emoji, fontSize = 29.sp) }
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text(line.name, color = Ink, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                Text("₹${line.price} each · ${line.prepMinutes} min", color = Muted, fontSize = 10.sp)
                if (line.addedBy.isNotBlank() && line.addedBy != "You") Text("Added for ${line.addedBy}", color = GreenDark, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                if (line.comboId.isNotBlank()) Text("Meal combo · includes ${line.comboComponents.size} dishes", color = GreenDark, fontSize = 9.sp)
                if (line.customizations.isNotEmpty()) {
                    Text(line.customizations.joinToString { it.name }, color = GreenDark, fontSize = 9.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.height(4.dp))
                Text("₹${line.price * line.quantity}", color = GreenDark, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
            }
            Surface(color = Canvas, shape = RoundedCornerShape(12.dp)) {
                Row(Modifier.padding(horizontal = 5.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("−", fontSize = 18.sp, color = GreenDark, modifier = Modifier.clickable { onChange(line.quantity - 1) }.padding(horizontal = 8.dp))
                    Text("${line.quantity}", fontWeight = FontWeight.ExtraBold, color = Ink, fontSize = 12.sp)
                    Text("+", fontSize = 18.sp, color = GreenDark, modifier = Modifier.clickable { onChange(line.quantity + 1) }.padding(horizontal = 8.dp))
                }
            }
        }
    }
}

@Composable
private fun BillRow(label: String, amount: String, bold: Boolean = false) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = if (bold) 12.sp else 11.sp, color = if (bold) Ink else Muted, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
        Text(amount, fontSize = if (bold) 16.sp else 12.sp, color = Ink, fontWeight = if (bold) FontWeight.ExtraBold else FontWeight.Medium)
    }
}

@Composable
private fun OrdersScreen(
    state: AppUiState,
    user: AuthUser,
    onCancel: (String) -> String?,
    onRetryPayment: (FoodOrder) -> Unit,
    onReorder: (FoodOrder) -> Unit
) {
    val orders = state.orders.filter { it.customerEmail == user.email }
    val activeCount = orders.count { it.status !in listOf(OrderStatus.COMPLETED, OrderStatus.REJECTED, OrderStatus.CANCELLED) }
    var receiptOrder by remember { mutableStateOf<FoodOrder?>(null) }
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Canvas),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column {
                Text("YOUR FOOD JOURNEY", color = GreenDark, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp)
                Spacer(Modifier.height(4.dp))
                Text("Your orders", fontSize = 28.sp, fontWeight = FontWeight.Black, color = Ink, letterSpacing = (-0.8).sp)
                Text("Follow your food from kitchen to pickup.", fontSize = 12.sp, color = Muted)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                AccountStatCard("${orders.size}", "All orders", Modifier.weight(1f))
                AccountStatCard("$activeCount", "In progress", Modifier.weight(1f))
                AccountStatCard("${orders.count { it.status == OrderStatus.COMPLETED }}", "Picked up", Modifier.weight(1f))
            }
        }
        if (orders.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = White), shape = RoundedCornerShape(22.dp)) {
                    EmptyState("Your first bite is waiting", "Place an order from Discover and we'll keep its progress right here.", "🧾")
                }
            }
        } else {
            item { Text("Recent activity", color = Ink, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold) }
            items(orders, key = { it.id }) { order ->
                OrderTrackingCard(order, onCancel, onRetryPayment, onReorder) { receiptOrder = order }
            }
        }
    }
    receiptOrder?.let { ReceiptDialog(it) { receiptOrder = null } }
}

@Composable
private fun OrderTrackingCard(
    order: FoodOrder,
    onCancel: (String) -> String?,
    onRetryPayment: (FoodOrder) -> Unit,
    onReorder: (FoodOrder) -> Unit,
    onReceipt: () -> Unit
) {
    val progress = when (order.status) {
        OrderStatus.PLACED -> 0.16f
        OrderStatus.ACCEPTED -> 0.38f
        OrderStatus.PREPARING -> 0.62f
        OrderStatus.READY -> 0.86f
        OrderStatus.COMPLETED -> 1f
        OrderStatus.REJECTED, OrderStatus.CANCELLED -> 0f
    }
    var showQr by remember { mutableStateOf(false) }
    var showCancelDialog by remember { mutableStateOf(false) }
    var cancelMessage by remember { mutableStateOf("") }
    val context = LocalContext.current
    var nowMillis by remember(order.id) { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(order.id, order.status, order.estimatedPickupAtMillis, order.cancellationDeadlineMillis) {
        while (order.status !in listOf(OrderStatus.COMPLETED, OrderStatus.REJECTED, OrderStatus.CANCELLED)) {
            nowMillis = System.currentTimeMillis()
            delay(1000)
        }
    }
    val qrBitmap = remember(showQr, order.qrPayload) {
        if (showQr) runCatching { BarcodeEncoder().encodeBitmap(order.qrPayload, BarcodeFormat.QR_CODE, 420, 420) }.getOrNull() else null
    }
    val cancellationRemaining = order.cancellationDeadlineMillis - nowMillis
    val canCancel = order.status == OrderStatus.PLACED && order.paymentStatus != "PAID" && cancellationRemaining > 0L
    Card(colors = CardDefaults.cardColors(containerColor = White), shape = RoundedCornerShape(21.dp), elevation = CardDefaults.cardElevation(2.dp)) {
        Column(Modifier.fillMaxWidth().padding(15.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(Mint), contentAlignment = Alignment.Center) { Text("🥡", fontSize = 22.sp) }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(order.canteenName, color = Ink, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                    Text("ORDER NUMBER  ·  ${order.id}", color = GreenDark, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.35.sp)
                    Text(order.placedAt, color = Muted, fontSize = 8.sp)
                }
                StatusPill(order.status)
            }
            Spacer(Modifier.height(13.dp))
            Surface(color = Canvas, shape = RoundedCornerShape(13.dp)) {
                Column(Modifier.fillMaxWidth().padding(11.dp)) {
                    Text(order.itemSummary, color = Ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(color = Mint, shape = RoundedCornerShape(50)) {
                            Text(if (order.isPreorder) "◷  Pre-order" else "⚡  ASAP pickup", color = GreenDark, fontWeight = FontWeight.Bold, fontSize = 9.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
                        }
                        Spacer(Modifier.width(7.dp))
                        Text(order.scheduledLabel, color = Muted, fontSize = 9.sp)
                    }
                }
            }
            if (order.status !in listOf(OrderStatus.CANCELLED, OrderStatus.REJECTED)) {
                Spacer(Modifier.height(13.dp))
                Surface(color = SoftBlue, shape = RoundedCornerShape(14.dp)) {
                    Column(Modifier.fillMaxWidth().padding(11.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(if (order.status == OrderStatus.READY) "READY FOR PICKUP" else if (order.isPreorder) "SCHEDULED PICKUP" else "ESTIMATED PICKUP", color = GreenDark, fontSize = 8.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.8.sp)
                                Text(if (order.status == OrderStatus.READY) "Collect your order now" else formatPickupDateTime(order.estimatedPickupAtMillis), color = Ink, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                            }
                            if (order.status != OrderStatus.READY && order.estimatedPickupAtMillis > 0L) {
                                val remaining = order.estimatedPickupAtMillis - nowMillis
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(if (remaining > 0L) "TIME LEFT" else "ESTIMATE PASSED", color = Muted, fontSize = 7.sp, fontWeight = FontWeight.ExtraBold)
                                    Text(if (remaining > 0L) formatCountdown(remaining) else "Check with canteen", color = if (remaining > 0L) GreenDark else Orange, fontSize = 11.sp, fontWeight = FontWeight.Black)
                                }
                            }
                        }
                        if (order.status == OrderStatus.PLACED) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                when {
                                    order.paymentStatus == "PAID" -> "Payment received. Contact the canteen if you need to change this order."
                                    canCancel -> "Cancel window · ${formatCountdown(cancellationRemaining)} remaining"
                                    else -> "The 2-minute cancellation window has ended. Contact the canteen for help."
                                },
                                color = Muted, fontSize = 8.sp, lineHeight = 12.sp
                            )
                        }
                    }
                }
                Spacer(Modifier.height(13.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("ORDER PROGRESS", color = Muted, fontSize = 8.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp, modifier = Modifier.weight(1f))
                    Text(if (order.status == OrderStatus.COMPLETED) "Enjoy your meal!" else order.status.displayName, color = GreenDark, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(7.dp))
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape), color = GreenDark, trackColor = Line)
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Pending", fontSize = 7.sp, color = Muted)
                    Text("Accepted", fontSize = 7.sp, color = Muted)
                    Text("Preparing", fontSize = 7.sp, color = Muted)
                    Text("Ready", fontSize = 7.sp, color = Muted)
                    Text("Done", fontSize = 7.sp, color = Muted)
                }
            } else {
                Spacer(Modifier.height(11.dp))
                Surface(color = Color(0xFFFFEFED), shape = RoundedCornerShape(12.dp)) {
                    Column(Modifier.fillMaxWidth().padding(11.dp)) {
                        Text(if (order.status == OrderStatus.REJECTED) "ORDER REJECTED" else "ORDER CANCELLED", color = Color(0xFFB6423D), fontSize = 8.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.8.sp)
                        Text(order.rejectionReason.ifBlank { if (order.status == OrderStatus.REJECTED) "The canteen could not fulfil this order." else "This order was cancelled before acceptance." }, color = Ink, fontSize = 10.sp, lineHeight = 15.sp)
                    }
                }
            }
            if (order.statusHistory.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Text("STATUS UPDATES", color = Muted, fontSize = 8.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
                Spacer(Modifier.height(7.dp))
                order.statusHistory.asReversed().take(5).forEach { event ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
                        Box(Modifier.padding(top = 4.dp).size(7.dp).clip(CircleShape).background(if (event.status == OrderStatus.REJECTED || event.status == OrderStatus.CANCELLED) Orange else GreenDark))
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(event.status.displayName, color = Ink, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            if (event.note.isNotBlank()) Text(event.note, color = Muted, fontSize = 9.sp, lineHeight = 13.sp)
                        }
                        Text(event.timestamp.substringAfter(", ", event.timestamp), color = Muted, fontSize = 8.sp)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Surface(color = Mint, shape = RoundedCornerShape(17.dp)) {
                Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("YOUR PICKUP CODE", color = GreenDark, fontSize = 8.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
                        Text(order.pickupCode, color = Ink, fontSize = 23.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp)
                        Text("Payment · ${paymentLabel(order.paymentStatus)}", color = Muted, fontSize = 9.sp)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("TOTAL", color = Muted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                        Text("₹${order.payableTotal}", color = Ink, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { showQr = !showQr }, enabled = order.status == OrderStatus.READY, modifier = Modifier.weight(1f)) { Text(if (showQr) "Hide QR" else "Pickup QR", fontSize = 9.sp, fontWeight = FontWeight.Bold) }
                TextButton(onClick = onReceipt, modifier = Modifier.weight(1f)) { Text("Receipt", fontSize = 9.sp, fontWeight = FontWeight.Bold) }
                if (order.paymentMethod == "UPI payment" && order.paymentStatus != "PAID" && order.status !in listOf(OrderStatus.CANCELLED, OrderStatus.REJECTED)) {
                    TextButton(onClick = { onRetryPayment(order) }) { Text("Retry UPI", fontSize = 9.sp) }
                }
                if (order.status == OrderStatus.PLACED) {
                    if (canCancel) TextButton(onClick = { showCancelDialog = true }) { Text("Cancel · ${formatCountdown(cancellationRemaining)}", color = Color(0xFFB64C45), fontSize = 8.sp) }
                    else Text("Cancel closed", color = Muted, fontSize = 8.sp, modifier = Modifier.padding(horizontal = 5.dp))
                }
                if (order.status in listOf(OrderStatus.COMPLETED, OrderStatus.REJECTED, OrderStatus.CANCELLED)) {
                    TextButton(onClick = { onReorder(order) }) { Text("↻ Reorder", color = GreenDark, fontSize = 9.sp, fontWeight = FontWeight.Bold) }
                }
            }
            if (order.status != OrderStatus.READY && order.status !in listOf(OrderStatus.COMPLETED, OrderStatus.REJECTED, OrderStatus.CANCELLED)) {
                Text("Your pickup QR will unlock when the canteen marks this order Ready.", color = Muted, fontSize = 8.sp, modifier = Modifier.padding(top = 1.dp))
            }
            if (showQr && order.status == OrderStatus.READY) {
                Divider(color = Line)
                Column(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Show this ticket at the pickup counter", color = Muted, fontSize = 10.sp)
                    if (qrBitmap != null) Image(bitmap = qrBitmap.asImageBitmap(), contentDescription = "QuickBite pickup QR", modifier = Modifier.size(185.dp).padding(6.dp))
                    Text(order.id, color = Ink, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                }
            }
        }
    }
    if (showCancelDialog) {
        AlertDialog(
            onDismissRequest = { showCancelDialog = false },
            containerColor = White,
            title = { Text("Cancel this order?", color = Ink, fontWeight = FontWeight.ExtraBold) },
            text = { Text("You can cancel while the order is Pending and the 2-minute cancellation window is open. This cannot be undone.", color = Muted, fontSize = 11.sp, lineHeight = 16.sp) },
            confirmButton = {
                TextButton(onClick = {
                    cancelMessage = onCancel(order.id) ?: "Order cancelled successfully."
                    if (cancelMessage == "Order cancelled successfully.") showCancelDialog = false
                }) { Text("Confirm cancellation", color = Color(0xFFB6423D), fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showCancelDialog = false }) { Text("Keep order") } }
        )
    }
    if (cancelMessage.isNotBlank()) {
        LaunchedEffect(cancelMessage) {
            if (cancelMessage.isNotBlank()) {
                Toast.makeText(context, cancelMessage, Toast.LENGTH_LONG).show()
                cancelMessage = ""
            }
        }
    }
}

@Composable
private fun ReceiptDialog(order: FoodOrder, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = White,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("QuickBite receipt", color = Ink, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                Text("Receipt reference · ${order.id}", color = Muted, fontSize = 10.sp)
            }
        },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 500.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(color = SoftBlue, shape = RoundedCornerShape(13.dp)) {
                    Column(Modifier.fillMaxWidth().padding(11.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(order.canteenName, color = GreenDark, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                        Text("${order.placedAt} · ${if (order.isPreorder) "Pre-order" else "ASAP pickup"}", color = Muted, fontSize = 9.sp)
                        if (order.estimatedPickupAtMillis > 0L) Text("Estimated pickup · ${formatPickupDateTime(order.estimatedPickupAtMillis)}", color = Ink, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                    }
                }
                Text("ITEM BREAKDOWN", color = Muted, fontWeight = FontWeight.ExtraBold, fontSize = 8.sp, letterSpacing = 1.sp)
                order.items.forEach { line ->
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        val addOnUnitTotal = line.customizations.sumOf { it.additionalPrice }
                        val baseUnitPrice = (line.price - addOnUnitTotal).coerceAtLeast(0)
                        BillRow("${line.quantity} × ${line.name} · ₹$baseUnitPrice each", "₹${baseUnitPrice * line.quantity}")
                        line.customizations.forEach { option ->
                            BillRow("  ${option.name} × ${line.quantity}", "+₹${option.additionalPrice * line.quantity}")
                        }
                        if (line.customizations.isNotEmpty()) {
                            BillRow("  Item total", "₹${line.price * line.quantity}", bold = true)
                        }
                    }
                }
                Divider(color = Line)
                Text("PAYMENT SUMMARY", color = Muted, fontWeight = FontWeight.ExtraBold, fontSize = 8.sp, letterSpacing = 1.sp)
                BillRow("Item subtotal", "₹${order.itemSubtotal}")
                BillRow("Platform fee", "₹${order.platformFee}")
                BillRow("Taxes", "₹${order.taxAmount}")
                if (order.discountAmount > 0) BillRow("Student offer · ${order.discountCode}", "−₹${order.discountAmount}")
                Divider(color = Line)
                BillRow("Total amount", "₹${order.payableTotal}", bold = true)
                Divider(color = Line)
                Text("ORDER DETAILS", color = Muted, fontWeight = FontWeight.ExtraBold, fontSize = 8.sp, letterSpacing = 1.sp)
                BillRow("Order type", if (order.isPreorder) "Pre-order" else "ASAP pickup")
                BillRow("Order status", order.status.displayName)
                BillRow("Payment method", order.paymentMethod)
                BillRow("Payment status", paymentLabel(order.paymentStatus))
                if (order.transactionReference.isNotBlank()) BillRow("Transaction reference", order.transactionReference)
                if (order.rejectionReason.isNotBlank()) Text("Reason: ${order.rejectionReason}", color = Color(0xFFB6423D), fontSize = 10.sp)
                BillRow("Pickup code", order.pickupCode, bold = true)
                Text("Keep this receipt for your records. QuickBite local receipts are generated on this device.", color = Muted, fontSize = 8.sp, lineHeight = 12.sp)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } }
    )
}

private fun paymentLabel(status: String): String = when (status) {
    "PAID" -> "Paid"
    "PENDING" -> "Pending confirmation"
    "FAILED" -> "Failed / not paid"
    else -> "Pay at pickup"
}

@Composable
private fun CanteenOrdersScreen(
    state: AppUiState,
    onSelectCanteen: (String) -> Unit,
    onAdvance: (String) -> Unit,
    onReject: (String, String) -> String?,
    onScan: () -> Unit,
    onManualPickup: (String) -> String,
    scanMessage: String,
    onToggleCanteen: (String, Boolean) -> Unit,
    onTogglePause: (String, Boolean) -> Unit,
    onSaveOperatingHours: (String, Boolean, String, String) -> String?,
    isCanteenAcceptingOrders: (String, Long) -> Boolean
) {
    var expanded by remember { mutableStateOf(false) }
    var showCodeDialog by remember { mutableStateOf(false) }
    var pickupCode by remember { mutableStateOf("") }
    var manualMessage by remember { mutableStateOf("") }
    var queueFilter by remember { mutableStateOf("All") }
    var nowTick by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            nowTick = System.currentTimeMillis()
        }
    }
    val context = LocalContext.current
    val canteen = state.canteens.firstOrNull { it.id == state.selectedCanteenId }

    if (canteen == null) {
        Box(Modifier.fillMaxSize().background(Canvas).padding(24.dp), contentAlignment = Alignment.Center) {
            Card(colors = CardDefaults.cardColors(containerColor = White), shape = RoundedCornerShape(24.dp)) {
                Column(Modifier.fillMaxWidth().padding(25.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(72.dp).clip(RoundedCornerShape(23.dp)).background(Mint), contentAlignment = Alignment.Center) { Text("🏪", fontSize = 34.sp) }
                    Spacer(Modifier.height(14.dp))
                    Text("Let's set up your outlet", color = Ink, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.height(7.dp))
                    Text("Add your canteen from My menu. Once your outlet is live, new student orders will appear here.", color = Muted, fontSize = 12.sp, lineHeight = 18.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            }
        }
        return
    }

    val orders = state.orders
        .filter { it.canteenId == canteen.id && it.status !in listOf(OrderStatus.COMPLETED, OrderStatus.REJECTED, OrderStatus.CANCELLED) }
        .sortedWith(compareBy<FoodOrder> { when (it.status) {
            OrderStatus.PLACED -> 0
            OrderStatus.ACCEPTED -> 1
            OrderStatus.PREPARING -> 2
            OrderStatus.READY -> 3
            else -> 4
        } }.thenBy { it.placedAtEpochMillis })
    val completed = state.orders.count { it.canteenId == canteen.id && it.status == OrderStatus.COMPLETED }
    val acceptingOrders = isCanteenAcceptingOrders(canteen.id, nowTick)
    val paused = canteen.id in state.temporarilyPausedCanteenIds
    val todayStart = Calendar.getInstance().apply {
        timeInMillis = nowTick
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val tomorrowStart = todayStart + 24L * 60L * 60L * 1000L
    val completedToday = state.orders.filter {
        it.canteenId == canteen.id && it.status == OrderStatus.COMPLETED &&
                it.completedAtEpochMillis >= todayStart && it.completedAtEpochMillis < tomorrowStart
    }
    val completedValueToday = completedToday.sumOf { it.payableTotal }
    val lowStockItems = state.customMenu.filter { item ->
        canteen.id in item.canteens && run {
            val key = "${canteen.id}:${item.id}"
            val quantity = state.stockQuantities[key]
            quantity != null && quantity > 0 && quantity <= (state.lowStockThresholds[key] ?: 5)
        }
    }
    val outOfStockCount = state.customMenu.count { item ->
        canteen.id in item.canteens && state.stockQuantities["${canteen.id}:${item.id}"] == 0
    }
    val filteredOrders = when (queueFilter) {
        "New" -> orders.filter { it.status == OrderStatus.PLACED }
        "Accepted" -> orders.filter { it.status == OrderStatus.ACCEPTED }
        "Preparing" -> orders.filter { it.status == OrderStatus.PREPARING }
        "Ready" -> orders.filter { it.status == OrderStatus.READY }
        else -> orders
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Canvas),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        item {
            Column {
                Text("YOUR COUNTER", color = GreenDark, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp)
                Spacer(Modifier.height(4.dp))
                Text("Kitchen mode", fontSize = 28.sp, fontWeight = FontWeight.Black, color = Ink, letterSpacing = (-0.7).sp)
                Text("Stay on top of every order and pickup.", fontSize = 11.sp, color = Muted)
            }
        }
        item {
            Box {
                OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), contentPadding = PaddingValues(horizontal = 13.dp, vertical = 11.dp)) {
                    Box(Modifier.size(39.dp).clip(RoundedCornerShape(12.dp)).background(Mint), contentAlignment = Alignment.Center) { Text("🏪", fontSize = 20.sp) }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.Start) {
                        Text(canteen.name, color = Ink, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                        Text(canteen.location, color = Muted, fontSize = 10.sp)
                    }
                    Text("Switch outlet  ⌄", color = GreenDark, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    state.canteens.forEach { option -> DropdownMenuItem(text = { Text(option.name) }, onClick = { onSelectCanteen(option.id); expanded = false }) }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Navy), shape = RoundedCornerShape(19.dp)) {
                Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (acceptingOrders) "You're open for orders" else "Orders are not being accepted", color = White, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                        val reason = when {
                            paused -> "Temporary pause is active. Resume when the kitchen is ready."
                            canteen.operatingHoursEnabled && !acceptingOrders -> "Outside scheduled hours · ${canteen.openingTime}–${canteen.closingTime}"
                            canteen.id !in state.openCanteenIds -> "Manual order acceptance is switched off."
                            else -> "Students can discover your menu and order now."
                        }
                        Text(reason, color = Color(0xFFD2DAE4), fontSize = 9.sp, lineHeight = 14.sp)
                    }
                    Switch(checked = canteen.id in state.openCanteenIds, onCheckedChange = { onToggleCanteen(canteen.id, it) })
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = White), shape = RoundedCornerShape(16.dp)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Temporary pause", color = Ink, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                        Text("Pause new orders without changing your regular schedule.", color = Muted, fontSize = 9.sp)
                    }
                    Switch(checked = paused, onCheckedChange = { onTogglePause(canteen.id, it) })
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                MetricCard("ACTIVE", orders.size.toString(), "Orders in queue", Modifier.weight(1f))
                MetricCard("COMPLETED", completed.toString(), "Picked up", Modifier.weight(1f))
                MetricCard("EST. QUEUE", "${canteen.queueMinutes}m", "Current wait", Modifier.weight(1f))
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFEDE9FF)), shape = RoundedCornerShape(19.dp)) {
                Column(Modifier.fillMaxWidth().padding(14.dp)) {
                    Text("TODAY'S SALES SUMMARY", color = GreenDark, fontSize = 8.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Column(Modifier.weight(1f)) {
                            Text("₹$completedValueToday", color = Ink, fontSize = 26.sp, fontWeight = FontWeight.Black)
                            Text("Completed order value", color = Muted, fontSize = 9.sp)
                        }
                        Surface(color = White, shape = RoundedCornerShape(12.dp)) {
                            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(completedToday.size.toString(), color = Ink, fontWeight = FontWeight.Black, fontSize = 18.sp)
                                Text("PICKED UP", color = Muted, fontSize = 7.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Text("Based on orders marked Completed today; this is order value, not payment settlement verification.", color = Muted, fontSize = 8.sp, lineHeight = 12.sp)
                }
            }
        }
        if (lowStockItems.isNotEmpty() || outOfStockCount > 0) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF1D9)), shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp)) {
                        Text("INVENTORY ALERT", color = Color(0xFF986000), fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = 0.8.sp)
                        Text(buildString {
                            if (outOfStockCount > 0) append("$outOfStockCount item(s) out of stock. ")
                            if (lowStockItems.isNotEmpty()) append("Low stock: ${lowStockItems.joinToString { it.name }}.")
                        }, color = Ink, fontSize = 10.sp, lineHeight = 15.sp)
                    }
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = White), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.fillMaxWidth().padding(13.dp)) {
                    Text("PICKUP VERIFICATION", color = Muted, fontSize = 8.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.1.sp)
                    Spacer(Modifier.height(9.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onScan, modifier = Modifier.weight(1f).height(47.dp), shape = RoundedCornerShape(13.dp), colors = ButtonDefaults.buttonColors(containerColor = GreenDark)) { Text("▦  Scan QR", fontWeight = FontWeight.Bold, fontSize = 11.sp) }
                        OutlinedButton(onClick = { showCodeDialog = true }, modifier = Modifier.weight(1f).height(47.dp), shape = RoundedCornerShape(13.dp)) { Text("Enter pickup code", fontSize = 10.sp) }
                    }
                    if (scanMessage.isNotBlank()) Text(scanMessage, color = GreenDark, fontSize = 10.sp, modifier = Modifier.padding(top = 7.dp))
                    if (manualMessage.isNotBlank()) Text(manualMessage, color = GreenDark, fontSize = 10.sp, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Kitchen queue", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Ink)
                    Text("Orders grouped by their current stage", fontSize = 10.sp, color = Muted)
                }
                Surface(color = Mint, shape = RoundedCornerShape(50)) { Text("${orders.size} active", color = GreenDark, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) }
            }
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                val filters = listOf(
                    "All" to orders.size,
                    "New" to orders.count { it.status == OrderStatus.PLACED },
                    "Accepted" to orders.count { it.status == OrderStatus.ACCEPTED },
                    "Preparing" to orders.count { it.status == OrderStatus.PREPARING },
                    "Ready" to orders.count { it.status == OrderStatus.READY }
                )
                items(filters) { (label, count) ->
                    FilterChip(selected = queueFilter == label, onClick = { queueFilter = label }, label = { Text("$label · $count", fontSize = 9.sp) })
                }
            }
        }
        if (filteredOrders.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = White), shape = RoundedCornerShape(19.dp)) {
                    EmptyState(if (orders.isEmpty()) "The kitchen is clear" else "No $queueFilter orders", if (orders.isEmpty()) "New orders from students will show up here." else "Orders will appear here when they reach this stage.", "🍽️")
                }
            }
        } else {
            items(filteredOrders, key = { it.id }) { order -> CanteenOrderCard(order, onAdvance, onReject) }
        }
    }

    if (showCodeDialog) {
        AlertDialog(
            onDismissRequest = { showCodeDialog = false }, containerColor = White,
            title = { Text("Verify pickup", color = Ink, fontWeight = FontWeight.ExtraBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Enter the student's 4-digit pickup code to complete a ready order.", color = Muted, fontSize = 11.sp)
                    OutlinedTextField(value = pickupCode, onValueChange = { pickupCode = it.filter(Char::isDigit).take(4) }, label = { Text("Pickup code") }, singleLine = true)
                    if (manualMessage.isNotBlank()) Text(manualMessage, color = GreenDark, fontSize = 10.sp)
                }
            },
            confirmButton = { TextButton(onClick = {
                manualMessage = onManualPickup(pickupCode)
                Toast.makeText(context, manualMessage, Toast.LENGTH_LONG).show()
                if (manualMessage.startsWith("Pickup verified")) { showCodeDialog = false; pickupCode = "" }
            }) { Text("Verify pickup", color = GreenDark, fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton(onClick = { showCodeDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun MetricCard(label: String, value: String, description: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier, colors = CardDefaults.cardColors(containerColor = White), shape = RoundedCornerShape(17.dp), elevation = CardDefaults.cardElevation(1.dp)) {
        Column(Modifier.fillMaxWidth().padding(11.dp)) {
            Text(label, color = Muted, fontSize = 7.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.7.sp, maxLines = 1)
            Spacer(Modifier.height(5.dp))
            Text(value, color = Ink, fontSize = 20.sp, fontWeight = FontWeight.Black, maxLines = 1)
            Text(description, color = Muted, fontSize = 8.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun CanteenOrderCard(
    order: FoodOrder,
    onAdvance: (String) -> Unit,
    onReject: (String, String) -> String?
) {
    val waitingForPayment = order.status == OrderStatus.PLACED && order.paymentMethod == "UPI payment" && order.paymentStatus != "PAID"
    val context = LocalContext.current
    var showRejectDialog by remember(order.id) { mutableStateOf(false) }
    var rejectionReason by remember(order.id) { mutableStateOf("") }
    val action = when (order.status) {
        OrderStatus.PLACED -> if (waitingForPayment) "Awaiting UPI payment" else "Accept order"
        OrderStatus.ACCEPTED -> "Start preparing"
        OrderStatus.PREPARING -> "Mark ready for pickup"
        OrderStatus.READY -> "Waiting for student pickup"
        else -> order.status.displayName
    }
    Card(colors = CardDefaults.cardColors(containerColor = White), shape = RoundedCornerShape(20.dp), elevation = CardDefaults.cardElevation(2.dp)) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(order.id, color = Ink, fontWeight = FontWeight.Black, fontSize = 14.sp)
                    Text(if (order.isPreorder) "PRE-ORDER · ${order.scheduledLabel}" else "ASAP ORDER · ${order.placedAt}", color = GreenDark, fontSize = 8.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.6.sp)
                    Text("Student · ${order.customerEmail}", color = Muted, fontSize = 8.sp)
                    if (order.estimatedPickupAtMillis > 0L) Text("Estimated pickup · ${formatPickupDateTime(order.estimatedPickupAtMillis)}", color = GreenDark, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                }
                StatusPill(order.status)
            }
            Divider(Modifier.padding(vertical = 10.dp), color = Line)
            order.items.forEach { line ->
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)).background(Mint), contentAlignment = Alignment.Center) { Text(line.emoji, fontSize = 17.sp) }
                    Spacer(Modifier.width(8.dp))
                    Text("${line.quantity} × ${line.name}", color = Ink, fontSize = 11.sp, modifier = Modifier.weight(1f), fontWeight = FontWeight.Medium)
                    Text("₹${line.price * line.quantity}", color = Muted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.height(10.dp))
            Surface(color = Canvas, shape = RoundedCornerShape(13.dp)) {
                Row(Modifier.fillMaxWidth().padding(11.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("PICKUP CODE", color = Muted, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                        Text(order.pickupCode, color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("TOTAL", color = Muted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                        Text("₹${order.payableTotal}", color = Ink, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            when (order.status) {
                OrderStatus.PLACED -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { showRejectDialog = true },
                            enabled = order.paymentStatus != "PAID",
                            modifier = Modifier.weight(0.85f).height(47.dp),
                            shape = RoundedCornerShape(13.dp)
                        ) { Text("Reject", color = Color(0xFFB6423D), fontWeight = FontWeight.Bold, fontSize = 11.sp) }
                        Button(
                            onClick = { onAdvance(order.id) }, enabled = !waitingForPayment,
                            modifier = Modifier.weight(1.15f).height(47.dp), shape = RoundedCornerShape(13.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = GreenDark)
                        ) { Text(action, fontWeight = FontWeight.Bold, fontSize = 11.sp) }
                    }
                    if (order.paymentStatus == "PAID") {
                        Text("Payment is marked paid. Resolve the payment/refund before rejecting this order.", color = Muted, fontSize = 8.sp, modifier = Modifier.padding(top = 5.dp))
                    }
                }
                OrderStatus.ACCEPTED, OrderStatus.PREPARING -> {
                    Button(onClick = { onAdvance(order.id) }, modifier = Modifier.fillMaxWidth().height(47.dp), shape = RoundedCornerShape(13.dp), colors = ButtonDefaults.buttonColors(containerColor = GreenDark)) {
                        Text(action, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }
                OrderStatus.READY -> {
                    Surface(color = Mint, shape = RoundedCornerShape(13.dp)) {
                        Text("Scan the student's QR or enter their pickup code above to confirm handoff.", color = Ink, fontSize = 10.sp, lineHeight = 15.sp, modifier = Modifier.fillMaxWidth().padding(12.dp))
                    }
                }
                else -> Unit
            }
        }
    }

    if (showRejectDialog) {
        AlertDialog(
            onDismissRequest = { showRejectDialog = false },
            containerColor = White,
            title = { Text("Reject this order?", color = Ink, fontWeight = FontWeight.ExtraBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("The student will receive a rejection update. Add a short reason so they know what happened.", color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
                    OutlinedTextField(
                        value = rejectionReason,
                        onValueChange = { rejectionReason = it.take(140) },
                        label = { Text("Reason (optional)") },
                        placeholder = { Text("e.g. Item is unavailable") },
                        singleLine = false,
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val result = onReject(order.id, rejectionReason)
                    if (result == null) showRejectDialog = false
                    else Toast.makeText(context, result, Toast.LENGTH_LONG).show()
                }) { Text("Reject order", color = Color(0xFFB6423D), fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showRejectDialog = false }) { Text("Keep order") } }
        )
    }
}

@Composable
private fun MenuManagementScreen(
    state: AppUiState,
    menu: List<FoodItem>,
    onSelectCanteen: (String) -> Unit,
    onToggleAvailability: (String, String, Boolean) -> Unit,
    onAddItem: (FoodItem, Int, Int) -> Unit,
    onUpdateItem: (FoodItem) -> Unit,
    onDeleteItem: (String, String) -> Unit,
    onSaveVpa: (String) -> Unit,
    onToggleCanteen: (String, Boolean) -> Unit,
    onAddCanteen: (String, String, Int) -> String?,
    onSetStock: (String, String, Int, Int) -> String?,
    onTogglePause: (String, Boolean) -> Unit,
    onSaveOperatingHours: (String, Boolean, String, String) -> String?,
    isCanteenAcceptingOrders: (String, Long) -> Boolean,
    discountOffers: List<DiscountOffer>,
    mealCombos: List<MealCombo>,
    onSaveDiscountOffer: (String, String, String, String, Int, Int, Int) -> String?,
    onToggleDiscountOffer: (String, Boolean) -> Unit,
    onDeleteDiscountOffer: (String) -> Unit,
    onSaveMealCombo: (String, String, String, Set<String>, Int) -> String?,
    onToggleMealCombo: (String, Boolean) -> Unit,
    onDeleteMealCombo: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showCanteenDialog by remember { mutableStateOf(false) }
    var showHoursDialog by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<FoodItem?>(null) }
    var deletingItem by remember { mutableStateOf<FoodItem?>(null) }
    var stockEditingItem by remember { mutableStateOf<FoodItem?>(null) }
    var showDiscountDialog by remember { mutableStateOf(false) }
    var showComboDialog by remember { mutableStateOf(false) }
    var vpa by remember(state.merchantUpiId) { mutableStateOf(state.merchantUpiId) }
    var nowTick by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) { delay(30_000); nowTick = System.currentTimeMillis() }
    }
    val canteen = state.canteens.firstOrNull { it.id == state.selectedCanteenId }
    val context = LocalContext.current

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Canvas),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        item {
            Column {
                Text("OUTLET STUDIO", color = GreenDark, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp)
                Spacer(Modifier.height(4.dp))
                Text("Your food lineup", fontSize = 27.sp, fontWeight = FontWeight.Black, color = Ink, letterSpacing = (-0.7).sp)
                Text("Keep your outlet details and menu up to date.", fontSize = 11.sp, color = Muted)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { showCanteenDialog = true }, modifier = Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = GreenDark)) { Text("＋ Add outlet", fontWeight = FontWeight.Bold, fontSize = 11.sp) }
                if (canteen != null) OutlinedButton(onClick = { showAddDialog = true }, modifier = Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(14.dp)) { Text("＋ Add food", fontWeight = FontWeight.Bold, fontSize = 11.sp) }
            }
        }
        if (canteen == null) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = White), shape = RoundedCornerShape(22.dp)) {
                    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(70.dp).clip(RoundedCornerShape(23.dp)).background(Mint), contentAlignment = Alignment.Center) { Text("🏪", fontSize = 34.sp) }
                        Spacer(Modifier.height(12.dp))
                        Text("Build your first outlet", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                        Spacer(Modifier.height(5.dp))
                        Text("Add the canteen name and location. Then publish food items, prices and preparation times for students to discover.", color = Muted, fontSize = 11.sp, lineHeight = 17.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                }
            }
        } else {
            val isOpen = isCanteenAcceptingOrders(canteen.id, nowTick)
            val manuallyEnabled = canteen.id in state.openCanteenIds
            val temporarilyPaused = canteen.id in state.temporarilyPausedCanteenIds
            val lowStockItems = menu.filter { item ->
                val key = "${canteen.id}:${item.id}"
                val stock = state.stockQuantities[key]
                stock != null && stock > 0 && stock <= (state.lowStockThresholds[key] ?: 5)
            }
            val outOfStockItems = menu.filter { item -> state.stockQuantities["${canteen.id}:${item.id}"] == 0 }
            item {
                Box {
                    OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), contentPadding = PaddingValues(horizontal = 13.dp, vertical = 11.dp)) {
                        Box(Modifier.size(39.dp).clip(RoundedCornerShape(12.dp)).background(Mint), contentAlignment = Alignment.Center) { Text("🏪", fontSize = 20.sp) }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.Start) {
                            Text(canteen.name, color = Ink, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                            Text(canteen.location, color = Muted, fontSize = 10.sp)
                        }
                        Text("Change  ⌄", color = GreenDark, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        state.canteens.forEach { option -> DropdownMenuItem(text = { Text(option.name) }, onClick = { onSelectCanteen(option.id); expanded = false }) }
                    }
                }
            }
            item {
                Card(colors = CardDefaults.cardColors(containerColor = White), shape = RoundedCornerShape(17.dp)) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(if (isOpen) "Outlet accepting orders" else "Outlet currently closed", color = if (isOpen) Color(0xFF147A57) else Color(0xFFB64C45), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                            Text(if (isOpen) "Your menu is visible to students." else "Students cannot place new orders right now.", color = Muted, fontSize = 9.sp)
                        }
                        Switch(checked = manuallyEnabled, onCheckedChange = { onToggleCanteen(canteen.id, it) })
                    }
                }
            }
            item {
                Card(colors = CardDefaults.cardColors(containerColor = White), shape = RoundedCornerShape(17.dp)) {
                    Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Operating hours", color = Ink, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                                Text(if (canteen.operatingHoursEnabled) "Scheduled ${canteen.openingTime} – ${canteen.closingTime}" else "Schedule disabled · manual controls only", color = Muted, fontSize = 9.sp)
                            }
                            TextButton(onClick = { showHoursDialog = true }) { Text("Edit hours", color = GreenDark, fontWeight = FontWeight.Bold, fontSize = 10.sp) }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Enforce operating hours", color = Ink, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                Text("Automatically stop new orders outside the schedule.", color = Muted, fontSize = 8.sp)
                            }
                            Switch(
                                checked = canteen.operatingHoursEnabled,
                                onCheckedChange = { enabled ->
                                    val error = onSaveOperatingHours(canteen.id, enabled, canteen.openingTime, canteen.closingTime)
                                    if (error != null) Toast.makeText(context, error, Toast.LENGTH_LONG).show()
                                }
                            )
                        }
                        Divider(color = Line)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Temporary pause", color = Ink, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                Text("Pause incoming orders without changing opening hours.", color = Muted, fontSize = 8.sp)
                            }
                            Switch(checked = temporarilyPaused, onCheckedChange = { onTogglePause(canteen.id, it) })
                        }
                    }
                }
            }
            if (outOfStockItems.isNotEmpty() || lowStockItems.isNotEmpty()) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF1D9)), shape = RoundedCornerShape(16.dp)) {
                        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("STOCK ALERTS", color = Color(0xFF986000), fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                            if (outOfStockItems.isNotEmpty()) Text("Out of stock: ${outOfStockItems.joinToString { it.name }}", color = Ink, fontSize = 9.sp)
                            if (lowStockItems.isNotEmpty()) Text("Running low: ${lowStockItems.joinToString { it.name }}", color = Ink, fontSize = 9.sp)
                            Text("Update quantities below to keep student availability accurate.", color = Muted, fontSize = 8.sp)
                        }
                    }
                }
            }
            item {
                Card(colors = CardDefaults.cardColors(containerColor = White), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("MEAL COMBOS", color = GreenDark, fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                                Text("Bundle dishes at a better price", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                            }
                            TextButton(onClick = { showComboDialog = true }, enabled = menu.size >= 2) { Text("＋ Create", color = GreenDark, fontWeight = FontWeight.Bold) }
                        }
                        val outletCombos = mealCombos.filter { it.canteenId == canteen.id }
                        if (outletCombos.isEmpty()) Text("Create a combo with 2–6 dishes from your menu.", color = Muted, fontSize = 9.sp)
                        outletCombos.forEach { combo ->
                            val names = combo.components.keys.mapNotNull { id -> menu.firstOrNull { it.id == id }?.name }
                            Row(Modifier.fillMaxWidth().background(Canvas, RoundedCornerShape(13.dp)).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(combo.name, color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    Text(names.joinToString(" + ").ifBlank { "Some dishes are no longer listed" }, color = Muted, fontSize = 8.sp)
                                    Text("₹${combo.comboPrice} · ${if (combo.active) "Published" else "Paused"}", color = GreenDark, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                }
                                Switch(checked = combo.active, onCheckedChange = { onToggleMealCombo(combo.id, it) })
                                TextButton(onClick = { onDeleteMealCombo(combo.id) }) { Text("Delete", color = Orange, fontSize = 8.sp) }
                            }
                        }
                    }
                }
            }
            item {
                Card(colors = CardDefaults.cardColors(containerColor = White), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("STUDENT OFFERS", color = GreenDark, fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                                Text("Create promo codes for students", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                            }
                            TextButton(onClick = { showDiscountDialog = true }) { Text("＋ Add offer", color = GreenDark, fontWeight = FontWeight.Bold) }
                        }
                        val outletOffers = discountOffers.filter { it.canteenId == canteen.id }
                        if (outletOffers.isEmpty()) Text("No offers yet. Create a code such as CAMPUS10.", color = Muted, fontSize = 9.sp)
                        outletOffers.forEach { offer ->
                            Row(Modifier.fillMaxWidth().background(Canvas, RoundedCornerShape(13.dp)).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(offer.title, color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    Text(offer.code, color = GreenDark, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                                    Text(if (offer.discountType == "PERCENT") "${offer.value}% off · min. ₹${offer.minimumOrder}" else "₹${offer.value} off · min. ₹${offer.minimumOrder}", color = Muted, fontSize = 8.sp)
                                }
                                Switch(checked = offer.active, onCheckedChange = { onToggleDiscountOffer(offer.id, it) })
                                TextButton(onClick = { onDeleteDiscountOffer(offer.id) }) { Text("Delete", color = Orange, fontSize = 8.sp) }
                            }
                        }
                    }
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Your food menu", fontSize = 18.sp, color = Ink, fontWeight = FontWeight.ExtraBold)
                        Text("${menu.size} items · Edit pricing and availability", color = Muted, fontSize = 10.sp)
                    }
                    TextButton(onClick = { showAddDialog = true }) { Text("＋ Add item", color = GreenDark, fontWeight = FontWeight.Bold) }
                }
            }
            if (menu.isEmpty()) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = White), shape = RoundedCornerShape(18.dp)) {
                        EmptyState("Your menu is ready for its first dish", "Add a food item and it will appear in the student menu.", "🍲")
                    }
                }
            } else {
                items(menu, key = { it.id }) { item ->
                    val availabilityEnabled = "${canteen.id}:${item.id}" in state.availableItemKeys
                    val stockKey = "${canteen.id}:${item.id}"
                    val stock = state.stockQuantities[stockKey]
                    val threshold = state.lowStockThresholds[stockKey] ?: 5
                    val stockLabel = when {
                        stock == null -> "Stock not set"
                        stock == 0 -> "OUT OF STOCK"
                        stock <= threshold -> "LOW STOCK · $stock left"
                        else -> "$stock units in stock"
                    }
                    val stockColor = when {
                        stock == null -> Muted
                        stock == 0 -> Color(0xFFB6423D)
                        stock <= threshold -> Color(0xFF986000)
                        else -> Color(0xFF147A57)
                    }
                    Card(colors = CardDefaults.cardColors(containerColor = White), shape = RoundedCornerShape(17.dp), elevation = CardDefaults.cardElevation(1.dp)) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(52.dp).clip(RoundedCornerShape(15.dp)).background(Mint), contentAlignment = Alignment.Center) { Text(item.emoji, fontSize = 27.sp) }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(item.name, color = Ink, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    Spacer(Modifier.width(5.dp))
                                    DietaryBadge(isVegetarian = item.isVegetarian)
                                }
                                Text("₹${item.price} · ${item.prepMinutes} min · ${item.category}", color = Muted, fontSize = 9.sp)
                                Text(stockLabel, color = stockColor, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                                Text(if (availabilityEnabled) "Published to students" else "Hidden from student menu", color = if (availabilityEnabled) Color(0xFF147A57) else Color(0xFFB64C45), fontSize = 8.sp)
                                TextButton(onClick = { stockEditingItem = item }, contentPadding = PaddingValues(0.dp)) { Text(if (stock == null) "＋ Set stock" else "Manage stock", fontSize = 9.sp, color = GreenDark, fontWeight = FontWeight.Bold) }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                TextButton(onClick = { editingItem = item }) { Text("Edit", fontSize = 9.sp, color = GreenDark) }
                                TextButton(onClick = { deletingItem = item }) { Text("Delete", fontSize = 9.sp, color = Color(0xFFB64C45)) }
                            }
                            Switch(checked = availabilityEnabled, onCheckedChange = { onToggleAvailability(canteen.id, item.id, it) })
                        }
                    }
                }
            }
            item {
                Card(colors = CardDefaults.cardColors(containerColor = White), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.fillMaxWidth().padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).background(Mint), contentAlignment = Alignment.Center) { Text("₹", color = GreenDark, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
                            Spacer(Modifier.width(9.dp))
                            Column {
                                Text("Payment setup", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                                Text("Configure UPI for online checkout", color = Muted, fontSize = 9.sp)
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(value = vpa, onValueChange = { vpa = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Canteen UPI ID / VPA") }, placeholder = { Text("canteen@bank") }, shape = RoundedCornerShape(14.dp))
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Used at student checkout", color = Muted, fontSize = 9.sp, modifier = Modifier.weight(1f))
                            Button(onClick = { onSaveVpa(vpa); Toast.makeText(context, "UPI ID saved", Toast.LENGTH_SHORT).show() }, enabled = vpa.contains("@"), shape = RoundedCornerShape(11.dp), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)) { Text("Save details", fontSize = 10.sp) }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(14.dp)) }
    }

    if (showComboDialog && canteen != null) AddMealComboDialog(
        menu = menu,
        onDismiss = { showComboDialog = false },
        onSave = { name, description, selectedItems, price ->
            val error = onSaveMealCombo(canteen.id, name, description, selectedItems, price)
            if (error == null) showComboDialog = false else Toast.makeText(context, error, Toast.LENGTH_LONG).show()
        }
    )
    if (showDiscountDialog && canteen != null) AddDiscountOfferDialog(
        onDismiss = { showDiscountDialog = false },
        onSave = { title, code, type, value, minimum ->
            val error = onSaveDiscountOffer(canteen.id, title, code, type, value, minimum, 0)
            if (error == null) showDiscountDialog = false else Toast.makeText(context, error, Toast.LENGTH_LONG).show()
        }
    )
    if (showCanteenDialog) AddCanteenDialog(onDismiss = { showCanteenDialog = false }, onSave = { name, location, queue ->
        val error = onAddCanteen(name, location, queue)
        if (error == null) showCanteenDialog = false else Toast.makeText(context, error, Toast.LENGTH_LONG).show()
    })
    if (showAddDialog && canteen != null) AddMenuItemDialog(canteen.id, onDismiss = { showAddDialog = false }, onSave = { item, stock, threshold -> onAddItem(item, stock, threshold); showAddDialog = false })
    if (showHoursDialog && canteen != null) OperatingHoursDialog(
        canteen = canteen,
        onDismiss = { showHoursDialog = false },
        onSave = { enabled, opening, closing ->
            val error = onSaveOperatingHours(canteen.id, enabled, opening, closing)
            if (error == null) showHoursDialog = false else Toast.makeText(context, error, Toast.LENGTH_LONG).show()
        }
    )
    stockEditingItem?.let { item ->
        val key = "${canteen?.id}:${item.id}"
        StockManagementDialog(
            itemName = item.name,
            currentQuantity = state.stockQuantities[key],
            currentThreshold = state.lowStockThresholds[key] ?: 5,
            onDismiss = { stockEditingItem = null },
            onSave = { quantity, threshold ->
                val error = canteen?.let { onSetStock(it.id, item.id, quantity, threshold) } ?: "Select a canteen first."
                if (error == null) stockEditingItem = null else Toast.makeText(context, error, Toast.LENGTH_LONG).show()
            }
        )
    }
    editingItem?.let { item ->
        EditMenuItemDialog(item, onDismiss = { editingItem = null }, onSave = { updated ->
            onUpdateItem(updated)
            editingItem = null
        })
    }
    deletingItem?.let { item ->
        AlertDialog(
            onDismissRequest = { deletingItem = null },
            containerColor = White,
            title = { Text("Remove ${item.name}?", color = Ink, fontWeight = FontWeight.ExtraBold) },
            text = { Text("This removes the dish from ${canteen?.name ?: "this outlet"}. Existing order receipts will keep their saved item details.", color = Muted, fontSize = 11.sp, lineHeight = 16.sp) },
            confirmButton = {
                TextButton(onClick = {
                    canteen?.let { onDeleteItem(it.id, item.id) }
                    deletingItem = null
                    Toast.makeText(context, "${item.name} removed from menu", Toast.LENGTH_SHORT).show()
                }) { Text("Remove item", color = Color(0xFFB64C45), fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { deletingItem = null }) { Text("Keep item", color = Muted) } }
        )
    }
}

@Composable
private fun GroupOrderCard(
    members: List<String>,
    activeMember: String,
    onSaveMembers: (List<String>) -> String?,
    onSelectMember: (String) -> Unit
) {
    var showEditor by remember { mutableStateOf(false) }
    var memberText by remember(members) { mutableStateOf(members.joinToString(", ")) }
    var memberMenuExpanded by remember { mutableStateOf(false) }
    val context = LocalContext.current
    Card(colors = CardDefaults.cardColors(containerColor = White), shape = RoundedCornerShape(18.dp), elevation = CardDefaults.cardElevation(0.dp)) {
        Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(39.dp).clip(RoundedCornerShape(13.dp)).background(SoftBlue), contentAlignment = Alignment.Center) { Text("👯", fontSize = 21.sp) }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("ORDER WITH YOUR CREW", color = GreenDark, fontSize = 8.sp, fontWeight = FontWeight.Black, letterSpacing = 0.8.sp)
                    Text(if (members.isEmpty()) "Making it a group thing?" else "${members.size + 1} people in this bag", color = Ink, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                }
                TextButton(onClick = { memberText = members.joinToString(", "); showEditor = true }) { Text(if (members.isEmpty()) "＋ Add people" else "Edit group", color = GreenDark, fontSize = 9.sp, fontWeight = FontWeight.Bold) }
            }
            if (members.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Adding food for", color = Muted, fontSize = 9.sp, modifier = Modifier.padding(end = 7.dp))
                    Box {
                        Surface(color = Mint, shape = RoundedCornerShape(50), modifier = Modifier.clickable { memberMenuExpanded = true }) {
                            Text("$activeMember  ⌄", color = GreenDark, fontSize = 9.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp))
                        }
                        DropdownMenu(expanded = memberMenuExpanded, onDismissRequest = { memberMenuExpanded = false }) {
                            (listOf("You") + members).forEach { name ->
                                DropdownMenuItem(text = { Text(name) }, onClick = { onSelectMember(name); memberMenuExpanded = false })
                            }
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Text("Items stay tagged by person", color = Muted, fontSize = 8.sp)
                }
            } else {
                Text("Add your friends' names, then switch who you're ordering for as you browse.", color = Muted, fontSize = 9.sp, lineHeight = 14.sp)
            }
            Text("Group ordering is collected on this device for now; invite links and phone-to-phone joining come with sync.", color = Muted, fontSize = 8.sp, lineHeight = 12.sp)
        }
    }
    if (showEditor) {
        AlertDialog(
            onDismissRequest = { showEditor = false },
            containerColor = White,
            title = { Text("Build your group order", color = Ink, fontWeight = FontWeight.Black) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Enter participant names separated by commas. You can add up to 8 friends.", color = Muted, fontSize = 10.sp, lineHeight = 15.sp)
                    OutlinedTextField(
                        value = memberText,
                        onValueChange = { memberText = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Friends' names") },
                        placeholder = { Text("Aarav, Riya, Kabir") },
                        minLines = 2,
                        shape = RoundedCornerShape(13.dp)
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val names = memberText.split(',', '\n').map { it.trim() }.filter { it.isNotBlank() }
                    val error = onSaveMembers(names)
                    if (error == null) showEditor = false else Toast.makeText(context, error, Toast.LENGTH_LONG).show()
                }, colors = ButtonDefaults.buttonColors(containerColor = GreenDark)) { Text("Save group") }
            },
            dismissButton = { TextButton(onClick = { showEditor = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun MealComboCard(
    combo: MealCombo,
    componentNames: List<String>,
    saving: Int,
    onAdd: () -> Unit
) {
    Card(modifier = Modifier.width(218.dp), colors = CardDefaults.cardColors(containerColor = Navy), shape = RoundedCornerShape(19.dp), elevation = CardDefaults.cardElevation(0.dp)) {
        Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(35.dp).clip(RoundedCornerShape(11.dp)).background(Green), contentAlignment = Alignment.Center) { Text("🍱", fontSize = 19.sp) }
                Spacer(Modifier.weight(1f))
                if (saving > 0) Surface(color = Green, shape = RoundedCornerShape(50)) {
                    Text("SAVE ₹$saving", color = Ink, fontSize = 8.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
                }
            }
            Text(combo.name, color = White, fontSize = 14.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(componentNames.joinToString(" + ").ifBlank { combo.description }, color = Color(0xFFD8D3E7), fontSize = 8.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, minLines = 2)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("₹${combo.comboPrice}", color = Green, fontSize = 18.sp, fontWeight = FontWeight.Black)
                Spacer(Modifier.weight(1f))
                Button(onClick = onAdd, shape = RoundedCornerShape(11.dp), colors = ButtonDefaults.buttonColors(containerColor = Green), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp)) {
                    Text("Add combo +", color = Ink, fontSize = 9.sp, fontWeight = FontWeight.Black)
                }
            }
        }
    }
}

@Composable
private fun DiscountOfferCard(offer: DiscountOffer, compact: Boolean = false) {
    val description = if (offer.discountType == "PERCENT") "${offer.value}% off" else "₹${offer.value} off"
    Card(modifier = Modifier.width(if (compact) 190.dp else 220.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFFEAF5C9)), shape = RoundedCornerShape(17.dp), elevation = CardDefaults.cardElevation(0.dp)) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(37.dp).clip(RoundedCornerShape(12.dp)).background(Green), contentAlignment = Alignment.Center) { Text("%", color = Ink, fontWeight = FontWeight.Black, fontSize = 19.sp) }
            Spacer(Modifier.width(9.dp))
            Column(Modifier.weight(1f)) {
                Text(offer.title, color = Ink, fontSize = 10.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(description, color = GreenDark, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                Text("CODE ${offer.code} · MIN ₹${offer.minimumOrder}", color = Muted, fontSize = 7.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
    }
}

@Composable
private fun AddMealComboDialog(
    menu: List<FoodItem>,
    onDismiss: () -> Unit,
    onSave: (String, String, Set<String>, Int) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var selectedIds by remember { mutableStateOf(emptySet<String>()) }
    val regularTotal = menu.filter { it.id in selectedIds }.sumOf { it.price }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = White,
        title = { Text("Create a meal combo 🍱", color = Ink, fontWeight = FontWeight.Black) },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Combo name") }, singleLine = true)
                OutlinedTextField(value = description, onValueChange = { description = it.take(100) }, modifier = Modifier.fillMaxWidth(), label = { Text("Short description") }, singleLine = true)
                Text("Choose 2–6 dishes", color = Ink, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                menu.forEach { item ->
                    Row(Modifier.fillMaxWidth().clickable {
                        selectedIds = if (item.id in selectedIds) selectedIds - item.id else selectedIds + item.id
                    }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = item.id in selectedIds, onCheckedChange = { checked -> selectedIds = if (checked) selectedIds + item.id else selectedIds - item.id })
                        Text("${item.emoji}  ${item.name}", color = Ink, fontSize = 10.sp, modifier = Modifier.weight(1f))
                        Text("₹${item.price}", color = Muted, fontSize = 9.sp)
                    }
                }
                Text("Regular total: ₹$regularTotal", color = Muted, fontSize = 9.sp)
                OutlinedTextField(value = price, onValueChange = { price = it.filter(Char::isDigit).take(5) }, modifier = Modifier.fillMaxWidth(), label = { Text("Combo price (₹)") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(onClick = { onSave(name, description, selectedIds, price.toIntOrNull() ?: 0) }, enabled = name.isNotBlank() && selectedIds.size in 2..6 && (price.toIntOrNull() ?: 0) in 1 until regularTotal, colors = ButtonDefaults.buttonColors(containerColor = GreenDark)) { Text("Save combo") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AddDiscountOfferDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, Int, Int) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("PERCENT") }
    var value by remember { mutableStateOf("10") }
    var minimum by remember { mutableStateOf("0") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = White,
        title = { Text("Create student offer ✦", color = Ink, fontWeight = FontWeight.Black) },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it.take(40) }, modifier = Modifier.fillMaxWidth(), label = { Text("Offer title") }, singleLine = true)
                OutlinedTextField(value = code, onValueChange = { code = it.uppercase(Locale.ROOT).filter { ch -> ch.isLetterOrDigit() }.take(15) }, modifier = Modifier.fillMaxWidth(), label = { Text("Promo code") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    FilterChip(selected = type == "PERCENT", onClick = { type = "PERCENT" }, label = { Text("Percentage") })
                    FilterChip(selected = type == "FIXED", onClick = { type = "FIXED" }, label = { Text("Fixed ₹") })
                }
                OutlinedTextField(value = value, onValueChange = { value = it.filter(Char::isDigit).take(4) }, modifier = Modifier.fillMaxWidth(), label = { Text(if (type == "PERCENT") "Discount percentage" else "Discount amount") }, singleLine = true)
                OutlinedTextField(value = minimum, onValueChange = { minimum = it.filter(Char::isDigit).take(6) }, modifier = Modifier.fillMaxWidth(), label = { Text("Minimum order (₹)") }, singleLine = true)
                Text("Codes are valid only for this canteen. Students enter the code in their bag before checkout.", color = Muted, fontSize = 8.sp, lineHeight = 12.sp)
            }
        },
        confirmButton = {
            Button(onClick = { onSave(title, code, type, value.toIntOrNull() ?: 0, minimum.toIntOrNull() ?: 0) }, enabled = title.isNotBlank() && code.length >= 3 && (value.toIntOrNull() ?: 0) > 0, colors = ButtonDefaults.buttonColors(containerColor = GreenDark)) { Text("Publish offer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun StockManagementDialog(
    itemName: String,
    currentQuantity: Int?,
    currentThreshold: Int,
    onDismiss: () -> Unit,
    onSave: (Int, Int) -> Unit
) {
    var quantity by remember(itemName, currentQuantity) { mutableStateOf((currentQuantity ?: 30).toString()) }
    var threshold by remember(itemName, currentThreshold) { mutableStateOf(currentThreshold.toString()) }
    var error by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = White,
        title = { Text("Manage stock · $itemName", color = Ink, fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("Set the quantity available for this canteen. QuickBite reserves stock when an order is placed and restores it if a pending order is cancelled or rejected.", color = Muted, fontSize = 10.sp, lineHeight = 15.sp)
                OutlinedTextField(value = quantity, onValueChange = { quantity = it.filter(Char::isDigit).take(4); error = "" }, label = { Text("Available quantity") }, singleLine = true)
                OutlinedTextField(value = threshold, onValueChange = { threshold = it.filter(Char::isDigit).take(3); error = "" }, label = { Text("Low-stock warning at") }, singleLine = true)
                Text("Set quantity to 0 to mark the item automatically out of stock. Restock it here to make it orderable again (provided it is still published).", color = Muted, fontSize = 9.sp, lineHeight = 14.sp)
                if (error.isNotBlank()) Text(error, color = Color(0xFFB6423D), fontSize = 10.sp)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val q = quantity.toIntOrNull()
                val t = threshold.toIntOrNull()
                when {
                    q == null || q !in 0..9999 -> error = "Enter a stock quantity from 0 to 9,999."
                    t == null || t !in 1..999 -> error = "Enter an alert threshold from 1 to 999."
                    else -> onSave(q, t)
                }
            }) { Text("Save stock", color = GreenDark, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = Muted) } }
    )
}

@Composable
private fun OperatingHoursDialog(
    canteen: Canteen,
    onDismiss: () -> Unit,
    onSave: (Boolean, String, String) -> Unit
) {
    var enabled by remember(canteen.id) { mutableStateOf(canteen.operatingHoursEnabled) }
    var opening by remember(canteen.id) { mutableStateOf(canteen.openingTime) }
    var closing by remember(canteen.id) { mutableStateOf(canteen.closingTime) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = White,
        title = { Text("Operating hours", color = Ink, fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Enforce this schedule", color = Ink, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        Text("Orders are blocked outside these hours.", color = Muted, fontSize = 9.sp)
                    }
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = opening, onValueChange = { opening = it.take(5) }, modifier = Modifier.weight(1f), label = { Text("Opens · HH:mm") }, singleLine = true)
                    OutlinedTextField(value = closing, onValueChange = { closing = it.take(5) }, modifier = Modifier.weight(1f), label = { Text("Closes · HH:mm") }, singleLine = true)
                }
                Text("Use 24-hour local time, e.g. 08:00 and 20:00. Overnight schedules are supported.", color = Muted, fontSize = 9.sp)
            }
        },
        confirmButton = { TextButton(onClick = { onSave(enabled, opening.trim(), closing.trim()) }) { Text("Save hours", color = GreenDark, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = Muted) } }
    )
}

@Composable
private fun AddCanteenDialog(onDismiss: () -> Unit, onSave: (String, String, Int) -> Unit) {
    var name by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var queue by remember { mutableStateOf("5") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = White,
        title = { Text("Add a canteen", color = Ink, fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("Create an outlet first. You can add its food menu next.", color = Muted, fontSize = 11.sp)
                OutlinedTextField(value = name, onValueChange = { name = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Canteen name") }, singleLine = true, shape = RoundedCornerShape(12.dp))
                OutlinedTextField(value = location, onValueChange = { location = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Location / Block") }, singleLine = true, shape = RoundedCornerShape(12.dp))
                OutlinedTextField(value = queue, onValueChange = { queue = it.filter(Char::isDigit).take(2) }, modifier = Modifier.fillMaxWidth(), label = { Text("Estimated queue time (minutes)") }, singleLine = true, shape = RoundedCornerShape(12.dp))
            }
        },
        confirmButton = { TextButton(onClick = { onSave(name, location, queue.toIntOrNull() ?: 5) }) { Text("Create canteen", color = GreenDark, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AddMenuItemDialog(canteenId: String, onDismiss: () -> Unit, onSave: (FoodItem, Int, Int) -> Unit) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("50") }
    var prep by remember { mutableStateOf("5") }
    var category by remember { mutableStateOf("Snacks") }
    var isVegetarian by remember { mutableStateOf<Boolean?>(null) }
    var initialStock by remember { mutableStateOf("30") }
    var lowStockThreshold by remember { mutableStateOf("5") }
    var error by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = White,
        title = { Text("Add menu item", color = Ink, fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Food name") }, singleLine = true)
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    OutlinedTextField(value = price, onValueChange = { price = it.filter(Char::isDigit) }, label = { Text("Price ₹") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = prep, onValueChange = { prep = it.filter(Char::isDigit) }, label = { Text("Prep min") }, modifier = Modifier.weight(1f), singleLine = true)
                }
                Text("Food category", color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    listOf("Snacks", "Meals", "Drinks").forEach { value -> FilterChip(selected = category == value, onClick = { category = value }, label = { Text(value, fontSize = 10.sp) }) }
                }
                Text("Dietary type *", color = Ink, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                Text("Choose the correct food type so students can filter safely.", color = Muted, fontSize = 9.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    FilterChip(
                        modifier = Modifier.weight(1f),
                        selected = isVegetarian == true,
                        onClick = { isVegetarian = true; error = "" },
                        label = { Text("●  Vegetarian", fontSize = 9.sp, maxLines = 1) }
                    )
                    FilterChip(
                        modifier = Modifier.weight(1f),
                        selected = isVegetarian == false,
                        onClick = { isVegetarian = false; error = "" },
                        label = { Text("■  Non-veg", fontSize = 9.sp, maxLines = 1) }
                    )
                }
                Text("INITIAL INVENTORY", color = Ink, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    OutlinedTextField(value = initialStock, onValueChange = { initialStock = it.filter(Char::isDigit).take(4) }, label = { Text("Starting stock") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(value = lowStockThreshold, onValueChange = { lowStockThreshold = it.filter(Char::isDigit).take(3) }, label = { Text("Alert at") }, modifier = Modifier.weight(1f), singleLine = true)
                }
                Text("Stock is reserved at checkout. An item becomes unavailable at zero stock.", color = Muted, fontSize = 9.sp)
                if (error.isNotBlank()) Text(error, color = Color(0xFFB64C45), fontSize = 10.sp)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val amount = price.toIntOrNull()
                val minutes = prep.toIntOrNull()
                val stock = initialStock.toIntOrNull()
                val threshold = lowStockThreshold.toIntOrNull()
                when {
                    name.isBlank() || amount == null || amount <= 0 || minutes == null || minutes <= 0 -> error = "Enter a name, positive price and preparation time."
                    isVegetarian == null -> error = "Select Vegetarian or Non-veg before adding this item."
                    stock == null || stock !in 0..9999 -> error = "Enter starting stock between 0 and 9,999."
                    threshold == null || threshold !in 1..999 -> error = "Enter a low-stock alert threshold between 1 and 999."
                    else -> onSave(
                        FoodItem(
                            id = "custom_${System.currentTimeMillis()}",
                            name = name.trim(),
                            description = description.ifBlank { "Freshly prepared" },
                            price = amount,
                            category = category,
                            emoji = "🍽️",
                            prepMinutes = minutes,
                            isVegetarian = isVegetarian == true,
                            canteens = setOf(canteenId)
                        ), stock, threshold
                    )
                }
            }) { Text("Add to menu") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun EditMenuItemDialog(item: FoodItem, onDismiss: () -> Unit, onSave: (FoodItem) -> Unit) {
    var name by remember(item.id) { mutableStateOf(item.name) }
    var description by remember(item.id) { mutableStateOf(item.description) }
    var price by remember(item.id) { mutableStateOf(item.price.toString()) }
    var prep by remember(item.id) { mutableStateOf(item.prepMinutes.toString()) }
    var category by remember(item.id) { mutableStateOf(item.category) }
    var isVegetarian by remember(item.id) { mutableStateOf(item.isVegetarian) }
    var error by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = White,
        title = { Text("Edit menu item", color = Ink, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                Modifier.fillMaxWidth().height(440.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it; error = "" }, modifier = Modifier.fillMaxWidth(), label = { Text("Food name") }, singleLine = true, shape = RoundedCornerShape(12.dp))
                OutlinedTextField(value = description, onValueChange = { description = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Description") }, minLines = 2, maxLines = 3, shape = RoundedCornerShape(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    OutlinedTextField(value = price, onValueChange = { price = it.filter(Char::isDigit); error = "" }, label = { Text("Price ₹") }, modifier = Modifier.weight(1f), singleLine = true, shape = RoundedCornerShape(12.dp))
                    OutlinedTextField(value = prep, onValueChange = { prep = it.filter(Char::isDigit); error = "" }, label = { Text("Prep min") }, modifier = Modifier.weight(1f), singleLine = true, shape = RoundedCornerShape(12.dp))
                }
                Text("Food category", color = Ink, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    listOf("Snacks", "Meals", "Drinks").forEach { value ->
                        FilterChip(selected = category == value, onClick = { category = value }, label = { Text(value, fontSize = 9.sp) })
                    }
                }
                Text("Dietary type", color = Ink, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    FilterChip(modifier = Modifier.weight(1f), selected = isVegetarian, onClick = { isVegetarian = true }, label = { Text("● Vegetarian", fontSize = 9.sp, maxLines = 1) })
                    FilterChip(modifier = Modifier.weight(1f), selected = !isVegetarian, onClick = { isVegetarian = false }, label = { Text("■ Non-veg", fontSize = 9.sp, maxLines = 1) })
                }
                Text("Past orders keep their original item details; the updated menu applies to future orders.", color = Muted, fontSize = 9.sp, lineHeight = 13.sp)
                if (error.isNotBlank()) Text(error, color = Color(0xFFB64C45), fontSize = 10.sp)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val amount = price.toIntOrNull()
                val minutes = prep.toIntOrNull()
                when {
                    name.trim().length < 2 -> error = "Enter a food name with at least 2 characters."
                    amount == null || amount <= 0 -> error = "Enter a valid price greater than zero."
                    minutes == null || minutes <= 0 -> error = "Enter a preparation time greater than zero."
                    else -> onSave(item.copy(
                        name = name.trim(),
                        description = description.trim().ifBlank { "Freshly prepared" },
                        price = amount,
                        prepMinutes = minutes,
                        category = category,
                        isVegetarian = isVegetarian
                    ))
                }
            }) { Text("Save changes", color = GreenDark, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = Muted) } }
    )
}

@Composable
private fun DietaryBadge(isVegetarian: Boolean) {
    val accent = if (isVegetarian) Color(0xFF24834A) else Color(0xFFD34A3F)
    val wash = if (isVegetarian) Color(0xFFE8F5E9) else Color(0xFFFFE8E5)
    Surface(color = wash, shape = RoundedCornerShape(6.dp)) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                Modifier.size(7.dp).clip(if (isVegetarian) CircleShape else RoundedCornerShape(1.dp)).background(accent)
            )
            Text(
                if (isVegetarian) "VEG" else "NON-VEG",
                color = accent,
                fontSize = 7.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 0.2.sp
            )
        }
    }
}

@Composable
private fun AccountScreen(
    user: AuthUser,
    state: AppUiState,
    onLogout: () -> Unit,
    onSaveName: (String) -> String?,
    onOpenOrders: () -> Unit,
    onOpenMenu: () -> Unit
) {
    var showEditProfile by remember { mutableStateOf(false) }
    var showLogoutConfirmation by remember { mutableStateOf(false) }
    var infoDialog by remember { mutableStateOf<String?>(null) }
    var editedName by remember(user.name) { mutableStateOf(user.name) }
    var editError by remember { mutableStateOf("") }

    val ownedCanteenIds = state.canteens.filter { it.ownerEmail.equals(user.email, ignoreCase = true) }.map { it.id }.toSet()
    val accountOrders = if (user.role == UserRole.STUDENT) state.orders.filter { it.customerEmail.equals(user.email, ignoreCase = true) }
    else state.orders.filter { it.canteenId in ownedCanteenIds }
    val completedOrders = accountOrders.count { it.status == OrderStatus.COMPLETED }
    val orderValue = accountOrders.filter { it.status !in listOf(OrderStatus.CANCELLED, OrderStatus.REJECTED) }.sumOf { it.total }
    val initials = user.name.trim().split(Regex("\\s+")).take(2).mapNotNull { it.firstOrNull()?.uppercase() }.joinToString("")
    val isManager = user.role == UserRole.CANTEEN_MANAGER

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Canvas),
        contentPadding = PaddingValues(start = 18.dp, top = 18.dp, end = 18.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column {
                Text("YOUR SPACE", color = GreenDark, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp)
                Spacer(Modifier.height(4.dp))
                Text("Your profile", fontSize = 28.sp, fontWeight = FontWeight.Black, color = Ink, letterSpacing = (-0.7).sp)
                Text("Your details, activity and QuickBite settings.", fontSize = 11.sp, color = Muted)
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Navy), shape = RoundedCornerShape(24.dp), elevation = CardDefaults.cardElevation(3.dp)) {
                Box(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFF7657F6), Color(0xFF44336F), Navy)))) {
                    Box(Modifier.align(Alignment.TopEnd).padding(top = 3.dp, end = 5.dp).size(125.dp).clip(CircleShape).background(Color(0x16FFFFFF)))
                    Column(Modifier.fillMaxWidth().padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(64.dp).clip(RoundedCornerShape(20.dp)).background(Green), contentAlignment = Alignment.Center) {
                                Text(initials.ifBlank { "Q" }, color = Ink, fontSize = 23.sp, fontWeight = FontWeight.Black)
                            }
                            Spacer(Modifier.width(13.dp))
                            Column(Modifier.weight(1f)) {
                                Text(user.name, color = White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(3.dp))
                                Text(user.email, color = Color(0xFFD1DAE5), fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            TextButton(onClick = { editedName = user.name; editError = ""; showEditProfile = true }) {
                                Text("Edit", color = Color(0xFFFFD0C2), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(color = Green, shape = RoundedCornerShape(50)) {
                                Text(user.role.label, color = Ink, modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.weight(1f))
                            Text(if (isManager) "OUTLET PARTNER" else "CAMPUS MEMBER", color = Color(0xFFCDD7E3), fontSize = 8.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
                        }
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                if (isManager) {
                    AccountStatCard("${ownedCanteenIds.size}", "Outlets", Modifier.weight(1f))
                    AccountStatCard("${accountOrders.size}", "Orders", Modifier.weight(1f))
                    AccountStatCard("$completedOrders", "Completed", Modifier.weight(1f))
                } else {
                    AccountStatCard("${accountOrders.size}", "Orders", Modifier.weight(1f))
                    AccountStatCard("$completedOrders", "Picked up", Modifier.weight(1f))
                    AccountStatCard("₹$orderValue", "Order value", Modifier.weight(1f))
                }
            }
        }
        item {
            AccountSectionTitle("PERSONAL INFORMATION")
            Card(colors = CardDefaults.cardColors(containerColor = White), shape = RoundedCornerShape(19.dp), elevation = CardDefaults.cardElevation(1.dp)) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp)) {
                    AccountDetailRow("Full name", user.name, "ID")
                    Divider(color = Line)
                    AccountDetailRow("Email address", user.email, "@")
                    Divider(color = Line)
                    AccountDetailRow("Account type", user.role.label, "✓")
                }
            }
        }
        item {
            AccountSectionTitle(if (isManager) "CANTEEN WORKSPACE" else "YOUR QUICKBITE")
            Card(colors = CardDefaults.cardColors(containerColor = White), shape = RoundedCornerShape(19.dp), elevation = CardDefaults.cardElevation(1.dp)) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 5.dp)) {
                    AccountActionRow(if (isManager) "▦" else "▤", if (isManager) "Order management" else "Order history & receipts", if (isManager) "Review incoming orders and verify pickups" else "Track orders, pickup codes and receipts", onOpenOrders)
                    Divider(color = Line)
                    if (isManager) {
                        AccountActionRow("☷", "Outlet, menu & payments", "Update your outlet, dishes, pricing and UPI", onOpenMenu)
                    } else {
                        AccountActionRow("₹", "Payments & checkout", "UPI and pay-at-counter information") { infoDialog = "payments" }
                    }
                }
            }
        }
        item {
            AccountSectionTitle("HELP & INFORMATION")
            Card(colors = CardDefaults.cardColors(containerColor = White), shape = RoundedCornerShape(19.dp), elevation = CardDefaults.cardElevation(1.dp)) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 5.dp)) {
                    AccountActionRow("?", "Help centre", "Guidance for orders, pickup and account access") { infoDialog = "help" }
                    Divider(color = Line)
                    AccountActionRow("◇", "Privacy & data", "How account and order information is stored") { infoDialog = "privacy" }
                    Divider(color = Line)
                    AccountActionRow("Q", "About QuickBite", "Product information and app version") { infoDialog = "about" }
                }
            }
        }
        item {
            OutlinedButton(
                onClick = { showLogoutConfirmation = true }, modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(15.dp), colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFB64C45)),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE8C9C6))
            ) { Text("Sign out", fontSize = 13.sp, fontWeight = FontWeight.Bold) }
            Spacer(Modifier.height(3.dp))
            Text("QUICKBITE  ·  VERSION 1.0.0", modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center, color = Muted, fontSize = 8.sp, letterSpacing = 1.1.sp)
        }
    }

    if (showEditProfile) {
        AlertDialog(
            onDismissRequest = { showEditProfile = false }, containerColor = White,
            title = { Text("Edit profile", color = Ink, fontWeight = FontWeight.ExtraBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Update the name shown across your QuickBite account.", color = Muted, fontSize = 11.sp)
                    OutlinedTextField(value = editedName, onValueChange = { editedName = it; editError = "" }, modifier = Modifier.fillMaxWidth(), label = { Text("Full name") }, singleLine = true, shape = RoundedCornerShape(13.dp))
                    if (editError.isNotBlank()) Text(editError, color = Color(0xFFB64C45), fontSize = 10.sp)
                }
            },
            confirmButton = { TextButton(onClick = { val error = onSaveName(editedName); if (error == null) showEditProfile = false else editError = error }) { Text("Save changes", color = GreenDark, fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton(onClick = { showEditProfile = false }) { Text("Cancel", color = Muted) } }
        )
    }
    if (showLogoutConfirmation) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirmation = false }, containerColor = White,
            title = { Text("Sign out of QuickBite?", color = Ink, fontWeight = FontWeight.ExtraBold) },
            text = { Text("You can sign back in any time with this account.", color = Muted, fontSize = 12.sp) },
            confirmButton = { TextButton(onClick = { showLogoutConfirmation = false; onLogout() }) { Text("Sign out", color = Color(0xFFB64C45), fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton(onClick = { showLogoutConfirmation = false }) { Text("Cancel") } }
        )
    }
    infoDialog?.let { key ->
        val (title, message) = when (key) {
            "payments" -> "Payments & checkout" to "Choose UPI or pay at pickup during checkout. UPI opens an installed payment app with the canteen's configured UPI ID and order amount. Confirm the payment in your UPI app. This version cannot independently verify bank settlement."
            "help" -> "QuickBite help centre" to "For an order issue, open Order history and keep your order ID and pickup code handy when speaking with the canteen team. Canteen managers can update dishes, prices and availability from My menu."
            "privacy" -> "Privacy & data" to "This version stores account profiles, canteen details, menus and order records on this device. Signing out does not delete saved records. UPI transactions are handled by the external payment app; QuickBite does not ask for or store your UPI PIN."
            else -> "About QuickBite" to "QuickBite makes campus food ordering easier. Browse canteen menus, place immediate or scheduled orders, follow order progress and collect meals using a pickup code or QR. Version 1.0.0."
        }
        AlertDialog(onDismissRequest = { infoDialog = null }, containerColor = White,
            title = { Text(title, color = Ink, fontWeight = FontWeight.ExtraBold) },
            text = { Text(message, color = Muted, fontSize = 12.sp, lineHeight = 18.sp) },
            confirmButton = { TextButton(onClick = { infoDialog = null }) { Text("Got it", color = GreenDark, fontWeight = FontWeight.Bold) } }
        )
    }
}

@Composable
private fun AccountStatCard(value: String, label: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier, colors = CardDefaults.cardColors(containerColor = White), shape = RoundedCornerShape(16.dp), elevation = CardDefaults.cardElevation(1.dp)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 11.dp, vertical = 13.dp)) {
            Text(value, color = Ink, fontSize = 19.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            Text(label, color = Muted, fontSize = 8.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun AccountSectionTitle(title: String) {
    Text(title, color = Muted, fontSize = 8.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.1.sp, modifier = Modifier.padding(bottom = 8.dp, start = 2.dp))
}

@Composable
private fun AccountDetailRow(label: String, value: String, symbol: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(Mint), contentAlignment = Alignment.Center) {
            Text(symbol, color = GreenDark, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(label, color = Muted, fontSize = 9.sp)
            Spacer(Modifier.height(3.dp))
            Text(value, color = Ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun AccountActionRow(icon: String, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).clickable(onClick = onClick).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(39.dp).clip(RoundedCornerShape(13.dp)).background(Mint), contentAlignment = Alignment.Center) {
            Text(icon, color = GreenDark, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(3.dp))
            Text(subtitle, color = Muted, fontSize = 9.sp, lineHeight = 13.sp)
        }
        Text("›", color = Muted, fontSize = 23.sp)
    }
}

@Composable
private fun StatusPill(status: OrderStatus) {
    val bg = when (status) {
        OrderStatus.PLACED -> Color(0xFFFFF3E2)
        OrderStatus.ACCEPTED -> Color(0xFFEDF1FF)
        OrderStatus.PREPARING -> Color(0xFFFFF0E6)
        OrderStatus.READY -> Mint
        OrderStatus.COMPLETED -> Color(0xFFEAF6EE)
        OrderStatus.REJECTED, OrderStatus.CANCELLED -> Color(0xFFFCEDEC)
    }
    val fg = when (status) {
        OrderStatus.PLACED -> Color(0xFF9A6416)
        OrderStatus.ACCEPTED -> Color(0xFF4B65A5)
        OrderStatus.PREPARING -> Color(0xFFB46929)
        OrderStatus.READY -> GreenDark
        OrderStatus.COMPLETED -> Color(0xFF248052)
        OrderStatus.REJECTED, OrderStatus.CANCELLED -> Color(0xFFB64C45)
    }
    Surface(color = bg, shape = RoundedCornerShape(50)) {
        Text(status.displayName, modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp), color = fg, fontSize = 8.sp, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
private fun EmptyState(title: String, message: String, emoji: String) {
    Column(Modifier.fillMaxWidth().padding(23.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(66.dp).clip(RoundedCornerShape(22.dp)).background(Mint), contentAlignment = Alignment.Center) {
            Text(emoji, fontSize = 32.sp)
        }
        Spacer(Modifier.height(12.dp))
        Text(title, color = Ink, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Spacer(Modifier.height(5.dp))
        Text(message, color = Muted, fontSize = 11.sp, lineHeight = 17.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}
