package cn.moerain.survival_elements.tree;

import cn.moerain.survival_elements.Survival_elements;
import cn.moerain.survival_elements.client.TreeShakeClient;
import cn.moerain.survival_elements.progress.ModProgress;
import dev.architectury.event.events.common.TickEvent;
import dev.architectury.networking.NetworkManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Entry point of the Falling Trees module. A tree is only started from
 * {@code Block.playerDestroy}, which vanilla calls exclusively when a player
 * breaks a block. Explosions, pistons, world generation and commands therefore
 * cannot fell a tree.
 */
public final class FallingTrees {
    /** Registered by data/survival_elements/damage_type/tree_crush.json. */
    public static final ResourceKey<DamageType> TREE_CRUSH = ResourceKey.create(Registries.DAMAGE_TYPE,
            Survival_elements.id("tree_crush"));

    private static final List<TreeFall> ACTIVE = new ArrayList<>();

    private FallingTrees() {
    }

    public static void init() {
        TickEvent.SERVER_LEVEL_POST.register(FallingTrees::tick);
        NetworkManager.registerS2C(TreeShake.TYPE, TreeShake.CODEC, (payload, context) ->
                context.queue(() -> TreeShakeClient.accept(payload.intensity(), payload.duration())));
    }

    /**
     * Called after the bottom log has been removed. Everything here is defensive:
     * an unrecognised block or an odd shape simply means the tree stays vanilla.
     */
    public static void onPlayerDestroy(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState state,
                                       ItemStack tool) {
        if (!FallingTreesConfig.enabled() || !player.isAlive() || player.isSpectator()) {
            return;
        }
        // Sneaking is the explicit "I just want this one block" gesture used by
        // players who are shaping a build out of natural logs.
        if (FallingTreesConfig.sneakDisables() && player.isShiftKeyDown()) {
            return;
        }
        TreeShape shape = TreeDetector.detect(level, pos, state);
        if (shape == null) {
            return;
        }
        ModProgress.award(player, ModProgress.FALLING_TREE);
        Vec3 direction = shape.type().leans() && shape.lean().lengthSqr() > 0.0
                ? shape.lean() : horizontalLook(player);
        start(level, shape, player, tool, direction, 0, 0);
    }

    static void startChain(ServerLevel level, TreeShape shape, @Nullable ServerPlayer owner, ItemStack tool,
                           Vec3 direction, int chainDepth) {
        // A short pause makes the second tree fall after the first one lands,
        // which looks like a genuine chain reaction instead of a clone.
        int delay = 8 + level.getRandom().nextInt(10);
        start(level, shape, owner, tool, direction, delay, chainDepth);
    }

    /** Sends a short camera shake to every nearby client. */
    public static void sendShake(ServerLevel level, Vec3 at, float intensity, int duration) {
        TreeShake payload = new TreeShake(intensity, duration);
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(at) <= 64.0 * 64.0 && NetworkManager.canPlayerReceive(player, TreeShake.TYPE)) {
                NetworkManager.sendToPlayer(player, payload);
            }
        }
    }

    private static void start(ServerLevel level, TreeShape shape, @Nullable ServerPlayer owner, ItemStack tool,
                              Vec3 direction, int delay, int chainDepth) {
        try {
            ACTIVE.add(new TreeFall(level, shape, owner, tool, direction, delay, chainDepth));
        } catch (RuntimeException error) {
            Survival_elements.LOGGER.error("Could not start falling tree at {}", shape.base(), error);
        }
    }

    private static void tick(ServerLevel level) {
        if (ACTIVE.isEmpty()) {
            return;
        }
        // A chain reaction adds another fall from inside TreeFall#tick, so iterate
        // over a snapshot and remove by identity instead of using an iterator.
        for (TreeFall fall : List.copyOf(ACTIVE)) {
            if (fall.level() != level) {
                continue;
            }
            try {
                if (fall.tick()) {
                    ACTIVE.remove(fall);
                }
            } catch (RuntimeException error) {
                Survival_elements.LOGGER.error("Falling tree at {} failed", fall.base(), error);
                fall.discard();
                ACTIVE.remove(fall);
            }
        }
    }

    private static Vec3 horizontalLook(ServerPlayer player) {
        Vec3 look = player.getLookAngle();
        Vec3 horizontal = new Vec3(look.x, 0.0, look.z);
        return horizontal.lengthSqr() < 1.0E-6 ? new Vec3(0.0, 0.0, 1.0) : horizontal.normalize();
    }
}
