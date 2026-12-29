package com.revenuecat.apitester.java.revenuecatui;

import androidx.annotation.OptIn;

import com.revenuecat.purchases.CustomerInfo;
import com.revenuecat.purchases.EntitlementInfo;
import com.revenuecat.purchases.ui.revenuecatui.ExperimentalPreviewRevenueCatUIPurchasesAPI;
import com.revenuecat.purchases.Offering;
import com.revenuecat.purchases.Purchases;
import com.revenuecat.purchases.PurchasesError;
import com.revenuecat.purchases.models.StoreProduct;
import com.revenuecat.purchases.ui.revenuecatui.CustomVariableValue;
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.AdPresenter;
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.CheckpointPassedCallback;
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.CheckpointListener;
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.CheckpointListenerEvent;
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.CheckpointResult;
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.CheckpointParams;
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.CheckpointFailureKind;
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.ErrorPresenter;
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.FlowPresentationMode;
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.FlowResult;
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.CheckpointsExtensionsKt;
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.ObtainedEntitlement;
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.ObtainedProduct;
import com.revenuecat.purchases.ui.revenuecatui.checkpoints.PaywallPresenter;

import java.util.Collections;
import java.util.Map;
import java.util.Set;

@SuppressWarnings({"unused"})
final class CheckpointsAPI {

    @OptIn(markerClass = ExperimentalPreviewRevenueCatUIPurchasesAPI.class)
    static void check(Purchases purchases, CheckpointParams params) {
        CheckpointPassedCallback callback = (CheckpointResult result) -> {
            FlowResult flow = result.getFlow();
            CustomerInfo customer = result.getCustomer();
            ObtainedEntitlement obtainedEntitlement = result.obtainedEntitlement("pro");
            boolean didObtainEntitlement = result.didObtainEntitlement("pro");
            ObtainedProduct obtainedProduct = result.obtainedProduct("monthly");
            boolean didObtainProduct = result.didObtainProduct("monthly");
            boolean hasEntitlement = result.hasEntitlement("pro");
            if (flow != null) {
                Set<ObtainedEntitlement> obtainedEntitlements = flow.getObtainedEntitlements();
                Set<ObtainedProduct> obtainedProducts = flow.getObtainedProducts();
                ObtainedEntitlement flowEntitlement = flow.obtainedEntitlement("pro");
                boolean flowDidObtainEntitlement = flow.didObtainEntitlement("pro");
                ObtainedProduct flowProduct = flow.obtainedProduct("monthly");
                boolean flowDidObtainProduct = flow.didObtainProduct("monthly");
            }
        };
        CheckpointsExtensionsKt.checkpoint(purchases, "checkpoint_identifier", callback);
        CheckpointsExtensionsKt.checkpoint(purchases, "checkpoint_identifier", params, callback);
        CheckpointListener listener = new CheckpointListener() {
            @Override public void onFlowEvent(CheckpointListenerEvent.FlowEvent event) {
                boolean closed = event.getType().equals(
                    CheckpointListenerEvent.FlowEvent.EventType.Companion.getFLOW_CLOSED());
                boolean interacted = event.getType().equals(
                    CheckpointListenerEvent.FlowEvent.EventType.Companion.getFLOW_COMPONENT_INTERACTED());
                boolean paywall = CheckpointListenerEvent.FlowEvent.Scope.Companion.getPAYWALL()
                    .equals(event.getScope());
            }
        };
        CheckpointsExtensionsKt.addCheckpointListener(purchases, listener);
        CheckpointsExtensionsKt.checkpoint(purchases, "checkpoint_identifier", null, listener, callback);
        CheckpointsExtensionsKt.removeCheckpointListener(purchases, listener);
    }

    @OptIn(markerClass = ExperimentalPreviewRevenueCatUIPurchasesAPI.class)
    static void checkParams(PaywallPresenter presenter, ErrorPresenter errorPresenter) {
        CheckpointParams params = new CheckpointParams.Builder()
                .setCustomVariables(Collections.singletonMap("key", new CustomVariableValue.String("value")))
                .setPaywallPresenter(presenter)
                .setPaywallPresenter(null)
                .setErrorPresenter(errorPresenter)
                .setErrorPresenter(null)
                .build();
        Map<String, CustomVariableValue> customVariables = params.getCustomVariables();
        PaywallPresenter paywallPresenter = params.getPaywallPresenter();
        ErrorPresenter currentErrorPresenter = params.getErrorPresenter();
    }

