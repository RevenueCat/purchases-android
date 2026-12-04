package com.revenuecat.purchases.ui.revenuecatui.checkpoints

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.revenuecat.purchases.CacheFetchPolicy
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.EntitlementInfo
import com.revenuecat.purchases.Offering
import com.revenuecat.purchases.Offerings
import com.revenuecat.purchases.Package
import com.revenuecat.purchases.PresentedOfferingContext
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.PurchasesErrorCode
import com.revenuecat.purchases.checkpoints.CheckpointResolution
import com.revenuecat.purchases.common.offlineentitlements.ProductEntitlementMapping
import com.revenuecat.purchases.common.workflows.PublishedWorkflow
import com.revenuecat.purchases.common.workflows.WorkflowStep
import com.revenuecat.purchases.interfaces.ReceiveCustomerInfoCallback
import com.revenuecat.purchases.models.Price
import com.revenuecat.purchases.models.StoreProduct
import com.revenuecat.purchases.models.StoreTransaction
import com.revenuecat.purchases.models.TestStoreProduct
import com.revenuecat.purchases.ui.revenuecatui.helpers.errorOrNull
import com.revenuecat.purchases.ui.revenuecatui.helpers.getOrNull
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonPrimitive
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.util.Date

@RunWith(AndroidJUnit4::class)
@Config(manifest = Config.NONE)
class FlowResultMappingTest {

    @Test
    fun `a run that presented nothing has no result`() {
        val run = CheckpointRun(flowOutcome = null, backedOut = false, traceId = "trace-id")

        assertThat(run.toResult(customerInfoWithActive(), customerInfoWithActive())).isNull()
    }

    @Test
    fun `a presented run reports what the delivered customer info holds over the one read before`() {
        val monthly = product("monthly")
        val before = customerInfoWithActive("plus").purchased("annual")
        val delivered = customerInfoWithActive("plus", "pro").purchased("monthly", "annual")
        val run = presented(CheckpointFlowOutcome.Dismissed, monthly, product("annual"))

        val result = run.toResult(before, delivered)

        assertThat(result.obtainedIdentifiers()).containsExactly("pro")
        assertThat(result?.obtainedProducts).containsExactly(ObtainedProduct(monthly))
    }

    @Test
    fun `an obtained entitlement carries the full entitlement info`() {
        val delivered = customerInfoWithActive("pro")
        val run = presented(CheckpointFlowOutcome.Purchased(delivered, mockk()))

        val obtained = run.toResult(customerInfoWithActive(), delivered)?.obtainedEntitlements?.single()
        assertThat(obtained?.entitlementInfo).isSameAs(delivered.entitlements.active.getValue("pro"))
    }

    @Test
    fun `a run whose delivered customer info holds nothing new yields an empty result`() {
        val before = customerInfoWithActive("pro").purchased("monthly")
        val delivered = customerInfoWithActive("pro").purchased("monthly")
        listOf(
            CheckpointFlowOutcome.Dismissed,
            CheckpointFlowOutcome.WebCheckoutOpened,
            CheckpointFlowOutcome.SyncFailed,
            object : CheckpointFlowOutcome() {},
        ).forEach { outcome ->
            val run = presented(outcome, product("monthly"))

            assertThat(run.toResult(before, delivered)).isEqualTo(FlowResult(emptySet(), emptySet()))
        }
    }

    @Test
    fun `an in-flow error yields no result`() {
        val error = PurchasesError(PurchasesErrorCode.StoreProblemError, "Simulated.")
        val run = presented(CheckpointFlowOutcome.Error(error))

        assertThat(run.toResult(customerInfoWithActive(), customerInfoWithActive("pro"))).isNull()
    }

    @Test
    fun `without a snapshot every active entitlement counts as obtained`() {
        val obtained = customerInfoWithActive("pro", "extra").obtainedEntitlements(activeEntitlementsBefore = null)

        assertThat(obtained.map { it.entitlementInfo.identifier }).containsExactlyInAnyOrder("extra", "pro")
    }

