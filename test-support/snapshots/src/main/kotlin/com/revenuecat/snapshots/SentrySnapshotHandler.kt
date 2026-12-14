@file:Suppress("ForbiddenPublicConstructor")

package com.revenuecat.snapshots

import app.cash.paparazzi.HtmlReportWriter
import app.cash.paparazzi.Snapshot
import app.cash.paparazzi.SnapshotHandler
import app.cash.paparazzi.SnapshotVerifier
import app.cash.paparazzi.TestName
import app.cash.paparazzi.detectMaxPercentDifferenceDefault
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.awt.image.BufferedImage
import java.io.File
import java.util.Locale

class SentrySnapshotHandler(
    private val metadataProvider: (Snapshot) -> SentrySnapshotMetadata,
    private val testNameOverride: TestName?,
) : SnapshotHandler {
    constructor(metadataProvider: (Snapshot) -> SentrySnapshotMetadata) : this(
        metadataProvider = metadataProvider,
        testNameOverride = null,
    )

    private val delegate = if (System.getProperty("paparazzi.test.verify")?.toBoolean() == true) {
        SnapshotVerifier(detectMaxPercentDifferenceDefault())
    } else {
        HtmlReportWriter(
            rootDirectory = File(requireNotNull(System.getProperty("paparazzi.report.dir"))),
            maxPercentDifference = detectMaxPercentDifferenceDefault(),
        )
    }
    private val isRecording = System.getProperty("paparazzi.test.record")?.toBoolean() == true

    override fun newFrameHandler(
        snapshot: Snapshot,
        frameCount: Int,
        fps: Int,
    ): SnapshotHandler.FrameHandler {
        val effectiveSnapshot = testNameOverride?.let { snapshot.copy(testName = it) } ?: snapshot
        val delegateFrameHandler = delegate.newFrameHandler(effectiveSnapshot, frameCount, fps)
        return object : SnapshotHandler.FrameHandler {
            override fun handle(image: BufferedImage) = delegateFrameHandler.handle(image)

            override fun close() {
                delegateFrameHandler.close()
                if (isRecording && fps == -1) {
                    effectiveSnapshot.writeSidecar(metadataProvider(effectiveSnapshot))
                }
            }
        }
    }

    override fun close() = delegate.close()
}

private fun Snapshot.writeSidecar(metadata: SentrySnapshotMetadata) {
    val json = buildJsonObject {
        put("display_name", metadata.displayName)
        put("group", metadata.group)
        metadata.diffThreshold?.let { put("diff_threshold", it) }
        metadata.canvasTheme?.let { put("canvas_theme", it.value) }
        if (metadata.tags.isNotEmpty()) {
            putJsonObject("tags") {
                metadata.tags.forEach { (key, value) -> put(key, value) }
            }
        }
        if (metadata.context.isNotEmpty()) put("context", metadata.context)
    }
    val snapshotDirectory = requireNotNull(System.getProperty("paparazzi.snapshot.dir")) {
        "paparazzi.snapshot.dir is required to write Sentry metadata"
    }
    val sidecar = File(File(snapshotDirectory, "images"), toPaparazziFileName(extension = "json"))
    sidecar.parentFile?.mkdirs()
    sidecar.writeText(SIDECAR_JSON.encodeToString(JsonObject.serializer(), json))
}

// Mirrors Paparazzi's internal Snapshot.toFileName, which is also used for the recorded PNG.
private fun Snapshot.toPaparazziFileName(extension: String): String {
    val methodName = testName.methodName.replace("\\s".toRegex(), "_")
    val snapshotName = name?.let { "_${it.lowercase(Locale.US).replace("\\s".toRegex(), "_")}" }.orEmpty()
    return "${testName.packageName}_${testName.className}_${methodName}$snapshotName.$extension"
}

private val SIDECAR_JSON = Json { prettyPrint = true }
