@file:OptIn(InternalRevenueCatAPI::class)

package com.revenuecat.purchases.checkpoints

import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.Offering
import com.revenuecat.purchases.Offerings
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.PurchasesErrorCode
import com.revenuecat.purchases.PurchasesException
import com.revenuecat.purchases.UiConfig
import com.revenuecat.purchases.ads.events.types.AdFormat
import com.revenuecat.purchases.ads.events.types.AdMediatorName
import com.revenuecat.purchases.common.CustomVariableKeyValidator
import com.revenuecat.purchases.common.DateProvider
import com.revenuecat.purchases.common.DefaultDateProvider
import com.revenuecat.purchases.common.audiences.AudiencesConfigProvider
import com.revenuecat.purchases.common.checkpoints.CheckpointDeliveries
import com.revenuecat.purchases.common.checkpoints.CheckpointFallbackRules
import com.revenuecat.purchases.common.checkpoints.CheckpointResponse
import com.revenuecat.purchases.common.checkpoints.CheckpointRule
import com.revenuecat.purchases.common.checkpoints.CheckpointRulesResolution
import com.revenuecat.purchases.common.checkpoints.CheckpointsConfigProvider
import com.revenuecat.purchases.common.debugLog
import com.revenuecat.purchases.common.errorLog
import com.revenuecat.purchases.common.events.FeatureEvent
import com.revenuecat.purchases.common.infoLog
import com.revenuecat.purchases.common.localrules.LocalRulesEvaluator
import com.revenuecat.purchases.common.localrules.RulesDimensionSnapshot
import com.revenuecat.purchases.common.localrules.RulesDimensionValue
import com.revenuecat.purchases.common.uiconfig.UiConfigProvider
import com.revenuecat.purchases.common.verboseLog
import com.revenuecat.purchases.common.warnLog
import com.revenuecat.purchases.common.workflows.PublishedWorkflow
import com.revenuecat.purchases.common.workflows.WorkflowManager
import com.revenuecat.purchases.common.workflows.WorkflowStep
import com.revenuecat.purchases.common.workflows.WorkflowStepGating
import com.revenuecat.purchases.common.workflows.events.WorkflowEvent
import com.revenuecat.purchases.common.workflows.events.WorkflowStepEntryReason
import com.revenuecat.purchases.rules.EventCountMode
import com.revenuecat.purchases.rules.EventCountSource
import com.revenuecat.purchases.rules.RulesEngine
import com.revenuecat.purchases.withPresentedCheckpointIdentifier
import com.revenuecat.purchases.withPresentedWorkflowContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.util.Date
import java.util.UUID

/**
 * Resolves a checkpoint through the `checkpoint_rules` topic: the checkpoint's rules are read from remote config
 * and evaluated in order against locally collected dimensions. The first rule within its schedule that matches
 * its audience and optional timing/frequency predicate wins.
 *
 * The winner is final. If its workflow turns out to be unservable — its body unavailable, a step's gate
 * unreadable, or the offerings its steps present unfetchable — the checkpoint resolves to
 * [CheckpointResolution.NoAction.Reason.CONFIGURATION_UNAVAILABLE] rather than falling through to a rule the
 * customer was not the first choice for. Which offering each UI step presents is not checked here: the workflow is
 * presented against the fetched offerings and a step whose offering is missing fails when it is reached.
 *
 * Resolution reads config across several suspension points, so a commit (or an identity change) can land halfway
 * through and leave the rules the winner was picked from stale. That answer is discarded and resolution starts
 * over against the new state, once — a second stale attempt reports
 * [CheckpointResolution.NoAction.Reason.CONFIGURATION_UNAVAILABLE] rather than spinning on a burst of commits.
 *
 * [SIMULATED_ERROR_CHECKPOINT_ID] is the one piece of PoC scaffolding left: it is the only way for the tester
 * apps to exercise the throw path, since nothing in the config-driven path throws.
 */
