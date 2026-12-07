package cn.moerain.survival_elements.climate;

import cn.moerain.survival_elements.Survival_elements;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Server-to-client notice shown as a vanilla system toast. */
public record ClimateNotice(Component title, Component message) implements CustomPacketPayload {
    public static final Type<ClimateNotice> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(Survival_elements.MOD_ID, "climate_notice"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ClimateNotice> CODEC = StreamCodec.composite(
            ComponentSerialization.STREAM_CODEC, ClimateNotice::title,
            ComponentSerialization.STREAM_CODEC, ClimateNotice::message,
            ClimateNotice::new);

    @Override
    public Type<ClimateNotice> type() {
        return TYPE;
    }
}
