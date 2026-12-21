package com.revenuecat.e2etests.main

import android.app.Activity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.PurchaseParams
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesException
import com.revenuecat.purchases.awaitCustomerInfo
import com.revenuecat.purchases.awaitGetProducts
import com.revenuecat.purchases.awaitPurchase
import com.revenuecat.purchases.models.StoreProduct
import kotlinx.coroutines.launch

private const val ENTITLEMENT_ID = "pro"

/**
 * Loads the given products and shows each one and its offer phase as the SDK reports them, with a
 * button to buy it. Each line starts with the product id so a flow can assert one product's values
 * when several products share them.
 */
@Composable
fun IntroOffersScreen(productIds: List<String>, modifier: Modifier = Modifier) {
    var products by remember { mutableStateOf<List<StoreProduct>?>(null) }
    var customerInfo by remember { mutableStateOf<CustomerInfo?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val activity = LocalContext.current as? Activity

    LaunchedEffect(Unit) {
        try {
            customerInfo = Purchases.sharedInstance.awaitCustomerInfo()
            products = loadProductsInOrder(productIds)
        } catch (e: PurchasesException) {
            error = e.message ?: "Failed to load products"
        } catch (e: IllegalStateException) {
            error = e.message
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text("entitlement ($ENTITLEMENT_ID): ${customerInfo.entitlementStatus()}")
        val loaded = products
        when {
            error != null -> Text(text = "Error: $error", color = MaterialTheme.colorScheme.error)
            loaded != null -> {
                Text("products loaded: ${loaded.size}")
                loaded.forEach { product ->
                    ProductOffer(
                        product = product,
                        onBuy = {
                            scope.launch {
                                try {
                                    activity?.let {
                                        customerInfo = Purchases.sharedInstance.awaitPurchase(
                                            PurchaseParams.Builder(activity = it, storeProduct = product).build(),
                                        ).customerInfo
                                    }
                                } catch (e: PurchasesException) {
                                    error = "purchase failed: ${e.message}"
                                }
                            }
                        },
                    )
                }
            }
            else -> Text("Loading products...")
        }
    }
}

@Composable
private fun ProductOffer(product: StoreProduct, onBuy: () -> Unit) {
    val id = product.id
    val offerPhase = product.defaultOption?.let { it.freePhase ?: it.introPhase }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("$id price: ${product.price.formatted}")
        Text("$id period: ${product.period?.iso8601 ?: "none"}")
        Text("$id offer payment mode: ${offerPhase?.offerPaymentMode?.name ?: "none"}")
        Text("$id offer price: ${offerPhase?.price?.formatted ?: "none"}")
        Text("$id offer period: ${offerPhase?.billingPeriod?.iso8601 ?: "none"}")
        Text("$id offer cycles: ${offerPhase?.billingCycleCount ?: "none"}")
        OutlinedButton(onClick = onBuy) {
            Text("Buy $id")
        }
    }
}

private suspend fun loadProductsInOrder(productIds: List<String>): List<StoreProduct> {
    val productsById = Purchases.sharedInstance.awaitGetProducts(productIds).associateBy { it.id }
    val missingIds = productIds.filter { it !in productsById }
    check(missingIds.isEmpty()) { "products not found: ${missingIds.joinToString(", ")}" }
    return productIds.map { productsById.getValue(it) }
}

private fun CustomerInfo?.entitlementStatus(): String {
    val entitlement = this?.entitlements?.get(ENTITLEMENT_ID)
    return when {
        this == null -> "loading"
        entitlement == null -> "nil"
        entitlement.isActive -> "active"
        else -> "inactive"
    }
}