@Suppress("TooManyFunctions", "LongParameterList")
internal class CheckpointWorkflowResolverImpl(
    private val workflowManager: WorkflowManager,
    private val uiConfigProvider: UiConfigProvider,
    private val checkpointsConfigProvider: CheckpointsConfigProvider,
    private val audiencesConfigProvider: AudiencesConfigProvider,
    private val localRulesEvaluator: LocalRulesEvaluator,
    private val getOfferings: suspend () -> Offerings,
    private val eventCountSourceAt: (Date) -> EventCountSource? = { null },
    private val track: (FeatureEvent) -> Unit = {},
    private val dateProvider: DateProvider = DefaultDateProvider(),
) : CheckpointWorkflowResolver {

    override suspend fun resolve(
        identifier: String,
        customVariables: Map<String, RulesDimensionValue>,
        traceId: String,
    ): CheckpointResolution {
        if (identifier == SIMULATED_ERROR_CHECKPOINT_ID) {
            val error = PurchasesError(
                PurchasesErrorCode.ConfigurationError,
                "Simulated error: checkpoint workflow not presentable.",
            )
            errorLog(error)
            throw PurchasesException(error)
        }
        val evaluationTimeMillis = dateProvider.now.time
        attemptResolve(identifier, customVariables, traceId, evaluationTimeMillis)?.let { return it }
        verboseLog { "Remote config changed while resolving checkpoint '$identifier'; resolving it again." }
        return attemptResolve(identifier, customVariables, traceId, evaluationTimeMillis)
            ?: configurationUnavailable(
                "Remote config kept changing while resolving checkpoint '$identifier'.",
                traceId,
            )
    }

    /**
     * One resolution attempt against a single config generation, or `null` if the generation moved under it — the
     * rules the winning rule came from are no longer the committed ones, so the answer can't be reported as if it
     * were. [resolve] retries such an attempt exactly once, so resolution never runs more than twice.
     */
    @Suppress("ReturnCount", "CyclomaticComplexMethod")
    private suspend fun attemptResolve(
        identifier: String,
        customVariables: Map<String, RulesDimensionValue>,
        traceId: String,
        evaluationTimeMillis: Long,
    ): CheckpointResolution? {
        val rulesResolution = when (val resolution = checkpointsConfigProvider.resolveCheckpoint(identifier)) {
            is CheckpointRulesResolution.Found -> resolution
            CheckpointRulesResolution.NotConfigured -> return unknownCheckpoint(identifier, traceId)
            CheckpointRulesResolution.Unavailable ->
                return configurationUnavailable("The rules for checkpoint '$identifier' could not be read.", traceId)
        }
        val matchResult = matchRule(
            identifier,
            rulesResolution.checkpoint,
            customVariables,
            evaluationTimeMillis,
        )
        // Checked before the result is unwrapped: a match that failed against a generation that moved mid-read
        // (audiences read from a later commit than the rules) is stale rather than authoritative, and deserves
        // the retry as much as a stale success does.
        if (!checkpointsConfigProvider.isCurrent(rulesResolution)) return null
        // An audience the SDK failed to evaluate (unreadable audiences, a predicate the engine cannot run) is not
        // the same answer as an audience the customer is outside of, so it can't report NO_MATCH. A predicate on a
        // dimension this SDK does not supply is the latter: the evaluator already counts it as a non-match.
        val rule = matchResult.getOrElse { error ->
            return configurationUnavailable(
                "The rules for checkpoint '$identifier' could not be evaluated: ${error.message}",
                traceId,
            )
        }
        if (rule == null) return noMatch(identifier, traceId)
        val uiConfig = try {
            uiConfigProvider.getUiConfig()
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            errorLog(e) { "UI config could not be fetched for checkpoint '$identifier'." }
            null
        } ?: return configurationUnavailable("UI config is unavailable for checkpoint '$identifier'.", traceId)
        // Held back until the result is known to be current, so a stale attempt that gets retried emits nothing.
        val pendingEvents = mutableListOf<FeatureEvent>()
        return resolveRule(identifier, workflowManager, rule, uiConfig, traceId, pendingEvents)
            .takeIf { checkpointsConfigProvider.isCurrent(rulesResolution) }
            ?.also { pendingEvents.forEach(track) }
    }

    /**
     * The whole audience dictionary is read once, so every rule is matched against audiences from the same
     * committed config, and matching itself never re-reads config.
     */
    @Suppress("ReturnCount")
    private suspend fun matchRule(
        identifier: String,
        checkpoint: CheckpointResponse,
        customVariables: Map<String, RulesDimensionValue>,
        evaluationTimeMillis: Long,
    ): Result<CheckpointRule?> {
        val rules = checkpoint.rules.filter { it.schedule?.includes(evaluationTimeMillis) != false }
        if (rules.isEmpty()) return Result.success(null)
        val audiences = audiencesConfigProvider.getAudiences()
            ?: return Result.failure(AudiencesUnavailableException())
        suspend fun audienceFor(rule: CheckpointRule): Result<String> =
            audiences[rule.audienceId]?.let { Result.success(it.rules) }
                ?: Result.failure(AudienceUnavailableException(rule.audienceId))
        val logPrefix = "[Checkpoint '$identifier'] "
        suspend fun evaluateFallback(
            source: CheckpointRule,
            key: String,
            snapshot: RulesDimensionSnapshot,
        ): Result<CheckpointRule?> {
            val target = checkpoint.fallbackTarget(source, key)
                ?: return Result.failure(IllegalStateException("fallback target is invalid or unavailable"))
            val decision = target.requirementDecision()
            return when {
                decision == RequirementDecision.Invalid || decision is RequirementDecision.Rule ->
                    Result.failure(IllegalStateException("fallback target requirements are invalid"))
                target.schedule?.includes(evaluationTimeMillis) == false -> Result.success(null)
                else -> localRulesEvaluator.match(
                    rules = listOf(target),
                    snapshot = snapshot,
                    logPrefix = logPrefix,
                    additionalCondition = { candidate, dimensions ->
                        evaluateConditions(
                            candidate,
                            dimensions,
                            decision,
                        )
                    },
                    predicateFor = ::audienceFor,
                )
            }
        }
        return localRulesEvaluator.match(
            rules = rules,
            customVariables = CustomVariableKeyValidator.validateAndFilter(customVariables),
            entryCheckpointIdentifier = null,
            logPrefix = logPrefix,
            additionalCondition = { rule, snapshot ->
                when (val decision = rule.requirementDecision()) {
                    is RequirementDecision.Rule -> evaluateFallback(rule, decision.id, snapshot)
                    else -> evaluateConditions(rule, snapshot, decision)
                }
            },
            predicateFor = ::audienceFor,
        )
    }

    private suspend fun evaluateConditions(
        rule: CheckpointRule,
        snapshot: RulesDimensionSnapshot,
        decision: RequirementDecision,
    ): Result<CheckpointRule?> = when (decision) {
        RequirementDecision.Continue -> matchesTimingFrequencyPredicate(rule, snapshot)
            .map { matches -> rule.takeIf { matches } }
        RequirementDecision.Skip -> Result.success(null)
        else -> predicateFailure("required features cannot be satisfied")
    }

    private fun CheckpointResponse.fallbackTarget(source: CheckpointRule, key: String): CheckpointRule? {
        val sourceId = source.id?.takeIf { it.isNotEmpty() } ?: return null
        val entries = fallbackRules as? CheckpointFallbackRules.Entries
        return entries?.let { it.rules[key] }?.takeIf { it.id == sourceId }
    }

    private sealed interface RequirementDecision {
        data object Continue : RequirementDecision
        data object Skip : RequirementDecision
        data object Stop : RequirementDecision
        data object Invalid : RequirementDecision
        data class Rule(val id: String) : RequirementDecision
    }

    @Suppress("ReturnCount")
    private fun CheckpointRule.requirementDecision(): RequirementDecision {
        val requirements = requiredFeatures ?: return RequirementDecision.Continue
        if (requirements !is JsonObject) return RequirementDecision.Invalid
        val decisions = requirements.map { (feature, fallback) -> featureDecision(feature, fallback) }
        val targets = decisions.filterIsInstance<RequirementDecision.Rule>().map { it.id }.toSet()
        return when {
            RequirementDecision.Invalid in decisions -> RequirementDecision.Invalid
            RequirementDecision.Stop in decisions -> RequirementDecision.Stop
            RequirementDecision.Skip in decisions -> RequirementDecision.Skip
            targets.size > 1 -> RequirementDecision.Invalid
            targets.size == 1 -> RequirementDecision.Rule(targets.single())
            else -> RequirementDecision.Continue
        }
    }

    private fun featureDecision(feature: String, fallback: JsonElement): RequirementDecision {
        val definition = fallback as? JsonObject ?: return RequirementDecision.Invalid
        val supported = feature in SUPPORTED_FEATURES
        return when (definition["type"]) {
            JsonPrimitive("stop") -> if (supported) RequirementDecision.Continue else RequirementDecision.Stop
            JsonPrimitive("skip") -> if (supported) RequirementDecision.Continue else RequirementDecision.Skip
            JsonPrimitive("ignore") -> RequirementDecision.Continue
            JsonPrimitive("rule") -> {
                val id = (definition["rule_id"] as? JsonPrimitive)
                    ?.takeIf { it.isString && it.content.isNotEmpty() }?.content
                when {
                    id == null -> RequirementDecision.Invalid
                    supported -> RequirementDecision.Continue
                    else -> RequirementDecision.Rule(id)
                }
            }
            else -> RequirementDecision.Invalid
        }
    }

    // Raw failure messages can carry SQLite details or evaluated customer values, so only a fixed reason is logged.
    @Suppress("ReturnCount")
    private suspend fun matchesTimingFrequencyPredicate(
        rule: CheckpointRule,
        snapshot: RulesDimensionSnapshot,
    ): Result<Boolean> {
        val predicate = rule.timingFrequencyPredicate ?: return Result.success(true)
        if (predicate !is JsonObject || predicate.size != 1) {
            return predicateFailure("timing_frequency_predicate expected one operator")
        }
        var historyUnavailable = false
        // Failures are returned rather than thrown so a cancellation leaves withContext as the same instance.
        val result = withContext(CheckpointDeliveries.io) {
            try {
                val source = HistoryReadTrackingSource(eventCountSourceAt(snapshot.evaluationDate))
                RulesEngine.evaluate(predicate.toString(), snapshot.values, source)
                    .also { historyUnavailable = source.failed }
            } catch (e: CancellationException) {
                Result.failure(e)
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                historyUnavailable = true
                Result.failure(e)
            }
        }
        result.exceptionOrNull()?.let { if (it is CancellationException) throw it }
        return result.fold(
            onSuccess = { Result.success(it) },
            onFailure = {
                predicateFailure(
                    if (historyUnavailable) {
                        "timing_frequency_predicate could not read the delivery history"
                    } else {
                        "timing_frequency_predicate is invalid"
                    },
                )
            },
        )
    }

    private fun <T> predicateFailure(reason: String): Result<T> = Result.failure(IllegalStateException(reason))

    @Suppress("ReturnCount")
    private suspend fun resolveRule(
        checkpointIdentifier: String,
        workflowManager: WorkflowManager,
        rule: CheckpointRule,
        uiConfig: UiConfig,
        traceId: String,
        pendingEvents: MutableList<FeatureEvent>,
    ): CheckpointResolution {
        val workflow = try {
            workflowManager.getWorkflowBody(rule.workflowId)
        } catch (e: PurchasesException) {
            return unservableRule(rule, "it could not be loaded: ${e.error}", traceId)
        }
        val initialStep = workflow.steps[workflow.initialStepId]
            ?: return unservableRule(rule, "its initial step was not found", traceId)
        workflow.steps.values.firstOrNull { it.gating == WorkflowStepGating.Invalid }?.let { step ->
            return unservableRule(rule, "step '${step.id}' has invalid gating", traceId)
        }
        return if (initialStep.isOfferingStep) {
            if (workflow.steps.size != 1) {
                unservableRule(rule, "an offering step cannot be mixed with other steps", traceId)
            } else {
                resolveOfferingRule(checkpointIdentifier, rule, workflow, initialStep, traceId, pendingEvents)
            }
        } else if (initialStep.isAdStep) {
            if (workflow.steps.size != 1) {
                unservableRule(rule, "an ad step cannot be mixed with other steps", traceId)
            } else {
                resolveAdRule(rule, workflow, initialStep, traceId, pendingEvents)
            }
        } else if (workflow.steps.values.any { it.isOfferingStep }) {
            unservableRule(rule, "a UI workflow cannot contain offering steps", traceId)
        } else if (workflow.steps.values.any { it.isAdStep }) {
            unservableRule(rule, "a UI workflow cannot contain ad steps", traceId)
        } else {
            resolveUiRule(checkpointIdentifier, rule, workflow, uiConfig, traceId)
        }
    }

    /**
     * An offering step has no UI, so it is the whole workflow: it starts when it is entered and completes once the
     * offering it presents has loaded. A step that cannot be served never completes.
     */
    @Suppress("ReturnCount")
    private suspend fun resolveOfferingRule(
        checkpointIdentifier: String,
        rule: CheckpointRule,
        workflow: PublishedWorkflow,
        step: WorkflowStep,
        traceId: String,
        pendingEvents: MutableList<FeatureEvent>,
    ): CheckpointResolution {
        val offeringIdentifier = step.offeringIdentifier
            ?: return unservableRule(rule, "the offering step has no valid offering identifier", traceId)

        val workflowBlobRef = workflowManager.workflowBlobRef(rule.workflowId)
        pendingEvents += WorkflowEvent.StepStarted(
            creationData = WorkflowEvent.CreationData(UUID.randomUUID(), Date()),
            workflowId = workflow.id,
            stepId = step.id,
            traceId = traceId,
            entryReason = WorkflowStepEntryReason.START.value,
            isFirstStep = true,
            isLastStep = true,
            workflowBlobRef = workflowBlobRef,
            fallbackOriginalStepId = step.fallbackOriginalStepId,
            experiment = step.experimentData(workflowBlobRef),
        )
        val offering = loadOfferings(checkpointIdentifier)?.all?.get(offeringIdentifier)
            ?: return unservableRule(rule, "offering '$offeringIdentifier' was not found in offerings", traceId)
        pendingEvents += WorkflowEvent.StepCompleted(
            creationData = WorkflowEvent.CreationData(UUID.randomUUID(), Date()),
            workflowId = workflow.id,
            stepId = step.id,
            traceId = traceId,
            isFirstStep = true,
            isLastStep = true,
            workflowBlobRef = workflowBlobRef,
            fallbackOriginalStepId = step.fallbackOriginalStepId,
            experiment = step.experimentData(workflowBlobRef),
        )
        val matched = matchedOffering(
            offering.withPresentedWorkflowContext(workflow.id, step.id, workflowBlobRef),
            checkpointIdentifier,
            rule,
            traceId,
        )
        debugLog {
            "Checkpoint resolved to offering '${matched.offering.identifier}' from workflow '${rule.workflowId}'"
        }
        return matched
    }

    /**
     * An ad step has no UI, so it is the whole workflow: it starts when it is entered and completes once it is
     * known to be servable. A step that cannot be served never completes.
     *
     * Only `ad_identifier`, `mediator` and `ad_format` are validated. `reward_verification` turns reward
     * verification off only when it is `none`: a missing or unknown value keeps it on.
     */
    @Suppress("ReturnCount")
    private suspend fun resolveAdRule(
        rule: CheckpointRule,
        workflow: PublishedWorkflow,
        step: WorkflowStep,
        traceId: String,
        pendingEvents: MutableList<FeatureEvent>,
    ): CheckpointResolution {
        val workflowBlobRef = workflowManager.workflowBlobRef(rule.workflowId)
        pendingEvents += WorkflowEvent.StepStarted(
            creationData = WorkflowEvent.CreationData(UUID.randomUUID(), Date()),
            workflowId = workflow.id,
            stepId = step.id,
            traceId = traceId,
            entryReason = WorkflowStepEntryReason.START.value,
            isFirstStep = true,
            isLastStep = true,
            workflowBlobRef = workflowBlobRef,
            fallbackOriginalStepId = step.fallbackOriginalStepId,
            experiment = step.experimentData(workflowBlobRef),
        )
        val adIdentifier = step.stringParam(AD_IDENTIFIER_PARAM)
            ?: return unservableRule(rule, "the ad step has no valid ad identifier", traceId)
        val mediator = step.stringParam(MEDIATOR_PARAM)
            ?: return unservableRule(rule, "the ad step has no valid mediator", traceId)
        val adFormat = step.stringParam(AD_FORMAT_PARAM)
            ?: return unservableRule(rule, "the ad step has no valid ad format", traceId)
        pendingEvents += WorkflowEvent.StepCompleted(
            creationData = WorkflowEvent.CreationData(UUID.randomUUID(), Date()),
            workflowId = workflow.id,
            stepId = step.id,
            traceId = traceId,
            isFirstStep = true,
            isLastStep = true,
            workflowBlobRef = workflowBlobRef,
            fallbackOriginalStepId = step.fallbackOriginalStepId,
            experiment = step.experimentData(workflowBlobRef),
        )
        debugLog { "Checkpoint resolved to ad '$adIdentifier' from workflow '${rule.workflowId}'" }
        return CheckpointResolution.MatchedAd(
            adIdentifier = adIdentifier,
            mediator = normalizedMediator(mediator),
            adFormat = AdFormat.fromString(adFormat),
            rewardVerificationEnabled = step.stringParam(REWARD_VERIFICATION_PARAM) != NO_REWARD_VERIFICATION,
            checkpointRuleId = rule.id,
            traceId = traceId,
        )
    }

    private fun WorkflowStep.stringParam(key: String): String? =
        (paramValues[key] as? JsonPrimitive)?.takeIf { it.isString }?.content?.takeIf { it.isNotEmpty() }

    // The backend serializes mediators in lowercase (`admob`) while the SDK's constants are mixed case (`AdMob`)
    // and compare case-sensitively, so presenters could not match on the raw value.
    private fun normalizedMediator(rawValue: String): AdMediatorName =
        KNOWN_MEDIATORS.firstOrNull { it.value.equals(rawValue, ignoreCase = true) }
            ?: AdMediatorName.fromString(rawValue)

    private fun matchedOffering(
        offering: Offering,
        checkpointIdentifier: String,
        rule: CheckpointRule,
        traceId: String,
    ): CheckpointResolution.MatchedOffering =
        CheckpointResolution.MatchedOffering(
            offering.withPresentedCheckpointIdentifier(checkpointIdentifier, traceId),
            checkpointRuleId = rule.id,
            traceId = traceId,
        )

    private suspend fun resolveUiRule(
        checkpointIdentifier: String,
        rule: CheckpointRule,
        workflow: PublishedWorkflow,
        uiConfig: UiConfig,
        traceId: String,
    ): CheckpointResolution {
        val offerings = loadOfferings(checkpointIdentifier)
            ?: return unservableRule(rule, "the offerings its steps present could not be fetched", traceId)
        debugLog { "Checkpoint resolved to workflow '${rule.workflowId}'" }
        workflowManager.prewarmWorkflowAssets(workflow, uiConfig)
        return CheckpointResolution.MatchedWorkflow(
            workflow,
            uiConfig,
            offerings,
            checkpointRuleId = rule.id,
            traceId = traceId,
            workflowBlobRef = workflowManager.workflowBlobRef(rule.workflowId),
        )
    }

    private suspend fun loadOfferings(checkpointIdentifier: String): Offerings? =
        try {
            getOfferings()
        } catch (e: PurchasesException) {
            errorLog { "Offerings could not be fetched for checkpoint '$checkpointIdentifier': ${e.error}" }
            null
        }

    private fun unservableRule(
        rule: CheckpointRule,
        reason: String,
        traceId: String,
    ): CheckpointResolution.NoAction {
        warnLog { "The matched checkpoint rule for workflow '${rule.workflowId}' can't be served: $reason." }
        return CheckpointResolution.NoAction(CheckpointResolution.NoAction.Reason.CONFIGURATION_UNAVAILABLE, traceId)
    }

    private fun configurationUnavailable(message: String, traceId: String): CheckpointResolution.NoAction {
        errorLog { message }
        return CheckpointResolution.NoAction(CheckpointResolution.NoAction.Reason.CONFIGURATION_UNAVAILABLE, traceId)
    }

    private fun unknownCheckpoint(identifier: String, traceId: String): CheckpointResolution.NoAction {
        infoLog { "Checkpoint '$identifier' is not configured in the dashboard." }
        return CheckpointResolution.NoAction(CheckpointResolution.NoAction.Reason.UNKNOWN_CHECKPOINT, traceId)
    }

    private fun noMatch(identifier: String, traceId: String): CheckpointResolution.NoAction {
        debugLog { "No rule for checkpoint '$identifier' matched." }
        return CheckpointResolution.NoAction(CheckpointResolution.NoAction.Reason.NO_MATCH, traceId)
    }

    private class AudienceUnavailableException(identifier: String) :
        Exception("audience '$identifier' could not be read")

    private class AudiencesUnavailableException :
        Exception("the audiences configuration could not be read")

    private companion object {
        val SUPPORTED_FEATURES = setOf("frequency_cap_v1")
        const val SIMULATED_ERROR_CHECKPOINT_ID = "f0rc3_3rr0r"
        const val AD_IDENTIFIER_PARAM = "ad_identifier"
        const val MEDIATOR_PARAM = "mediator"
        const val AD_FORMAT_PARAM = "ad_format"
        const val REWARD_VERIFICATION_PARAM = "reward_verification"
        const val NO_REWARD_VERIFICATION = "none"
        val KNOWN_MEDIATORS = listOf(AdMediatorName.AD_MOB)
    }
}

/** Tells a count the delivery history could not answer apart from an invalid predicate. */
private class HistoryReadTrackingSource(private val source: EventCountSource?) : EventCountSource {
    var failed = false
        private set

    override fun countRuleDeliveries(rulePublicId: String, mode: EventCountMode): Long =
        try {
            checkNotNull(source) { "No delivery history" }.countRuleDeliveries(rulePublicId, mode)
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            failed = true
            throw e
        }
}
