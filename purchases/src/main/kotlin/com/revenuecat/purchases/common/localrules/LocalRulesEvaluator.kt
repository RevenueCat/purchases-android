@file:OptIn(InternalRevenueCatAPI::class)

package com.revenuecat.purchases.common.localrules

import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.common.DateProvider
import com.revenuecat.purchases.common.DefaultDateProvider
import com.revenuecat.purchases.common.debugLog
import com.revenuecat.purchases.common.verboseLog
import com.revenuecat.purchases.common.warnLog
import com.revenuecat.purchases.rules.RulesEngine

internal sealed class LocalRulesEvaluationException(message: String) : Exception(message) {

    /** The predicate at [ruleIndex] could not be evaluated; [error] is a `RulesEngine.EvaluationException`. */
    internal data class PredicateEvaluation(
        val ruleIndex: Int,
        val error: Throwable,
    ) : LocalRulesEvaluationException("rule at index $ruleIndex could not be evaluated: ${error.message}")

    /** [reason] is a [RulesDimensionResolutionException]. */
    internal data class DimensionResolution(
        val reason: Throwable,
    ) : LocalRulesEvaluationException("dimensions could not be collected: ${reason.message}")
}

/**
 * Evaluates rules against freshly collected dimensions.
 *
 * One snapshot serves a whole call, so every rule in it is judged against the same view of the customer.
 */
internal class LocalRulesEvaluator(
    providers: List<RulesDimensionProvider>,
    currentAppUserId: () -> String,
    dateProvider: DateProvider = DefaultDateProvider(),
) {

    private val dimensionResolver = RulesDimensionResolver(providers, currentAppUserId, dateProvider)

    /**
     * The first rule that matches, or `null` when none does.
     *
     * A predicate that reads a dimension this SDK version does not supply is a non-match for that rule: the
     * customer is outside an audience the SDK cannot place them in, and the remaining rules are still walked.
     *
     * A predicate the engine cannot evaluate for any other reason (malformed JSON, an operator this SDK version
     * does not implement) is not enough to fail the call on its own: a later rule may still match definitively,
     * and it wins. Only when nothing matched does the first such failure surface, because then "no match" cannot
     * be told apart from "we failed to ask".
     *
     * When a predicate must be resolved before it can be evaluated, a resolution failure fails the call immediately.
     * [customVariables] are the caller's own values for this evaluation, readable under `custom.*`.
     *
     * Every rule's outcome is logged by its position in [rules], with [logPrefix] prepended verbatim to each line
     * (e.g. `[Checkpoint 'onboarding'] `). Logs never include dimension values or predicates, only dimension names
     * and how each rule fared.
     */
    suspend fun <Rule : LocalRule> match(
        rules: List<Rule>,
        customVariables: Map<String, RulesDimensionValue> = emptyMap(),
    ): Result<Rule?> = match(
        rules,
        customVariables,
        entryCheckpointIdentifier = null,
    ) { rule -> Result.success(rule.predicate) }

    suspend fun <Rule> match(
        rules: List<Rule>,
        customVariables: Map<String, RulesDimensionValue> = emptyMap(),
        logPrefix: String = "",
        entryCheckpointIdentifier: String?,
        predicateFor: suspend (Rule) -> Result<String>,
    ): Result<Rule?> = match(
        rules = rules,
        customVariables = customVariables,
        logPrefix = logPrefix,
        entryCheckpointIdentifier = entryCheckpointIdentifier,
        additionalCondition = { rule, _ -> Result.success(rule) },
        predicateFor = predicateFor,
    )

    /** A matched audience's condition selects a rule, declines it, or fails the ordered match. */
    @Suppress("ReturnCount", "LongParameterList")
    suspend fun <Rule> match(
        rules: List<Rule>,
        customVariables: Map<String, RulesDimensionValue>,
        logPrefix: String,
        entryCheckpointIdentifier: String?,
        additionalCondition: suspend (Rule, RulesDimensionSnapshot) -> Result<Rule?>,
        predicateFor: suspend (Rule) -> Result<String>,
    ): Result<Rule?> {
        if (rules.isEmpty()) {
            verboseLog { "${logPrefix}No rules to evaluate." }
            return Result.success(null)
        }

        val snapshot = dimensionResolver.snapshot(customVariables, entryCheckpointIdentifier).fold(
            onSuccess = { snapshot -> snapshot },
            onFailure = { error ->
                warnLog { "${logPrefix}Failed to resolve dimensions: ${error.message}" }
                return Result.failure(LocalRulesEvaluationException.DimensionResolution(error))
            },
        )
        return match(rules, snapshot, logPrefix, additionalCondition, predicateFor)
    }

    /** Evaluate rules against a snapshot already collected for the same resolution. */
    suspend fun <Rule> match(
        rules: List<Rule>,
        snapshot: RulesDimensionSnapshot,
        logPrefix: String,
        additionalCondition: suspend (Rule, RulesDimensionSnapshot) -> Result<Rule?>,
        predicateFor: suspend (Rule) -> Result<String>,
    ): Result<Rule?> {
        verboseLog { "${logPrefix}Evaluating ${rules.size} rules." }

        var firstFailure: LocalRulesEvaluationException.PredicateEvaluation? = null
        var answer: Result<Rule?>? = null
        for ((index, rule) in rules.withIndex()) {
            val predicate = predicateFor(rule).getOrElse { error -> return Result.failure(error) }
            val result = RulesEngine.evaluate(predicate, snapshot.values)
            val matches = result.getOrElse { error ->
                if (error is RulesEngine.EvaluationException.UnresolvedVariable) {
                    verboseLog {
                        "${logPrefix}Rule ${index + 1} did not match: it reads '${error.path}', which this SDK " +
                            "does not supply."
                    }
                } else {
                    debugLog { "${logPrefix}Rule ${index + 1} could not be evaluated (${error.message})." }
                    if (firstFailure == null) {
                        firstFailure = LocalRulesEvaluationException.PredicateEvaluation(index, error)
                    }
                }
                false
            }
            val selected = if (matches) {
                additionalCondition(rule, snapshot).fold(
                    onSuccess = { Result.success(it) },
                    onFailure = { Result.failure(LocalRulesEvaluationException.PredicateEvaluation(index, it)) },
                )
            } else {
                Result.success(null)
            }
            if (selected.fold(onSuccess = { it != null }, onFailure = { true })) {
                if (selected.isSuccess) verboseLog { "${logPrefix}Rule ${index + 1} matched." }
                answer = selected
                break
            }
            if (result.isSuccess) verboseLog { "${logPrefix}Rule ${index + 1} did not match." }
        }

        return answer ?: firstFailure?.let { failure -> Result.failure(failure) } ?: Result.success(null)
    }
}
