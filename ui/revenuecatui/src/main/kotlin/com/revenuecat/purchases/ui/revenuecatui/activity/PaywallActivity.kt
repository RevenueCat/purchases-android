package com.revenuecat.purchases.ui.revenuecatui.activity

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import android.view.Window
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.ActivityResultLauncher
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.googlefonts.Font
import androidx.compose.ui.text.googlefonts.GoogleFont
import androidx.core.content.IntentCompat
import androidx.lifecycle.ViewModelProvider
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.Offering
import com.revenuecat.purchases.Package
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.PurchasesErrorCode
import com.revenuecat.purchases.models.StoreTransaction
import com.revenuecat.purchases.ui.revenuecatui.FlowEvent
import com.revenuecat.purchases.ui.revenuecatui.OfferingSelection
import com.revenuecat.purchases.ui.revenuecatui.Paywall
import com.revenuecat.purchases.ui.revenuecatui.PaywallInteractionEvent
import com.revenuecat.purchases.ui.revenuecatui.PaywallListener
import com.revenuecat.purchases.ui.revenuecatui.PaywallOptions
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.ExitOfferDismissalHandoff
import com.revenuecat.purchases.ui.revenuecatui.fonts.FontProvider
import com.revenuecat.purchases.ui.revenuecatui.fonts.GoogleFontProvider
import com.revenuecat.purchases.ui.revenuecatui.fonts.PaywallFont
import com.revenuecat.purchases.ui.revenuecatui.fonts.TypographyType
import com.revenuecat.purchases.ui.revenuecatui.getPaywallViewModel
import com.revenuecat.purchases.ui.revenuecatui.helpers.Logger
import com.revenuecat.purchases.ui.revenuecatui.helpers.restoreSdkConfigurationIfNeeded
import com.revenuecat.purchases.ui.revenuecatui.helpers.saveSdkConfiguration
import com.revenuecat.purchases.ui.revenuecatui.helpers.shouldDisplayBlockForEntitlementIdentifier
import com.revenuecat.purchases.ui.revenuecatui.utils.Resumable

/**
 * Wrapper activity around [Paywall] that allows using it when you are not using Jetpack Compose directly.
 * It receives the [PaywallActivityArgs] as an extra and returns the [PaywallResult] as a result.
 */
@Suppress("TooManyFunctions")
internal class PaywallActivity : ComponentActivity() {
    companion object {
        const val ARGS_EXTRA = "paywall_args"
        const val RESULT_EXTRA = "paywall_result"
        const val NON_SERIALIZABLE_ARGS_KEY_EXTRA = "paywall_non_serializable_args_key"

        fun createResultIntent(result: PaywallResult, nonSerializableArgsKey: Int?): Intent {
            val intent = Intent().putExtra(RESULT_EXTRA, result)
            nonSerializableArgsKey?.let { intent.putExtra(NON_SERIALIZABLE_ARGS_KEY_EXTRA, it) }
            return intent
        }

        // Each PaywallActivity owns its own store entry and removes it when it finishes, so the exit offer
        // paywall gets a separate entry instead of sharing the key of the paywall that launched it.
        fun createExitOfferArgs(
            currentArgs: PaywallActivityArgs,
            exitOffering: Offering,
            handoff: ExitOfferDismissalHandoff,
        ): PaywallActivityArgs {
            val original = currentArgs.nonSerializableArgsKey
                ?.let { PaywallActivityNonSerializableArgsStore.get(it) }
            val observer = handoff.observeExitOffer(original?.exitOfferOutcomeObserver)
            val exitArgs = original?.copy(workflowPreview = null, exitOfferOutcomeObserver = observer)
                ?: observer?.let { PaywallActivityNonSerializableArgs(exitOfferOutcomeObserver = it) }
            val exitOfferNonSerializableArgsKey = exitArgs?.let(PaywallActivityNonSerializableArgsStore::store)
            return currentArgs.copy(
                offeringIdAndPresentedOfferingContext = OfferingSelection.IdAndPresentedOfferingContext(
                    offeringId = exitOffering.identifier,
                    presentedOfferingContext = null,
                ),
                nonSerializableArgsKey = exitOfferNonSerializableArgsKey,
            )
        }
    }

    private lateinit var exitOfferDismissalHandoff: ExitOfferDismissalHandoff

