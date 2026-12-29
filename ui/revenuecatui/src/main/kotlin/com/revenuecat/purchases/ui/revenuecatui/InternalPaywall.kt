@file:OptIn(InternalRevenueCatAPI::class)
@file:Suppress("TooManyFunctions")

package com.revenuecat.purchases.ui.revenuecatui

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.PurchasesErrorCode
import com.revenuecat.purchases.paywalls.components.ButtonComponent
import com.revenuecat.purchases.paywalls.events.PaywallComponentType
import com.revenuecat.purchases.ui.revenuecatui.UIConstant.defaultAnimation
import com.revenuecat.purchases.ui.revenuecatui.components.LoadedPaywallComponents
import com.revenuecat.purchases.ui.revenuecatui.components.LoadedWorkflowPaywall
import com.revenuecat.purchases.ui.revenuecatui.components.PaywallAction
import com.revenuecat.purchases.ui.revenuecatui.composables.CloseButton
import com.revenuecat.purchases.ui.revenuecatui.composables.ErrorDialog
import com.revenuecat.purchases.ui.revenuecatui.composables.SimpleSheetState
import com.revenuecat.purchases.ui.revenuecatui.data.PaywallState
import com.revenuecat.purchases.ui.revenuecatui.data.PaywallViewModel
import com.revenuecat.purchases.ui.revenuecatui.data.PaywallViewModelFactory
import com.revenuecat.purchases.ui.revenuecatui.data.PaywallViewModelImpl
import com.revenuecat.purchases.ui.revenuecatui.data.currentColors
import com.revenuecat.purchases.ui.revenuecatui.data.isInFullScreenMode
import com.revenuecat.purchases.ui.revenuecatui.data.processed.PaywallTemplate
import com.revenuecat.purchases.ui.revenuecatui.defaultpaywall.DefaultPaywallView
import com.revenuecat.purchases.ui.revenuecatui.extensions.conditional
import com.revenuecat.purchases.ui.revenuecatui.fonts.PaywallTheme
import com.revenuecat.purchases.ui.revenuecatui.helpers.LocalActivity
import com.revenuecat.purchases.ui.revenuecatui.helpers.Logger
import com.revenuecat.purchases.ui.revenuecatui.helpers.PaywallComponentInteractionTracker
import com.revenuecat.purchases.ui.revenuecatui.helpers.PaywallLegacyComponentInteraction
import com.revenuecat.purchases.ui.revenuecatui.helpers.WithLocalizedResources
import com.revenuecat.purchases.ui.revenuecatui.helpers.getActivity
import com.revenuecat.purchases.ui.revenuecatui.helpers.isInPreviewMode
import com.revenuecat.purchases.ui.revenuecatui.helpers.localizedTo
import com.revenuecat.purchases.ui.revenuecatui.helpers.paywallProductIdentifier
import com.revenuecat.purchases.ui.revenuecatui.helpers.paywallPurchaseButtonAction
import com.revenuecat.purchases.ui.revenuecatui.helpers.toLayoutDirection
import com.revenuecat.purchases.ui.revenuecatui.helpers.toResourceProvider
import com.revenuecat.purchases.ui.revenuecatui.templates.Template1
import com.revenuecat.purchases.ui.revenuecatui.templates.Template2
import com.revenuecat.purchases.ui.revenuecatui.templates.Template3
import com.revenuecat.purchases.ui.revenuecatui.templates.Template4
import com.revenuecat.purchases.ui.revenuecatui.templates.Template5
import com.revenuecat.purchases.ui.revenuecatui.templates.Template7
import com.revenuecat.purchases.ui.revenuecatui.utils.URLOpener
import com.revenuecat.purchases.ui.revenuecatui.utils.URLOpeningMethod
import java.util.Objects

