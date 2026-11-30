package com.revenuecat.purchases.rules

import com.revenuecat.purchases.rules.RulesEngine.EvaluationException
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.Test
import kotlin.coroutines.cancellation.CancellationException

class EventCountOperatorTest {
    private val cooldownCount = """{"rc.eventCount":["rule_delivered","rule-a","period",300]}"""
    private val dailyCount = """{"rc.eventCount":["rule_delivered","rule-a","period",86400]}"""

    @Test
    fun `known empty history returns numeric zero only for the supplied evaluation`() {
        val predicate = """{"===":[$cooldownCount,0]}"""
        assertThat(RulesEngine.evaluate(predicate, emptyMap(), history()).getOrThrow()).isTrue()
        assertThat(RulesEngine.evaluate(predicate, emptyMap()).exceptionOrNull())
            .isInstanceOf(EvaluationException::class.java)
    }

    @Test
    fun `unsupported event fails a zero comparison without reading history`() {
        val privateValue = "private-customer-value"
        val predicate = """{"==":[{"rc.eventCount":[{"var":"event"},"rule-a","period",300]},0]}"""
        val result = RulesEngine.evaluate(
            predicate,
            mapOf("event" to Value.StringValue(privateValue)),
            EventCountSource { _, _ -> error("unexpected read") },
        )

        val failure = result.exceptionOrNull()
        assertThat(failure).isInstanceOf(EvaluationException.TypeMismatch::class.java)
        assertThat(failure?.message).contains("rc.eventCount", "rule_delivered").doesNotContain(privateValue)
    }

    @Test
    fun `failed read propagates through a zero comparison`() {
        val result = RulesEngine.evaluate(
            """{"==":[$cooldownCount,0]}""",
            emptyMap(),
            EventCountSource { _, _ -> error("history read failed") },
        )
        assertThat(result.exceptionOrNull()).isEqualTo(EvaluationException.Unknown("history read failed"))
    }

    @Test
    fun `cancelled count read cancels evaluation`() {
        val cancellation = CancellationException("count cancelled")
        val source = EventCountSource { _, _ -> throw cancellation }

        assertThatThrownBy {
            RulesEngine.evaluate("""{"==":[$cooldownCount,0]}""", emptyMap(), source)
        }.isSameAs(cancellation)
    }

    @Test
    fun `iteration and let bindings retain the count source`() {
        val count =
            """{"rc.eventCount":["rule_delivered",{"var":""},{"var":"count_mode"},{"var":"window"}]}"""
        val predicate =
            """{"rc.let":[{"count_mode":"period","window":300},""" +
                """{"some":[["rule-a"],{"===":[$count,1]}]}]}"""
        assertThat(RulesEngine.evaluate(predicate, emptyMap(), history(30)).getOrThrow()).isTrue()
    }

    @Test
    fun `period session and ever modes reach the source`() {
        val seen = mutableListOf<EventCountMode>()
        val source = EventCountSource { rule, mode ->
            assertThat(rule).isEqualTo("rule-a")
            seen += mode
            1
        }
        val predicate =
            """{"and":[""" +
                """{"===":[{"rc.eventCount":["rule_delivered","rule-a","period",60]},1]},""" +
                """{"===":[{"rc.eventCount":["rule_delivered","rule-a","session"]},1]},""" +
                """{"===":[{"rc.eventCount":["rule_delivered","rule-a","ever"]},1]}]}"""

        assertThat(RulesEngine.evaluate(predicate, emptyMap(), source).getOrThrow()).isTrue()
        assertThat(seen).containsExactly(EventCountMode.Period(60), EventCountMode.Session, EventCountMode.Ever)
    }

    @Test
    fun `session and ever signatures evaluate end to end`() {
        val cases = listOf(
            "session" to EventCountMode.Session,
            "ever" to EventCountMode.Ever,
        )

        cases.forEach { (mode, expectedMode) ->
            var receivedMode: EventCountMode? = null
            val result = RulesEngine.evaluate(
                """{"===":[{"rc.eventCount":["rule_delivered","rule-a","$mode"]},1]}""",
                emptyMap(),
                EventCountSource { _, mode ->
                    receivedMode = mode
                    1
                },
            )

            assertThat(result.getOrThrow()).describedAs(mode).isTrue()
            assertThat(receivedMode).describedAs(mode).isEqualTo(expectedMode)
        }
    }

    @Test
    fun `mode signatures reject invalid arity types and values`() {
        val invalidArguments = listOf(
            """"rule_delivered","rule-a"""",
            """"rule_delivered","rule-a",300""",
            """"rule_delivered","rule-a","unknown"""",
            """"rule_delivered","rule-a","period"""",
            """"rule_delivered","rule-a","period",0""",
            """"rule_delivered","rule-a","period",1.5""",
            """"rule_delivered","rule-a","period","60"""",
            """"rule_delivered","rule-a","period",60,true""",
            """"rule_delivered","rule-a","session",60""",
            """"rule_delivered","rule-a","ever",60""",
        )

        invalidArguments.forEach { arguments ->
            val result = RulesEngine.evaluate(
                """{"rc.eventCount":[$arguments]}""",
                emptyMap(),
                EventCountSource { _, _ -> error("unexpected read") },
            )
            assertThat(result.exceptionOrNull())
                .describedAs(arguments)
                .isInstanceOf(EvaluationException.TypeMismatch::class.java)
        }
    }

    @Test
    fun `rolling daily limit and cooldown must both allow delivery`() {
        val predicate = """{"and":[{"<":[$dailyCount,2]},{"===":[$cooldownCount,0]}]}"""
        fun allows(vararg agesInSeconds: Long) =
            RulesEngine.evaluate(predicate, emptyMap(), history(*agesInSeconds)).getOrThrow()

        assertThat(allows(600, 90000)).isTrue()
        assertThat(allows(30)).isFalse()
        assertThat(allows(300)).isFalse()
        assertThat(allows(301)).isTrue()
        assertThat(allows(-1)).isTrue()
        assertThat(allows(600, 7200)).isFalse()
    }

    private fun history(vararg deliveryAgesInSeconds: Long) = EventCountSource { rulePublicId, mode ->
        assertThat(rulePublicId).isEqualTo("rule-a")
        val windowSeconds = (mode as EventCountMode.Period).windowSeconds
        deliveryAgesInSeconds.count { it in 0L..windowSeconds }.toLong()
    }
}