    @Test
    fun `a purchase obtains the presented products whose purchase date is new or changed`() {
        val monthly = product("monthly")
        val annual = product("annual")
        val lifetime = product("lifetime")
        val before = customerInfoWithActive().purchased("annual", date = Date(1_000)).purchased("lifetime")
        val after = customerInfoWithActive()
            .purchased("monthly")
            .purchased("annual", date = Date(2_000))
            .purchased("lifetime")

        val obtained = after.obtainedProducts(before, presenting(monthly, annual, lifetime), purchase = null)

        assertThat(obtained).containsExactlyInAnyOrder(ObtainedProduct(monthly), ObtainedProduct(annual))
    }

    @Test
    fun `products outside the presented ones are never reported`() {
        val before = customerInfoWithActive()
        val after = customerInfoWithActive().purchased("other")

        assertThat(after.obtainedProducts(before, presenting(product("monthly")), purchase = null)).isEmpty()
        assertThat(after.obtainedProducts(before, presenting(), purchase = null)).isEmpty()
        verify(exactly = 0) { after.getPurchaseDateForProductId("other") }
    }

    @Test
    fun `a purchase date keyed without the base plan is found through the plain product id`() {
        val monthly = subscriptionProduct(id = "monthly:p1m", productId = "monthly")
        val before = customerInfoWithActive()
        val after = customerInfoWithActive().purchased("monthly")

        assertThat(after.obtainedProducts(before, presenting(monthly), purchase = null))
            .containsExactly(ObtainedProduct(monthly))
    }

    @Test
    fun `the base plan the user bought is reported when several base plans of a product are presented`() {
        val monthly = subscriptionProduct(id = "monthly:p1m", productId = "monthly")
        val annual = subscriptionProduct(id = "monthly:p1y", productId = "monthly")
        val after = customerInfoWithActive().purchased("monthly:p1y")

        listOf(listOf(monthly, annual), listOf(annual, monthly)).forEach { presented ->
            val obtained = after.obtainedProducts(
                customerInfoWithActive(),
                presenting(*presented.toTypedArray()),
                purchase = null,
            )

            assertThat(obtained).hasSize(1)
            assertThat(obtained.single().product).isSameAs(annual)
            assertThat(FlowResult(emptySet(), obtained).obtainedProduct("monthly")?.product).isSameAs(annual)
        }
    }

    @Test
    fun `the same product presented by several packages is reported once`() {
        val first = product("monthly")
        val second = product("monthly")
        val after = customerInfoWithActive().purchased("monthly")

        val obtained = after.obtainedProducts(customerInfoWithActive(), presenting(first, second), purchase = null)

        assertThat(obtained).hasSize(1)
        assertThat(obtained.single().product).isSameAs(first)
    }

    @Test
    fun `the offering the purchase was made from gives its context to the product it bought`() {
        val fromA = PresentedOfferingContext("a")
        val fromB = PresentedOfferingContext("b")
        val presentedOfferings = listOf(
            offering("a", product("monthly", fromA), product("annual", fromA)),
            offering("b", product("monthly", fromB), product("annual", fromB)),
        )
        val after = customerInfoWithActive().purchased("monthly", "annual")

        val obtained = after.obtainedProducts(
            customerInfoWithActive(),
            presentedOfferings,
            purchase = transaction("monthly", presentedOfferingContext = fromB),
        )

        val byId = obtained.associateBy { it.product.purchasingData.productId }
        assertThat(byId.getValue("monthly").product.presentedOfferingContext).isEqualTo(fromB)
        assertThat(byId.getValue("annual").product.presentedOfferingContext).isNull()
        assertThat(byId.getValue("annual").product.id).isEqualTo("annual")
    }

    @Test
    fun `a product only one offering presents keeps that offering's context`() {
        val fromA = PresentedOfferingContext("a")
        val monthly = product("monthly", fromA)
        val after = customerInfoWithActive().purchased("monthly")

        val obtained = after.obtainedProducts(
            customerInfoWithActive(),
            listOf(offering("a", monthly, product("monthly", fromA)), offering("b", product("annual"))),
            purchase = null,
        )

        assertThat(obtained.single().product).isSameAs(monthly)
    }