@Composable
private fun PaywallFontScaling(
    automaticallyScaleFontSize: Boolean,
    content: @Composable () -> Unit,
) {
    if (automaticallyScaleFontSize) {
        content()
    } else {
        val density = LocalDensity.current
        CompositionLocalProvider(
            LocalDensity provides Density(density.density, fontScale = 1f),
        ) {
            content()
        }
    }
}

/**
 * Provides a [UriHandler] that notifies the listener about URLs opened from within the paywall content, such as
 * links in text components. URLs opened through [PaywallAction] are notified separately.
 */
@Composable
private fun NotifyingUriHandler(
    viewModel: PaywallViewModel,
    content: @Composable () -> Unit,
) {
    val platformUriHandler = LocalUriHandler.current
    val notifyingUriHandler = remember(platformUriHandler, viewModel) {
        object : UriHandler {
            override fun openUri(uri: String) {
                // Throws if the URI cannot be opened, which skips the notification.
                platformUriHandler.openUri(uri)
                viewModel.notifyUrlOpened(uri)
            }
        }
    }

    CompositionLocalProvider(LocalUriHandler provides notifyingUriHandler, content = content)
}

@Suppress("ViewModelForwarding")
@Composable
internal fun InternalPaywall(
    options: PaywallOptions,
    viewModel: PaywallViewModel = getPaywallViewModel(options),
    isDarkModeOverride: Boolean? = null,
    externalActionInterceptor: (suspend (PaywallAction.External) -> Boolean)? = null,
) {
    PaywallTheme(fontProvider = null, isDarkModeOverride = isDarkModeOverride) {
        InternalPaywallContent(options, viewModel, externalActionInterceptor)
    }
}

@Composable
private fun TrackPaywallHost(viewModel: PaywallViewModel) {
    val activity = LocalContext.current.getActivity()
    DisposableEffect(viewModel, activity) {
        viewModel.onPaywallPresented(activity)
        onDispose {
            viewModel.onPaywallDismissed(activity?.isChangingConfigurations == true)
        }
    }
}

