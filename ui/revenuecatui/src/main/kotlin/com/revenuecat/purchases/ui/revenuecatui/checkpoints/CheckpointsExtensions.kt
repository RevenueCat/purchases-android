package com.revenuecat.purchases.ui.revenuecatui.checkpoints

import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.ui.revenuecatui.ExperimentalPreviewRevenueCatUIPurchasesAPI

@ExperimentalPreviewRevenueCatUIPurchasesAPI
public fun Purchases.addCheckpointListener(listener: CheckpointListener) {
    checkpointsManager.addCheckpointListener(listener)
}

@ExperimentalPreviewRevenueCatUIPurchasesAPI
public fun Purchases.removeCheckpointListener(listener: CheckpointListener) {
    checkpointsManager.removeCheckpointListener(listener)
}

@ExperimentalPreviewRevenueCatUIPurchasesAPI
public fun Purchases.checkpoint(
    checkpointIdentifier: String,
    params: CheckpointParams? = null,
    listener: CheckpointListener,
    callback: CheckpointPassedCallback,
) {
    checkpointsManager.checkpoint(this, checkpointIdentifier, params, listener, callback)
}

@InternalRevenueCatAPI
@ExperimentalPreviewRevenueCatUIPurchasesAPI
public fun Purchases.checkpoint(
    checkpointIdentifier: String,
    params: CheckpointParams?,
    listener: CheckpointListener?,
    callback: CheckpointPassedCallback,
    onInvocationEnd: () -> Unit,
) {
    checkpointsManager.checkpoint(this, checkpointIdentifier, params, listener, callback, onInvocationEnd)
}

/**
 * Registers that [checkpointIdentifier] was hit. Depending on the configured targeting rules, this may present a
 * flow or do nothing. [callback] is invoked at most once, on the main thread, when the user goes through the
 * checkpoint:
 * - with a null [CheckpointResult.flow] when there was nothing to present: the checkpoint is not configured, or
 *   no rule matched;
 * - with what the user obtained when the presented flow ended with a purchase or restore, or through a close
 *   action.
 *
 * Either way the result carries the customer's information after the flow, synced when it ended with a purchase
 * or restore. It is not invoked when the checkpoint could not be served, the customer's information could not be
 * read included (the error goes to the [ErrorPresenter], the user stays where they were), nor when the user backs
 * out of the presented flow (system back, or a back action on a flow's first step): the flow is dismissed and the
 * app keeps the user where they were. Don't model a checkpoint as a pending operation the user waits on.
 *
 * Only one checkpoint flow is presented at a time. A checkpoint that resolves to a flow while another one is
 * already on screen is ignored and its callback is never invoked: the call that presented the flow is the one
 * that reports.
 *
 * Every checkpoint is a soft gate today. Hard gates, configured in the dashboard, will additionally require the
 * user to meet a backend-provided rule (typically holding an entitlement) before the callback is invoked.
 *
 * This call never throws. Why nothing was presented is reported in the logs.
 *
 * @param checkpointIdentifier The checkpoint identifier, as configured in the RevenueCat dashboard. After the SDK
 * trims surrounding whitespace and lowercases it, it must be 1 to 255 characters long and contain only ASCII letters,
 * numbers, underscores, and hyphens. Invalid identifiers go to the checkpoint error presenter.
 * @param params Optional per-call parameters, like custom properties usable in targeting rules.
 * @param callback Receives the [CheckpointResult] once the user passes the checkpoint.
 */
@ExperimentalPreviewRevenueCatUIPurchasesAPI
public fun Purchases.checkpoint(
    checkpointIdentifier: String,
    params: CheckpointParams?,
    callback: CheckpointPassedCallback,
) {
    checkpointsManager.checkpoint(this, checkpointIdentifier, params, callback)
}

/**
 * [checkpoint] without per-call parameters.
 */
@ExperimentalPreviewRevenueCatUIPurchasesAPI
public fun Purchases.checkpoint(
    checkpointIdentifier: String,
    callback: CheckpointPassedCallback,
) {
    checkpoint(checkpointIdentifier, params = null, callback = callback)
}

/**
 * Presents the offerings checkpoints resolve to with app-owned UI, unless the call supplies its own through
 * [CheckpointParams.paywallPresenter]. When neither is set, an offering's configured paywall is presented
 * instead, falling back to the default paywall. Held by this [Purchases] instance, so it is cleared when the SDK
 * is reconfigured.
 */
@ExperimentalPreviewRevenueCatUIPurchasesAPI
public var Purchases.paywallPresenter: PaywallPresenter?
    get() = checkpointsManager.paywallPresenter
    set(value) {
        checkpointsManager.paywallPresenter = value
    }

/**
 * Presents the errors the SDK runs into while serving a checkpoint with app-owned UI, unless the call supplies its
 * own through [CheckpointParams.errorPresenter]. When neither is set, the SDK presents its own error dialog
 * through a presenter of its own. Held by this [Purchases] instance, so it is cleared when the SDK is reconfigured.
 */
@ExperimentalPreviewRevenueCatUIPurchasesAPI
public var Purchases.errorPresenter: ErrorPresenter?
    get() = checkpointsManager.errorPresenter
    set(value) {
        checkpointsManager.errorPresenter = value
    }

/**
 * Presents the ads checkpoints resolve to. Set this to let an ad mediator adapter show the ad of a checkpoint that
 * resolves to an ad step, with no per-checkpoint app code. When it is not set, such a checkpoint is not passed.
 * Held by this [Purchases] instance, so it is cleared when the SDK is reconfigured.
 */
@ExperimentalPreviewRevenueCatUIPurchasesAPI
public var Purchases.adPresenter: AdPresenter?
    get() = checkpointsManager.adPresenter
    set(value) {
        checkpointsManager.adPresenter = value
    }

/**
 * The [CheckpointsManager] owned by this [Purchases] instance, created on first use and kept in the
 * instance's opaque `internalCpManagerSlot`. Storing it there rather than in a singleton ties any in-flight
 * presentation to the lifetime of the SDK instance, so reconfiguring the SDK cannot inherit a presentation that
 * will never complete.
 *
 * Synchronized on the receiver because reading and creating are two separate calls into the slot.
 */
internal val Purchases.checkpointsManager: CheckpointsManager
    get() = synchronized(this) {
        internalCpManagerSlot as? CheckpointsManager
            ?: CheckpointsManager().also { internalCpManagerSlot = it }
    }
