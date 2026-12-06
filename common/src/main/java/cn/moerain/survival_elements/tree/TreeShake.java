package cn.moerain.survival_elements.tree;

import cn.moerain.survival_elements.Survival_elements;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sent by the server when a tree lands. The client turns the intensity into a
 * short camera shake; the packet carries no positions so it cannot be used to
 * leak anything or to move a player.
 */
public record TreeShake(float intensity, int duration) implements CustomPacketPayload {
    public static final Type<TreeShake> TYPE = new Type<>(Survival_elements.id("tree_shake"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TreeShake> CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, TreeShake::intensity,
            ByteBufCodecs.VAR_INT, TreeShake::duration,
            TreeShake::new);

    public TreeShake {
        intensity = Float.isFinite(intensity) ? Math.clamp(intensity, 0.0f, 1.5f) : 0.0f;
        duration = Math.clamp(duration, 0, 60);
    }

    @Override
    public Type<TreeShake> type() {
        return TYPE;
    }
}