@Suppress("LongMethod", "ViewModelForwarding")
@Composable
private fun InternalPaywallContent(
    options: PaywallOptions,
    viewModel: PaywallViewModel,
    externalActionInterceptor: (suspend (PaywallAction.External) -> Boolean)?,
) {
    TrackPaywallHost(viewModel)

    BackHandler {
        if (!viewModel.handleBackNavigation()) {
            viewModel.closePaywall(reason = PaywallDismissReason.NAVIGATED_BACK)
        }
    }

    val colorScheme = MaterialTheme.colorScheme
    val isDark = isSystemInDarkTheme()
    SideEffect {
        viewModel.refreshStateIfLocaleChanged()
        viewModel.refreshStateIfColorsChanged(colorScheme = colorScheme, isDark = isDark)
    }

    val state = viewModel.state.collectAsStateWithLifecycle().value

    val componentInteractionTracker = remember(viewModel) {
        PaywallComponentInteractionTracker { data ->
            viewModel.trackComponentInteraction(data)
        }
    }

    PaywallTheme(fontProvider = options.fontProvider) {
        AnimatedVisibility(
            visible = state is PaywallState.Loading || state is PaywallState.Error,
            enter = fadeIn(animationSpec = defaultAnimation()),
            exit = fadeOut(animationSpec = defaultAnimation()),
        ) {
            LoadingPaywall(
                mode = options.mode,
                shouldDisplayDismissButton = options.shouldDisplayDismissButton,
                onDismiss = viewModel::closePaywall,
            )
        }
    }

    PaywallTheme(fontProvider = options.fontProvider) {
        AnimatedVisibility(
            visible = state is PaywallState.Loaded.Legacy,
            enter = fadeIn(animationSpec = defaultAnimation()),
            exit = fadeOut(animationSpec = defaultAnimation()),
        ) {
            if (state is PaywallState.Loaded.Legacy) {
                LoadedPaywall(state = state, viewModel = viewModel, isDarkTheme = isDark)
            } else {
                Logger.e(
                    "State is not loaded while transitioning animation. This may happen if state changes from " +
                        "being loaded to a different state. This should not happen.",
                )
            }
        }
    }

    // V2 Paywalls set custom fonts on the dashboard, so we don't want to use FontProvider here to set the fonts.
    AnimatedVisibility(
        visible = state is PaywallState.Loaded.Components,
        enter = fadeIn(animationSpec = defaultAnimation()),
        exit = fadeOut(animationSpec = defaultAnimation()),
    ) {
        if (state is PaywallState.Loaded.Components) {
            val paywallComponents = state.offering.paywallComponents
            if (paywallComponents != null) {
                LaunchedEffect(
                    viewModel,
                    state.offering.identifier,
                    paywallComponents.dataOrNull?.id,
                    paywallComponents.dataOrNull?.revision,
                    options.mode,
                    state.locale.toString(),
                    isDark,
                    viewModel.workflowState.value?.visitId,
                    // The skeleton and the step that replaces it share a screen id, so the swap needs
                    // its own key for the impression to track once the real step is on screen.
                    viewModel.workflowState.value?.isSkeleton,
                ) {
                    viewModel.trackPaywallImpressionIfNeeded()
                }
            }
            PaywallFontScaling(
                automaticallyScaleFontSize = paywallComponents?.dataOrNull?.automaticallyScaleFontSize ?: true,
            ) {
                NotifyingUriHandler(viewModel) {
                    val workflowState = viewModel.workflowState.value
                    if (workflowState != null) {
                        LoadedWorkflowPaywall(
                            workflowState = workflowState,
                            onTransitionComplete = viewModel::onTransitionComplete,
                            clickHandler = rememberPaywallActionHandler(
                                viewModel,
                                state.sheet,
                                externalActionInterceptor,
                            ),
                            componentInteractionTracker = componentInteractionTracker,
                        )
                    } else {
                        LoadedPaywallComponents(
                            state = state,
                            clickHandler = rememberPaywallActionHandler(
                                viewModel,
                                state.sheet,
                                externalActionInterceptor,
                            ),
                            componentInteractionTracker = componentInteractionTracker,
                        )
                    }
                }
            }
        } else {
            Logger.e(
                "State is not loaded while transitioning animation. This may happen if state changes " +
                    "from being loaded to a different state. This should not happen.",
            )
        }
    }

    when (state) {
        is PaywallState.Loading -> {}

        is PaywallState.Error -> ErrorStateDialog(state, viewModel, options)

        is PaywallState.Loaded -> {
            viewModel.actionError.value?.let { error ->
                val errorDialog = @Composable {
                    ActionErrorDialog(
                        error = error,
                        localeOverride = viewModel.preferredUILocaleOverride,
                        dismissRequest = viewModel::clearActionError,
                    )
                }
                when (state) {
                    is PaywallState.Loaded.Legacy -> PaywallTheme(fontProvider = options.fontProvider) { errorDialog() }
                    is PaywallState.Loaded.Components -> errorDialog()
                }
            }
        }
    }
}

@Composable
private fun ActionErrorDialog(error: PurchasesError, localeOverride: String?, dismissRequest: () -> Unit) {
    if (error.code != PurchasesErrorCode.PaymentPendingError) {
        ErrorDialog(dismissRequest = dismissRequest, error = error.message)
        return
    }

    // The dialog sits outside the paywall content's locale providers.
    val context = LocalContext.current
    val resources = remember(context, LocalConfiguration.current, localeOverride) {
        context.localizedTo(localeOverride)
    }
    WithLocalizedResources(resources) {
        ErrorDialog(
            dismissRequest = dismissRequest,
            error = stringResource(R.string.revenuecatui_checkpoint_error_payment_pending),
            showErrorIcon = false,
        )
    }
}

