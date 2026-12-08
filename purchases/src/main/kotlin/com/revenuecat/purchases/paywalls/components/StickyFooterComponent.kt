package com.revenuecat.purchases.paywalls.components

import androidx.compose.runtime.Immutable
import com.revenuecat.purchases.InternalRevenueCatAPI
import com.revenuecat.purchases.common.debugLog
import com.revenuecat.purchases.paywalls.components.common.ComponentOverride
import com.revenuecat.purchases.utils.serializers.NullToEmptyListSerializer
import dev.drewhamilton.poko.Poko
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

@InternalRevenueCatAPI
@Poko
@Serializable
@SerialName("sticky_footer")
@Immutable
public class StickyFooterComponent(
    @get:JvmSynthetic
    public val stack: StackComponent,
    @get:JvmSynthetic
    public val layout: Layout? = null,
    @get:JvmSynthetic
    @Serializable(with = NullToEmptyListSerializer::class)
    public val overrides: List<ComponentOverride<PartialStickyFooterComponent>> = emptyList(),
) : PaywallComponent {
    public constructor(stack: StackComponent) : this(stack, layout = null, overrides = emptyList())

    @Serializable(with = FooterLayoutSerializer::class)
    public abstract class Layout private constructor(internal val serialValue: String) {
        public companion object {
            @JvmField
            public val NORMAL: Layout = object : Layout("normal") {}

            @JvmField
            public val SPLIT_LEADING: Layout = object : Layout("split_leading") {}

            @JvmField
            public val SPLIT_TRAILING: Layout = object : Layout("split_trailing") {}
        }
    }
}

@InternalRevenueCatAPI
@Poko
@Serializable
@Immutable
public class PartialStickyFooterComponent(
    @get:JvmSynthetic
    public val layout: StickyFooterComponent.Layout? = null,
) : PartialComponent

@OptIn(InternalRevenueCatAPI::class)
internal object FooterLayoutSerializer : KSerializer<StickyFooterComponent.Layout> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor(
        "com.revenuecat.purchases.paywalls.components.StickyFooterComponent.Layout",
        PrimitiveKind.STRING,
    )

    private val layoutsByValue = listOf(
        StickyFooterComponent.Layout.NORMAL,
        StickyFooterComponent.Layout.SPLIT_LEADING,
        StickyFooterComponent.Layout.SPLIT_TRAILING,
    ).associateBy { it.serialValue }

    override fun deserialize(decoder: Decoder): StickyFooterComponent.Layout {
        val value = decoder.decodeString()
        val layout = layoutsByValue[value]
        return if (layout != null) {
            layout
        } else {
            debugLog { "Unknown paywall footer layout '$value'. Falling back to 'normal'." }
            StickyFooterComponent.Layout.NORMAL
        }
    }

    override fun serialize(encoder: Encoder, value: StickyFooterComponent.Layout) {
        encoder.encodeString(value.serialValue)
    }
}