    private val exitOfferLauncher: ActivityResultLauncher<PaywallActivityArgs> =
        registerForActivityResult(PaywallContract()) { result ->
            setResult(RESULT_OK, createResultIntent(result))
            finish()
        }

    private fun getArgs(): PaywallActivityArgs? {
        return IntentCompat.getParcelableExtra(intent, ARGS_EXTRA, PaywallActivityArgs::class.java)
    }

    private fun getFontProvider(): FontProvider? {
        val googleFontProviders = mutableMapOf<GoogleFontProvider, GoogleFont.Provider>()
        val fontsMap = getArgs()?.fonts?.mapValues { (_, fontFamily) ->
            val fonts = fontFamily?.fonts?.map { font ->
                when (font) {
                    is PaywallFont.ResourceFont -> Font(font.resourceId, font.fontWeight, FontStyle(font.fontStyle))
                    is PaywallFont.AssetFont -> Font(font.path, assets, font.fontWeight, FontStyle(font.fontStyle))
                    is PaywallFont.GoogleFont -> {
                        val googleFontProvider = font.fontProvider
                        val provider = googleFontProviders.getOrElse(googleFontProvider) {
                            val googleProvider = googleFontProvider.toGoogleProvider()
                            googleFontProviders[googleFontProvider] = googleProvider
                            googleProvider
                        }
                        Font(GoogleFont(font.fontName), provider, font.fontWeight, FontStyle(font.fontStyle))
                    }
                }
            }
            fonts?.let { FontFamily(it) }
        } ?: return null
        return object : FontProvider {
            override fun getFont(type: TypographyType): FontFamily? {
                return fontsMap[type]
            }
        }
    }

