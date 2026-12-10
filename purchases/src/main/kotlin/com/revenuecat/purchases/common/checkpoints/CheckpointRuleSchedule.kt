@file:OptIn(ExperimentalTime::class)

package com.revenuecat.purchases.common.checkpoints

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

@Serializable(with = CheckpointRuleScheduleSerializer::class)
internal data class CheckpointRuleSchedule(val start: Instant?, val end: Instant?) {
    fun includes(epochMillis: Long): Boolean {
        val now = Instant.fromEpochMilliseconds(epochMillis)
        return (start == null || now >= start) && (end == null || now < end)
    }
}

internal object CheckpointRuleScheduleSerializer : KSerializer<CheckpointRuleSchedule> {
    private val serializer = JsonObject.serializer()
    override val descriptor = serializer.descriptor

    override fun deserialize(decoder: Decoder): CheckpointRuleSchedule {
        val schedule = serializer.deserialize(decoder)
        val start = schedule["start"]?.parseBound()
        val end = schedule["end"]?.parseBound()
        val hasReversedOrEmptyWindow = start != null && end != null && start >= end
        if ((start == null && end == null) || hasReversedOrEmptyWindow) {
            throw SerializationException("Invalid checkpoint rule schedule bounds.")
        }
        return CheckpointRuleSchedule(start, end)
    }

    override fun serialize(encoder: Encoder, value: CheckpointRuleSchedule) {
        val schedule = buildMap {
            value.start?.let { put("start", JsonPrimitive(it.toString())) }
            value.end?.let { put("end", JsonPrimitive(it.toString())) }
        }
        serializer.serialize(encoder, JsonObject(schedule))
    }

    private fun JsonElement.parseBound(): Instant {
        if (this !is JsonPrimitive || !isString) {
            throw SerializationException("Expected a checkpoint rule schedule timestamp.")
        }
        return try {
            Instant.parse(content)
        } catch (_: IllegalArgumentException) {
            throw SerializationException("Invalid checkpoint rule schedule timestamp.")
        }
    }
}
