package cn.moerain.survival_elements.climate;

import cn.moerain.survival_elements.Survival_elements;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Tells the client to draw the short blue draft vignette after a gust. */
public record StructureDraft() implements CustomPacketPayload {
    public static final Type<StructureDraft> TYPE = new Type<>(Survival_elements.id("structure_draft"));
    public static final StreamCodec<RegistryFriendlyByteBuf, StructureDraft> CODEC =
            StreamCodec.unit(new StructureDraft());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
