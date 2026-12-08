package cn.moerain.survival_elements.climate;

import cn.moerain.survival_elements.Survival_elements;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** The player's answer to a {@link StructurePrompt}. */
public record StructureResponse(String key, boolean accept) implements CustomPacketPayload {
    public static final Type<StructureResponse> TYPE = new Type<>(Survival_elements.id("structure_response"));
    public static final StreamCodec<RegistryFriendlyByteBuf, StructureResponse> CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, StructureResponse::key,
            ByteBufCodecs.BOOL, StructureResponse::accept,
            StructureResponse::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