// With an app error presenter, the ViewModel has already handed the error to it, so nothing is shown here.
@Composable
private fun ErrorStateDialog(state: PaywallState.Error, viewModel: PaywallViewModel, options: PaywallOptions) {
    if (options.errorPresenter != null) return
    PaywallTheme(fontProvider = options.fontProvider) {
        ErrorDialog(
            dismissRequest = { viewModel.closePaywall(result = state.toPaywallResult()) },
            error = state.errorMessage,
        )
    }
}

@Suppress("LongMethod")
@Composable
private fun LoadedPaywall(
    state: PaywallState.Loaded.Legacy,
    viewModel: PaywallViewModel,
    isDarkTheme: Boolean,
) {
    val configuration = LocalConfiguration.current
    val localeLanguageTags = configuration.locales.toLanguageTags()
    val offering = state.offering
    val paywallRevision = offering.paywall?.revision ?: offering.paywallComponents?.dataOrNull?.revision
    val paywallIdentifier = offering.paywall?.id ?: offering.paywallComponents?.dataOrNull?.id
    LaunchedEffect(
        viewModel,
        offering.identifier,
        paywallIdentifier,
        paywallRevision,
        // The default paywall reports its own revision, so showing or leaving it is a new presentation.
        state.validationWarning != null,
        state.templateConfiguration.mode,
        localeLanguageTags,
        isDarkTheme,
    ) {
        viewModel.trackPaywallImpressionIfNeeded()
    }
    val context = LocalContext.current
    val activity = context.getActivity()

    if (state.validationWarning != null) {
        val defaultBackground = MaterialTheme.colorScheme.background
        val defaultOnSurface = MaterialTheme.colorScheme.onSurface
        Box(
            modifier = Modifier.screenModeBackground(state.isInFullScreenMode, defaultBackground),
        ) {
            DefaultPaywallView(
                packages = state.templateConfiguration.packages.all,
                selectedPackage = state.selectedPackage.value,
                warning = state.validationWarning,
                onSelectPackage = viewModel::selectPackage,
                onPurchase = {
                    val rcPackage = state.selectedPackage.value.rcPackage
                    viewModel.trackComponentInteraction(
                        paywallPurchaseButtonAction(
                            componentName = PaywallLegacyComponentInteraction.PURCHASE_BUTTON_NAME,
                            componentValue = PaywallLegacyComponentInteraction.Value.IN_APP_CHECKOUT,
                            componentUrl = null,
                            currentPackageIdentifier = rcPackage.identifier,
                            currentProductIdentifier = rcPackage.product.paywallProductIdentifier(),
                        ),
                    )
                    viewModel.purchaseSelectedPackage(activity)
                },
                onRestore = {
                    viewModel.trackComponentInteraction(
                        componentType = PaywallComponentType.BUTTON,
                        componentName = PaywallLegacyComponentInteraction.RESTORE_BUTTON_NAME,
                        componentValue = PaywallLegacyComponentInteraction.Value.RESTORE_PURCHASES,
                    )
                    viewModel.restorePurchases()
                },
            )
            CloseButton(
                shouldDisplayDismissButton = state.shouldDisplayDismissButton,
                color = defaultOnSurface,
                actionInProgress = viewModel.actionInProgress.value,
                onClick = viewModel::closePaywall,
            )
        }
        return
    }

    val backgroundColor = state.templateConfiguration.getCurrentColors().background
    Box(
        modifier = Modifier.screenModeBackground(state.isInFullScreenMode, backgroundColor),
    ) {
        val configuration = state.configurationWithOverriddenLocale()
        val layoutDirection = remember(state.templateConfiguration.locale) {
            state.templateConfiguration.locale.toLayoutDirection()
        }

        CompositionLocalProvider(
            LocalActivity provides activity,
            LocalContext provides state.contextWithConfiguration(configuration),
            LocalConfiguration provides configuration,
            LocalLayoutDirection provides layoutDirection,
        ) {
            TemplatePaywall(state = state, viewModel = viewModel)
        }
        CloseButton(
            shouldDisplayDismissButton = state.shouldDisplayDismissButton,
            color = state.currentColors.closeButton,
            actionInProgress = viewModel.actionInProgress.value,
            onClick = viewModel::closePaywall,
        )
    }
}

