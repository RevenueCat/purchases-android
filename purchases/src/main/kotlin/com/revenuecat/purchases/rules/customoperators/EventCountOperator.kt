package com.revenuecat.purchases.rules.customoperators

import com.revenuecat.purchases.rules.EventCountMode
import com.revenuecat.purchases.rules.RulesEngine.EvaluationException
import com.revenuecat.purchases.rules.Scope
import com.revenuecat.purchases.rules.Value
import com.revenuecat.purchases.rules.operators.Operators

internal object EventCountOperator {
    private const val SCOPED_ARGUMENT_COUNT = 3
    private const val PERIOD_ARGUMENT_COUNT = 4
    private const val PERIOD_WINDOW_ARGUMENT_INDEX = 3

    @Suppress("ThrowsCount")
    fun opEventCount(args: Value, vars: Scope): Value {
        val evaluated = Operators.evalArgs(args, vars)
        Operators.checkArity(
            evaluated.size,
            listOf(SCOPED_ARGUMENT_COUNT, PERIOD_ARGUMENT_COUNT),
            "rc.eventCount",
        )
        val event = evaluated[0]
        val rule = evaluated[1]
        val mode = evaluated[2]
        if (event != Value.StringValue("rule_delivered")) {
            throw EvaluationException.TypeMismatch("rc.eventCount expected event type rule_delivered")
        }
        if (rule !is Value.StringValue || rule.value.isBlank()) {
            throw EvaluationException.TypeMismatch("rc.eventCount expected a non-empty rule public ID")
        }
        if (mode !is Value.StringValue) {
            throw EvaluationException.TypeMismatch("rc.eventCount expected a mode string")
        }
        val parsedMode = parseMode(mode.value, evaluated)
        val source = vars.eventCountSource ?: throw EvaluationException.Unknown("rc.eventCount source unavailable")
        return Value.IntValue(source.countRuleDeliveries(rule.value, parsedMode))
    }

    private fun parseMode(mode: String, args: List<Value>): EventCountMode {
        return when (mode) {
            "period" -> {
                Operators.checkArity(args.size, listOf(PERIOD_ARGUMENT_COUNT), "rc.eventCount period")
                val window = args[PERIOD_WINDOW_ARGUMENT_INDEX]
                if (window !is Value.IntValue || window.value <= 0) {
                    throw EvaluationException.TypeMismatch(
                        "rc.eventCount period mode expected a positive integer window in seconds",
                    )
                }
                EventCountMode.Period(window.value)
            }
            "session" -> {
                Operators.checkArity(args.size, listOf(SCOPED_ARGUMENT_COUNT), "rc.eventCount session")
                EventCountMode.Session
            }
            "ever" -> {
                Operators.checkArity(args.size, listOf(SCOPED_ARGUMENT_COUNT), "rc.eventCount ever")
                EventCountMode.Ever
            }
            else -> throw EvaluationException.TypeMismatch("rc.eventCount expected mode period, session, or ever")
        }
    }
}
