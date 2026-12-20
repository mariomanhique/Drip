package com.mariomanhique.drip.billing

import com.revenuecat.purchases.kmp.LogLevel
import com.revenuecat.purchases.kmp.Purchases
import com.revenuecat.purchases.kmp.PurchasesDelegate
import com.revenuecat.purchases.kmp.configure
import com.revenuecat.purchases.kmp.models.CustomerInfo
import com.revenuecat.purchases.kmp.models.PurchasesError
import com.revenuecat.purchases.kmp.models.StoreProduct
import com.revenuecat.purchases.kmp.models.StoreTransaction
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** RevenueCat wrapper: entitlement state for the Plus plan (`drippin_pro`). */
object Subscriptions {
    // Test Store key. Replace with the platform keys (appl_/goog_) before release.
    private const val API_KEY = "test_dUtMZnDsfBqXHZaEkXjthNxvlEY"
    const val ENTITLEMENT = "drippin_pro"

    private val _isPro = MutableStateFlow(false)
    val isPro: StateFlow<Boolean> = _isPro.asStateFlow()

    private var configured = false

    fun configure(debug: Boolean = false) {
        if (configured) return
        configured = true
        runCatching {
            if (debug) Purchases.logLevel = LogLevel.DEBUG
            Purchases.configure(apiKey = API_KEY)
            Purchases.sharedInstance.delegate = object : PurchasesDelegate {
                override fun onCustomerInfoUpdated(customerInfo: CustomerInfo) = apply(customerInfo)
                override fun onPurchasePromoProduct(
                    product: StoreProduct,
                    startPurchase: (onError: (error: PurchasesError, userCancelled: Boolean) -> Unit, onSuccess: (storeTransaction: StoreTransaction, customerInfo: CustomerInfo) -> Unit) -> Unit,
                ) {}
            }
            refresh()
        }.onFailure { configured = false }
    }

    /** Ties purchases to the Firebase uid so entitlements follow the account across devices. */
    fun logIn(uid: String) {
        if (!configured) return
        Purchases.sharedInstance.logIn(uid, onError = {}, onSuccess = { info, _ -> apply(info) })
    }

    fun logOut() {
        if (!configured) return
        _isPro.value = false
        Purchases.sharedInstance.logOut(onError = {}, onSuccess = { apply(it) })
    }

    fun refresh() {
        if (!configured) return
        Purchases.sharedInstance.getCustomerInfo(onError = {}, onSuccess = { apply(it) })
    }

    fun apply(info: CustomerInfo) {
        _isPro.value = info.entitlements[ENTITLEMENT]?.isActive == true
    }
}