    @Test
    fun `a product several offerings present carries no context unless the purchase says which`() {
        val presentedOfferings = listOf(
            offering("a", product("monthly", PresentedOfferingContext("a"))),
            offering("b", product("monthly", PresentedOfferingContext("b"))),
        )
        val after = customerInfoWithActive().purchased("monthly")

        val withoutPurchase = after.obtainedProducts(customerInfoWithActive(), presentedOfferings, purchase = null)
        val otherPurchase = after.obtainedProducts(
            customerInfoWithActive(),
            presentedOfferings,
            purchase = transaction("annual", presentedOfferingContext = PresentedOfferingContext("b")),
        )

        assertThat(withoutPurchase.single().product.presentedOfferingContext).isNull()
        assertThat(otherPurchase.single().product.presentedOfferingContext).isNull()
    }

    @Test
    fun `obtained products are the same when they share the store product id`() {
        val monthly = ObtainedProduct(product("monthly"))

        assertThat(monthly).isEqualTo(ObtainedProduct(product("monthly")))
        assertThat(monthly.hashCode()).isEqualTo(ObtainedProduct(product("monthly")).hashCode())
        assertThat(monthly).isNotEqualTo(ObtainedProduct(product("annual")))
    }

    @Test
    fun `obtainedProduct and didObtainProduct match on the store product id`() {
        val monthly = subscriptionProduct(id = "monthly:p1m", productId = "monthly")
        val result = FlowResult(obtainedEntitlements = emptySet(), obtainedProducts = setOf(ObtainedProduct(monthly)))

        assertThat(result.obtainedProduct("monthly")?.product).isSameAs(monthly)
        assertThat(result.didObtainProduct("monthly")).isTrue
        assertThat(result.obtainedProduct("monthly:p1m")).isNull()
        assertThat(result.didObtainProduct("annual")).isFalse
    }

    @Test
    fun `obtainedEntitlement and didObtainEntitlement match on the entitlement id`() {
        val pro = customerInfoWithActive("pro").entitlements.active.getValue("pro")
        val result = FlowResult(obtainedEntitlements = setOf(ObtainedEntitlement(pro)), obtainedProducts = emptySet())

        assertThat(result.obtainedEntitlement("pro")?.entitlementInfo).isSameAs(pro)
        assertThat(result.didObtainEntitlement("pro")).isTrue
        assertThat(result.obtainedEntitlement("plus")).isNull()
        assertThat(result.didObtainEntitlement("plus")).isFalse
    }

    @Test
    fun `a checkpoint result delegates lookups to its flow and answers nothing without one`() {
        val monthly = product("monthly")
        val pro = customerInfoWithActive("pro").entitlements.active.getValue("pro")
        val flow = FlowResult(setOf(ObtainedEntitlement(pro)), setOf(ObtainedProduct(monthly)))
        val withFlow = CheckpointResult(flow, customerInfoWithActive())
        val withoutFlow = CheckpointResult(flow = null, customer = customerInfoWithActive())

        assertThat(withFlow.obtainedEntitlement("pro")?.entitlementInfo).isSameAs(pro)
        assertThat(withFlow.didObtainEntitlement("pro")).isTrue
        assertThat(withFlow.obtainedProduct("monthly")?.product).isSameAs(monthly)
        assertThat(withFlow.didObtainProduct("monthly")).isTrue
        assertThat(withoutFlow.obtainedEntitlement("pro")).isNull()
        assertThat(withoutFlow.didObtainEntitlement("pro")).isFalse
        assertThat(withoutFlow.obtainedProduct("monthly")).isNull()
        assertThat(withoutFlow.didObtainProduct("monthly")).isFalse
    }

