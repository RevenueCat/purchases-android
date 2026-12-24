package com.revenuecat.purchases.ui.revenuecatui.data

import com.revenuecat.purchases.CacheFetchPolicy
import com.revenuecat.purchases.CreateSupportTicketResult
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.Offering
import com.revenuecat.purchases.Offerings
import com.revenuecat.purchases.PurchaseParams
import com.revenuecat.purchases.PurchaseResult
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesAreCompletedBy
import com.revenuecat.purchases.PurchasesException
import com.revenuecat.purchases.Store
import com.revenuecat.purchases.UiConfig
import com.revenuecat.purchases.awaitCreateSupportTicket
import com.revenuecat.purchases.awaitCustomerCenterConfigData
import com.revenuecat.purchases.awaitCustomerInfo
import com.revenuecat.purchases.awaitGetProducts
import com.revenuecat.purchases.awaitGetVirtualCurrencies
import com.revenuecat.purchases.awaitOfferings
import com.revenuecat.purchases.awaitPurchase
import com.revenuecat.purchases.awaitRestore
import com.revenuecat.purchases.awaitSyncPurchases
import com.revenuecat.purchases.common.events.FeatureEvent
import com.revenuecat.purchases.common.localrules.RulesDimensionValue
import com.revenuecat.purchases.common.workflows.PublishedWorkflow
import com.revenuecat.purchases.common.workflows.WorkflowActionID
import com.revenuecat.purchases.common.workflows.WorkflowResolution
import com.revenuecat.purchases.common.workflows.WorkflowStep
import com.revenuecat.purchases.common.workflows.WorkflowStepID
import com.revenuecat.purchases.common.workflows.WorkflowTriggerAction
import com.revenuecat.purchases.customercenter.CustomerCenterConfigData
import com.revenuecat.purchases.customercenter.CustomerCenterListener
import com.revenuecat.purchases.internalAwaitPurchase
import com.revenuecat.purchases.models.StoreProduct
import com.revenuecat.purchases.models.googleProduct
import com.revenuecat.purchases.storage.FileRepository
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.CheckpointsManager
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.DismissalCompletion
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.DismissalTrigger
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.FlowDismissalSource
import com.revenuecat.purchases.virtualcurrencies.VirtualCurrencies

/**
 * Abstraction over [Purchases] that can be mocked.
 */
@Suppress("TooManyFunctions")
internal interface PurchasesType {
    val appUserID: String

    val fileRepositoryOverride: FileRepository? get() = null

    suspend fun awaitPurchase(purchaseParams: PurchaseParams.Builder): PurchaseResult

    suspend fun awaitPaywallPurchase(
        purchaseParams: PurchaseParams.Builder,
        onUserCancelled: () -> Unit,
    ): PurchaseResult = awaitPurchase(purchaseParams)

    fun flowDismissalWork(taskID: Int?, content: FlowDismissalSource): DismissalCompletion? = null

    suspend fun awaitRestore(): CustomerInfo

    suspend fun awaitOfferings(): Offerings

    suspend fun awaitCustomerInfo(
        fetchPolicy: CacheFetchPolicy = CacheFetchPolicy.default(),
    ): CustomerInfo

    suspend fun awaitCustomerCenterConfigData(): CustomerCenterConfigData

    suspend fun awaitGetProduct(productId: String, basePlan: String?): StoreProduct?

    @Throws(PurchasesException::class)
    suspend fun awaitGetVirtualCurrencies(): VirtualCurrencies

    fun invalidateVirtualCurrenciesCache()

    fun track(event: FeatureEvent)

    val purchasesAreCompletedBy: PurchasesAreCompletedBy

    suspend fun awaitSyncPurchases(): CustomerInfo

    val storefrontCountryCode: String?

    val store: Store

    val customerCenterListener: CustomerCenterListener?

    val preferredUILocaleOverride: String?

    @Throws(PurchasesException::class)
    suspend fun awaitCreateSupportTicket(email: String, description: String): CreateSupportTicketResult

    @Throws(PurchasesException::class)
    suspend fun awaitGetWorkflow(workflowId: String): PublishedWorkflow

    @Throws(PurchasesException::class)
    suspend fun awaitGetUiConfig(): UiConfig

    suspend fun resolveWorkflowForPresentation(offering: Offering): WorkflowResolution

    suspend fun awaitWorkflowBlobRef(workflowId: String): String?

    suspend fun resolveBranches(
        step: WorkflowStep,
        customVariables: Map<String, RulesDimensionValue>,
        entryCheckpointIdentifier: String?,
    ): Map<WorkflowActionID, WorkflowStepID>

    suspend fun resolveBranch(
        branch: WorkflowTriggerAction.Branch,
        customVariables: Map<String, RulesDimensionValue>,
        entryCheckpointIdentifier: String?,
    ): WorkflowStepID
}

