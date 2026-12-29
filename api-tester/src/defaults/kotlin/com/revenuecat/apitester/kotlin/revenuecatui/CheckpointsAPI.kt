@file:OptIn(ExperimentalPreviewRevenueCatUIPurchasesAPI::class, InternalRevenueCatAPI::class)

package com.revenuecat.apitester.kotlin.revenuecatui

import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.Offering
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.ads.events.types.AdFormat
import com.revenuecat.purchases.ads.events.types.AdMediatorName
import com.revenuecat.purchases.ui.revenuecatui.CustomVariableValue
import com.revenuecat.purchases.ui.revenuecatui.ExperimentalPreviewRevenueCatUIPurchasesAPI
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.AdPresenter
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.CheckpointFailureKind
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.CheckpointListener
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.CheckpointListenerEvent
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.CheckpointParams
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.CheckpointPassedCallback
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.CheckpointResult
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.ErrorPresenter
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.FlowPresentationMode
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.PaywallPresenter
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.adPresenter
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.addCheckpointListener
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.checkpoint
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.errorPresenter
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.paywallPresenter
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.removeCheckpointListener

@Suppress("unused", "UNUSED_VARIABLE")
private class CheckpointsAPI {

    fun checkCheckpoint(purchases: Purchases, params: CheckpointParams, callback: CheckpointPassedCallback) {
        val listener = object : CheckpointListener {
            override fun onFlowEvent(context: CheckpointListenerEvent.FlowEvent) {
                val closed = context.type == CheckpointListenerEvent.FlowEvent.EventType.FLOW_CLOSED
                val interacted =
                    context.type == CheckpointListenerEvent.FlowEvent.EventType.FLOW_COMPONENT_INTERACTED
                val paywall = context.scope == CheckpointListenerEvent.FlowEvent.Scope.PAYWALL
            }
        }
        purchases.addCheckpointListener(listener)
        purchases.checkpoint("checkpoint_identifier", listener = listener) { }
        purchases.checkpoint("checkpoint_identifier", params, listener, callback)
        purchases.checkpoint("checkpoint_identifier", params, listener, callback) { }
        purchases.removeCheckpointListener(listener)
        purchases.checkpoint("checkpoint_identifier") { result: CheckpointResult -> }
        purchases.checkpoint("checkpoint_identifier", params) { result: CheckpointResult -> }
        purchases.checkpoint("checkpoint_identifier", params = null) { result: CheckpointResult -> }
        purchases.checkpoint("checkpoint_identifier", callback)
        purchases.checkpoint(
            checkpointIdentifier = "checkpoint_identifier",
            params = params,
            callback = callback,
        )
    }

    fun checkParams(presenter: PaywallPresenter, errorPresenter: ErrorPresenter) {
        val fromBuilder: CheckpointParams = CheckpointParams.Builder()
            .setCustomVariables(mapOf("key" to CustomVariableValue.String("value")))
            .setPaywallPresenter(presenter)
            .setPaywallPresenter(null)
            .setErrorPresenter(errorPresenter)
            .setErrorPresenter(null)
            .build()
        val fromDsl: CheckpointParams = CheckpointParams {
            customVariables { "key" to "value" }
            paywallPresenter(presenter)
            paywallPresenter { params: PaywallPresenter.Params, completion: PaywallPresenter.Completion ->
                completion.complete(PaywallPresenter.Completion.Result.Closed)
            }
            errorPresenter(errorPresenter)
            errorPresenter { params: ErrorPresenter.Params, completion: ErrorPresenter.Completion ->
                completion.complete()
            }
        }
        val customVariables: Map<String, CustomVariableValue> = fromDsl.customVariables
        val paywallPresenter: PaywallPresenter? = fromDsl.paywallPresenter
        val currentErrorPresenter: ErrorPresenter? = fromDsl.errorPresenter
    }

    fun checkPaywallPresenter(purchases: Purchases, presenter: PaywallPresenter) {
        purchases.paywallPresenter = presenter
        purchases.paywallPresenter = null
        val currentPresenter: PaywallPresenter? = purchases.paywallPresenter
        val lambdaPresenter = PaywallPresenter {
                params: PaywallPresenter.Params, completion: PaywallPresenter.Completion ->
            val offering: Offering = params.offering
            val checkpointIdentifier: String = params.checkpointIdentifier
            val customVariables: Map<String, CustomVariableValue> = params.customVariables
            val presentationMode: FlowPresentationMode = params.presentationMode
            completion.complete(PaywallPresenter.Completion.Result.Continued)
            completion.complete(PaywallPresenter.Completion.Result.Closed)
            completion.complete(PaywallPresenter.Completion.Result.NavigatedBack)
        }
    }

    fun checkCompletionResult(result: PaywallPresenter.Completion.Result) {
        when (result) {
            PaywallPresenter.Completion.Result.Continued -> {}
            PaywallPresenter.Completion.Result.Closed -> {}
            PaywallPresenter.Completion.Result.NavigatedBack -> {}
            // The hierarchy is closed but not sealed, so consumers must handle cases added later.
            else -> {}
        }
    }

    fun checkAdPresenter(purchases: Purchases, presenter: AdPresenter, error: PurchasesError) {
        purchases.adPresenter = presenter
        purchases.adPresenter = null
        val currentPresenter: AdPresenter? = purchases.adPresenter
        val lambdaPresenter = AdPresenter {
                params: AdPresenter.Params, completion: AdPresenter.Completion ->
            val checkpointIdentifier: String = params.checkpointIdentifier
            val adIdentifier: String = params.adIdentifier
            val mediator: AdMediatorName = params.mediator
            val adFormat: AdFormat = params.adFormat
            val rewardVerificationEnabled: Boolean = params.rewardVerificationEnabled
            completion.complete(AdPresenter.Completion.Result.Shown)
            completion.complete(AdPresenter.Completion.Result.RewardNotEarned)
            completion.complete(AdPresenter.Completion.Result.failed(error))
        }
    }

    fun checkAdCompletionResult(result: AdPresenter.Completion.Result) {
        when (result) {
            AdPresenter.Completion.Result.Shown -> {}
            AdPresenter.Completion.Result.RewardNotEarned -> {}
            is AdPresenter.Completion.Result.Failed -> {
                val error: PurchasesError = result.error
            }
            // The hierarchy is closed but not sealed, so consumers must handle cases added later.
            else -> {}
        }
    }

    fun checkErrorPresenter(purchases: Purchases, presenter: ErrorPresenter) {
        purchases.errorPresenter = presenter
        purchases.errorPresenter = null
        val currentPresenter: ErrorPresenter? = purchases.errorPresenter
        val lambdaPresenter = ErrorPresenter {
                params: ErrorPresenter.Params, completion: ErrorPresenter.Completion ->
            val error: PurchasesError = params.error
            val checkpointIdentifier: String = params.checkpointIdentifier
            val customVariables: Map<String, CustomVariableValue> = params.customVariables
            val kind: CheckpointFailureKind = params.kind
            completion.complete()
        }
    }

    fun checkCheckpointFailureKind(kind: CheckpointFailureKind) {
        when (kind) {
            CheckpointFailureKind.FLOW_COULD_NOT_BE_SHOWN -> {}
            CheckpointFailureKind.FLOW_ACTION_FAILED -> {}
            CheckpointFailureKind.FLOW_RESULT_SYNC_FAILED -> {}
            // Not an enum, so values added later must be handled too.
            else -> {}
        }
    }
}