    @Test
    fun `hasEntitlement reads the delivered customer, obtained or not`() {
        val pro = customerInfoWithActive("pro").entitlements.active.getValue("pro")
        val heldBefore = CheckpointResult(flow = null, customer = customerInfoWithActive("pro"))
        val obtainedOnly = CheckpointResult(
            flow = FlowResult(setOf(ObtainedEntitlement(pro)), emptySet()),
            customer = customerInfoWithActive(),
        )

        assertThat(heldBefore.hasEntitlement("pro")).isTrue
        assertThat(heldBefore.didObtainEntitlement("pro")).isFalse
        assertThat(heldBefore.hasEntitlement("plus")).isFalse
        assertThat(obtainedOnly.hasEntitlement("pro")).isFalse
    }

    @Test
    fun `the customer info a flow produced is the purchase, restore or sync one`() {
        val customerInfo = customerInfoWithActive("pro")
        val producing = listOf(
            CheckpointFlowOutcome.Purchased(customerInfo, mockk()),
            CheckpointFlowOutcome.Restored(customerInfo),
            CheckpointFlowOutcome.Finished(customerInfo),
        )
        val others = listOf(
            CheckpointFlowOutcome.Dismissed,
            CheckpointFlowOutcome.WebCheckoutOpened,
            CheckpointFlowOutcome.SyncFailed,
            CheckpointFlowOutcome.Error(PurchasesError(PurchasesErrorCode.StoreProblemError, "Simulated.")),
            object : CheckpointFlowOutcome() {},
        )

        producing.forEach { assertThat(it.customerInfo).isSameAs(customerInfo) }
        others.forEach { assertThat(it.customerInfo).isNull() }
    }

    @Test
    fun `a run delivers the customer info its flow produced without reading the cache`() = runTest {
        val produced = customerInfoWithActive("pro")
        val purchases = mockk<Purchases>()
        val run = presented(CheckpointFlowOutcome.Purchased(produced, mockk()))

        val delivered = run.customerInfoAfter(purchases, customerInfoBefore = mockk())

        assertThat(delivered).isSameAs(produced)
        verify(exactly = 0) { purchases.getCustomerInfo(any(), any()) }
    }

    @Test
    fun `a run whose flow produced nothing delivers the cached customer info, else the one read before`() = runTest {
        val cached = customerInfoWithActive()
        val before = customerInfoWithActive()
        val purchases = mockk<Purchases>()
        every { purchases.getCustomerInfo(CacheFetchPolicy.CACHE_ONLY, any()) } answers {
            secondArg<ReceiveCustomerInfoCallback>().onReceived(cached)
        }

        assertThat(presented(CheckpointFlowOutcome.Dismissed).customerInfoAfter(purchases, before)).isSameAs(cached)

        every { purchases.getCustomerInfo(CacheFetchPolicy.CACHE_ONLY, any()) } answers {
            secondArg<ReceiveCustomerInfoCallback>()
                .onError(PurchasesError(PurchasesErrorCode.CustomerInfoError, "No cache."))
        }

        assertThat(presented(CheckpointFlowOutcome.Dismissed).customerInfoAfter(purchases, before)).isSameAs(before)
        val run = CheckpointRun(flowOutcome = null, backedOut = false, traceId = "trace-id")
        assertThat(run.customerInfoAfter(purchases, before))
            .isSameAs(before)
    }

    @Test
    fun `a customer info read delivers the customer info under the requested policy, or the error`() = runTest {
        val customerInfo = customerInfoWithActive()
        val error = PurchasesError(PurchasesErrorCode.NetworkError, "Simulated.")
        val purchases = mockk<Purchases> {
            every { getCustomerInfo(CacheFetchPolicy.CACHED_OR_FETCHED, any()) } answers {
                secondArg<ReceiveCustomerInfoCallback>().onReceived(customerInfo)
            }
            every { getCustomerInfo(CacheFetchPolicy.FETCH_CURRENT, any()) } answers {
                secondArg<ReceiveCustomerInfoCallback>().onError(error)
            }
        }

        assertThat(purchases.customerInfo(CacheFetchPolicy.CACHED_OR_FETCHED).getOrNull()).isSameAs(customerInfo)
        assertThat(purchases.customerInfo(CacheFetchPolicy.FETCH_CURRENT).errorOrNull()).isEqualTo(error)
    }

