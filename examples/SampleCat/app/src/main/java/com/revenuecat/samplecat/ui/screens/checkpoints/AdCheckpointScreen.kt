package com.revenuecat.samplecat.ui.screens.checkpoints

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesException
import com.revenuecat.purchases.awaitCustomerInfo
import com.revenuecat.purchases.awaitGetVirtualCurrencies
import com.revenuecat.purchases.ui.revenuecatui.ExperimentalPreviewRevenueCatUIPurchasesAPI
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.CheckpointParams
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.checkpoint
import com.revenuecat.samplecat.R
import com.revenuecat.samplecat.config.CheckpointIdentifiers
import kotlinx.coroutines.launch

private enum class AdKind(@StringRes val labelRes: Int, val checkpointIdentifier: String) {
    INTERSTITIAL(R.string.checkpoints_ad_interstitial, CheckpointIdentifiers.INTERSTITIAL_AD),
    REWARDED(R.string.checkpoints_ad_rewarded, CheckpointIdentifiers.REWARDED_AD),
}

/**
 * An ad checkpoint: the dashboard resolves the checkpoint to an ad step, and the registered ad presenter shows the
 * ad. An interstitial passes once it is dismissed. A rewarded ad passes only when the customer earned its reward,
 * so closing it early keeps the customer here, like a dismissed paywall would.
 *
 * The Checkpoints API is experimental. Opt in with [ExperimentalPreviewRevenueCatUIPurchasesAPI].
 */
@OptIn(ExperimentalPreviewRevenueCatUIPurchasesAPI::class)
@Composable
fun AdCheckpointScreen(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    var adKind by rememberSaveable { mutableStateOf(AdKind.INTERSTITIAL) }
    var status by rememberSaveable { mutableStateOf<String?>(null) }
    var activeEntitlements by remember { mutableStateOf(emptyList<String>()) }
    var balances by remember { mutableStateOf(emptyMap<String, Int>()) }
    val idleStatus = stringResource(R.string.checkpoints_ad_idle)
    val runningStatus = stringResource(R.string.checkpoints_ad_running, adKind.checkpointIdentifier)
    val passedStatus = stringResource(R.string.checkpoints_ad_passed, adKind.checkpointIdentifier)
    val passedWithoutFlowStatus = stringResource(R.string.checkpoints_ad_no_flow, adKind.checkpointIdentifier)
    val failedStatus = stringResource(R.string.checkpoints_failed)

    suspend fun refreshBalances() {
        try {
            balances = Purchases.sharedInstance.awaitGetVirtualCurrencies().all.mapValues { it.value.balance }
        } catch (_: PurchasesException) {
            // The list keeps what it showed.
        }
    }

    fun runCheckpoint() {
        // A checkpoint only reports back when it passes. Closing a rewarded ad early leaves this status as it is.
        status = runningStatus
        Purchases.sharedInstance.checkpoint(
            adKind.checkpointIdentifier,
            CheckpointParams {
                errorPresenter { params, completion ->
                    status = failedStatus.format(params.error.message)
                    completion.complete()
                }
            },
        ) { result ->
            status = if (result.flow == null) passedWithoutFlowStatus else passedStatus
            activeEntitlements = result.customer.entitlements.active.keys.sorted()
            scope.launch { refreshBalances() }
        }
    }

    LaunchedEffect(Unit) {
        try {
            activeEntitlements = Purchases.sharedInstance.awaitCustomerInfo().entitlements.active.keys.sorted()
        } catch (_: PurchasesException) {
            // The list stays empty.
        }
        refreshBalances()
    }

    CheckpointSampleScaffold(
        title = stringResource(R.string.checkpoints_ad),
        onBackClick = onBackClick,
        modifier = modifier,
    ) {
        AdKindCard(adKind = adKind, onAdKindSelect = { adKind = it })
        SampleCard {
            Text(
                text = stringResource(R.string.checkpoints_latest_result),
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = status ?: idleStatus,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        CustomerCard(activeEntitlements = activeEntitlements, balances = balances)
        Button(onClick = ::runCheckpoint) {
            Text(stringResource(R.string.checkpoints_ad_run, adKind.checkpointIdentifier))
        }
    }
}

@Composable
private fun AdKindCard(adKind: AdKind, onAdKindSelect: (AdKind) -> Unit) {
    SampleCard {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            AdKind.entries.forEachIndexed { index, kind ->
                SegmentedButton(
                    selected = adKind == kind,
                    onClick = { onAdKindSelect(kind) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = AdKind.entries.size),
                ) {
                    Text(stringResource(kind.labelRes))
                }
            }
        }
        Text(
            text = stringResource(R.string.checkpoints_ad_setup, adKind.checkpointIdentifier),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CustomerCard(activeEntitlements: List<String>, balances: Map<String, Int>) {
    val entitlementActive = stringResource(R.string.checkpoints_ad_entitlement_active)
    SampleCard {
        Text(
            text = stringResource(R.string.checkpoints_ad_customer),
            style = MaterialTheme.typography.titleSmall,
        )
        Text(
            text = activeEntitlements.takeIf { it.isNotEmpty() }
                ?.joinToString { entitlementActive.format(it) }
                ?: stringResource(R.string.checkpoints_ad_no_entitlements),
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            text = balances.takeIf { it.isNotEmpty() }
                ?.entries?.sortedBy { it.key }?.joinToString { "${it.key}: ${it.value}" }
                ?: stringResource(R.string.checkpoints_ad_no_balances),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}
