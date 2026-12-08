package com.revenuecat.purchases.paywalls.components

import com.revenuecat.purchases.JsonTools
import com.revenuecat.purchases.assertDebugLog
import kotlinx.serialization.encodeToString
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test

internal class FooterLayoutTests {
    @Test
    fun `round trips supported footer layouts`() {
        val layouts = mapOf(
            "normal" to StickyFooterComponent.Layout.NORMAL,
            "split_leading" to StickyFooterComponent.Layout.SPLIT_LEADING,
            "split_trailing" to StickyFooterComponent.Layout.SPLIT_TRAILING,
        )
        layouts.forEach { (value, expected) ->
            val footer = JsonTools.json.decodeFromString<StickyFooterComponent>(
                """{"layout":"$value","stack":{"type":"stack","components":[]}}""",
            )
            assertThat(footer.layout).isEqualTo(expected)
            assertThat(JsonTools.json.encodeToString(checkNotNull(footer.layout))).isEqualTo("\"$value\"")
        }
    }

    @Test
    fun `defaults unsupported layouts to normal in both the base and viewport overrides`() {
        listOf("hidden", "future").forEach { value ->
            assertDebugLog("Unknown paywall footer layout '$value'. Falling back to 'normal'.") {
                val footer = JsonTools.json.decodeFromString<StickyFooterComponent>(
                    """{
                        "layout":"$value",
                        "stack":{"type":"stack","components":[]},
                        "overrides":[{
                            "conditions":[{"type":"window_width_condition","operator":">=","value":700}],
                            "properties":{"layout":"$value"}
                        }]
                    }""".trimIndent(),
                )
                assertThat(footer.layout).isEqualTo(StickyFooterComponent.Layout.NORMAL)
                assertThat(footer.overrides.single().properties.layout).isEqualTo(StickyFooterComponent.Layout.NORMAL)
            }
        }
    }

    @Test
    fun `the original JVM constructor supplies the default footer layout`() {
        val stack = StackComponent(emptyList())
        val footer = StickyFooterComponent::class.java.getConstructor(StackComponent::class.java).newInstance(stack)

        assertThat(footer.stack).isSameAs(stack)
        assertThat(footer.layout).isNull()
        assertThat(footer.overrides).isEmpty()
    }

    @Test
    fun `decodes absent, null, and empty overrides as no overrides`() {
        val stack = """"stack":{"type":"stack","components":[]}"""
        listOf("", ""","overrides":null""", ""","overrides":[]""").forEach { overrides ->
            val footer = JsonTools.json.decodeFromString<StickyFooterComponent>("{$stack$overrides}")

            assertThat(footer.overrides).isEmpty()
        }
    }

    @Test
    fun `decodes viewport overrides without changing the base`() {
        val footer = JsonTools.json.decodeFromString<StickyFooterComponent>(
            """{
                "stack":{"type":"stack","components":[]},
                "overrides":[{
                    "conditions":[{"type":"window_width_condition","operator":">=","value":700}],
                    "properties":{"layout":"split_trailing"}
                }]
            }""".trimIndent(),
        )
        assertThat(footer.layout).isNull()
        assertThat(footer.overrides.single().properties.layout).isEqualTo(StickyFooterComponent.Layout.SPLIT_TRAILING)
    }
}