    @Test
    fun `a workflow presents the offerings its steps reference, on the step or on its screen, once each`() {
        val monthly = product("monthly")
        val annual = product("annual")
        val resolution = CheckpointResolution.MatchedWorkflow(
            PublishedWorkflow(
                id = "workflow",
                displayName = "Workflow",
                initialStepId = "on-step",
                steps = mapOf(
                    "on-step" to step("on-step", screenId = "screen", offeringId = "default"),
                    "on-screen" to step("on-screen", screenId = "annual-screen", offeringId = null),
                    "again" to step("again", screenId = "annual-screen", offeringId = "annual"),
                    "unknown" to step("unknown", screenId = "screen", offeringId = "missing"),
                    "none" to step("none", screenId = null, offeringId = null),
                ),
                screens = mapOf("annual-screen" to mockk { every { offeringIdentifier } returns "annual" }),
            ),
            mockk(),
            offerings(offering("default", monthly), offering("annual", annual), offering("other", product("other"))),
            checkpointRuleId = null,
            traceId = "trace-id",
            workflowBlobRef = null,
        )

        val presented = resolution.presentedOfferings
            .flatMap { offering -> offering.availablePackages.map { it.product } }

        assertThat(presented).containsExactly(monthly, annual)
    }

    @Test
    fun `the entitlements presented offerings grant are read per base plan, then per store product`() {
        val mapping = mapping("sub:p1m" to listOf("pro"), "sub" to listOf("plus"), "coins" to listOf("gold"))
        val offerings = presenting(
            subscriptionProduct("sub:p1m", "sub"),
            subscriptionProduct("sub:p1y", "sub"),
            product("coins"),
            product("unmapped"),
        )

        assertThat(offerings.entitlementsGrantedBy(mapping))
            .containsExactlyInAnyOrder(setOf("pro"), setOf("plus"), setOf("gold"))
    }

    @Test
    fun `no entitlement is presented without a cached product-entitlement mapping`() {
        assertThat(presenting(product("monthly")).entitlementsGrantedBy(null)).isEmpty()
    }

    @Test
    fun `a presented entitlement the user did not hold before is a grant`() {
        val customerInfo = customerInfoWithActive("plus", "pro")

        assertThat(customerInfo.grantsPresentedEntitlement(setOf("plus"), setOf(setOf("pro")))).isTrue
        assertThat(customerInfo.grantsPresentedEntitlement(null, setOf(setOf("pro")))).isTrue
    }

    @Test
    fun `an entitlement held before, or one no presented product grants, is not a grant`() {
        val customerInfo = customerInfoWithActive("plus", "pro")

        assertThat(customerInfo.grantsPresentedEntitlement(setOf("plus", "pro"), setOf(setOf("pro")))).isFalse
        assertThat(customerInfo.grantsPresentedEntitlement(setOf("plus"), setOf(setOf("gold")))).isFalse
        assertThat(customerInfo.grantsPresentedEntitlement(null, emptySet())).isFalse
    }

    @Test
    fun `restoring only part of an offered product's entitlements is not a grant`() {
        val presented = presenting(product("monthly"))
            .entitlementsGrantedBy(mapping("monthly" to listOf("pro", "premium")))

        assertThat(customerInfoWithActive("pro").grantsPresentedEntitlement(emptySet(), presented)).isFalse
        assertThat(customerInfoWithActive("pro").grantsPresentedEntitlement(null, presented)).isFalse
    }

    @Test
    fun `completing an offered entitlement set is a grant even when part was already active`() {
        val presented = presenting(product("monthly"))
            .entitlementsGrantedBy(mapping("monthly" to listOf("pro", "premium")))
        val restored = customerInfoWithActive("pro", "premium")

        assertThat(restored.grantsPresentedEntitlement(emptySet(), presented)).isTrue
        assertThat(restored.grantsPresentedEntitlement(setOf("pro"), presented)).isTrue
        assertThat(restored.grantsPresentedEntitlement(null, presented)).isTrue
    }

