package com.revenuecat.purchases.ui.revenuecatui.data

import com.revenuecat.purchases.CacheFetchPolicy
import com.revenuecat.purchases.CreateSupportTicketResult
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.Offering
import com.revenuecat.purchases.Offerings
import com.revenuecat.purchases.PurchaseParams
import com.revenuecat.purchases.PurchaseResult
import com.revenuecat.purchases.PurchasesAreCompletedBy
import com.revenuecat.purchases.Store
import com.revenuecat.purchases.UiConfig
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
import com.revenuecat.purchases.models.StoreProduct
import com.revenuecat.purchases.virtualcurrencies.VirtualCurrencies

/**
 * Mock implementation of [PurchasesType] for previews and test data
 * NOTE: This is only used for UI previews and test data, not for actual testing
 */
@Suppress("TooManyFunctions")
internal class MockPurchasesType(
    override val appUserID: String = "",
    override val preferredUILocaleOverride: String? = null,
    override val purchasesAreCompletedBy: PurchasesAreCompletedBy = PurchasesAreCompletedBy.REVENUECAT,
    override val storefrontCountryCode: String? = null,
    override val store: Store = Store.PLAY_STORE,
    override val customerCenterListener: CustomerCenterListener? = null,
) : PurchasesType {
    override suspend fun awaitPurchase(purchaseParams: PurchaseParams.Builder): PurchaseResult {
        throw NotImplementedError("Mock implementation for previews only")
    }
    override suspend fun awaitRestore(): CustomerInfo {
        throw NotImplementedError("Mock implementation for previews only")
    }
    override suspend fun awaitOfferings(): Offerings {
        throw NotImplementedError("Mock implementation for previews only")
    }
    override suspend fun awaitCustomerInfo(fetchPolicy: CacheFetchPolicy): CustomerInfo {
        throw NotImplementedError("Mock implementation for previews only")
    }
    override suspend fun awaitCustomerCenterConfigData(): CustomerCenterConfigData {
        throw NotImplementedError("Mock implementation for previews only")
    }
    override suspend fun awaitGetProduct(productId: String, basePlan: String?): StoreProduct? {
        throw NotImplementedError("Mock implementation for previews only")
    }
    override suspend fun awaitGetVirtualCurrencies(): VirtualCurrencies {
        throw NotImplementedError("Mock implementation for previews only")
    }

    override fun invalidateVirtualCurrenciesCache() {
        // No-op for mock
    }
    override fun track(event: FeatureEvent) {
        // No-op for mock
    }
    override suspend fun awaitSyncPurchases(): CustomerInfo {
        throw NotImplementedError("Mock implementation for previews only")
    }
    override suspend fun awaitCreateSupportTicket(email: String, description: String): CreateSupportTicketResult {
        // No-op for mock - return success to simulate success
        return CreateSupportTicketResult(success = true)
    }
    override suspend fun awaitGetWorkflow(workflowId: String): PublishedWorkflow {
        throw NotImplementedError("Mock implementation for previews only")
    }

    override suspend fun resolveBranches(
        step: WorkflowStep,
        customVariables: Map<String, RulesDimensionValue>,
        entryCheckpointIdentifier: String?,
    ): Map<WorkflowActionID, WorkflowStepID> = emptyMap()

    override suspend fun awaitGetUiConfig(): UiConfig {
        throw NotImplementedError("Mock implementation for previews only")
    }

    override suspend fun awaitWorkflowBlobRef(workflowId: String): String? = null

    override suspend fun resolveWorkflowForPresentation(offering: Offering): WorkflowResolution =
        WorkflowResolution.NoWorkflow

    override suspend fun resolveBranch(
        branch: WorkflowTriggerAction.Branch,
        customVariables: Map<String, RulesDimensionValue>,
        entryCheckpointIdentifier: String?,
    ): WorkflowStepID = branch.fallbackStepId
}
