@file:OptIn(InternalRevenueCatAPI::class)

package com.revenuecat.purchases.common.workflows

import com.revenuecat.purchases.ColorAlias
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.paywalls.components.PackageComponent
import com.revenuecat.purchases.paywalls.components.common.Background
import com.revenuecat.purchases.paywalls.components.properties.Border
import com.revenuecat.purchases.paywalls.components.properties.ColorInfo
import com.revenuecat.purchases.paywalls.components.properties.ColorScheme
import com.revenuecat.purchases.paywalls.components.properties.Shadow
import org.assertj.core.api.Assertions.assertThat
import org.junit.Test

/**
 * `glass_effect` is an iOS-only stack property. This decodes a workflow through the production parser to show that
 * Android ignores it and keeps the stack's normal style.
 *
 * Without `glass_effect`, the screen's paywall passes `mafdet paywall validate`. The glass version adds
 * `glass_effect` to the package stack and to its selected override, and changes nothing else.
 */
internal class WorkflowGlassEffectDeserializationTest {

    @Test
    fun `Workflow with glass_effect decodes the same as without it`() {
        // Arrange
        val withGlass = workflowJson(
            glassEffect = """"glass_effect": { "style": "regular" },""",
            overrideGlassEffect = """"glass_effect": { "style": "clear" },""",
        )
        val withoutGlass = workflowJson(glassEffect = "", overrideGlassEffect = "")

        // Act
        val workflowWithGlass = WorkflowJsonParser.parsePublishedWorkflow(withGlass)
        val workflowWithoutGlass = WorkflowJsonParser.parsePublishedWorkflow(withoutGlass)

        // Assert
        assertThat(workflowWithGlass).isEqualTo(workflowWithoutGlass)
        val root = workflowWithGlass.screens.getValue("pw_glass").componentsConfig.base.stack
        val card = (root.components.first() as PackageComponent).stack
        assertThat(card.background)
            .isEqualTo(Background.Color(ColorScheme(light = ColorInfo.Alias(ColorAlias("primary")))))
        assertThat(card.border)
            .isEqualTo(Border(color = ColorScheme(light = ColorInfo.Alias(ColorAlias("secondary"))), width = 2.0))
        assertThat(card.shadow).isEqualTo(
            Shadow(color = ColorScheme(light = ColorInfo.Alias(ColorAlias("tertiary"))), radius = 8.0, x = 1.0, y = 2.0),
        )
        assertThat(card.overrides.single().properties.border)
            .isEqualTo(Border(color = ColorScheme(light = ColorInfo.Alias(ColorAlias("primary"))), width = 4.0))
    }

    @Suppress("LongMethod")
    private fun workflowJson(glassEffect: String, overrideGlassEffect: String): String = """
        {
          "id": "wf_glass",
          "display_name": "Glass",
          "initial_step_id": "paywall",
          "steps": {
            "paywall": { "id": "paywall", "type": "screen", "screen_id": "pw_glass" }
          },
          "screens": {
            "pw_glass": {
              "template_name": "components",
              "asset_base_url": "https://assets.pawwalls.com",
              "components_config": {
                "base": {
                  "background": {
                    "type": "color",
                    "value": { "light": { "type": "hex", "value": "#ffffffff" } }
                  },
                  "stack": {
                    "type": "stack",
                    "id": "root",
                    "size": { "width": { "type": "fill" }, "height": { "type": "fill" } },
                    "dimension": { "type": "vertical", "alignment": "center", "distribution": "start" },
                    "padding": { "top": 0, "bottom": 0, "leading": 0, "trailing": 0 },
                    "margin": { "top": 0, "bottom": 0, "leading": 0, "trailing": 0 },
                    "components": [
                      {
                        "type": "package",
                        "id": "pkg",
                        "package_id": "${'$'}rc_annual",
                        "is_selected_by_default": true,
                        "stack": {
                          "type": "stack",
                          "id": "card",
                          "name": "Card",
                          "components": [],
                          "size": { "width": { "type": "fill" }, "height": { "type": "fit" } },
                          "dimension": { "type": "vertical", "alignment": "center", "distribution": "start" },
                          "padding": { "top": 0, "bottom": 0, "leading": 0, "trailing": 0 },
                          "margin": { "top": 0, "bottom": 0, "leading": 0, "trailing": 0 },
                          "background": {
                            "type": "color",
                            "value": { "light": { "type": "alias", "value": "primary" } }
                          },
                          "border": {
                            "color": { "light": { "type": "alias", "value": "secondary" } },
                            "width": 2
                          },
                          "shadow": {
                            "color": { "light": { "type": "alias", "value": "tertiary" } },
                            "radius": 8,
                            "x": 1,
                            "y": 2
                          },
                          $glassEffect
                          "overrides": [
                            {
                              "conditions": [ { "type": "selected" } ],
                              "properties": {
                                $overrideGlassEffect
                                "border": {
                                  "color": { "light": { "type": "alias", "value": "primary" } },
                                  "width": 4
                                }
                              }
                            }
                          ]
                        }
                      },
                      {
                        "type": "purchase_button",
                        "id": "buy",
                        "method": { "type": "in_app_checkout" },
                        "stack": {
                          "type": "stack",
                          "id": "buy_stack",
                          "size": { "width": { "type": "fill" }, "height": { "type": "fit" } },
                          "dimension": { "type": "vertical", "alignment": "center", "distribution": "start" },
                          "padding": { "top": 0, "bottom": 0, "leading": 0, "trailing": 0 },
                          "margin": { "top": 0, "bottom": 0, "leading": 0, "trailing": 0 },
                          "components": [
                            {
                              "type": "text",
                              "id": "buy_text",
                              "text_lid": "buy_lid",
                              "font_weight": "regular",
                              "font_size": 16,
                              "horizontal_alignment": "center",
                              "color": { "light": { "type": "hex", "value": "#000000ff" } },
                              "size": { "width": { "type": "fit" }, "height": { "type": "fit" } },
                              "padding": { "top": 0, "bottom": 0, "leading": 0, "trailing": 0 },
                              "margin": { "top": 0, "bottom": 0, "leading": 0, "trailing": 0 }
                            }
                          ]
                        }
                      }
                    ]
                  }
                }
              },
              "components_localizations": { "en_US": { "buy_lid": "Continue" } },
              "default_locale": "en_US"
            }
          }
        }
    """.trimIndent()
}