    @SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
    @Suppress("LongMethod")
    override fun onCreate(savedInstanceState: Bundle?) {
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        super.onCreate(savedInstanceState)
        exitOfferDismissalHandoff = ViewModelProvider(this)[ExitOfferDismissalHandoff::class.java]
        restoreSdkConfigurationIfNeeded(this, savedInstanceState)

        val args = getArgs()
        val wasLaunchedThroughSDK = args?.wasLaunchedThroughSDK ?: false
        if (!wasLaunchedThroughSDK && !Purchases.isConfigured) {
            Logger.e(
                "PaywallActivity was launched incorrectly. " +
                    "Please use PaywallActivityLauncher, or Paywall/PaywallDialog/PaywallFooter " +
                    "composables to display the Paywall.",
            )
            finish()
            return
        }

        val nonSerializableArgs = args?.nonSerializableArgsKey?.let {
            PaywallActivityNonSerializableArgsStore.get(it)
        }
        if (args?.nonSerializableArgsKey != null && nonSerializableArgs == null) {
            Logger.w(
                "PaywallActivity was recreated after process death causing " +
                    "PurchaseLogic and/or PaywallListener to be lost. Finishing activity.",
            )
            setResult(RESULT_OK, createResultIntent(PaywallResult.Cancelled))
            finish()
            return
        }
        setResult(RESULT_OK, createResultIntent(PaywallResult.Cancelled))

        val userListener = nonSerializableArgs?.listener
        val purchaseLogic = nonSerializableArgs?.purchaseLogic

        val compositeListener = object : PaywallListener {
            override fun onPurchasePackageInitiated(rcPackage: Package, resume: Resumable) {
                if (userListener != null) {
                    userListener.onPurchasePackageInitiated(rcPackage, resume)
                } else {
                    resume()
                }
            }

            override fun onRestoreInitiated(resume: Resumable) {
                if (userListener != null) {
                    userListener.onRestoreInitiated(resume)
                } else {
                    resume()
                }
            }

            override fun onPurchaseStarted(rcPackage: Package) {
                userListener?.onPurchaseStarted(rcPackage)
            }

            override fun onPurchaseCompleted(customerInfo: CustomerInfo, storeTransaction: StoreTransaction) {
                userListener?.onPurchaseCompleted(customerInfo, storeTransaction)
                setResult(RESULT_OK, createResultIntent(PaywallResult.Purchased(customerInfo)))
            }

            override fun onPurchaseError(error: PurchasesError) {
                userListener?.onPurchaseError(error)
                val result = if (error.code == PurchasesErrorCode.PurchaseCancelledError) {
                    PaywallResult.Cancelled
                } else {
                    PaywallResult.Error(error)
                }
                setResult(RESULT_OK, createResultIntent(result))
            }

            override fun onPurchaseCancelled() {
                userListener?.onPurchaseCancelled()
            }

            override fun onRestoreStarted() {
                userListener?.onRestoreStarted()
            }

            override fun onRestoreCompleted(customerInfo: CustomerInfo) {
                userListener?.onRestoreCompleted(customerInfo)
                setResult(RESULT_OK, createResultIntent(PaywallResult.Restored(customerInfo)))
            }

            override fun onRestoreError(error: PurchasesError) {
                userListener?.onRestoreError(error)
                setResult(RESULT_OK, createResultIntent(PaywallResult.Error(error)))
            }

            override fun onWebCheckoutOpened() {
                userListener?.onWebCheckoutOpened()
            }

            override fun onUrlOpened(url: String) {
                userListener?.onUrlOpened(url)
            }

            override fun onInteraction(event: PaywallInteractionEvent) {
                userListener?.onInteraction(event)
            }

            override fun onFlowEvent(event: FlowEvent) {
                userListener?.onFlowEvent(event)
            }
        }

        val edgeToEdge = args?.edgeToEdge == true
        if (edgeToEdge) {
            enableEdgeToEdge()
        }

        val offeringSelection = args?.offeringIdAndPresentedOfferingContext
        val shouldDisplayBlock = args?.requiredEntitlementIdentifier
            ?.let(::shouldDisplayBlockForEntitlementIdentifier)

        setContent {
            MaterialTheme {
                // Scaffold padding is intentionally ignored because we zero out contentWindowInsets
                // and let the Paywall composable handle its own insets to avoid double padding.
                Scaffold(
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                ) { _ ->
                    Box(
                        Modifier.fillMaxSize(),
                    ) {
                        val paywallOptions = PaywallOptions.Builder(
                            dismissRequest = { onDismissRequest(exitOffering = null, result = null) },
                        )
                            .setOfferingSelection(offeringSelection)
                            .setFontProvider(getFontProvider())
                            .setShouldDisplayDismissButton(
                                args?.shouldDisplayDismissButton ?: DEFAULT_DISPLAY_DISMISS_BUTTON,
                            )
                            .setListener(compositeListener)
                            .setPurchaseLogic(purchaseLogic)
                            .setDismissRequestWithExitOffering { exitOffering, result, _ ->
                                onDismissRequest(exitOffering, result)
                            }
                            .setOnExitOfferDismissalHandoff { exitOfferDismissalHandoff.stage(it) }
                            .setCustomVariables(args?.customVariables ?: emptyMap())
                            .apply {
                                exitOfferOutcomeObserver = nonSerializableArgs?.exitOfferOutcomeObserver
                                if (exitOfferOutcomeObserver != null) {
                                    setAfterFlowDismissal { hit -> exitOfferDismissalHandoff.stage { hit() } }
                                }
                                nonSerializableArgs?.workflowPreview?.let {
                                    injectedWorkflow(it.workflow, it.offerings, it.uiConfig)
                                }
                            }
                            .build()
                        val viewModel = getPaywallViewModel(
                            options = paywallOptions,
                            shouldDisplayBlock = shouldDisplayBlock,
                        )

                        LaunchedEffect(Unit) {
                            viewModel.preloadExitOffering()
                        }

                        Paywall(paywallOptions)
                    }
                }
            }
        }
    }

    private fun onDismissRequest(exitOffering: Offering?, result: PaywallResult?) {
        result?.let { setResult(RESULT_OK, createResultIntent(it)) }
        if (exitOffering != null) {
            launchExitOfferActivity(exitOffering)
        } else {
            finish()
        }
    }

    private fun launchExitOfferActivity(exitOffering: Offering) {
        val currentArgs = getArgs() ?: run {
            finish()
            return
        }
        // Launch the exit offer activity on top of this one
        // When it finishes, exitOfferLauncher callback will forward its result and finish this activity
        exitOfferLauncher.launch(createExitOfferArgs(currentArgs, exitOffering, exitOfferDismissalHandoff))
    }

    override fun onSaveInstanceState(outState: Bundle) {
        saveSdkConfiguration(outState)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) {
            exitOfferDismissalHandoff.complete()
            getArgs()?.nonSerializableArgsKey?.let { PaywallActivityNonSerializableArgsStore.remove(it) }
        }
    }

    private fun createResultIntent(result: PaywallResult): Intent {
        return createResultIntent(result, getArgs()?.nonSerializableArgsKey)
    }
}