@Composable
private fun TemplatePaywall(state: PaywallState.Loaded.Legacy, viewModel: PaywallViewModel) {
    when (state.templateConfiguration.template) {
        PaywallTemplate.TEMPLATE_1 -> Template1(state = state, viewModel = viewModel)
        PaywallTemplate.TEMPLATE_2 -> Template2(state = state, viewModel = viewModel)
        PaywallTemplate.TEMPLATE_3 -> Template3(state = state, viewModel = viewModel)
        PaywallTemplate.TEMPLATE_4 -> Template4(state = state, viewModel = viewModel)
        PaywallTemplate.TEMPLATE_5 -> Template5(state = state, viewModel = viewModel)
        PaywallTemplate.TEMPLATE_7 -> Template7(state = state, viewModel = viewModel)
    }
}

@Stable
@Composable
internal fun getPaywallViewModel(
    options: PaywallOptions,
    shouldDisplayBlock: ((CustomerInfo) -> Boolean)? = options.shouldDisplayBlock,
): PaywallViewModel {
    val applicationContext = LocalContext.current.applicationContext
    val viewModel = viewModel<PaywallViewModelImpl>(
        key = paywallViewModelKey(options),
        factory = PaywallViewModelFactory(
            applicationContext.toResourceProvider(),
            options,
            MaterialTheme.colorScheme,
            isSystemInDarkTheme(),
            shouldDisplayBlock = shouldDisplayBlock,
            preview = isInPreviewMode(),
        ),
    )
    viewModel.updateOptions(options)
    return viewModel
}

// Paywalls opened from different checkpoints must not share a model, even when the offering is the same.
// Custom variables stay out of the key: the same model takes them through updateOptions, so an open workflow keeps
// its step.
internal fun paywallViewModelKey(options: PaywallOptions): String =
    Objects.hash(
        options.copy(customVariables = emptyMap()),
        options.offeringSelection.entryCheckpointIdentifier,
    ).toString()

@ReadOnlyComposable
@Composable
private fun PaywallState.Loaded.Legacy.contextWithConfiguration(configuration: Configuration): Context {
    val context = LocalContext.current

    // Context.createConfigurationContext returns `null` with Paparazzi
    return context.createConfigurationContext(configuration) ?: context
}

@ReadOnlyComposable
@Composable
private fun PaywallState.Loaded.Legacy.configurationWithOverriddenLocale(): Configuration {
    val configuration = Configuration(LocalConfiguration.current)
    configuration.setLocale(templateConfiguration.locale)

    return configuration
}

@Composable
private fun rememberPaywallActionHandler(
    viewModel: PaywallViewModel,
    sheet: SimpleSheetState,
    interceptor: (suspend (PaywallAction.External) -> Boolean)?,
): suspend (PaywallAction.External) -> Unit {
    val context: Context = LocalContext.current
    val activity: Activity? = context.getActivity()
    return remember(viewModel, sheet, interceptor) {
        val handler: suspend (PaywallAction.External) -> Unit = { action ->
            when (action) {
                is PaywallAction.External.RestorePurchases -> viewModel.handleRestorePurchases()
                is PaywallAction.External.PurchasePackage ->
                    if (activity == null) {
                        Logger.e("Activity is null, not initiating package purchase")
                    } else {
                        viewModel.handlePackagePurchase(
                            activity,
                            pkg = action.rcPackage,
                            resolvedOffer = action.resolvedOffer,
                        )
                    }

                is PaywallAction.External.LaunchWebCheckout ->
                    handleLaunchWebCheckout(context, viewModel, sheet, action)

                is PaywallAction.External.NavigateBack -> {
                    if (!viewModel.handleBackNavigation()) {
                        // On a workflow's first step this backs out like system back. A standalone paywall has
                        // nowhere to go back to, so there navigate-back is its close action.
                        val reason = if (viewModel.workflowState.value != null) {
                            PaywallDismissReason.NAVIGATED_BACK
                        } else {
                            PaywallDismissReason.CLOSE
                        }
                        viewModel.closePaywall(reason = reason)
                    }
                }

                is PaywallAction.External.CloseWorkflow -> viewModel.closePaywall()

                is PaywallAction.External.WorkflowTrigger ->
                    viewModel.handleWorkflowAction(action.componentId, action.triggerType)

                is PaywallAction.External.NavigateTo -> when (val destination = action.destination) {
                    is PaywallAction.External.NavigateTo.Destination.CustomerCenter ->
                        Logger.w("Customer Center is not yet implemented on Android.")

                    is PaywallAction.External.NavigateTo.Destination.Url ->
                        if (context.handleUrlDestination(url = destination.url, method = destination.method)) {
                            viewModel.notifyUrlOpened(destination.url)
                        }
                }
            }
        }
        { action -> handleInterceptedAction(action, interceptor, handler) }
    }
}

