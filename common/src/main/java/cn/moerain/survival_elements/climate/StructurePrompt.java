package cn.moerain.survival_elements.climate;

import cn.moerain.survival_elements.Survival_elements;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Sent to the client when a player enters a structure that can be registered. */
public record StructurePrompt(String key, int kind) implements CustomPacketPayload {
    public static final Type<StructurePrompt> TYPE = new Type<>(Survival_elements.id("structure_prompt"));
    public static final StreamCodec<RegistryFriendlyByteBuf, StructurePrompt> CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, StructurePrompt::key,
            ByteBufCodecs.VAR_INT, StructurePrompt::kind,
            StructurePrompt::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
