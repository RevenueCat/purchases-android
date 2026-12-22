package com.revenuecat.purchases.ui.revenuecatui.views

import android.content.Context
import android.util.AttributeSet
import androidx.annotation.VisibleForTesting
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.Offering
import com.revenuecat.purchases.Package
import com.revenuecat.purchases.PresentedOfferingContext
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.common.CustomVariableKeyValidator
import com.revenuecat.purchases.models.StoreTransaction
import com.revenuecat.purchases.ui.revenuecatui.CustomVariableValue
import com.revenuecat.purchases.ui.revenuecatui.DismissRequestWithExitOffering
import com.revenuecat.purchases.ui.revenuecatui.FlowEvent
import com.revenuecat.purchases.ui.revenuecatui.InternalPaywall
import com.revenuecat.purchases.ui.revenuecatui.OfferingSelection
import com.revenuecat.purchases.ui.revenuecatui.Paywall
import com.revenuecat.purchases.ui.revenuecatui.PaywallDismissReason
import com.revenuecat.purchases.ui.revenuecatui.PaywallInteractionEvent
import com.revenuecat.purchases.ui.revenuecatui.PaywallListener
import com.revenuecat.purchases.ui.revenuecatui.PaywallOptions
import com.revenuecat.purchases.ui.revenuecatui.PaywallPurchaseLogic
import com.revenuecat.purchases.ui.revenuecatui.R
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.ExitOfferDismissalHandoff
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.ExitOfferOutcomeObserver
import com.revenuecat.purchases.ui.revenuecatui.data.PaywallViewModel
import com.revenuecat.purchases.ui.revenuecatui.fonts.FontProvider
import com.revenuecat.purchases.ui.revenuecatui.getPaywallViewModel
import com.revenuecat.purchases.ui.revenuecatui.utils.Resumable

/**
 * View that wraps the [Paywall] Composable to display the Paywall through XML layouts and the View system.
 */
@Suppress("TooManyFunctions")
public class PaywallView : CompatComposeView {

    public constructor(context: Context, attrs: AttributeSet?) : super(context, attrs) {
        init(context, attrs)
    }