private suspend fun handleInterceptedAction(
    action: PaywallAction.External,
    interceptor: (suspend (PaywallAction.External) -> Boolean)?,
    handler: suspend (PaywallAction.External) -> Unit,
) {
    if (interceptor?.invoke(action) != true) handler(action)
}

private fun handleLaunchWebCheckout(
    context: Context,
    viewModel: PaywallViewModel,
    sheet: SimpleSheetState,
    action: PaywallAction.External.LaunchWebCheckout,
) {
    val url = viewModel.getWebCheckoutUrl(action)
    if (url == null) {
        Logger.e("Web checkout URL cannot be found, not launching web checkout.")
        return
    }
    viewModel.invalidateCustomerInfoCache()
    val opened = context.handleUrlDestination(url, action.openMethod)
    if (opened) {
        viewModel.notifyWebCheckoutOpened()
    }
    if (action.autoDismiss) {
        // Like iOS, auto-dismiss closes the innermost container: the sheet when the button was tapped inside one
        // (the scrim blocks the page behind it), otherwise the paywall.
        if (sheet.visible) {
            Logger.d("Auto-dismissing sheet after launching web checkout.")
            sheet.hide()
        } else {
            Logger.d("Auto-dismissing paywall after launching web checkout.")
            viewModel.closePaywall()
        }
    }
}

/**
 * @return whether the URL was actually opened.
 */
private fun Context.handleUrlDestination(url: String, method: ButtonComponent.UrlMethod): Boolean {
    val openingMethod = when (method) {
        ButtonComponent.UrlMethod.IN_APP_BROWSER -> URLOpeningMethod.IN_APP_BROWSER
        ButtonComponent.UrlMethod.EXTERNAL_BROWSER -> URLOpeningMethod.EXTERNAL_BROWSER
        ButtonComponent.UrlMethod.DEEP_LINK -> URLOpeningMethod.DEEP_LINK
        ButtonComponent.UrlMethod.UNKNOWN -> {
            // Buttons like this should be hidden, so this log should never be shown.
            Logger.e("Ignoring button click with unknown open method for URL: '$url'. This is a bug in the SDK.")
            return false
        }
    }

    return URLOpener.openURL(this, url, openingMethod)
}

private fun Modifier.screenModeBackground(isInFullScreenMode: Boolean, backgroundColor: Color): Modifier = this
    .conditional(isInFullScreenMode) {
        Modifier
            .fillMaxHeight()
            .background(backgroundColor)
    }
    .conditional(!isInFullScreenMode) {
        Modifier
            .clip(
                RoundedCornerShape(
                    topStart = UIConstant.defaultCornerRadius,
                    topEnd = UIConstant.defaultCornerRadius,
                ),
            )
            .background(backgroundColor)
    }
