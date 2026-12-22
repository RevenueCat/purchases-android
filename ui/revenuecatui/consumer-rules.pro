-dontwarn com.revenuecat.snapshots.SnapshotConfig

# Instantiated reflectively by java.util.ServiceLoader through its META-INF/services descriptor: nothing
# references it directly.
-keep class com.revenuecat.purchases.ui.revenuecatui.paywalls.PaywallAssetWarmerImpl {
    <init>();
}

# Discovered through the PurchasesService descriptor on SDK configuration.
-keep class com.revenuecat.purchases.ui.revenuecatui.checkpoints.StandardCheckpointCoordinator {
    <init>();
}
