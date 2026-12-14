package com.revenuecat.snapshots

/**
 * Snapshot-test configuration shared by snapshot producers and upload providers.
 *
 * @param ignore whether the annotated preview should be excluded from snapshot testing.
 * @param diffThreshold fraction of changed pixels allowed before the snapshot is considered changed.
 */
@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
annotation class SnapshotConfig(
    val ignore: Boolean = false,
    val diffThreshold: Float = 0f,
)
