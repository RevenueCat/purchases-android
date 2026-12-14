package com.revenuecat.purchases.ui.revenuecatui.snapshottests

import com.revenuecat.snapshots.SnapshotConfig
import sergio.sastre.composable.preview.scanner.android.AndroidPreviewInfo
import sergio.sastre.composable.preview.scanner.core.preview.ComposablePreview
import java.lang.reflect.Method

internal data class SnapshotConfiguration(
    val ignore: Boolean = false,
    val diffThreshold: Float? = null,
)

internal object GenericSnapshotConfigAdapter {
    fun from(method: Method): SnapshotConfiguration? = method.getAnnotation(SnapshotConfig::class.java)?.let {
        require(it.diffThreshold in 0f..1f) {
            "Snapshot diff threshold must be between 0 and 1 for ${method.declaringClass.name}#${method.name}"
        }
        SnapshotConfiguration(
            ignore = it.ignore,
            diffThreshold = it.diffThreshold.takeIf { threshold -> threshold > 0f },
        )
    }
}

internal fun ComposablePreview<AndroidPreviewInfo>.snapshotConfiguration(): SnapshotConfiguration =
    GenericSnapshotConfigAdapter.from(snapshotMethod()) ?: SnapshotConfiguration()

internal fun ComposablePreview<AndroidPreviewInfo>.snapshotMethod(): Method =
    Class.forName(declaringClass)
        .declaredMethods
        .single { it.name == methodName }
