package com.revenuecat.purchases.rules

/** Counts against a single evaluation's reference time. A failed read must throw. */
internal fun interface EventCountSource {
    fun countRuleDeliveries(rulePublicId: String, mode: EventCountMode): Long
}