    @Test
    fun `partial entitlement sets from different products do not combine into a grant`() {
        val presented = presenting(product("monthly"), product("annual")).entitlementsGrantedBy(
            mapping("monthly" to listOf("pro", "premium"), "annual" to listOf("extra", "bonus")),
        )

        assertThat(customerInfoWithActive("pro", "extra").grantsPresentedEntitlement(emptySet(), presented)).isFalse
        assertThat(customerInfoWithActive("extra", "bonus").grantsPresentedEntitlement(emptySet(), presented)).isTrue
    }

    @Test
    fun `an already active complete set does not qualify a partial restore for another product`() {
        val presented = presenting(product("monthly"), product("annual")).entitlementsGrantedBy(
            mapping("monthly" to listOf("pro", "premium"), "annual" to listOf("extra", "bonus")),
        )
        val restored = customerInfoWithActive("pro", "premium", "extra")

        assertThat(restored.grantsPresentedEntitlement(setOf("pro", "premium"), presented)).isFalse
    }

    private fun step(id: String, screenId: String?, offeringId: String?) = WorkflowStep(
        id = id,
        type = "screen",
        screenId = screenId,
        paramValues = offeringId?.let { mapOf("offering_identifier" to JsonPrimitive(it)) }.orEmpty(),
    )

    private fun offerings(vararg offerings: Offering): Offerings {
        val byId = offerings.associateBy { it.identifier }
        return mockk {
            every { all } returns byId
            every { this@mockk[any()] } answers { byId[firstArg()] }
        }
    }

    private fun mapping(vararg entries: Pair<String, List<String>>) = ProductEntitlementMapping(
        entries.associate { (productId, entitlements) ->
            productId to ProductEntitlementMapping.Mapping(productId, null, entitlements)
        },
    )

    private fun presented(outcome: CheckpointFlowOutcome, vararg presentedProducts: StoreProduct) =
        CheckpointRun(
            outcome,
            backedOut = false,
            traceId = "trace-id",
            presentedOfferings = presenting(*presentedProducts),
        )

    private fun presenting(vararg products: StoreProduct, identifier: String = "default"): List<Offering> =
        listOf(offering(identifier, *products))

    private fun offering(identifier: String, vararg products: StoreProduct): Offering = mockk {
        every { this@mockk.identifier } returns identifier
        every { availablePackages } returns products.map { p -> mockk<Package> { every { product } returns p } }
    }

    private fun transaction(vararg productIds: String, presentedOfferingContext: PresentedOfferingContext?) =
        mockk<StoreTransaction> {
            every { this@mockk.productIds } returns productIds.toList()
            every { this@mockk.presentedOfferingContext } returns presentedOfferingContext
        }

    private fun FlowResult?.obtainedIdentifiers(): List<String>? =
        this?.obtainedEntitlements?.map { it.entitlementInfo.identifier }

    private fun customerInfoWithActive(vararg identifiers: String): CustomerInfo {
        val active = identifiers.associateWith { id -> mockk<EntitlementInfo> { every { identifier } returns id } }
        return mockk {
            every { entitlements.active } returns active
            every { getPurchaseDateForProductId(any()) } returns null
        }
    }

    private fun CustomerInfo.purchased(vararg identifiers: String, date: Date = Date(1_000)): CustomerInfo = apply {
        identifiers.forEach { identifier -> every { getPurchaseDateForProductId(identifier) } returns date }
    }

    private fun product(identifier: String, presentedOfferingContext: PresentedOfferingContext? = null): StoreProduct =
        TestStoreProduct(
            identifier,
            "name",
            "title",
            "description",
            Price("$1.99", 1_990_000, "USD"),
            presentedOfferingContext = presentedOfferingContext,
        )

    private fun subscriptionProduct(id: String, productId: String): StoreProduct = mockk {
        every { this@mockk.id } returns id
        every { purchasingData.productId } returns productId
        every { presentedOfferingContext } returns null
    }
}
