package com.quickbite.app.data

import java.util.UUID

data class Canteen(
    val id: String,
    val name: String,
    val location: String,
    val queueMinutes: Int = 5,
    val ownerEmail: String = "",
    /** Opening and closing times use the device's local 24-hour clock (HH:mm). */
    val openingTime: String = "08:00",
    val closingTime: String = "20:00",
    /** Disabled by default to preserve the existing manual open/closed behavior. */
    val operatingHoursEnabled: Boolean = false
)

data class FoodItem(
    val id: String,
    val name: String,
    val description: String,
    val price: Int,
    val category: String,
    val emoji: String,
    val prepMinutes: Int,
    val isVegetarian: Boolean = true,
    val canteens: Set<String> = emptySet()
)

data class CartCustomization(
    val name: String,
    val additionalPrice: Int = 0
)

data class CartLine(
    val itemId: String,
    val name: String,
    /** Per-unit price including selected add-ons or the saved combo price. */
    val price: Int,
    val emoji: String,
    val quantity: Int,
    val prepMinutes: Int,
    val customizations: List<CartCustomization> = emptyList(),
    /** Distinguishes separate customizations of the same menu item in one cart. */
    val lineId: String = itemId,
    /** Local group-order attribution. This is informational until multi-device sync exists. */
    val addedBy: String = "You",
    /** Non-empty for a meal-combo cart line. */
    val comboId: String = "",
    /** Ingredient item IDs and quantities reserved by one combo. */
    val comboComponents: Map<String, Int> = emptyMap()
)

enum class UserRole(val label: String) {
    STUDENT("Student"),
    CANTEEN_MANAGER("Canteen manager")
}

data class AuthUser(val name: String, val email: String, val role: UserRole)

enum class OrderStatus(val displayName: String) {
    PLACED("Pending"),
    ACCEPTED("Accepted"),
    PREPARING("Preparing"),
    READY("Ready"),
    COMPLETED("Completed"),
    REJECTED("Rejected"),
    CANCELLED("Cancelled")
}

data class OrderStatusEvent(
    val status: OrderStatus,
    val timestamp: String,
    val note: String = ""
)

data class FoodOrder(
    val id: String,
    val pickupCode: String,
    val canteenId: String,
    val canteenName: String,
    val items: List<CartLine>,
    val scheduledLabel: String,
    val isPreorder: Boolean,
    val paymentMethod: String,
    val placedAt: String,
    val status: OrderStatus,
    val customerEmail: String = "",
    val paymentStatus: String = "NOT_REQUIRED",
    val transactionReference: String = "",
    val statusHistory: List<OrderStatusEvent> = emptyList(),
    val rejectionReason: String = "",
    /** Millisecond timestamps keep ETA/countdown and cancellation checks independent of locale formatting. */
    val placedAtEpochMillis: Long = 0L,
    val estimatedPickupAtMillis: Long = 0L,
    val cancellationDeadlineMillis: Long = 0L,
    /** Stable checkout fingerprint used to reject accidental rapid duplicate submissions. */
    val checkoutFingerprint: String = "",
    /** Inventory reserved at checkout, keyed by "canteenId:itemId" for safe restoration on cancel/reject. */
    val stockReservation: Map<String, Int> = emptyMap(),
    /** Actual local pickup-completion time, used for daily completed-order summaries. */
    val completedAtEpochMillis: Long = 0L,
    /** Discount snapshot stored on the order; offer changes never rewrite old receipts. */
    val discountCode: String = "",
    val discountAmount: Int = 0
) {
    val total: Int get() = items.sumOf { it.price * it.quantity }
    val itemSubtotal: Int get() = total
    val platformFee: Int get() = 0
    val taxAmount: Int get() = 0
    val payableTotal: Int get() = (total + platformFee + taxAmount - discountAmount).coerceAtLeast(0)
    val itemCount: Int get() = items.sumOf { it.quantity }
    val itemSummary: String
        get() = items.joinToString { line ->
            val options = line.customizations.takeIf { it.isNotEmpty() }
                ?.joinToString(prefix = " (", postfix = ")") { it.name }.orEmpty()
            "${line.quantity} × ${line.name}$options${if (line.addedBy.isNotBlank() && line.addedBy != "You") " · ${line.addedBy}" else ""}"
        }
    val qrPayload: String get() = "QUICKBITE|$id|$pickupCode"
}

data class ReorderResult(
    val success: Boolean,
    val message: String,
    val addedCount: Int = 0,
    val skippedItems: List<String> = emptyList()
)

data class DiscountOffer(
    val id: String,
    val canteenId: String,
    val title: String,
    val code: String,
    /** PERCENT or FIXED */
    val discountType: String,
    val value: Int,
    val minimumOrder: Int = 0,
    /** For percentage offers, zero means no additional cap. */
    val maximumDiscount: Int = 0,
    val active: Boolean = true
) {
    fun discountFor(subtotal: Int): Int {
        if (!active || subtotal < minimumOrder || subtotal <= 0 || value <= 0) return 0
        val raw = if (discountType == "PERCENT") subtotal * value / 100 else value
        val capped = if (discountType == "PERCENT" && maximumDiscount > 0) minOf(raw, maximumDiscount) else raw
        return capped.coerceIn(0, subtotal)
    }
}

data class MealCombo(
    val id: String,
    val canteenId: String,
    val name: String,
    val description: String,
    /** Component menu item ID to quantity. */
    val components: Map<String, Int>,
    val comboPrice: Int,
    val active: Boolean = true
)

data class PeakHourInfo(
    val label: String,
    val activeOrders: Int,
    val estimatedWaitMinutes: Int,
    val detail: String
)

data class AppUiState(
    val selectedCanteenId: String = "",
    val cart: List<CartLine> = emptyList(),
    val orders: List<FoodOrder> = emptyList(),
    val availableItemKeys: Set<String> = emptySet(),
    val openCanteenIds: Set<String> = emptySet(),
    val customMenu: List<FoodItem> = emptyList(),
    val priceOverrides: Map<String, Int> = emptyMap(),
    val merchantUpiId: String = "",
    val canteens: List<Canteen> = emptyList(),
    val favoriteItemIds: Set<String> = emptySet(),
    /** Missing key means stock tracking has not been configured for that outlet/item. */
    val stockQuantities: Map<String, Int> = emptyMap(),
    val lowStockThresholds: Map<String, Int> = emptyMap(),
    /** Temporary pause is separate from the manager's normal open/closed switch. */
    val temporarilyPausedCanteenIds: Set<String> = emptySet(),
    /** In this local-only release, group members are entered on the same device. */
    val groupMembers: List<String> = emptyList(),
    val activeGroupMember: String = "You",
    val discountOffers: List<DiscountOffer> = emptyList(),
    val appliedDiscountCode: String = "",
    val mealCombos: List<MealCombo> = emptyList()
)
