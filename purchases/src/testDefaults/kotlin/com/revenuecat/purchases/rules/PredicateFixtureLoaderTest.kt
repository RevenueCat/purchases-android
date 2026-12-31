package com.revenuecat.purchases.rules

import com.revenuecat.purchases.rules.helpers.PredicateConformanceFixtureLoader
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test

/**
 * Guards for the predicate fixture corpus itself, kept out of the
 * parameterized [PredicateFixtureTest] so they run once.
 *
 * If you rename this class or its package, update `scripts/sdk_fixture_alerts.mjs` and its tests.
 */
internal class PredicateFixtureLoaderTest {

    @Test
    fun `each fixture file loads cases`() {
        val casesByFile = PredicateConformanceFixtureLoader.casesByFile
        assertThat(casesByFile.keys).containsExactlyInAnyOrder(
            "all.json", "arithmetic.json", "cat.json", "comparison.json", "equality.json", "evaluator.json",
            "filter.json", "in.json", "log.json", "logic.json", "map.json", "max.json", "merge.json", "min.json",
            "missing.json", "missing_some.json", "none.json", "predicate_conformance_v1.json", "rc_case.json",
            "rc_entries.json", "rc_let.json", "rc_regex_extract.json", "rc_regex_match.json", "rc_regex_replace.json",
            "rc_root_var.json", "rc_semver.json", "rc_slice.json", "rc_sort_by.json", "rc_split.json", "reduce.json",
            "some.json", "substr.json", "unresolved_variable.json", "var.json",
        )
        casesByFile.forEach { (name, cases) ->
            assertThat(cases).describedAs(name).isNotEmpty
        }
    }
}