    public constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) : super(
        context,
        attrs,
        defStyleAttr,
    ) {
        init(context, attrs)
    }

    /**
     * Constructor when creating the view programmatically with a dismiss handler.
     */
    public constructor(
        context: Context,
        offering: Offering?,
        listener: PaywallListener?,
        fontProvider: FontProvider?,
        shouldDisplayDismissButton: Boolean?,
        dismissHandler: (() -> Unit)?,
    ) : this(context, offering, listener, fontProvider, shouldDisplayDismissButton, null, dismissHandler)

    /**
     * Constructor when creating the view programmatically.
     */
    @Suppress("LongParameterList")
    @JvmOverloads
    public constructor(
        context: Context,
        offering: Offering? = null,
        listener: PaywallListener? = null,
        fontProvider: FontProvider? = null,
        shouldDisplayDismissButton: Boolean? = null,
        purchaseLogic: PaywallPurchaseLogic? = null,
        dismissHandler: (() -> Unit)? = null,
    ) : super(context) {
        setPaywallListener(listener)
        setDismissHandler(dismissHandler)
        setPurchaseLogic(purchaseLogic)
        offering?.let {
            setOfferingId(
                offeringId = it.identifier,
                presentedOfferingContext = it.presentedOfferingContext,
            )
        }
        this.shouldDisplayDismissButton = shouldDisplayDismissButton
        this.initialFontProvider = fontProvider
        init(context, null)
    }

    private val paywallOptionsState = mutableStateOf(
        PaywallOptions.Builder {
            dismiss()
        }.build(),
    )
    private var initialOfferingInfo: OfferingSelection.IdAndPresentedOfferingContext? = null
    private var initialFontProvider: FontProvider? = null
    private var dismissHandler: (() -> Unit)? = null
    private var exitOfferHandler: ((Offering, ExitOfferDismissalHandoff) -> Unit)? = null
    private val exitOfferDismissalHandoff = ExitOfferDismissalHandoff()

    @VisibleForTesting
    internal var currentViewModel: PaywallViewModel? = null

    private var listener: PaywallListener? = null
    private var purchaseLogic: PaywallPurchaseLogic? = null
    private var shouldDisplayDismissButton: Boolean? = null
    private var internalListener: PaywallListener = object : PaywallListener {
        override fun onPurchasePackageInitiated(rcPackage: Package, resume: Resumable) {
            listener?.onPurchasePackageInitiated(rcPackage, resume) ?: resume()
        }
        override fun onRestoreInitiated(resume: Resumable) {
            listener?.onRestoreInitiated(resume) ?: resume()
        }
        override fun onPurchaseStarted(rcPackage: Package) { listener?.onPurchaseStarted(rcPackage) }
        override fun onPurchaseCompleted(customerInfo: CustomerInfo, storeTransaction: StoreTransaction) {
            listener?.onPurchaseCompleted(customerInfo, storeTransaction)
        }
        override fun onPurchaseError(error: PurchasesError) { listener?.onPurchaseError(error) }
        override fun onPurchaseCancelled() { listener?.onPurchaseCancelled() }
        override fun onRestoreStarted() { listener?.onRestoreStarted() }
        override fun onRestoreCompleted(customerInfo: CustomerInfo) { listener?.onRestoreCompleted(customerInfo) }
        override fun onRestoreError(error: PurchasesError) { listener?.onRestoreError(error) }
        override fun onWebCheckoutOpened() { listener?.onWebCheckoutOpened() }
        override fun onUrlOpened(url: String) { listener?.onUrlOpened(url) }
        override fun onInteraction(event: PaywallInteractionEvent) { listener?.onInteraction(event) }
        override fun onFlowEvent(event: FlowEvent) { listener?.onFlowEvent(event) }
    }

    private var paywallOptions: PaywallOptions
        get() = paywallOptionsState.value
        set(value) {
            paywallOptionsState.value = value
        }

    /**
     * Sets a [PaywallListener] to receive callbacks from the Paywall.
     *
     * @note The listener callbacks will **not** be called when the app is handling purchase and restore logic itself,
     * ie when Purchases has been configured with purchasesAreCompletedBy as PurchasesAreCompletedBy.MY_APP.
     */
    public fun setPaywallListener(listener: PaywallListener?) {
        this.listener = listener
    }

    /**
     * Sets a dismiss handler which will be called:
     * - When the user successfully purchases
     * - If there is an error loading the offerings and the user clicks through the error dialog
     * - If the user taps on the close button
     * - If the user calls the back button with the paywall present.
     */
    public fun setDismissHandler(dismissHandler: (() -> Unit)?) {
        this.dismissHandler = dismissHandler
    }

    /**
     * Sets a handler that is called instead of the dismiss handler when the paywall is closed and an exit offer
     * should be presented. The host is responsible for presenting the given [Offering]. When not set (the default),
     * exit offers are not shown and every dismissal goes through the dismiss handler. Use
     * [setExitOfferHandlerWithCompletion] when dismissal should be reported after the exit offer.
     */
    @InternalRevenueCatAPI
    public fun setExitOfferHandler(exitOfferHandler: ((Offering) -> Unit)?) {
        updateExitOfferHandler(exitOfferHandler?.let(::adaptLegacyExitOfferHandler))
    }

    /** Configure the exit-offer view before showing it and call completion once it closes or is skipped. */
    @InternalRevenueCatAPI
    public fun setExitOfferHandlerWithCompletion(exitOfferHandler: ((Offering, ExitOfferCompletion) -> Unit)?) {
        updateExitOfferHandler(exitOfferHandler?.let(::adaptCompletionAwareExitOfferHandler))
    }

    @OptIn(InternalRevenueCatAPI::class)
    private fun adaptCompletionAwareExitOfferHandler(
        handler: (Offering, ExitOfferCompletion) -> Unit,
    ): (Offering, ExitOfferDismissalHandoff) -> Unit = { offering, handoff ->
        val observer = handoff.observeExitOffer(paywallOptions.exitOfferOutcomeObserver)
        val complete = handoff.takeCompletion()
        handler(offering, ExitOfferCompletion(offering, observer) { complete(true) })
    }

    private fun adaptLegacyExitOfferHandler(onExit: (Offering) -> Unit): (Offering, ExitOfferDismissalHandoff) -> Unit =
        { offering, handoff ->
            val complete = handoff.takeCompletion()
            try {
                onExit(offering)
            } finally {
                complete(false)
            }
        }

    @InternalRevenueCatAPI
    public class ExitOfferCompletion internal constructor(
        private val offering: Offering,
        private val observer: ExitOfferOutcomeObserver?,
        complete: () -> Unit,
    ) : () -> Unit by complete {
        /** Carries the originating dismissal into the view that actually displays this offer. */
        public fun configure(view: PaywallView) {
            view.paywallOptions = view.paywallOptions.copy(
                offeringSelection = OfferingSelection.IdAndPresentedOfferingContext(
                    offering.identifier,
                    presentedOfferingContext = null,
                ),
                isExitOffer = true,
                exitOfferOutcomeObserver = observer,
            )
        }
    }

    private fun updateExitOfferHandler(exitOfferHandler: ((Offering, ExitOfferDismissalHandoff) -> Unit)?) {
        this.exitOfferHandler = exitOfferHandler
        paywallOptions = paywallOptions.copy(
            dismissRequestWithExitOffering = dismissRequestWithExitOffering(),
            onExitOfferDismissalHandoff = exitOfferDismissalHandoff::stage,
        )
    }

    /**
     * Sets the [PaywallPurchaseLogic] to handle purchases and restores within the Paywall.
     * This is required when `Purchases` has been configured with
     * `purchasesAreCompletedBy` as `PurchasesAreCompletedBy.MY_APP`.
     */
    public fun setPurchaseLogic(purchaseLogic: PaywallPurchaseLogic?) {
        this.purchaseLogic = purchaseLogic
        paywallOptions = paywallOptions.copy(purchaseLogic = purchaseLogic)
    }

    /**
     * Sets the offering id and presented offering context to be used to display the Paywall.
     * If not set, the default one will be used.
     */
    @JvmOverloads
    public fun setOfferingId(offeringId: String?, presentedOfferingContext: PresentedOfferingContext? = null) {
        val offeringSelection = if (offeringId == null) {
            OfferingSelection.None
        } else {
            OfferingSelection.IdAndPresentedOfferingContext(
                offeringId = offeringId,
                presentedOfferingContext = presentedOfferingContext,
            )
        }
        paywallOptions = paywallOptions.copy(
            offeringSelection = offeringSelection,
            isExitOffer = false,
            exitOfferOutcomeObserver = null,
        )
    }

    /**
     * Sets the font provider to be used for the Paywall. If not set, the default one will be used.
     * Only available for original template paywalls. Ignored for V2 Paywalls.
     */
    public fun setFontProvider(fontProvider: FontProvider?) {
        paywallOptions = paywallOptions.copy(fontProvider = fontProvider)
    }

    /**
     * Sets the visibility of the dismiss button in the Paywall.
     * Only available for original template paywalls. Ignored for V2 Paywalls.
     */
    public fun setDisplayDismissButton(shouldDisplayDismissButton: Boolean) {
        paywallOptions = paywallOptions.copy(shouldDisplayDismissButton = shouldDisplayDismissButton)
    }

    /**
     * Sets custom variables to be used in paywall text. These values will replace
     * `{{ custom.key }}` or `{{ $custom.key }}` placeholders in the paywall configuration.
     *
     * @param variables A map of variable names to their [CustomVariableValue] values.
     */
    public fun setCustomVariables(variables: Map<String, CustomVariableValue>) {
        val validVariables = CustomVariableKeyValidator.validateAndFilter(variables)
        paywallOptions = paywallOptions.copy(customVariables = validVariables)
    }

    override fun onBackPressed() {
        val viewModel = currentViewModel
        if (viewModel != null && (exitOfferHandler != null || viewModel.workflowState.value != null)) {
            // Same routing as the BackHandler in InternalPaywall, which doesn't run when this view manages its own
            // view tree owners and consumes the back key itself.
            if (!viewModel.handleBackNavigation()) {
                val removeView = dismissHandler == null && exitOfferHandler == null
                viewModel.closePaywall(reason = PaywallDismissReason.NAVIGATED_BACK)
                if (removeView) super.onBackPressed()
            }
        } else {
            dismissHandler?.run { dismiss() } ?: super.onBackPressed()
        }
    }

    private fun init(context: Context, attrs: AttributeSet?) {
        parseAttributes(context, attrs)
        paywallOptions = PaywallOptions.Builder { dismiss() }
            .setListener(internalListener)
            .setFontProvider(initialFontProvider)
            .setOfferingIdAndPresentedOfferingContext(initialOfferingInfo)
            .setShouldDisplayDismissButton(shouldDisplayDismissButton ?: false)
            .setPurchaseLogic(purchaseLogic)
            .setDismissRequestWithExitOffering(dismissRequestWithExitOffering())
            .build()
    }

    @SuppressWarnings("DestructuringDeclarationWithTooManyEntries")
    private fun parseAttributes(context: Context, attrs: AttributeSet?) {
        val (offeringId, fontProvider, shouldDisplayDismissButton, _) =
            PaywallViewAttributesReader.parseAttributes(context, attrs, R.styleable.PaywallView) ?: return
        this.initialOfferingInfo = offeringId?.let {
            OfferingSelection.IdAndPresentedOfferingContext(
                offeringId = offeringId,
                // WIP: We do not support presentedOfferingContext when using the view in XML layouts.
                presentedOfferingContext = null,
            )
        }
        this.initialFontProvider = fontProvider
        this.shouldDisplayDismissButton = shouldDisplayDismissButton
    }

    private fun dismiss() {
        dismissHandler?.invoke()
    }

    private fun dismissRequestWithExitOffering(): DismissRequestWithExitOffering? {
        if (exitOfferHandler == null) return null
        val request: DismissRequestWithExitOffering = { exitOffering, _, _ -> dismissOrShowExitOffer(exitOffering) }
        return request
    }

    private fun dismissOrShowExitOffer(exitOffering: Offering?) {
        val handler = exitOfferHandler
        if (exitOffering != null && handler != null) {
            handler(exitOffering, exitOfferDismissalHandoff)
        } else {
            dismiss()
        }
    }

    @Composable
    override fun Content() {
        val paywallOptions by remember {
            paywallOptionsState
        }
        RevenueCatTheme {
            val viewModel = getPaywallViewModel(paywallOptions)
            SideEffect { currentViewModel = viewModel }
            if (paywallOptions.dismissRequestWithExitOffering != null) {
                // Same exit offer preload PaywallDialog and PaywallActivity do. SideEffect rather than
                // LaunchedEffect: the preload is a synchronous, idempotent flag, so it doesn't need to wait for the
                // effect coroutine to be dispatched.
                SideEffect {
                    viewModel.preloadExitOffering()
                }
            }
            InternalPaywall(paywallOptions, viewModel)
        }
    }
}
