package com.quickbite.app.data

import android.app.Application
import android.util.Base64
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class QuickBiteViewModel(application: Application) : AndroidViewModel(application) {
    /** Students may cancel for two minutes while an order is still Pending. */
    private val cancellationWindowMillis = 2 * 60 * 1000L
    private val duplicateSubmissionWindowMillis = 8 * 1000L

    private val preferences = application.getSharedPreferences("quickbite_local_store", 0)
    private val authPreferences = application.getSharedPreferences("quickbite_auth_store", 0)
    private val _state = MutableStateFlow(loadState())
    val state: StateFlow<AppUiState> = _state.asStateFlow()

    private val _authState = MutableStateFlow(loadCurrentUser())
    val authState: StateFlow<AuthUser?> = _authState.asStateFlow()

    init {
        _authState.value?.let { restoreFavoritesFor(it.email) }
    }

    fun register(name: String, emailInput: String, password: String, role: UserRole): String? {
        val email = emailInput.trim().lowercase(Locale.ROOT)
        if (name.trim().length < 2) return "Enter your full name."
        if (!email.contains("@") || !email.substringAfter('@').contains('.')) return "Enter a valid email address."
        if (password.length < 6) return "Password must contain at least 6 characters."
        val accounts = readAccounts()
        if ((0 until accounts.length()).any { accounts.getJSONObject(it).optString("email") == email }) {
            return "An account with this email already exists. Please sign in."
        }
        val saltBytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val salt = Base64.encodeToString(saltBytes, Base64.NO_WRAP)
        val hash = passwordHash(salt, password)
        accounts.put(JSONObject().put("name", name.trim()).put("email", email).put("role", role.name).put("salt", salt).put("hash", hash))
        authPreferences.edit().putString("accounts", accounts.toString()).putString("current_email", email).apply()
        _authState.value = AuthUser(name.trim(), email, role)
        restoreFavoritesFor(email)
        return null
    }

    fun login(emailInput: String, password: String): String? {
        val email = emailInput.trim().lowercase(Locale.ROOT)
        val accounts = readAccounts()
        for (index in 0 until accounts.length()) {
            val account = accounts.getJSONObject(index)
            if (account.optString("email") == email) {
                val expected = account.optString("hash")
                val actual = passwordHash(account.optString("salt"), password)
                if (!MessageDigest.isEqual(expected.toByteArray(), actual.toByteArray())) return "Incorrect password."
                val role = runCatching { UserRole.valueOf(account.optString("role")) }.getOrDefault(UserRole.STUDENT)
                val user = AuthUser(account.optString("name"), email, role)
                authPreferences.edit().putString("current_email", email).apply()
                _authState.value = user
                restoreFavoritesFor(email)
                return null
            }
        }
        return "No account found. Please register first."
    }

    fun logout() {
        val email = _authState.value?.email
        if (email != null) persistFavoritesFor(email, _state.value.favoriteItemIds)
        update { it.copy(favoriteItemIds = emptySet()) }
        authPreferences.edit().remove("current_email").apply()
        _authState.value = null
    }

    fun updateProfileName(nameInput: String): String? {
        val name = nameInput.trim()
        if (name.length < 2) return "Name must contain at least 2 characters."
        val currentUser = _authState.value ?: return "Please sign in again to update your profile."
        val accounts = readAccounts()
        val index = (0 until accounts.length()).firstOrNull {
            accounts.getJSONObject(it).optString("email").equals(currentUser.email, ignoreCase = true)
        } ?: return "We could not find this account. Please sign in again."
        val account = accounts.getJSONObject(index)
        account.put("name", name)
        accounts.put(index, account)
        authPreferences.edit().putString("accounts", accounts.toString()).apply()
        _authState.value = currentUser.copy(name = name)
        return null
    }

    private fun loadCurrentUser(): AuthUser? {
        val email = authPreferences.getString("current_email", null) ?: return null
        val accounts = readAccounts()
        for (index in 0 until accounts.length()) {
            val account = accounts.getJSONObject(index)
            if (account.optString("email") == email) {
                val role = runCatching { UserRole.valueOf(account.optString("role")) }.getOrDefault(UserRole.STUDENT)
                return AuthUser(account.optString("name"), email, role)
            }
        }
        return null
    }

    private fun readAccounts(): JSONArray = runCatching {
        JSONArray(authPreferences.getString("accounts", "[]") ?: "[]")
    }.getOrDefault(JSONArray())

    private fun passwordHash(salt: String, password: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest("$salt:$password".toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(digest, Base64.NO_WRAP)
    }

    fun selectCanteen(id: String) = update { current ->
        if (current.canteenById(id) == null) current
        else if (current.selectedCanteenId == id) current
        else current.copy(selectedCanteenId = id, cart = emptyList(), appliedDiscountCode = "")
    }

    private fun inventoryKey(canteenId: String, itemId: String) = "$canteenId:$itemId"

    private fun parseClockMinutes(value: String): Int? {
        if (!value.matches(Regex("^(?:[01]\\d|2[0-3]):[0-5]\\d$"))) return null
        val parts = value.split(":")
        return parts[0].toInt() * 60 + parts[1].toInt()
    }

    private fun isItemAvailableInState(state: AppUiState, canteenId: String, itemId: String): Boolean {
        val key = inventoryKey(canteenId, itemId)
        if (key !in state.availableItemKeys) return false
        return state.stockQuantities[key]?.let { it > 0 } ?: true
    }

    private fun acceptsOrders(state: AppUiState, canteenId: String, nowMillis: Long): Boolean {
        val canteen = state.canteens.firstOrNull { it.id == canteenId } ?: return false
        if (canteenId !in state.openCanteenIds || canteenId in state.temporarilyPausedCanteenIds) return false
        if (!canteen.operatingHoursEnabled) return true
        val opening = parseClockMinutes(canteen.openingTime) ?: return false
        val closing = parseClockMinutes(canteen.closingTime) ?: return false
        if (opening == closing) return false
        val calendar = java.util.Calendar.getInstance().apply { timeInMillis = nowMillis }
        val currentMinute = calendar.get(java.util.Calendar.HOUR_OF_DAY) * 60 + calendar.get(java.util.Calendar.MINUTE)
        return if (opening < closing) currentMinute >= opening && currentMinute < closing
        else currentMinute >= opening || currentMinute < closing // Supports overnight opening hours.
    }

    fun isCanteenAcceptingOrders(canteenId: String, nowMillis: Long = System.currentTimeMillis()): Boolean =
        acceptsOrders(_state.value, canteenId, nowMillis)

    fun isItemAvailableForOrder(canteenId: String, itemId: String): Boolean {
        val current = _state.value
        val key = inventoryKey(canteenId, itemId)
        if (key !in current.availableItemKeys) return false
        val stock = current.stockQuantities[key]
        return stock == null || stock > 0
    }

    fun stockQuantityFor(canteenId: String, itemId: String): Int? =
        _state.value.stockQuantities[inventoryKey(canteenId, itemId)]

    fun lowStockThresholdFor(canteenId: String, itemId: String): Int =
        _state.value.lowStockThresholds[inventoryKey(canteenId, itemId)] ?: 5

    fun setStockQuantity(canteenId: String, itemId: String, quantity: Int, lowStockThreshold: Int): String? {
        if (quantity !in 0..9999) return "Stock quantity must be between 0 and 9,999."
        if (lowStockThreshold !in 1..999) return "Low-stock alert threshold must be between 1 and 999."
        val current = _state.value
        if (current.customMenu.none { it.id == itemId && canteenId in it.canteens }) return "This food item is not part of the selected canteen."
        val key = inventoryKey(canteenId, itemId)
        update { state ->
            state.copy(
                stockQuantities = state.stockQuantities + (key to quantity),
                lowStockThresholds = state.lowStockThresholds + (key to lowStockThreshold)
            )
        }
        return null
    }

    fun setOperatingHours(canteenId: String, enabled: Boolean, openingTime: String, closingTime: String): String? {
        val opening = parseClockMinutes(openingTime) ?: return "Opening time must use 24-hour HH:mm format, e.g. 08:00."
        val closing = parseClockMinutes(closingTime) ?: return "Closing time must use 24-hour HH:mm format, e.g. 20:00."
        if (opening == closing) return "Opening and closing times cannot be the same."
        if (_state.value.canteens.none { it.id == canteenId }) return "Canteen not found."
        update { state ->
            state.copy(canteens = state.canteens.map { canteen ->
                if (canteen.id == canteenId) canteen.copy(
                    openingTime = openingTime,
                    closingTime = closingTime,
                    operatingHoursEnabled = enabled
                ) else canteen
            })
        }
        return null
    }

    fun toggleTemporaryPause(canteenId: String, paused: Boolean) = update { state ->
        val pausedIds = if (paused) state.temporarilyPausedCanteenIds + canteenId
        else state.temporarilyPausedCanteenIds - canteenId
        state.copy(temporarilyPausedCanteenIds = pausedIds)
    }

    /** Component quantities for both regular dishes and combo lines. */
    private fun componentRequests(lines: List<CartLine>): Map<String, Int> {
        val requested = linkedMapOf<String, Int>()
        lines.forEach { line ->
            if (line.comboComponents.isNotEmpty()) {
                line.comboComponents.forEach { (itemId, unitsPerCombo) ->
                    requested[itemId] = (requested[itemId] ?: 0) + unitsPerCombo.coerceAtLeast(1) * line.quantity
                }
            } else {
                requested[line.itemId] = (requested[line.itemId] ?: 0) + line.quantity
            }
        }
        return requested
    }

    fun setGroupMembers(names: List<String>): String? {
        val normalized = names.map { it.trim().replace(Regex("\\s+"), " ") }
            .filter { it.isNotBlank() && !it.equals("You", ignoreCase = true) }
            .distinctBy { it.lowercase(Locale.ROOT) }
        if (normalized.size > 8) return "A group order can include up to 8 additional people."
        if (normalized.any { it.length !in 2..28 }) return "Each participant name must contain 2–28 characters."
        update { current ->
            val active = current.activeGroupMember.takeIf { it == "You" || normalized.any { name -> name.equals(it, true) } } ?: "You"
            current.copy(groupMembers = normalized, activeGroupMember = active)
        }
        return null
    }

    fun setActiveGroupMember(name: String) = update { current ->
        val valid = name == "You" || current.groupMembers.any { it.equals(name, ignoreCase = true) }
        if (valid) current.copy(activeGroupMember = if (name == "You") "You" else current.groupMembers.first { it.equals(name, true) }) else current
    }

    fun peakHourInfo(canteenId: String, nowMillis: Long = System.currentTimeMillis()): PeakHourInfo {
        val current = _state.value
        val canteen = current.canteens.firstOrNull { it.id == canteenId }
            ?: return PeakHourInfo("Unknown", 0, 0, "Canteen information unavailable")
        val active = current.orders.count { order ->
            if (order.canteenId != canteenId || order.placedAtEpochMillis > nowMillis) return@count false
            when (order.status) {
                OrderStatus.ACCEPTED, OrderStatus.PREPARING -> true
                // Future pre-orders only affect the live queue when pickup is approaching.
                OrderStatus.PLACED -> !order.isPreorder || order.estimatedPickupAtMillis <= nowMillis + 45L * 60_000L
                else -> false
            }
        }
        val estimatedWait = (canteen.queueMinutes + active * 3).coerceAtMost(90)
        val label = when {
            active >= 7 || estimatedWait >= 30 -> "Busy"
            active >= 3 || estimatedWait >= 15 -> "Moderate"
            else -> "Quiet"
        }
        val detail = "$active active order(s) · about $estimatedWait min estimated queue"
        return PeakHourInfo(label, active, estimatedWait, detail)
    }

    fun saveDiscountOffer(
        canteenId: String,
        titleInput: String,
        codeInput: String,
        discountType: String,
        value: Int,
        minimumOrder: Int,
        maximumDiscount: Int = 0
    ): String? {
        val title = titleInput.trim()
        val code = codeInput.trim().uppercase(Locale.ROOT).replace(Regex("\\s+"), "")
        if (_state.value.canteens.none { it.id == canteenId }) return "Select a valid canteen first."
        if (title.length !in 3..40) return "Offer title must contain 3–40 characters."
        if (!code.matches(Regex("^[A-Z0-9]{3,15}$"))) return "Use a promo code with 3–15 letters or numbers."
        if (discountType !in setOf("PERCENT", "FIXED")) return "Choose a valid discount type."
        if (discountType == "PERCENT" && value !in 1..90) return "Percentage discount must be between 1% and 90%."
        if (discountType == "FIXED" && value !in 1..5000) return "Fixed discount must be between ₹1 and ₹5,000."
        if (minimumOrder !in 0..100000) return "Minimum order must be between ₹0 and ₹1,00,000."
        if (maximumDiscount !in 0..10000) return "Maximum discount must be between ₹0 and ₹10,000."
        val current = _state.value
        if (current.discountOffers.any { it.canteenId == canteenId && it.code.equals(code, true) }) return "This promo code already exists for the selected canteen."
        val offer = DiscountOffer(UUID.randomUUID().toString(), canteenId, title, code, discountType, value, minimumOrder, maximumDiscount, true)
        update { it.copy(discountOffers = it.discountOffers + offer) }
        return null
    }

    fun setDiscountOfferActive(offerId: String, active: Boolean) = update { current ->
        current.copy(discountOffers = current.discountOffers.map { if (it.id == offerId) it.copy(active = active) else it })
    }

    fun deleteDiscountOffer(offerId: String) = update { current ->
        val removedCode = current.discountOffers.firstOrNull { it.id == offerId }?.code.orEmpty()
        current.copy(
            discountOffers = current.discountOffers.filterNot { it.id == offerId },
            appliedDiscountCode = if (current.appliedDiscountCode.equals(removedCode, true)) "" else current.appliedDiscountCode
        )
    }

    fun applyDiscountCode(codeInput: String): String? {
        val user = _authState.value ?: return "Please sign in to apply a student offer."
        if (user.role != UserRole.STUDENT) return "Student offers are available to student accounts only."
        val code = codeInput.trim().uppercase(Locale.ROOT)
        if (code.isBlank()) return "Enter a promo code."
        val current = _state.value
        if (current.cart.isEmpty()) return "Add food to your bag before applying an offer."
        val offer = current.discountOffers.firstOrNull {
            it.canteenId == current.selectedCanteenId && it.code.equals(code, true) && it.active
        } ?: return "This promo code is invalid or inactive for this canteen."
        val subtotal = current.cart.sumOf { it.price * it.quantity }
        if (subtotal < offer.minimumOrder) return "Add at least ₹${offer.minimumOrder} of food to use this code."
        if (offer.discountFor(subtotal) <= 0) return "This offer does not apply to your current bag."
        update { it.copy(appliedDiscountCode = offer.code) }
        return null
    }

    fun clearAppliedDiscount() = update { it.copy(appliedDiscountCode = "") }

    fun appliedDiscountAmount(subtotal: Int = _state.value.cart.sumOf { it.price * it.quantity }): Int {
        val current = _state.value
        val offer = current.discountOffers.firstOrNull {
            it.canteenId == current.selectedCanteenId && it.code.equals(current.appliedDiscountCode, true) && it.active
        } ?: return 0
        return offer.discountFor(subtotal)
    }

    fun saveMealCombo(canteenId: String, nameInput: String, descriptionInput: String, itemIds: Set<String>, comboPrice: Int): String? {
        val name = nameInput.trim()
        val description = descriptionInput.trim()
        if (_state.value.canteens.none { it.id == canteenId }) return "Select a valid canteen first."
        if (name.length !in 3..40) return "Combo name must contain 3–40 characters."
        if (itemIds.size < 2 || itemIds.size > 6) return "Choose between 2 and 6 menu items for a combo."
        val menu = _state.value.customMenu.filter { canteenId in it.canteens && it.id in itemIds }
        if (menu.size != itemIds.size) return "One or more selected dishes are no longer in this canteen's menu."
        val regularPrice = menu.sumOf { _state.value.priceOverrides[it.id] ?: it.price }
        if (comboPrice !in 1 until regularPrice) return "Combo price must be lower than the regular combined price (₹$regularPrice)."
        if (description.length > 100) return "Combo description must be 100 characters or fewer."
        val combo = MealCombo(UUID.randomUUID().toString(), canteenId, name, description, itemIds.associateWith { 1 }, comboPrice, true)
        update { it.copy(mealCombos = it.mealCombos + combo) }
        return null
    }

    fun setMealComboActive(comboId: String, active: Boolean) = update { current ->
        current.copy(mealCombos = current.mealCombos.map { if (it.id == comboId) it.copy(active = active) else it })
    }

    fun deleteMealCombo(comboId: String) = update { current ->
        current.copy(mealCombos = current.mealCombos.filterNot { it.id == comboId })
    }

    fun addMealCombo(comboId: String): String? {
        val current = _state.value
        val combo = current.mealCombos.firstOrNull { it.id == comboId && it.active }
            ?: return "This combo is no longer available."
        if (combo.canteenId != current.selectedCanteenId) return "Select ${current.canteenById(combo.canteenId)?.name ?: "this canteen"} to order the combo."
        if (!acceptsOrders(current, combo.canteenId, System.currentTimeMillis())) return "This canteen is not accepting orders right now."
        val menuById = current.customMenu.filter { combo.canteenId in it.canteens }.associateBy { it.id }
        val existingRequests = componentRequests(current.cart)
        combo.components.forEach { (itemId, units) ->
            val item = menuById[itemId] ?: return "A dish in this combo is no longer on the menu."
            if (!isItemAvailableInState(current, combo.canteenId, itemId)) return "${item.name} in this combo is currently unavailable."
            val stock = current.stockQuantities[inventoryKey(combo.canteenId, itemId)]
            val required = (existingRequests[itemId] ?: 0) + units
            if (stock != null && stock < required) return "Not enough ${item.name} stock for this combo."
        }
        val prep = combo.components.keys.mapNotNull { menuById[it]?.prepMinutes }.maxOrNull() ?: 5
        val currentMember = current.activeGroupMember
        val existing = current.cart.firstOrNull { it.comboId == combo.id && it.addedBy == currentMember }
        val line = if (existing == null) CartLine(
            itemId = "combo:${combo.id}", name = combo.name, price = combo.comboPrice, emoji = "🍱",
            quantity = 1, prepMinutes = prep, lineId = UUID.randomUUID().toString(), addedBy = currentMember,
            comboId = combo.id, comboComponents = combo.components
        ) else null
        update { latest ->
            val updatedCart = if (existing == null) latest.cart + line!! else latest.cart.map {
                if (it.lineId == existing.lineId) it.copy(quantity = it.quantity + 1) else it
            }
            latest.copy(cart = updatedCart)
        }
        return null
    }

    fun checkoutStockProblem(canteenId: String, cart: List<CartLine>): String? {
        val current = _state.value
        val requested = componentRequests(cart)
        val insufficient = requested.entries.firstOrNull { (itemId, quantity) ->
            val trackedStock = current.stockQuantities[inventoryKey(canteenId, itemId)]
            trackedStock != null && trackedStock < quantity
        } ?: return null
        val itemName = current.customMenu.firstOrNull { it.id == insufficient.key }?.name ?: "A combo ingredient"
        val left = current.stockQuantities[inventoryKey(canteenId, insufficient.key)] ?: 0
        return if (left == 0) "$itemName is out of stock. Remove the affected dish or combo to continue."
        else "Only $left unit(s) of $itemName remain. Update your bag quantity."
    }

    fun addCanteen(nameInput: String, locationInput: String, queueMinutes: Int = 5): String? {
        val name = nameInput.trim()
        val location = locationInput.trim()
        if (name.length < 2) return "Enter a canteen name."
        if (location.length < 2) return "Enter a location or block."
        val current = _state.value
        if (current.canteens.any { it.name.equals(name, ignoreCase = true) }) return "A canteen with this name already exists."
        val id = "canteen_${UUID.randomUUID().toString().take(8)}"
        val canteen = Canteen(id, name, location, queueMinutes.coerceIn(1, 60), _authState.value?.email.orEmpty())
        update { it.copy(canteens = it.canteens + canteen, selectedCanteenId = id, openCanteenIds = it.openCanteenIds + id) }
        return null
    }

    fun menuFor(canteenId: String): List<FoodItem> {
        val current = _state.value
        return current.customMenu
            .filter { canteenId in it.canteens }
            .map { item -> current.priceOverrides[item.id]?.let { item.copy(price = it) } ?: item }
    }

    fun addItem(item: FoodItem, customizations: List<CartCustomization> = emptyList()) = update { current ->
        val stockKey = inventoryKey(current.selectedCanteenId, item.id)
        if (stockKey !in current.availableItemKeys || current.selectedCanteenId !in item.canteens) return@update current
        val trackedStock = current.stockQuantities[stockKey]
        if (trackedStock != null) {
            if (trackedStock <= 0) return@update current
            val alreadyInCart = componentRequests(current.cart)[item.id] ?: 0
            if (alreadyInCart >= trackedStock) return@update current
        }
        if (!acceptsOrders(current, current.selectedCanteenId, System.currentTimeMillis())) return@update current
        val normalizedOptions = customizations.distinctBy { it.name }
        val unitPrice = item.price + normalizedOptions.sumOf { it.additionalPrice }
        val existing = current.cart.firstOrNull { it.itemId == item.id && it.customizations == normalizedOptions && it.addedBy == current.activeGroupMember }
        val nextCart = if (existing == null) {
            current.cart + CartLine(
                itemId = item.id,
                name = item.name,
                price = unitPrice,
                emoji = item.emoji,
                quantity = 1,
                prepMinutes = item.prepMinutes,
                customizations = normalizedOptions,
                lineId = UUID.randomUUID().toString(),
                addedBy = current.activeGroupMember
            )
        } else {
            current.cart.map { if (it.lineId == existing.lineId) it.copy(quantity = it.quantity + 1) else it }
        }
        current.copy(cart = nextCart)
    }

    /** quantity is changed by cart line ID because one dish may have multiple customization combinations. */
    fun changeQuantity(lineId: String, quantity: Int) = update { current ->
        val next = if (quantity <= 0) current.cart.filterNot { it.lineId == lineId }
        else current.cart.map { if (it.lineId == lineId) it.copy(quantity = quantity) else it }
        current.copy(cart = next)
    }

    fun clearCart() = update { it.copy(cart = emptyList(), appliedDiscountCode = "") }

    fun placeOrder(
        isPreorder: Boolean,
        slot: String,
        paymentMethod: String,
        scheduledPickupAtMillis: Long? = null
    ): FoodOrder? {
        val current = _state.value
        val user = _authState.value ?: return null
        if (current.cart.isEmpty()) return null
        val canteen = current.canteenById(current.selectedCanteenId) ?: return null
        val nowMillis = System.currentTimeMillis()
        if (user.role != UserRole.STUDENT) return null
        if (!acceptsOrders(current, canteen.id, nowMillis)) return null
        val currentCombos = current.mealCombos.associateBy { it.id }
        if (current.cart.any { line -> line.comboId.isNotBlank() && currentCombos[line.comboId]?.active != true }) return null
        val requestedByItem = componentRequests(current.cart)
        if (requestedByItem.keys.any { !isItemAvailableInState(current, canteen.id, it) }) return null
        val hasInsufficientStock = requestedByItem.any { (itemId, quantity) ->
            val stock = current.stockQuantities[inventoryKey(canteen.id, itemId)]
            stock != null && stock < quantity
        }
        if (hasInsufficientStock) return null
        val appliedOffer = current.discountOffers.firstOrNull {
            it.canteenId == canteen.id && it.code.equals(current.appliedDiscountCode, true) && it.active
        }
        if (current.appliedDiscountCode.isNotBlank() && appliedOffer == null) return null
        val subtotal = current.cart.sumOf { it.price * it.quantity }
        val discountAmount = appliedOffer?.discountFor(subtotal) ?: 0
        if (current.appliedDiscountCode.isNotBlank() && discountAmount <= 0) return null
        val stockReservation = requestedByItem.mapNotNull { (itemId, quantity) ->
            val key = inventoryKey(canteen.id, itemId)
            if (key in current.stockQuantities) key to quantity else null
        }.toMap()
        val now = Date(nowMillis)
        val pickupAt: Long? = if (isPreorder) scheduledPickupAtMillis ?: return null else null
        if (pickupAt != null && pickupAt <= nowMillis) return null

        // Stable fingerprint excludes the generated cart line ID, but includes item choices, quantities and checkout options.
        val fingerprint = buildString {
            append(user.email.lowercase(Locale.ROOT)).append('|')
            append(canteen.id).append('|')
            current.cart.sortedWith(compareBy<CartLine> { it.itemId }.thenBy { it.customizations.joinToString { option -> option.name } })
                .forEach { line ->
                    append(line.itemId).append(':').append(line.comboId).append(':').append(line.quantity).append(':').append(line.price).append(':')
                    append(line.addedBy).append(':')
                    append(line.customizations.sortedBy { it.name }.joinToString(",") { "${it.name}=${it.additionalPrice}" })
                    append(';')
                }
            append('|').append(isPreorder).append('|').append(pickupAt ?: 0L).append('|').append(paymentMethod)
            append('|').append(appliedOffer?.code.orEmpty()).append(':').append(discountAmount)
        }
        val previousMatchingSubmission = current.orders.firstOrNull { existing ->
            existing.customerEmail.equals(user.email, ignoreCase = true) &&
                    existing.checkoutFingerprint == fingerprint &&
                    existing.placedAtEpochMillis > 0L &&
                    nowMillis - existing.placedAtEpochMillis in 0..duplicateSubmissionWindowMillis &&
                    existing.status !in listOf(OrderStatus.CANCELLED, OrderStatus.REJECTED)
        }
        if (previousMatchingSubmission != null) {
            // Treat a rapid identical checkout as the same submission, not a second order.
            update { latest -> latest.copy(cart = emptyList(), appliedDiscountCode = "", groupMembers = emptyList(), activeGroupMember = "You") }
            return previousMatchingSubmission
        }

        val datePart = SimpleDateFormat("yyMMdd", Locale.getDefault()).format(now)
        var orderId: String
        do {
            orderId = "QB-$datePart-${(SecureRandom().nextInt(9000) + 1000)}"
        } while (current.orders.any { it.id == orderId })

        var pickupCode: String
        do {
            pickupCode = "%04d".format(Locale.ROOT, (SecureRandom().nextInt(9000) + 1000))
        } while (current.orders.any { it.pickupCode == pickupCode })

        val nowLabel = formatOrderTime(now)
        val isUpi = paymentMethod == "UPI payment"
        val estimatedPickupAt: Long = pickupAt ?: run {
            val longestPrep = current.cart.maxOfOrNull { it.prepMinutes } ?: 5
            val queueAndPrepMinutes = (canteen.queueMinutes + longestPrep).coerceAtLeast(5)
            nowMillis + queueAndPrepMinutes * 60_000L
        }
        val pickupLabel = if (isPreorder) slot else "ASAP · ${formatClockTime(estimatedPickupAt)} estimated"
        val order = FoodOrder(
            id = orderId,
            pickupCode = pickupCode,
            canteenId = canteen.id,
            canteenName = canteen.name,
            items = current.cart,
            scheduledLabel = pickupLabel,
            isPreorder = isPreorder,
            paymentMethod = paymentMethod,
            placedAt = nowLabel,
            status = OrderStatus.PLACED,
            customerEmail = user.email,
            paymentStatus = if (isUpi) "PENDING" else "NOT_REQUIRED",
            statusHistory = listOf(OrderStatusEvent(OrderStatus.PLACED, nowLabel, "Order placed. Waiting for canteen confirmation.")),
            placedAtEpochMillis = nowMillis,
            estimatedPickupAtMillis = estimatedPickupAt,
            cancellationDeadlineMillis = nowMillis + cancellationWindowMillis,
            checkoutFingerprint = fingerprint,
            stockReservation = stockReservation,
            discountCode = appliedOffer?.code.orEmpty(),
            discountAmount = discountAmount
        )
        update { latest ->
            val updatedStocks = latest.stockQuantities.toMutableMap()
            stockReservation.forEach { (key, quantity) -> updatedStocks[key] = ((updatedStocks[key] ?: 0) - quantity).coerceAtLeast(0) }
            latest.copy(
                cart = emptyList(), orders = listOf(order) + latest.orders, stockQuantities = updatedStocks,
                appliedDiscountCode = "", groupMembers = emptyList(), activeGroupMember = "You"
            )
        }
        return order
    }

    private fun formatClockTime(timestampMillis: Long): String =
        SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(timestampMillis))

    private fun formatOrderTime(date: Date = Date()): String =
        SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(date)

    private fun addStatusEvent(order: FoodOrder, status: OrderStatus, note: String): FoodOrder {
        val event = OrderStatusEvent(status, formatOrderTime(), note)
        return order.copy(status = status, statusHistory = order.statusHistory + event)
    }

    fun updatePaymentResult(orderId: String, status: String, reference: String = "") = update { current ->
        current.copy(orders = current.orders.map { order ->
            if (order.id == orderId) order.copy(paymentStatus = status, transactionReference = reference) else order
        })
    }

    /** Advances only kitchen-controlled steps. READY -> COMPLETED is reserved for QR/code pickup verification. */
    fun advanceOrder(orderId: String) = update { current ->
        current.copy(orders = current.orders.map { order ->
            if (order.id != orderId) return@map order
            if (order.status == OrderStatus.PLACED && order.paymentMethod == "UPI payment" && order.paymentStatus != "PAID") {
                return@map order
            }
            val next = when (order.status) {
                OrderStatus.PLACED -> OrderStatus.ACCEPTED
                OrderStatus.ACCEPTED -> OrderStatus.PREPARING
                OrderStatus.PREPARING -> OrderStatus.READY
                OrderStatus.READY, OrderStatus.COMPLETED, OrderStatus.REJECTED, OrderStatus.CANCELLED -> null
            } ?: return@map order
            val note = when (next) {
                OrderStatus.ACCEPTED -> "The canteen accepted your order."
                OrderStatus.PREPARING -> "The kitchen has started preparing your food."
                OrderStatus.READY -> "Your order is ready. Please collect it from the canteen."
                else -> next.displayName
            }
            addStatusEvent(order, next, note)
        })
    }

    fun rejectOrder(orderId: String, reasonInput: String): String? {
        val order = _state.value.orders.firstOrNull { it.id == orderId } ?: return "Order not found."
        if (order.status != OrderStatus.PLACED) return "Only pending orders can be rejected."
        if (order.paymentStatus == "PAID") return "This order is marked as paid. Resolve the payment/refund before rejecting it."
        val reason = reasonInput.trim().ifBlank { "The canteen is unable to fulfil this order." }
        update { current ->
            val updatedStocks = current.stockQuantities.toMutableMap()
            order.stockReservation.forEach { (key, quantity) ->
                if (key in current.stockQuantities) updatedStocks[key] = (updatedStocks[key] ?: 0) + quantity
            }
            current.copy(
                orders = current.orders.map { candidate ->
                    if (candidate.id != orderId || candidate.status != OrderStatus.PLACED) candidate
                    else addStatusEvent(candidate.copy(rejectionReason = reason), OrderStatus.REJECTED, "Order rejected: $reason")
                },
                stockQuantities = updatedStocks
            )
        }
        return null
    }

    private fun completePickup(orderId: String) = update { current ->
        current.copy(orders = current.orders.map { order ->
            if (order.id == orderId && order.status == OrderStatus.READY) {
                addStatusEvent(order.copy(completedAtEpochMillis = System.currentTimeMillis()), OrderStatus.COMPLETED, "Pickup verified by the canteen.")
            } else order
        })
    }

    fun validatePickupQr(contents: String?): String {
        if (contents.isNullOrBlank()) return "No QR code was detected."
        val pieces = contents.split('|')
        if (pieces.size != 3 || pieces[0] != "QUICKBITE") return "This QR code is not a QuickBite pickup ticket."
        val orderId = pieces[1]
        val code = pieces[2]
        val current = _state.value
        val order = current.orders.firstOrNull {
            it.id == orderId && it.pickupCode == code && it.canteenId == current.selectedCanteenId
        } ?: return "This pickup ticket does not belong to the selected outlet or could not be verified."
        if (order.status != OrderStatus.READY) return "${order.id} is ${order.status.displayName.lowercase()}. Mark it ready before pickup."
        completePickup(orderId)
        return "Pickup verified. ${order.id} is now completed."
    }

    fun validatePickupCode(codeInput: String): String {
        val code = codeInput.trim()
        if (code.length != 4 || code.any { !it.isDigit() }) return "Enter the 4-digit pickup code."
        val order = _state.value.orders.firstOrNull {
            it.pickupCode == code && it.canteenId == _state.value.selectedCanteenId
        } ?: return "No order at this outlet matches this pickup code."
        if (order.status != OrderStatus.READY) return "${order.id} is ${order.status.displayName.lowercase()}. Mark it ready before pickup."
        completePickup(order.id)
        return "Pickup verified. ${order.id} is now completed."
    }

    fun canCancelOrder(orderId: String, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val order = _state.value.orders.firstOrNull { it.id == orderId } ?: return false
        return order.status == OrderStatus.PLACED &&
                order.paymentStatus != "PAID" &&
                order.cancellationDeadlineMillis > 0L &&
                nowMillis <= order.cancellationDeadlineMillis
    }

    fun cancelOrder(orderId: String): String? {
        val order = _state.value.orders.firstOrNull { it.id == orderId }
            ?: return "We couldn't find this order."
        if (order.status != OrderStatus.PLACED) return "Only pending orders can be cancelled."
        if (order.paymentStatus == "PAID") return "This order is marked as paid. Contact the canteen for cancellation and refund support."
        if (order.cancellationDeadlineMillis <= 0L || System.currentTimeMillis() > order.cancellationDeadlineMillis) {
            return "The 2-minute cancellation window has ended. Please contact the canteen for help."
        }
        update { current ->
            val updatedStocks = current.stockQuantities.toMutableMap()
            order.stockReservation.forEach { (key, quantity) ->
                if (key in current.stockQuantities) updatedStocks[key] = (updatedStocks[key] ?: 0) + quantity
            }
            current.copy(
                orders = current.orders.map { candidate ->
                    if (candidate.id == orderId && candidate.status == OrderStatus.PLACED) {
                        addStatusEvent(candidate, OrderStatus.CANCELLED, "Cancelled by the student within the cancellation window.")
                    } else candidate
                },
                stockQuantities = updatedStocks
            )
        }
        return null
    }

    fun setItemAvailability(canteenId: String, itemId: String, available: Boolean) = update { current ->
        val key = inventoryKey(canteenId, itemId)
        val keys = if (available) current.availableItemKeys + key else current.availableItemKeys - key
        current.copy(availableItemKeys = keys)
    }

    fun toggleCanteenOpen(canteenId: String, open: Boolean) = update { current ->
        val ids = if (open) current.openCanteenIds + canteenId else current.openCanteenIds - canteenId
        current.copy(openCanteenIds = ids)
    }

    fun addMenuItem(item: FoodItem, initialStock: Int = 30, lowStockThreshold: Int = 5) = update { current ->
        if (item.canteens.isEmpty() || item.canteens.any { id -> current.canteenById(id) == null }) return@update current
        if (initialStock !in 0..9999 || lowStockThreshold !in 1..999) return@update current
        val stock = current.stockQuantities.toMutableMap()
        val thresholds = current.lowStockThresholds.toMutableMap()
        item.canteens.forEach { canteenId ->
            val key = inventoryKey(canteenId, item.id)
            stock[key] = initialStock
            thresholds[key] = lowStockThreshold
        }
        current.copy(
            customMenu = current.customMenu + item,
            availableItemKeys = current.availableItemKeys + item.canteens.map { inventoryKey(it, item.id) },
            stockQuantities = stock,
            lowStockThresholds = thresholds
        )
    }

    fun updateMenuItem(updatedItem: FoodItem) = update { current ->
        if (updatedItem.name.isBlank() || updatedItem.price <= 0 || updatedItem.prepMinutes <= 0) return@update current
        val exists = current.customMenu.any { it.id == updatedItem.id }
        if (!exists) return@update current
        val updatedCart = current.cart.map { line ->
            if (line.itemId == updatedItem.id) line.copy(
                name = updatedItem.name,
                price = updatedItem.price + line.customizations.sumOf { it.additionalPrice },
                emoji = updatedItem.emoji,
                prepMinutes = updatedItem.prepMinutes
            ) else line
        }
        current.copy(
            customMenu = current.customMenu.map { if (it.id == updatedItem.id) updatedItem else it },
            priceOverrides = current.priceOverrides - updatedItem.id,
            cart = updatedCart
        )
    }

    /** Removes the item from only this outlet; historical order snapshots remain untouched. */
    fun deleteMenuItem(canteenId: String, itemId: String) {
        update { current ->
            val remainingMenu = current.customMenu.mapNotNull { item ->
                if (item.id != itemId || canteenId !in item.canteens) item
                else item.copy(canteens = item.canteens - canteenId).takeIf { it.canteens.isNotEmpty() }
            }
            val stillExists = remainingMenu.any { it.id == itemId }
            current.copy(
                customMenu = remainingMenu,
                availableItemKeys = current.availableItemKeys - "$canteenId:$itemId",
                priceOverrides = if (stillExists) current.priceOverrides else current.priceOverrides - itemId,
                cart = if (current.selectedCanteenId == canteenId) current.cart.filterNot { it.itemId == itemId } else current.cart,
                favoriteItemIds = if (stillExists) current.favoriteItemIds else current.favoriteItemIds - itemId,
                stockQuantities = current.stockQuantities - "$canteenId:$itemId",
                lowStockThresholds = current.lowStockThresholds - "$canteenId:$itemId"
            )
        }
        _authState.value?.let { persistFavoritesFor(it.email, _state.value.favoriteItemIds) }
    }

    fun toggleFavorite(itemId: String) {
        val current = _state.value
        val next = if (itemId in current.favoriteItemIds) current.favoriteItemIds - itemId else current.favoriteItemIds + itemId
        update { it.copy(favoriteItemIds = next) }
        _authState.value?.let { persistFavoritesFor(it.email, next) }
    }

    private fun favoritePreferenceKey(email: String) = "favorite_items_${email.trim().lowercase(Locale.ROOT)}"

    private fun restoreFavoritesFor(email: String) {
        val saved = runCatching {
            val array = JSONArray(authPreferences.getString(favoritePreferenceKey(email), "[]") ?: "[]")
            List(array.length()) { array.getString(it) }.toSet()
        }.getOrDefault(emptySet())
        update { it.copy(favoriteItemIds = saved) }
    }

    private fun persistFavoritesFor(email: String, favoriteIds: Set<String>) {
        authPreferences.edit()
            .putString(favoritePreferenceKey(email), JSONArray().apply { favoriteIds.forEach { put(it) } }.toString())
            .apply()
    }

    fun reorder(orderId: String): ReorderResult {
        val current = _state.value
        val order = current.orders.firstOrNull { it.id == orderId }
            ?: return ReorderResult(false, "We couldn't find this previous order.")
        val canteen = current.canteenById(order.canteenId)
            ?: return ReorderResult(false, "This canteen is no longer available.")
        if (!acceptsOrders(current, order.canteenId, System.currentTimeMillis())) {
            return ReorderResult(false, "${canteen.name} is currently closed or temporarily paused. Try again when it accepts orders.")
        }
        if (current.cart.isNotEmpty() && current.selectedCanteenId != order.canteenId) {
            return ReorderResult(false, "Your bag already contains items from another canteen. Clear your bag before reordering.")
        }

        val menuById = current.customMenu.filter { order.canteenId in it.canteens }.associateBy { it.id }
        val availableLines = mutableListOf<CartLine>()
        val skipped = mutableListOf<String>()
        order.items.forEach { previousLine ->
            if (previousLine.comboId.isNotBlank()) {
                val combo = current.mealCombos.firstOrNull { it.id == previousLine.comboId && it.canteenId == order.canteenId && it.active }
                val requests = combo?.components?.mapValues { it.value * previousLine.quantity }.orEmpty()
                val valid = combo != null && combo.components.keys.all { itemId ->
                    menuById.containsKey(itemId) && isItemAvailableInState(current, order.canteenId, itemId) &&
                            (current.stockQuantities[inventoryKey(order.canteenId, itemId)]?.let { it >= (requests[itemId] ?: 0) } ?: true)
                }
                if (!valid || combo == null) skipped += previousLine.name
                else {
                    val prep = combo.components.keys.mapNotNull { menuById[it]?.prepMinutes }.maxOrNull() ?: previousLine.prepMinutes
                    availableLines += previousLine.copy(
                        itemId = "combo:${combo.id}", name = combo.name, price = combo.comboPrice,
                        prepMinutes = prep, comboComponents = combo.components, lineId = UUID.randomUUID().toString()
                    )
                }
            } else {
                val currentItem = menuById[previousLine.itemId]
                val stockKey = inventoryKey(order.canteenId, previousLine.itemId)
                val isAvailable = isItemAvailableInState(current, order.canteenId, previousLine.itemId)
                val remainingStock = current.stockQuantities[stockKey]
                if (currentItem == null || !isAvailable || (remainingStock != null && remainingStock < previousLine.quantity)) {
                    skipped += previousLine.name
                } else {
                    val currentPrice = current.priceOverrides[currentItem.id] ?: currentItem.price
                    availableLines += previousLine.copy(
                        name = currentItem.name,
                        price = currentPrice + previousLine.customizations.sumOf { it.additionalPrice },
                        emoji = currentItem.emoji,
                        prepMinutes = currentItem.prepMinutes,
                        lineId = UUID.randomUUID().toString()
                    )
                }
            }
        }
        if (availableLines.isEmpty()) {
            val detail = skipped.distinct().take(3).joinToString()
            return ReorderResult(false, "None of the items from this order are currently available${if (detail.isNotBlank()) ": $detail" else "."}", skippedItems = skipped.distinct())
        }

        update { latest ->
            val baseCart = if (latest.selectedCanteenId == order.canteenId) latest.cart else emptyList()
            val merged = baseCart.toMutableList()
            availableLines.forEach { newLine ->
                val same = merged.indexOfFirst { it.itemId == newLine.itemId && it.customizations == newLine.customizations && it.comboId == newLine.comboId && it.addedBy == newLine.addedBy }
                if (same >= 0) merged[same] = merged[same].copy(quantity = merged[same].quantity + newLine.quantity)
                else merged += newLine
            }
            latest.copy(selectedCanteenId = order.canteenId, cart = merged)
        }
        val skippedMessage = if (skipped.isEmpty()) "" else " ${skipped.distinct().size} unavailable item(s) were skipped."
        return ReorderResult(true, "${availableLines.sumOf { it.quantity }} item(s) added from ${canteen.name}.$skippedMessage", availableLines.sumOf { it.quantity }, skipped.distinct())
    }

    fun setMerchantUpiId(value: String) = update { it.copy(merchantUpiId = value.trim()) }

    private fun update(reducer: (AppUiState) -> AppUiState) {
        val next = reducer(_state.value)
        _state.value = next
        saveState(next)
    }

    private fun saveState(state: AppUiState) {
        preferences.edit()
            .putString("canteen", state.selectedCanteenId)
            .putString("cart", JSONArray().apply { state.cart.forEach { put(it.toJson()) } }.toString())
            .putString("orders", JSONArray().apply { state.orders.forEach { put(it.toJson()) } }.toString())
            .putString("available", JSONArray().apply { state.availableItemKeys.forEach { put(it) } }.toString())
            .putString("open_canteens", JSONArray().apply { state.openCanteenIds.forEach { put(it) } }.toString())
            .putString("custom_menu", JSONArray().apply { state.customMenu.forEach { put(it.toJson()) } }.toString())
            .putString("price_overrides", JSONObject().apply { state.priceOverrides.forEach { (key, value) -> put(key, value) } }.toString())
            .putString("merchant_upi", state.merchantUpiId)
            .putString("canteens", JSONArray().apply { state.canteens.forEach { put(it.toJson()) } }.toString())
            .putString("favorite_items", JSONArray().apply { state.favoriteItemIds.forEach { put(it) } }.toString())
            .putString("stock_quantities", JSONObject().apply { state.stockQuantities.forEach { (key, value) -> put(key, value) } }.toString())
            .putString("low_stock_thresholds", JSONObject().apply { state.lowStockThresholds.forEach { (key, value) -> put(key, value) } }.toString())
            .putString("paused_canteens", JSONArray().apply { state.temporarilyPausedCanteenIds.forEach { put(it) } }.toString())
            .putString("group_members", JSONArray().apply { state.groupMembers.forEach { put(it) } }.toString())
            .putString("active_group_member", state.activeGroupMember)
            .putString("discount_offers", JSONArray().apply { state.discountOffers.forEach { put(it.toJson()) } }.toString())
            .putString("applied_discount_code", state.appliedDiscountCode)
            .putString("meal_combos", JSONArray().apply { state.mealCombos.forEach { put(it.toJson()) } }.toString())
            .apply()
    }

    private fun loadState(): AppUiState = try {
        val cartArray = JSONArray(preferences.getString("cart", "[]") ?: "[]")
        val ordersArray = JSONArray(preferences.getString("orders", "[]") ?: "[]")
        val availableArray = JSONArray(preferences.getString("available", "[]") ?: "[]")
        val openArray = JSONArray(preferences.getString("open_canteens", "[]") ?: "[]")
        val customArray = JSONArray(preferences.getString("custom_menu", "[]") ?: "[]")
        val prices = JSONObject(preferences.getString("price_overrides", "{}") ?: "{}")
        val canteenArray = JSONArray(preferences.getString("canteens", "[]") ?: "[]")
        val favoritesArray = JSONArray(preferences.getString("favorite_items", "[]") ?: "[]")
        val stockObject = JSONObject(preferences.getString("stock_quantities", "{}") ?: "{}")
        val thresholdObject = JSONObject(preferences.getString("low_stock_thresholds", "{}") ?: "{}")
        val pausedArray = JSONArray(preferences.getString("paused_canteens", "[]") ?: "[]")
        val groupMembersArray = JSONArray(preferences.getString("group_members", "[]") ?: "[]")
        val discountsArray = JSONArray(preferences.getString("discount_offers", "[]") ?: "[]")
        val combosArray = JSONArray(preferences.getString("meal_combos", "[]") ?: "[]")
        val canteens = List(canteenArray.length()) { canteenArray.getJSONObject(it).toCanteen() }
        val available = List(availableArray.length()) { availableArray.getString(it) }.toSet()
        val open = List(openArray.length()) { openArray.getString(it) }.toSet()
        val priceMap = prices.keys().asSequence().associateWith { prices.getInt(it) }
        val stockMap = stockObject.keys().asSequence().associateWith { stockObject.getInt(it).coerceAtLeast(0) }
        val thresholdMap = thresholdObject.keys().asSequence().associateWith { thresholdObject.getInt(it).coerceAtLeast(1) }
        val pausedIds = List(pausedArray.length()) { pausedArray.getString(it) }.toSet()
        val savedSelection = preferences.getString("canteen", "") ?: ""
        AppUiState(
            selectedCanteenId = savedSelection.takeIf { id -> canteens.any { it.id == id } } ?: canteens.firstOrNull()?.id.orEmpty(),
            cart = if (canteens.any { it.id == savedSelection }) List(cartArray.length()) { cartArray.getJSONObject(it).toCartLine() } else emptyList(),
            orders = List(ordersArray.length()) { ordersArray.getJSONObject(it).toFoodOrder() }.filter { order -> canteens.any { it.id == order.canteenId } },
            availableItemKeys = available,
            openCanteenIds = open,
            customMenu = List(customArray.length()) { customArray.getJSONObject(it).toFoodItem() },
            priceOverrides = priceMap,
            merchantUpiId = preferences.getString("merchant_upi", "") ?: "",
            canteens = canteens,
            favoriteItemIds = List(favoritesArray.length()) { favoritesArray.getString(it) }.toSet(),
            stockQuantities = stockMap,
            lowStockThresholds = thresholdMap,
            temporarilyPausedCanteenIds = pausedIds,
            groupMembers = List(groupMembersArray.length()) { groupMembersArray.getString(it) },
            activeGroupMember = preferences.getString("active_group_member", "You") ?: "You",
            discountOffers = List(discountsArray.length()) { discountsArray.getJSONObject(it).toDiscountOffer() },
            appliedDiscountCode = preferences.getString("applied_discount_code", "") ?: "",
            mealCombos = List(combosArray.length()) { combosArray.getJSONObject(it).toMealCombo() }
        )
    } catch (_: Exception) {
        AppUiState()
    }

    private fun Canteen.toJson() = JSONObject()
        .put("id", id).put("name", name).put("location", location)
        .put("queueMinutes", queueMinutes).put("ownerEmail", ownerEmail)
        .put("openingTime", openingTime).put("closingTime", closingTime)
        .put("operatingHoursEnabled", operatingHoursEnabled)

    private fun JSONObject.toCanteen() = Canteen(
        getString("id"), getString("name"), optString("location"), optInt("queueMinutes", 5), optString("ownerEmail", ""),
        optString("openingTime", "08:00"), optString("closingTime", "20:00"), optBoolean("operatingHoursEnabled", false)
    )

    private fun DiscountOffer.toJson() = JSONObject()
        .put("id", id).put("canteenId", canteenId).put("title", title).put("code", code)
        .put("discountType", discountType).put("value", value).put("minimumOrder", minimumOrder)
        .put("maximumDiscount", maximumDiscount).put("active", active)

    private fun JSONObject.toDiscountOffer() = DiscountOffer(
        optString("id", UUID.randomUUID().toString()), optString("canteenId"), optString("title"),
        optString("code").uppercase(Locale.ROOT), optString("discountType", "PERCENT"),
        optInt("value", 0), optInt("minimumOrder", 0), optInt("maximumDiscount", 0), optBoolean("active", true)
    )

    private fun MealCombo.toJson() = JSONObject().apply {
        put("id", id); put("canteenId", canteenId); put("name", name); put("description", description)
        put("components", JSONObject().apply { components.forEach { (key, value) -> put(key, value) } })
        put("comboPrice", comboPrice); put("active", active)
    }

    private fun JSONObject.toMealCombo(): MealCombo {
        val componentObject = optJSONObject("components") ?: JSONObject()
        val components = componentObject.keys().asSequence().associateWith { componentObject.optInt(it, 1).coerceAtLeast(1) }
        return MealCombo(optString("id", UUID.randomUUID().toString()), optString("canteenId"), optString("name"),
            optString("description"), components, optInt("comboPrice", 0), optBoolean("active", true))
    }

    private fun CartLine.toJson() = JSONObject()
        .put("itemId", itemId).put("lineId", lineId).put("name", name).put("price", price)
        .put("emoji", emoji).put("quantity", quantity).put("prepMinutes", prepMinutes)
        .put("addedBy", addedBy).put("comboId", comboId)
        .put("comboComponents", JSONObject().apply { comboComponents.forEach { (key, value) -> put(key, value) } })
        .put("customizations", JSONArray().apply {
            customizations.forEach { option -> put(JSONObject().put("name", option.name).put("additionalPrice", option.additionalPrice)) }
        })

    private fun FoodItem.toJson() = JSONObject().apply {
        put("id", id); put("name", name); put("description", description); put("price", price)
        put("category", category); put("emoji", emoji); put("prepMinutes", prepMinutes); put("vegetarian", isVegetarian)
        put("canteens", JSONArray().apply { this@toJson.canteens.forEach { put(it) } })
    }

    private fun FoodOrder.toJson() = JSONObject().apply {
        put("id", id); put("pickupCode", pickupCode); put("canteenId", canteenId)
        put("canteenName", canteenName); put("items", JSONArray().apply { this@toJson.items.forEach { put(it.toJson()) } })
        put("scheduledLabel", scheduledLabel); put("isPreorder", isPreorder)
        put("paymentMethod", paymentMethod); put("placedAt", placedAt); put("status", status.name)
        put("customerEmail", customerEmail); put("paymentStatus", paymentStatus); put("transactionReference", transactionReference)
        put("rejectionReason", rejectionReason)
        put("placedAtEpochMillis", placedAtEpochMillis)
        put("estimatedPickupAtMillis", estimatedPickupAtMillis)
        put("cancellationDeadlineMillis", cancellationDeadlineMillis)
        put("checkoutFingerprint", checkoutFingerprint)
        put("stockReservation", JSONObject().apply { stockReservation.forEach { (key, value) -> put(key, value) } })
        put("completedAtEpochMillis", completedAtEpochMillis)
        put("discountCode", discountCode); put("discountAmount", discountAmount)
        put("statusHistory", JSONArray().apply {
            this@toJson.statusHistory.forEach { event ->
                put(JSONObject().put("status", event.status.name).put("timestamp", event.timestamp).put("note", event.note))
            }
        })
    }

    private fun JSONObject.toCartLine(): CartLine {
        val options = optJSONArray("customizations") ?: JSONArray()
        val itemId = getString("itemId")
        return CartLine(
            itemId = itemId,
            name = getString("name"),
            price = getInt("price"),
            emoji = getString("emoji"),
            quantity = getInt("quantity"),
            prepMinutes = getInt("prepMinutes"),
            customizations = List(options.length()) { index ->
                val option = options.getJSONObject(index)
                CartCustomization(option.optString("name"), option.optInt("additionalPrice", 0))
            },
            lineId = optString("lineId", itemId).ifBlank { itemId },
            addedBy = optString("addedBy", "You"),
            comboId = optString("comboId", ""),
            comboComponents = (optJSONObject("comboComponents") ?: JSONObject()).keys().asSequence()
                .associateWith { optJSONObject("comboComponents")?.optInt(it, 1)?.coerceAtLeast(1) ?: 1 }
        )
    }

    private fun JSONObject.toFoodItem(): FoodItem {
        val canteenArray = optJSONArray("canteens") ?: JSONArray()
        return FoodItem(
            getString("id"), getString("name"), optString("description"), getInt("price"),
            optString("category", "Snacks"), optString("emoji", "🍽️"), optInt("prepMinutes", 5),
            optBoolean("vegetarian", true), List(canteenArray.length()) { canteenArray.getString(it) }.toSet()
        )
    }

    private fun JSONObject.toFoodOrder(): FoodOrder {
        val itemArray = getJSONArray("items")
        val placedLabel = optString("placedAt", "Previously placed")
        val parsedPlacedAt = runCatching {
            SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).parse(placedLabel)?.time ?: 0L
        }.getOrDefault(0L)
        val placedEpoch = optLong("placedAtEpochMillis", parsedPlacedAt)
        val legacyEstimate = if (placedEpoch > 0L) placedEpoch + 15 * 60_000L else 0L
        val savedReservation = optJSONObject("stockReservation")
        val stockReservation = savedReservation?.keys()?.asSequence()?.associateWith { savedReservation.getInt(it) } ?: emptyMap()
        val completedFallback = runCatching {
            val history = optJSONArray("statusHistory") ?: JSONArray()
            (0 until history.length()).map { history.getJSONObject(it) }
                .lastOrNull { it.optString("status") == OrderStatus.COMPLETED.name }
                ?.optString("timestamp")?.let { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).parse(it)?.time }
                ?: 0L
        }.getOrDefault(0L)
        return FoodOrder(
            id = getString("id"),
            pickupCode = getString("pickupCode"),
            canteenId = getString("canteenId"),
            canteenName = getString("canteenName"),
            items = List(itemArray.length()) { itemArray.getJSONObject(it).toCartLine() },
            scheduledLabel = getString("scheduledLabel"),
            isPreorder = getBoolean("isPreorder"),
            paymentMethod = getString("paymentMethod"),
            placedAt = placedLabel,
            status = runCatching { OrderStatus.valueOf(getString("status")) }.getOrDefault(OrderStatus.PLACED),
            customerEmail = optString("customerEmail", ""),
            paymentStatus = optString("paymentStatus", "NOT_REQUIRED"),
            transactionReference = optString("transactionReference", ""),
            statusHistory = run {
                val history = optJSONArray("statusHistory")
                if (history == null || history.length() == 0) {
                    listOf(OrderStatusEvent(
                        runCatching { OrderStatus.valueOf(getString("status")) }.getOrDefault(OrderStatus.PLACED),
                        placedLabel,
                        "Status saved before order timeline was introduced."
                    ))
                } else List(history.length()) { index ->
                    val event = history.getJSONObject(index)
                    OrderStatusEvent(
                        runCatching { OrderStatus.valueOf(event.optString("status")) }.getOrDefault(OrderStatus.PLACED),
                        event.optString("timestamp"),
                        event.optString("note")
                    )
                }
            },
            rejectionReason = optString("rejectionReason", ""),
            placedAtEpochMillis = placedEpoch,
            estimatedPickupAtMillis = optLong("estimatedPickupAtMillis", legacyEstimate),
            cancellationDeadlineMillis = optLong(
                "cancellationDeadlineMillis",
                if (placedEpoch > 0L) placedEpoch + cancellationWindowMillis else 0L
            ),
            checkoutFingerprint = optString("checkoutFingerprint", ""),
            stockReservation = stockReservation,
            completedAtEpochMillis = optLong("completedAtEpochMillis", completedFallback),
            discountCode = optString("discountCode", ""),
            discountAmount = optInt("discountAmount", 0).coerceAtLeast(0)
        )
    }

}

private fun AppUiState.canteenById(id: String): Canteen? = canteens.firstOrNull { it.id == id }
