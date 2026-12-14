package com.revenuecat.purchases.common.checkpoints

import com.revenuecat.purchases.common.warnLog
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.SerializationException as JsonSerializationException

@Serializable
internal data class CheckpointResponse(
    @Serializable(with = CheckpointRulesSerializer::class)
    val rules: List<CheckpointRule> = emptyList(),
    @SerialName("fallback_rules")
    @Serializable(with = CheckpointFallbackRulesSerializer::class)
    val fallbackRules: CheckpointFallbackRules = CheckpointFallbackRules.Absent,
)

internal sealed class CheckpointFallbackRules {
    data object Absent : CheckpointFallbackRules()
    data object Invalid : CheckpointFallbackRules()
    data class Entries(val rules: Map<String, CheckpointRule?>) : CheckpointFallbackRules()
}

internal object CheckpointFallbackRulesSerializer : KSerializer<CheckpointFallbackRules> {
    override val descriptor: SerialDescriptor = JsonElement.serializer().descriptor

    override fun deserialize(decoder: Decoder): CheckpointFallbackRules {
        val jsonDecoder = decoder as? JsonDecoder
            ?: throw JsonSerializationException("Checkpoint fallback rules can only be deserialized from JSON.")
        val element = jsonDecoder.decodeJsonElement()
        if (element !is JsonObject) return CheckpointFallbackRules.Invalid
        return CheckpointFallbackRules.Entries(
            element.mapValues { (_, value) ->
                decodeRule(jsonDecoder, value)
            },
        )
    }

    override fun serialize(encoder: Encoder, value: CheckpointFallbackRules) {
        val jsonEncoder = encoder as? JsonEncoder
            ?: throw JsonSerializationException("Checkpoint fallback rules can only be serialized to JSON.")
        val element = when (value) {
            CheckpointFallbackRules.Absent, CheckpointFallbackRules.Invalid -> JsonNull
            is CheckpointFallbackRules.Entries -> JsonObject(
                value.rules.mapValues { (_, rule) ->
                    rule?.let { jsonEncoder.json.encodeToJsonElement(it) } ?: JsonNull
                },
            )
        }
        jsonEncoder.encodeJsonElement(element)
    }
}

@Serializable
internal data class CheckpointRule(
    val id: String? = null,
    @SerialName("audience_id")
    val audienceId: String,
    @SerialName("workflow_id")
    val workflowId: String,
    // Retain the wire value so a malformed predicate reports an evaluation failure when its audience matches.
    @SerialName("timing_frequency_predicate")
    val timingFrequencyPredicate: JsonElement? = null,
    @SerialName("required_features")
    val requiredFeatures: JsonElement? = null,
    val schedule: CheckpointRuleSchedule? = null,
)

private val checkpointRuleListSerializer = ListSerializer(CheckpointRule.serializer())

internal object CheckpointRulesSerializer : KSerializer<List<CheckpointRule>> {
    override val descriptor: SerialDescriptor = checkpointRuleListSerializer.descriptor

    override fun deserialize(decoder: Decoder): List<CheckpointRule> {
        val jsonDecoder = decoder as? JsonDecoder
            ?: throw JsonSerializationException("Checkpoint rules can only be deserialized from JSON.")
        return when (val element = jsonDecoder.decodeJsonElement()) {
            JsonNull -> emptyList()
            is JsonArray -> {
                // Decode each rule independently so malformed entries do not prevent valid sibling rules
                // from being parsed.
                element.mapNotNull { entry -> decodeRule(jsonDecoder, entry) }
            }
            else -> {
                warnLog { "Skipping malformed checkpoint rules: expected an array." }
                emptyList()
            }
        }
    }

    override fun serialize(encoder: Encoder, value: List<CheckpointRule>) {
        checkpointRuleListSerializer.serialize(encoder, value)
    }
}

private fun decodeRule(decoder: JsonDecoder, element: JsonElement): CheckpointRule? =
    try {
        val ruleObject = element as? JsonObject
            ?: throw JsonSerializationException("Expected a checkpoint rule object.")
        val rule = decoder.json.decodeFromJsonElement<CheckpointRule>(ruleObject)
        if (ruleObject["schedule"] === JsonNull) {
            throw JsonSerializationException("Expected a checkpoint rule schedule object.")
        }
        // Nullable field decoding collapses explicit null and omission. Only omission means uncapped.
        val explicitNull = ruleObject["timing_frequency_predicate"] === JsonNull
        val requiredFeaturesNull = ruleObject["required_features"] === JsonNull
        validateRule(
            rule.copy(
                timingFrequencyPredicate = if (explicitNull) JsonNull else rule.timingFrequencyPredicate,
                requiredFeatures = if (requiredFeaturesNull) JsonNull else rule.requiredFeatures,
            ),
        )
    } catch (_: JsonSerializationException) {
        skipRule("invalid structure")
    }

private fun validateRule(rule: CheckpointRule): CheckpointRule? {
    val reason = when {
        rule.audienceId.isEmpty() -> "missing 'audience_id'"
        rule.workflowId.isEmpty() -> "missing 'workflow_id'"
        else -> null
    }
    return if (reason == null) rule else skipRule(reason)
}

private fun skipRule(reason: String): CheckpointRule? {
    warnLog { "Skipping malformed checkpoint rule: $reason." }
    return null
}
