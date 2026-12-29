package com.revenuecat.apitester.java.revenuecatui;

import androidx.annotation.NonNull;

import com.revenuecat.purchases.CustomerInfo;
import com.revenuecat.purchases.Package;
import com.revenuecat.purchases.PurchasesError;
import com.revenuecat.purchases.models.StoreTransaction;
import com.revenuecat.purchases.ui.revenuecatui.FlowEvent;
import com.revenuecat.purchases.ui.revenuecatui.PaywallInteractionEvent;
import com.revenuecat.purchases.ui.revenuecatui.PaywallListener;
import com.revenuecat.purchases.ui.revenuecatui.utils.Resumable;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

@SuppressWarnings({"unused", "FieldCanBeLocal"})
final class PaywallListenerAPI {
    void check() {
        PaywallListener listener = new PaywallListener() {
            @Override
            public void onPurchasePackageInitiated(@NonNull Package rcPackage, @NonNull Resumable resume) {}

            @Override
            public void onPurchaseStarted(@NonNull Package rcPackage) {}

            @Override
            public void onPurchaseError(@NonNull PurchasesError error) {}

            @Override
            public void onPurchaseCompleted(@NonNull CustomerInfo customerInfo, @NonNull StoreTransaction storeTransaction) {}

            @Override
            public void onPurchaseCancelled() {}

            @Override
            public void onRestoreInitiated(@NonNull Resumable resume) {}

            @Override
            public void onRestoreStarted() {}

            @Override
            public void onRestoreError(@NonNull PurchasesError error) {}

            @Override
            public void onRestoreCompleted(@NonNull CustomerInfo customerInfo) {}

            @Override
            public void onWebCheckoutOpened() {}

            @Override
            public void onUrlOpened(@NonNull String url) {}

            @Override
            public void onInteraction(@NonNull PaywallInteractionEvent event) {
                Map<String, Object> rawProperties = event.getRawProperties();
                String string = event.getProperty(PaywallInteractionEvent.Keys.COMPONENT_TYPE);
                Integer integer = event.getProperty(PaywallInteractionEvent.Keys.ORIGIN_INDEX);
                Long longValue = event.getProperty(PaywallInteractionEvent.Keys.TIMESTAMP);
                Boolean bool = event.getProperty(PaywallInteractionEvent.Keys.DARK_MODE);
                String name = PaywallInteractionEvent.Keys.COMPONENT_TYPE.getName();
            }

            @Override
            public void onFlowEvent(@NonNull FlowEvent event) {
                Map<String, Object> rawProperties = event.getRawProperties();
                String string = event.getProperty(FlowEvent.Keys.EVENT_TYPE);
                Integer integer = event.getProperty(FlowEvent.Keys.PAYWALL_REVISION);
                Long longValue = event.getProperty(FlowEvent.Keys.TIMESTAMP);
                Boolean booleanValue = event.getProperty(FlowEvent.Keys.IS_FIRST_STEP);
                List<String> list = event.getProperty(FlowEvent.Keys.SCREEN_TYPE);
                String name = FlowEvent.Keys.EVENT_TYPE.getName();
            }
        };

        List<PaywallInteractionEvent.Key<?>> keys = Arrays.asList(
                PaywallInteractionEvent.Keys.EVENT_ID,
                PaywallInteractionEvent.Keys.TIMESTAMP,
                PaywallInteractionEvent.Keys.SESSION_ID,
                PaywallInteractionEvent.Keys.OFFERING_ID,
                PaywallInteractionEvent.Keys.PAYWALL_ID,
                PaywallInteractionEvent.Keys.PAYWALL_REVISION,
                PaywallInteractionEvent.Keys.DISPLAY_MODE,
                PaywallInteractionEvent.Keys.DARK_MODE,
                PaywallInteractionEvent.Keys.LOCALE,
                PaywallInteractionEvent.Keys.COMPONENT_TYPE,
                PaywallInteractionEvent.Keys.COMPONENT_VALUE,
                PaywallInteractionEvent.Keys.COMPONENT_NAME,
                PaywallInteractionEvent.Keys.COMPONENT_URL,
                PaywallInteractionEvent.Keys.ORIGIN_INDEX,
                PaywallInteractionEvent.Keys.DESTINATION_INDEX,
                PaywallInteractionEvent.Keys.ORIGIN_CONTEXT_NAME,
                PaywallInteractionEvent.Keys.DESTINATION_CONTEXT_NAME,
                PaywallInteractionEvent.Keys.DEFAULT_INDEX,
                PaywallInteractionEvent.Keys.ORIGIN_PACKAGE_ID,
                PaywallInteractionEvent.Keys.DESTINATION_PACKAGE_ID,
                PaywallInteractionEvent.Keys.DEFAULT_PACKAGE_ID,
                PaywallInteractionEvent.Keys.CURRENT_PACKAGE_ID,
                PaywallInteractionEvent.Keys.RESULTING_PACKAGE_ID,
                PaywallInteractionEvent.Keys.ORIGIN_PRODUCT_ID,
                PaywallInteractionEvent.Keys.DESTINATION_PRODUCT_ID,
                PaywallInteractionEvent.Keys.DEFAULT_PRODUCT_ID,
                PaywallInteractionEvent.Keys.CURRENT_PRODUCT_ID,
                PaywallInteractionEvent.Keys.RESULTING_PRODUCT_ID
        );
        List<String> componentTypes = Arrays.asList(
                PaywallInteractionEvent.ComponentTypes.TAB,
                PaywallInteractionEvent.ComponentTypes.SWITCH,
                PaywallInteractionEvent.ComponentTypes.CAROUSEL,
                PaywallInteractionEvent.ComponentTypes.BUTTON,
                PaywallInteractionEvent.ComponentTypes.TEXT,
                PaywallInteractionEvent.ComponentTypes.PACKAGE,
                PaywallInteractionEvent.ComponentTypes.PACKAGE_SELECTION_SHEET,
                PaywallInteractionEvent.ComponentTypes.PURCHASE_BUTTON
        );
        List<FlowEvent.Key<?>> flowEventKeys = Arrays.asList(
                FlowEvent.Keys.EVENT_TYPE,
                FlowEvent.Keys.EVENT_ID,
                FlowEvent.Keys.TIMESTAMP,
                FlowEvent.Keys.FLOW_ID,
                FlowEvent.Keys.FLOW_NAME,
                FlowEvent.Keys.STEP_ID,
                FlowEvent.Keys.STEP_TYPE,
                FlowEvent.Keys.SCREEN_TYPE,
                FlowEvent.Keys.SCREEN_NAME,
                FlowEvent.Keys.TRACE_ID,
                FlowEvent.Keys.LOCALE,
                FlowEvent.Keys.EXPERIMENT_ID,
                FlowEvent.Keys.EXPERIMENT_VARIANT,
                FlowEvent.Keys.FROM_STEP_ID,
                FlowEvent.Keys.TO_STEP_ID,
                FlowEvent.Keys.ENTRY_REASON,
                FlowEvent.Keys.IS_FIRST_STEP,
                FlowEvent.Keys.IS_LAST_STEP,
                FlowEvent.Keys.PAYWALL_ID,
                FlowEvent.Keys.OFFERING_ID,
                FlowEvent.Keys.PAYWALL_REVISION,
                FlowEvent.Keys.SESSION_ID,
                FlowEvent.Keys.DISPLAY_MODE,
                FlowEvent.Keys.DARK_MODE,
                FlowEvent.Keys.COMPONENT_TYPE,
                FlowEvent.Keys.COMPONENT_VALUE,
                FlowEvent.Keys.COMPONENT_NAME,
                FlowEvent.Keys.COMPONENT_URL,
                FlowEvent.Keys.ORIGIN_INDEX,
                FlowEvent.Keys.DESTINATION_INDEX,
                FlowEvent.Keys.ORIGIN_CONTEXT_NAME,
                FlowEvent.Keys.DESTINATION_CONTEXT_NAME,
                FlowEvent.Keys.DEFAULT_INDEX,
                FlowEvent.Keys.ORIGIN_PACKAGE_ID,
                FlowEvent.Keys.DESTINATION_PACKAGE_ID,
                FlowEvent.Keys.DEFAULT_PACKAGE_ID,
                FlowEvent.Keys.CURRENT_PACKAGE_ID,
                FlowEvent.Keys.RESULTING_PACKAGE_ID,
                FlowEvent.Keys.ORIGIN_PRODUCT_ID,
                FlowEvent.Keys.DESTINATION_PRODUCT_ID,
                FlowEvent.Keys.DEFAULT_PRODUCT_ID,
                FlowEvent.Keys.CURRENT_PRODUCT_ID,
                FlowEvent.Keys.RESULTING_PRODUCT_ID
        );
        List<String> flowEventTypes = Arrays.asList(
                FlowEvent.EventTypes.FLOW_STEP_STARTED,
                FlowEvent.EventTypes.FLOW_STEP_COMPLETED,
                FlowEvent.EventTypes.FLOW_CLOSE,
                FlowEvent.EventTypes.FLOW_COMPONENT_INTERACTED,
                FlowEvent.EventTypes.PAYWALL_IMPRESSION,
                FlowEvent.EventTypes.PAYWALL_CLOSE
        );

        // Only compiles with -Xjvm-default=all-compatibility; guards against method additions
        // becoming source-breaking for Java implementors.
        PaywallListener listenerWithDefaults = new PaywallListener() {};
    }
}
