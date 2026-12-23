package com.revenuecat.apitester.java;

import androidx.annotation.OptIn;

import com.android.billingclient.api.ProductDetails;
import com.revenuecat.purchases.ExperimentalPreviewRevenueCatPurchasesAPI;
import com.revenuecat.purchases.PresentedOfferingContext;
import com.revenuecat.purchases.models.DiscountInfo;
import com.revenuecat.purchases.models.GoogleOneTimePurchaseOption;
import com.revenuecat.purchases.models.LimitedQuantityInfo;
import com.revenuecat.purchases.models.OneTimePurchaseOption;
import com.revenuecat.purchases.models.OneTimePurchaseOptions;
import com.revenuecat.purchases.models.Price;
import com.revenuecat.purchases.models.ValidTimeWindow;

import java.util.Date;
import java.util.List;

@SuppressWarnings({"unused"})
final class OneTimePurchaseOptionAPI {
    @OptIn(markerClass = ExperimentalPreviewRevenueCatPurchasesAPI.class)
    static void check(final OneTimePurchaseOption option) {
        final String id = option.getId();
        final boolean isBase = option.isBase();
        final Price price = option.getPrice();
        final Price fullPrice = option.getFullPrice();
        final DiscountInfo discount = option.getDiscount();
        final ValidTimeWindow validTimeWindow = option.getValidTimeWindow();
        final LimitedQuantityInfo limitedQuantity = option.getLimitedQuantity();
        final List<String> tags = option.getTags();
        final PresentedOfferingContext presentedOfferingContext = option.getPresentedOfferingContext();
    }

    @OptIn(markerClass = ExperimentalPreviewRevenueCatPurchasesAPI.class)
    static void checkGoogle(final GoogleOneTimePurchaseOption option) {
        check(option);
        final String productId = option.getProductId();
        final String purchaseOptionId = option.getPurchaseOptionId();
        final String offerId = option.getOfferId();
        final String offerToken = option.getOfferToken();
        final ProductDetails productDetails = option.getProductDetails();
    }

    @OptIn(markerClass = ExperimentalPreviewRevenueCatPurchasesAPI.class)
    static void checkOptions(final OneTimePurchaseOptions options) {
        final List<OneTimePurchaseOption> list = options;
        final OneTimePurchaseOption base = options.getBase();
        final List<OneTimePurchaseOption> discounts = options.getDiscounts();
        final OneTimePurchaseOption lowestPrice = options.getLowestPrice();
        final List<OneTimePurchaseOption> tagged = options.withTag("tag");
        for (OneTimePurchaseOption option : options) {
            check(option);
        }
    }

    @OptIn(markerClass = ExperimentalPreviewRevenueCatPurchasesAPI.class)
    static void checkDiscountInfo(final DiscountInfo discountInfo) {
        if (discountInfo instanceof DiscountInfo.Percentage) {
            final int percentage = ((DiscountInfo.Percentage) discountInfo).getPercentage();
        } else if (discountInfo instanceof DiscountInfo.FixedAmount) {
            final Price amount = ((DiscountInfo.FixedAmount) discountInfo).getAmount();
        }
    }

    @OptIn(markerClass = ExperimentalPreviewRevenueCatPurchasesAPI.class)
    static void checkValidTimeWindow(final ValidTimeWindow validTimeWindow) {
        final Date startDate = validTimeWindow.getStartDate();
        final Date endDate = validTimeWindow.getEndDate();
    }

    @OptIn(markerClass = ExperimentalPreviewRevenueCatPurchasesAPI.class)
    static void checkLimitedQuantityInfo(final LimitedQuantityInfo limitedQuantityInfo) {
        final int maximumQuantity = limitedQuantityInfo.getMaximumQuantity();
        final int remainingQuantity = limitedQuantityInfo.getRemainingQuantity();
    }
}