@Suppress("TooManyFunctions")
internal class PurchasesImpl(
    val purchases: Purchases = Purchases.sharedInstance,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) : PurchasesType {
    override val appUserID: String
        get() = purchases.appUserID

    override suspend fun awaitPurchase(purchaseParams: PurchaseParams.Builder): PurchaseResult {
        return purchases.awaitPurchase(purchaseParams.build())
    }

    @OptIn(InternalRevenueCatAPI::class)
    override suspend fun awaitPaywallPurchase(
        purchaseParams: PurchaseParams.Builder,
        onUserCancelled: () -> Unit,
    ): PurchaseResult {
        // Amazon reports both purchase failures and user cancellations as FAILED.
        if (store == Store.AMAZON) return awaitPurchase(purchaseParams)

        return purchases.internalAwaitPurchase(purchaseParams.build(), onUserCancelled)
    }

    @OptIn(InternalRevenueCatAPI::class)
    override fun flowDismissalWork(taskID: Int?, content: FlowDismissalSource): DismissalCompletion? {
        val manager = purchases.internalCpManagerSlot as? CheckpointsManager
        val coordinator = manager?.standardCheckpointCoordinator ?: return null
        val trigger = DismissalTrigger(purchases.appUserID, taskID, nowMillis())
        return { allowCheckpointPresentation ->
            coordinator.flowDismissed(purchases, trigger, content, allowCheckpointPresentation)
        }
    }

    override suspend fun awaitRestore(): CustomerInfo {
        return purchases.awaitRestore()
    }

    override suspend fun awaitOfferings(): Offerings {
        return purchases.awaitOfferings()
    }

    override suspend fun awaitCustomerInfo(fetchPolicy: CacheFetchPolicy): CustomerInfo {
        return purchases.awaitCustomerInfo(fetchPolicy)
    }

    override suspend fun awaitCustomerCenterConfigData(): CustomerCenterConfigData {
        return purchases.awaitCustomerCenterConfigData()
    }

    override suspend fun awaitGetProduct(productId: String, basePlan: String?): StoreProduct? {
        val products = purchases.awaitGetProducts(listOf(productId))
        // Get products returns one product per base plan ID if it is a subscription product.
        // If the product is an in-app product, it will return a single product.
        return if (basePlan == null) {
            products.firstOrNull()
        } else {
            products.firstOrNull { it.googleProduct?.basePlanId == basePlan }
        }
    }

    @Throws(PurchasesException::class)
    override suspend fun awaitGetVirtualCurrencies(): VirtualCurrencies {
        return purchases.awaitGetVirtualCurrencies()
    }

    override fun invalidateVirtualCurrenciesCache() {
        purchases.invalidateVirtualCurrenciesCache()
    }

    override fun track(event: FeatureEvent) {
        purchases.track(event)
    }

    override suspend fun awaitSyncPurchases(): CustomerInfo {
        return purchases.awaitSyncPurchases()
    }

    override val purchasesAreCompletedBy: PurchasesAreCompletedBy
        get() = purchases.purchasesAreCompletedBy

    override val storefrontCountryCode: String?
        get() = purchases.storefrontCountryCode

    override val store: Store
        get() = purchases.store

    override val customerCenterListener: CustomerCenterListener?
        get() = purchases.customerCenterListener

    override val preferredUILocaleOverride: String?
        get() = purchases.preferredUILocaleOverride

    @Throws(PurchasesException::class)
    override suspend fun awaitCreateSupportTicket(email: String, description: String): CreateSupportTicketResult {
        return purchases.awaitCreateSupportTicket(email, description)
    }

    @Throws(PurchasesException::class)
    override suspend fun awaitGetWorkflow(workflowId: String): PublishedWorkflow {
        return purchases.awaitGetWorkflow(workflowId)
    }

    @Throws(PurchasesException::class)
    override suspend fun awaitGetUiConfig(): UiConfig = purchases.awaitGetUiConfig()

    @OptIn(InternalRevenueCatAPI::class)
    override suspend fun resolveWorkflowForPresentation(offering: Offering): WorkflowResolution =
        purchases.resolveWorkflowForPresentation(offering)

    @OptIn(InternalRevenueCatAPI::class)
    override suspend fun resolveBranches(
        step: WorkflowStep,
        customVariables: Map<String, RulesDimensionValue>,
        entryCheckpointIdentifier: String?,
    ): Map<WorkflowActionID, WorkflowStepID> =
        purchases.resolveBranches(step, customVariables, entryCheckpointIdentifier)

    override suspend fun resolveBranch(
        branch: WorkflowTriggerAction.Branch,
        customVariables: Map<String, RulesDimensionValue>,
        entryCheckpointIdentifier: String?,
    ): WorkflowStepID = purchases.resolveBranch(branch, customVariables, entryCheckpointIdentifier)

    @OptIn(InternalRevenueCatAPI::class)
    override suspend fun awaitWorkflowBlobRef(workflowId: String): String? =
        purchases.awaitWorkflowBlobRef(workflowId)
}