    @OptIn(markerClass = ExperimentalPreviewRevenueCatUIPurchasesAPI.class)
    static void checkObtainedEntitlement(ObtainedEntitlement obtainedEntitlement) {
        EntitlementInfo entitlementInfo = obtainedEntitlement.getEntitlementInfo();
    }

    @OptIn(markerClass = ExperimentalPreviewRevenueCatUIPurchasesAPI.class)
    static void checkObtainedProduct(ObtainedProduct obtained) {
        StoreProduct product = obtained.getProduct();
    }

    @OptIn(markerClass = ExperimentalPreviewRevenueCatUIPurchasesAPI.class)
    static void checkPaywallPresenter(Purchases purchases) {
        PaywallPresenter presenter = (PaywallPresenter.Params params, PaywallPresenter.Completion completion) -> {
            Offering offering = params.getOffering();
            String checkpointIdentifier = params.getCheckpointIdentifier();
            Map<String, CustomVariableValue> customVariables = params.getCustomVariables();
            FlowPresentationMode presentationMode = params.getPresentationMode();
            completion.complete(PaywallPresenter.Completion.Result.Continued.INSTANCE);
            completion.complete(PaywallPresenter.Completion.Result.Closed.INSTANCE);
            completion.complete(PaywallPresenter.Completion.Result.NavigatedBack.INSTANCE);
        };
        CheckpointsExtensionsKt.setPaywallPresenter(purchases, presenter);
        CheckpointsExtensionsKt.setPaywallPresenter(purchases, null);
        PaywallPresenter current = CheckpointsExtensionsKt.getPaywallPresenter(purchases);
    }

    @OptIn(markerClass = ExperimentalPreviewRevenueCatUIPurchasesAPI.class)
    static void checkAdPresenter(Purchases purchases, PurchasesError error) {
        AdPresenter presenter = (AdPresenter.Params params, AdPresenter.Completion completion) -> {
            String checkpointIdentifier = params.getCheckpointIdentifier();
            String adIdentifier = params.getAdIdentifier();
            boolean rewardVerificationEnabled = params.getRewardVerificationEnabled();
            completion.complete(AdPresenter.Completion.Result.Shown.INSTANCE);
            completion.complete(AdPresenter.Completion.Result.RewardNotEarned.INSTANCE);
            completion.complete(AdPresenter.Completion.Result.failed(error));
        };
        CheckpointsExtensionsKt.setAdPresenter(purchases, presenter);
        CheckpointsExtensionsKt.setAdPresenter(purchases, null);
        AdPresenter current = CheckpointsExtensionsKt.getAdPresenter(purchases);
    }

    @OptIn(markerClass = ExperimentalPreviewRevenueCatUIPurchasesAPI.class)
    static void checkErrorPresenter(Purchases purchases) {
        ErrorPresenter presenter = (ErrorPresenter.Params params, ErrorPresenter.Completion completion) -> {
            PurchasesError error = params.getError();
            String checkpointIdentifier = params.getCheckpointIdentifier();
            Map<String, CustomVariableValue> customVariables = params.getCustomVariables();
            CheckpointFailureKind kind = params.getKind();
            completion.complete();
        };
        CheckpointsExtensionsKt.setErrorPresenter(purchases, presenter);
        CheckpointsExtensionsKt.setErrorPresenter(purchases, null);
        ErrorPresenter current = CheckpointsExtensionsKt.getErrorPresenter(purchases);
    }

    @OptIn(markerClass = ExperimentalPreviewRevenueCatUIPurchasesAPI.class)
    static void checkCheckpointFailureKind(CheckpointFailureKind kind) {
        CheckpointFailureKind before = CheckpointFailureKind.FLOW_COULD_NOT_BE_SHOWN;
        CheckpointFailureKind during = CheckpointFailureKind.FLOW_ACTION_FAILED;
        CheckpointFailureKind after = CheckpointFailureKind.FLOW_RESULT_SYNC_FAILED;
        boolean isBefore = kind.equals(before);
    }
}
