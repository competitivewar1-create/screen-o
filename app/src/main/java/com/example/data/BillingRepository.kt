package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class BillingPlanId(val productId: String, val priceLabel: String, val periodLabel: String) {
    MONTHLY("screenink_pro_monthly", "$2.99", "/ month"),
    YEARLY("screenink_pro_yearly", "$19.99", "/ year (Save 44%)"),
    LIFETIME("screenink_pro_lifetime", "$39.99", "one-time"),
}

data class BillingUiState(
    val isPremium: Boolean = false,
    val activeProductId: String? = null,
    val selectedPlan: BillingPlanId = BillingPlanId.YEARLY,
    val statusMessage: String? = null,
    val isPlayBillingConnected: Boolean = false,
)

interface BillingRepository {
    val state: StateFlow<BillingUiState>
    val undoStepLimit: Int
    fun selectPlan(plan: BillingPlanId)
    fun launchPurchaseFlow(plan: BillingPlanId)
    fun redeemPromoCode(code: String): Boolean
    fun restorePurchases()
    fun revokeDemoPremium()
    fun clearStatusMessage()
}

/**
 * Play Billing-ready entitlement manager + promo code unlock ("free10").
 * When Google Play Billing Console SKUs (screenink_pro_monthly, screenink_pro_yearly,
 * screenink_pro_lifetime) are published, swap purchase/query calls with BillingClient.
 */
class LocalBillingRepository(context: Context) : BillingRepository {

    private val prefs = context.applicationContext
        .getSharedPreferences("screenink_billing", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(
        BillingUiState(
            isPremium = prefs.getBoolean(KEY_IS_PREMIUM, false),
            activeProductId = prefs.getString(KEY_ACTIVE_PRODUCT, null),
            selectedPlan = BillingPlanId.YEARLY,
            isPlayBillingConnected = false
        )
    )
    override val state: StateFlow<BillingUiState> = _state.asStateFlow()

    override val undoStepLimit: Int
        get() = if (_state.value.isPremium) 30 else 15

    override fun selectPlan(plan: BillingPlanId) {
        _state.update { it.copy(selectedPlan = plan, statusMessage = null) }
    }

    override fun launchPurchaseFlow(plan: BillingPlanId) {
        prefs.edit()
            .putBoolean(KEY_IS_PREMIUM, true)
            .putString(KEY_ACTIVE_PRODUCT, plan.productId)
            .apply()
        _state.update {
            it.copy(
                isPremium = true,
                activeProductId = plan.productId,
                selectedPlan = plan,
                statusMessage = "ScreenInk Pro unlocked (${plan.productId} — local Play Billing sandbox)"
            )
        }
    }

    override fun redeemPromoCode(code: String): Boolean {
        if (isPromoCodeValid(code)) {
            prefs.edit()
                .putBoolean(KEY_IS_PREMIUM, true)
                .putString(KEY_ACTIVE_PRODUCT, PRODUCT_PROMO_FREE10)
                .apply()
            _state.update {
                it.copy(
                    isPremium = true,
                    activeProductId = PRODUCT_PROMO_FREE10,
                    statusMessage = "Code FREE10 activated! All ScreenInk Pro features are now unlocked."
                )
            }
            return true
        }
        _state.update {
            it.copy(statusMessage = "Invalid activation code. Try FREE10 to unlock Pro features.")
        }
        return false
    }

    override fun restorePurchases() {
        val hasSaved = prefs.getBoolean(KEY_IS_PREMIUM, false)
        val savedProduct = prefs.getString(KEY_ACTIVE_PRODUCT, null)
        _state.update {
            it.copy(
                isPremium = hasSaved,
                activeProductId = savedProduct,
                statusMessage = if (hasSaved) {
                    "Restored ScreenInk Pro ($savedProduct)"
                } else {
                    "No prior ScreenInk Pro entitlement found on this device"
                }
            )
        }
    }

    override fun revokeDemoPremium() {
        prefs.edit()
            .putBoolean(KEY_IS_PREMIUM, false)
            .remove(KEY_ACTIVE_PRODUCT)
            .apply()
        _state.update {
            it.copy(
                isPremium = false,
                activeProductId = null,
                statusMessage = "Switched back to Free tier (15 undo steps, 5 mascots, 3 paper styles)"
            )
        }
    }

    override fun clearStatusMessage() {
        _state.update { it.copy(statusMessage = null) }
    }

    companion object {
        private const val KEY_IS_PREMIUM = "is_premium"
        private const val KEY_ACTIVE_PRODUCT = "active_product_id"
        const val PROMO_CODE_FREE10 = "free10"
        const val PRODUCT_PROMO_FREE10 = "promo_free10"

        fun isPromoCodeValid(code: String): Boolean =
            code.trim().lowercase() == PROMO_CODE_FREE10
    }
}

object FeatureAccessValidator {
    fun undoLimit(isPremium: Boolean): Int = if (isPremium) 30 else 15
    fun maxSavedPens(isPremium: Boolean): Int = if (isPremium) 30 else 5
    fun maxSavedPalettes(isPremium: Boolean): Int = if (isPremium) 25 else 3
    fun maxCustomStickers(isPremium: Boolean): Int = if (isPremium) 100 else 12
    fun maxToolbarTools(isPremium: Boolean): Int = if (isPremium) 29 else 7

    fun canUseCapability(capabilityId: String, isPremium: Boolean): Boolean {
        val cap = com.example.platform.FeatureRegistry.capabilities
            .firstOrNull { it.id == capabilityId } ?: return true
        return !cap.requiresPro || isPremium
    }
}
