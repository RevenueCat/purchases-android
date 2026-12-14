@file:OptIn(ExperimentalPreviewRevenueCatUIPurchasesAPI::class)

package com.revenuecat.paywallstester.ui.screens.checkpoints

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.revenuecat.paywallstester.data.RecentCheckpointsStore
import com.revenuecat.paywallstester.ui.screens.checkpoints.CheckpointsViewModel.CheckpointResultUi
import com.revenuecat.paywallstester.ui.screens.checkpoints.CheckpointsViewModel.UiState
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.ui.revenuecatui.CustomVariableValue
import com.revenuecat.purchases.ui.revenuecatui.ExperimentalPreviewRevenueCatUIPurchasesAPI
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.CheckpointParams
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.CheckpointResult
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.FlowPresentationMode
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.PaywallPresenter
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.checkpoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

interface CheckpointsViewModel {
    data class CheckpointResultUi(
        val title: String,
        val detail: String,
        val isError: Boolean,
        val raw: String,
    )

    data class UiState(
        val recents: List<String> = emptyList(),
        val configured: List<String> = emptyList(),
        val waitingFor: String? = null,
        val lastResult: CheckpointResultUi? = null,
        val checkpointCompleted: Boolean = false,
        val presentWithAppPaywall: Boolean = false,
        val presentErrorsWithApp: Boolean = false,
        val presentationMode: FlowPresentationMode = FlowPresentationMode.DEFAULT,
        val customVariables: Map<String, CustomVariableValue> = DEFAULT_CUSTOM_VARIABLES,
    )

    companion object {
        val DEFAULT_CUSTOM_VARIABLES: Map<String, CustomVariableValue> = mapOf(
            "source" to CustomVariableValue.String("paywall-tester"),
        )
    }

    val state: StateFlow<UiState>

    val paywallRequest: StateFlow<AppPaywallPresenter.Request?>

    val errorRequest: StateFlow<AppErrorPresenter.Request?>

    fun hit(identifier: String)

    fun resetTest()

    fun refreshConfigured()

    fun setPresentWithAppPaywall(enabled: Boolean)

    fun setPresentErrorsWithApp(enabled: Boolean)

    fun setPresentationMode(mode: FlowPresentationMode)

    fun saveCustomVariable(previousName: String?, name: String, value: CustomVariableValue)

    fun removeCustomVariable(name: String)
}

internal class CheckpointsViewModelImpl(
    private val recentCheckpointsStore: RecentCheckpointsStore,
) : ViewModel(), CheckpointsViewModel {

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val context = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]!!
                CheckpointsViewModelImpl(recentCheckpointsStore = RecentCheckpointsStore(context))
            }
        }
    }

    override val state: StateFlow<UiState>
        get() = _state.asStateFlow()

    private val _state = MutableStateFlow(UiState(recents = recentCheckpointsStore.recents()))

    // Retries share an ID: the SDK may present an earlier call and skip a later call's callback.
    // Only reset or completion invalidates the pending callbacks from this test.
    private var testId = 0L

    private val appPaywallPresenter = AppPaywallPresenter()

    override val paywallRequest: StateFlow<AppPaywallPresenter.Request?>
        get() = appPaywallPresenter.request

    private val appErrorPresenter = AppErrorPresenter()

    override val errorRequest: StateFlow<AppErrorPresenter.Request?>
        get() = appErrorPresenter.request

    // Never blocks on the previous callback: the SDK skips it when the user backs out of a paywall or when another
    // checkpoint flow is already on screen, so waiting for it would leave the screen stuck.
    override fun hit(identifier: String) {
        val checkpointIdentifier = identifier.trim()
        if (checkpointIdentifier.isEmpty()) return
        val currentTestId = testId
        val updatedRecents = recentCheckpointsStore.recordUse(checkpointIdentifier)
        _state.update {
            it.copy(
                recents = updatedRecents,
                waitingFor = checkpointIdentifier,
                lastResult = null,
                checkpointCompleted = false,
            )
        }
        val appPresenter = PaywallPresenter { params, completion ->
            appPaywallPresenter.present(params, completion) { result ->
                onAppPaywallFinished(currentTestId, result)
            }
        }
        val params = CheckpointParams {
            setCustomVariables(_state.value.customVariables)
            if (_state.value.presentWithAppPaywall) paywallPresenter(appPresenter)
            if (_state.value.presentErrorsWithApp) errorPresenter(appErrorPresenter)
            presentationMode(_state.value.presentationMode)
        }
        Purchases.sharedInstance.checkpoint(checkpointIdentifier, params) { result ->
            if (currentTestId != testId) return@checkpoint
            testId++
            _state.update {
                it.copy(waitingFor = null, lastResult = result.toUi(), checkpointCompleted = true)
            }
        }
    }

    override fun resetTest() {
        testId++
        _state.update { it.copy(waitingFor = null, lastResult = null, checkpointCompleted = false) }
    }

    @OptIn(InternalRevenueCatAPI::class)
    override fun refreshConfigured() {
        viewModelScope.launch {
            val configured = Purchases.sharedInstance.awaitGetCheckpointIds()
            _state.update { it.copy(configured = configured) }
        }
    }

    override fun setPresentWithAppPaywall(enabled: Boolean) {
        _state.update { it.copy(presentWithAppPaywall = enabled) }
    }

    override fun setPresentErrorsWithApp(enabled: Boolean) {
        _state.update { it.copy(presentErrorsWithApp = enabled) }
    }

    override fun setPresentationMode(mode: FlowPresentationMode) {
        _state.update { it.copy(presentationMode = mode) }
    }

    override fun saveCustomVariable(previousName: String?, name: String, value: CustomVariableValue) {
        _state.update { state ->
            val variables = if (previousName != null && previousName != name) {
                state.customVariables - previousName
            } else {
                state.customVariables
            }
            state.copy(customVariables = variables + (name to value))
        }
    }

    override fun removeCustomVariable(name: String) {
        _state.update { it.copy(customVariables = it.customVariables - name) }
    }

    private fun onAppPaywallFinished(currentTestId: Long, result: PaywallPresenter.Completion.Result) {
        if (
            currentTestId != testId ||
            result != PaywallPresenter.Completion.Result.NavigatedBack ||
            _state.value.waitingFor == null
        ) {
            return
        }
        _state.update {
            it.copy(
                waitingFor = null,
                lastResult = CheckpointResultUi(
                    title = "Backed out",
                    detail = "The user navigated back, so the checkpoint callback is not invoked.",
                    isError = false,
                    raw = "NavigatedBack",
                ),
            )
        }
    }

    // Why nothing was presented, and any failure, are in the SDK logs.
    private fun CheckpointResult.toUi(): CheckpointResultUi {
        val activeNow = "Active now: ${customer.entitlements.active.keys.joinToString().ifEmpty { "none" }}"
        val raw = "flow=$flow, originalAppUserId=${customer.originalAppUserId}"
        val flow = flow ?: return CheckpointResultUi(
            title = "Nothing presented",
            detail = "See the logs for the reason. $activeNow",
            isError = false,
            raw = raw,
        )
        return CheckpointResultUi(
            title = "Flow presented",
            detail = if (flow.obtainedEntitlements.isNotEmpty() || flow.obtainedProducts.isNotEmpty()) {
                val entitlements = flow.obtainedEntitlements.joinToString { it.entitlementInfo.identifier }
                val products = flow.obtainedProducts.joinToString { it.product.purchasingData.productId }
                "Obtained entitlements: $entitlements, products: $products. $activeNow"
            } else {
                "Nothing obtained. $activeNow"
            },
            isError = false,
            raw = raw,
        )
    }
}
