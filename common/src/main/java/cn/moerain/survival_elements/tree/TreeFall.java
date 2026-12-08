package cn.moerain.survival_elements.tree;

import cn.moerain.survival_elements.Survival_elements;
import cn.moerain.survival_elements.climate.ClimateSystem;
import cn.moerain.survival_elements.mixin.BlockDisplayInvoker;
import cn.moerain.survival_elements.mixin.DisplayInvoker;
import cn.moerain.survival_elements.sanity.SanitySystem;
import com.mojang.math.Transformation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * One rigid tree body. The trunk pivots around its stump, the canopy is carried
 * along, and the real blocks are removed while cheap BlockDisplay entities make
 * the motion visible. When the body reaches the ground the stored loot is
 * spawned, nearby entities are crushed and the tree may knock over a neighbour.
 */
final class TreeFall {
    private static final float HALF_PI = (float) (Math.PI / 2.0);
    private static final Vector3f UNIT_SCALE = new Vector3f(1.0f, 1.0f, 1.0f);
    private static final Quaternionf NO_ROTATION = new Quaternionf();

    private final ServerLevel level;
    private final TreeShape shape;
    private final @Nullable ServerPlayer owner;
    private final ItemStack tool;
    private final Vec3 pivot;
    private final Vec3 direction;
    private final double axisX;
    private final double axisZ;
    private final int tiltTicks;
    private final float acceleration;
    private final float maxTilt;
    private final boolean wet;
    private final int chainDepth;

    private final List<DisplayPart> parts = new ArrayList<>();
    private final List<BlockDrop> drops = new ArrayList<>();
    private final Map<BlockPos, BlockState> states = new HashMap<>();

    private int delay;
    private int age;
    private boolean falling;
    private float angle;
    private float velocity;

    TreeFall(ServerLevel level, TreeShape shape, @Nullable ServerPlayer owner, ItemStack tool,
             Vec3 direction, int delay, int chainDepth) {
        this.level = level;
        this.shape = shape;
        this.owner = owner;
        this.tool = tool == null || tool.isEmpty() ? ItemStack.EMPTY : tool.copy();
        this.direction = normalizeHorizontal(direction);
        this.axisX = this.direction.z;
        this.axisZ = -this.direction.x;
        this.pivot = shape.pivot();
        this.delay = delay;
        this.chainDepth = chainDepth;

        float speed = owner == null ? 3.0f : Math.max(1.0f, owner.getDestroySpeed(shape.baseState()));
        float speedScale = Math.clamp(5.0f / (speed + 2.0f), 0.55f, 1.40f);
        int baseTilt = shape.type().tiltTicks()
                + Math.round(Math.min(30.0f, shape.logCount() * 0.30f))
                + Math.max(0, shape.height() - 10) * 2;
        this.tiltTicks = Math.max(12, Math.round(baseTilt * speedScale));
        this.acceleration = shape.type().acceleration();
        this.maxTilt = (float) Math.toRadians(switch (shape.type()) {
            case DARK_OAK -> 9.0;
            case JUNGLE -> 10.0;
            case ACACIA -> 15.0;
            default -> 13.0;
        });
        this.wet = FallingTreesConfig.wetWood() && level.isRaining()
                && level.getBiome(shape.base()).value().hasPrecipitation();

        collectBlocks();
        collectDrops();
        spawnDisplays();
        removeBlocks();
    }

    ServerLevel level() {
        return level;
    }

    BlockPos base() {
        return shape.base();
    }

    /** Tears down in-flight displays without spawning loot, used on hard failures. */
    void discard() {
        for (DisplayPart part : parts) {
            part.display.discard();
        }
        parts.clear();
        drops.clear();
    }

    private void collectBlocks() {
        for (BlockPos pos : shape.logs()) {
            states.put(pos, pos.equals(shape.base()) ? shape.baseState() : level.getBlockState(pos));
        }
        for (BlockPos pos : shape.leaves()) {
            states.put(pos, level.getBlockState(pos));
        }
    }

    private void collectDrops() {
        if (!level.getGameRules().get(GameRules.BLOCK_DROPS)) {
            return;
        }
        for (BlockPos pos : shape.logs()) {
            if (pos.equals(shape.base())) {
                // Vanilla already spawned the bottom log's drop when the player
                // broke it; only the rest of the tree is handled here.
                continue;
            }
            addDrop(pos, true);
        }
        for (BlockPos pos : shape.leaves()) {
            addDrop(pos, false);
        }
    }

    private void addDrop(BlockPos pos, boolean log) {
        BlockState state = states.get(pos);
        List<ItemStack> items = new ArrayList<>(Block.getDrops(state, level, pos, level.getBlockEntity(pos),
                owner, tool));
        if (log && wet) {
            for (ItemStack stack : items) {
                TreeContent.markWet(stack);
            }
        }
        if (!items.isEmpty()) {
            drops.add(new BlockDrop(pos, items));
        }
    }

    private void spawnDisplays() {
        for (BlockPos pos : shape.logs()) {
            addDisplay(pos);
        }

        List<BlockPos> leaves = new ArrayList<>();
        for (BlockPos pos : shape.leaves()) {
            if (isExposedLeaf(pos)) {
                leaves.add(pos);
            }
        }
        int budget = Math.clamp(320 - shape.logCount(), 40, 220);
        if (leaves.size() > budget) {
            double step = leaves.size() / (double) budget;
            List<BlockPos> sampled = new ArrayList<>(budget);
            for (int i = 0; i < budget; i++) {
                sampled.add(leaves.get((int) (i * step)));
            }
            leaves = sampled;
        }
        for (BlockPos pos : leaves) {
            addDisplay(pos);
        }
    }

    private boolean isExposedLeaf(BlockPos pos) {
        for (Direction direction : Direction.values()) {
            if (!shape.leaves().contains(pos.relative(direction))) {
                return true;
            }
        }
        return false;
    }

    private void addDisplay(BlockPos pos) {
        BlockState state = states.get(pos);
        if (state == null) {
            return;
        }
        Vec3 center = Vec3.atCenterOf(pos);
        Display.BlockDisplay display = new Display.BlockDisplay(EntityTypes.BLOCK_DISPLAY, level);
        ((BlockDisplayInvoker) display).survivalElements$setBlockState(state);
        ((DisplayInvoker) display).survivalElements$setTransformation(Transformation.IDENTITY);
        ((DisplayInvoker) display).survivalElements$setTransformationInterpolationDuration(1);
        display.setPos(center.x, center.y, center.z);
        display.setNoGravity(true);
        display.setSilent(true);
        if (level.addFreshEntity(display)) {
            parts.add(new DisplayPart(display, center.subtract(pivot)));
        } else {
            display.discard();
        }
    }

    private void removeBlocks() {
        for (BlockPos pos : shape.logs()) {
            if (!pos.equals(shape.base())) {
                level.removeBlock(pos, false);
            }
        }
        for (BlockPos pos : shape.leaves()) {
            level.removeBlock(pos, false);
        }
    }

    /** @return true once the whole animation is finished and the fall can be dropped. */
    boolean tick() {
        if (delay > 0) {
            delay--;
            if (delay == 0) {
                playTiltSound(0.9f);
            }
            return false;
        }

        age++;
        if (!falling) {
            if (age <= tiltTicks) {
                float progress = age / (float) tiltTicks;
                angle = maxTilt * progress * progress * (3.0f - 2.0f * progress);
                if (age % 8 == 0) {
                    playTiltSound(0.75f + Math.min(0.35f, shape.height() * 0.01f));
                }
                if (age % 10 == 0) {
                    dust(2);
                }
                if (shape.type() == TreeType.CHERRY && age % 5 == 0) {
                    petals(3);
                }
                updateDisplays();
                return false;
            }
            falling = true;
            velocity = 0.035f;
        }

        angle += velocity;
        velocity *= acceleration;
        if (angle >= HALF_PI) {
            angle = HALF_PI;
            updateDisplays();
            impact();
            return true;
        }
        updateDisplays();
        if (age % 4 == 0) {
            dust(1);
        }
        if (shape.type() == TreeType.CHERRY && age % 3 == 0) {
            petals(4);
        }
        return false;
    }

    private void updateDisplays() {
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        Quaternionf rotation = new Quaternionf().rotateAxis(angle, (float) axisX, 0.0f, (float) axisZ);
        Transformation transformation = new Transformation(new Vector3f(), rotation, UNIT_SCALE, NO_ROTATION);

        for (DisplayPart part : parts) {
            Vec3 rotated = rotate(part.offset, cos, sin);
            part.display.setPos(pivot.x + rotated.x, pivot.y + rotated.y, pivot.z + rotated.z);
            ((DisplayInvoker) part.display).survivalElements$setTransformation(transformation);
        }
    }

    private Vec3 rotate(Vec3 value, double cos, double sin) {
        double dot = axisX * value.x + axisZ * value.z;
        double crossX = -axisZ * value.y;
        double crossY = axisZ * value.x - axisX * value.z;
        double crossZ = axisX * value.y;
        double oneMinusCos = 1.0 - cos;
        return new Vec3(
                value.x * cos + crossX * sin + axisX * dot * oneMinusCos,
                value.y * cos + crossY * sin,
                value.z * cos + crossZ * sin + axisZ * dot * oneMinusCos);
    }

    private void playTiltSound(float volume) {
        Vec3 at = pivot.add(0.0, Math.min(4.0, 1.0 + shape.height() * 0.18), 0.0);
        level.playSound(null, at.x, at.y, at.z, shape.type().tiltSound(), SoundSource.BLOCKS,
                volume, 0.55f + level.getRandom().nextFloat() * 0.12f);
        if (age % 24 == 0) {
            level.playSound(null, at.x, at.y, at.z, shape.type().crackSound(), SoundSource.BLOCKS,
                    volume * 0.8f, 0.48f);
        }
    }

    private void dust(int count) {
        double along = Math.min(shape.height() * 0.6, 3.0 + age * 0.25);
        Vec3 at = pivot.add(direction.x * along, 0.2, direction.z * along);
        level.sendParticles(ParticleTypes.POOF, at.x, at.y, at.z, count, 0.35, 0.1, 0.35, 0.01);
    }

    private void petals(int count) {
        Vec3 at = pivot.add(direction.x * shape.height() * 0.7, shape.height() * 0.25,
                direction.z * shape.height() * 0.7);
        level.sendParticles(ParticleTypes.CHERRY_LEAVES, at.x, at.y, at.z, count, 1.2, 1.4, 1.2, 0.02);
    }

    private void impact() {
        try {
            playImpactSound();
            impactParticles();
            dropLoot();
            crushEntities();
            crushPlants();
            applySurvivalEffects();
            chainReaction();
        } catch (Throwable error) {
            Survival_elements.LOGGER.error("Falling tree impact failed at {}", shape.base(), error);
        } finally {
            for (DisplayPart part : parts) {
                part.display.discard();
            }
            parts.clear();
        }
        // A cosmetic network packet must never be able to take the loot with it.
        try {
            FallingTrees.sendShake(level, pivot, shape.giant() ? 0.55f : 0.22f, shape.giant() ? 22 : 14);
        } catch (RuntimeException error) {
            Survival_elements.LOGGER.warn("Could not send falling tree shake at {}", shape.base(), error);
        }
    }

    private void playImpactSound() {
        Vec3 at = pivot.add(direction.x * Math.min(shape.height(), 8) * 0.5, 0.4,
                direction.z * Math.min(shape.height(), 8) * 0.5);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.WOOD.breakSound().orElseThrow().value(),
                SoundSource.BLOCKS, shape.giant() ? 2.0f : 1.3f, 0.45f);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GRAVEL.breakSound().orElseThrow().value(),
                SoundSource.BLOCKS, shape.giant() ? 1.5f : 0.9f, 0.65f);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.WOOD.fallSound().orElseThrow().value(),
                SoundSource.BLOCKS, shape.giant() ? 1.6f : 0.9f, 0.55f);
        if (shape.giant()) {
            level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(),
                    SoundSource.BLOCKS, 0.65f, 0.55f);
        }
    }

    private void impactParticles() {
        for (int i = 1; i <= shape.height() + 1; i++) {
            if (i % 2 == 0) {
                continue;
            }
            Vec3 at = pivot.add(direction.x * i, 0.25, direction.z * i);
            level.sendParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, shape.giant() ? 4 : 2,
                    0.45, 0.15, 0.45, 0.02);
            level.sendParticles(ParticleTypes.POOF, at.x, at.y + 0.2, at.z, shape.giant() ? 3 : 1,
                    0.5, 0.2, 0.5, 0.01);
        }
        if (shape.type() == TreeType.CHERRY) {
            Vec3 at = pivot.add(direction.x * shape.height() * 0.65, 0.8, direction.z * shape.height() * 0.65);
            level.sendParticles(ParticleTypes.CHERRY_LEAVES, at.x, at.y, at.z, shape.giant() ? 80 : 45,
                    2.5, 1.8, 2.5, 0.03);
        }
    }

    private void dropLoot() {
        for (BlockDrop drop : drops) {
            Vec3 end = finalCenter(drop.pos());
            int x = (int) Math.floor(end.x);
            int z = (int) Math.floor(end.z);
            int y = Math.max((int) Math.floor(end.y),
                    level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z));
            BlockPos at = new BlockPos(x, y, z);
            for (ItemStack stack : drop.items()) {
                Block.popResource(level, at, stack);
            }
        }
        drops.clear();
    }

    private Vec3 finalCenter(BlockPos pos) {
        Vec3 offset = Vec3.atCenterOf(pos).subtract(pivot);
        return pivot.add(rotate(offset, Math.cos(HALF_PI), Math.sin(HALF_PI)));
    }

    private void crushEntities() {
        if (!FallingTreesConfig.crushDamage() || shape.height() <= 6 && shape.logCount() <= 8) {
            return;
        }

        double length = shape.height();
        Vec3 tip = pivot.add(direction.x * length, 0.0, direction.z * length);
        double width = 1.05 + (shape.type().thick() ? 0.85 : 0.0) + (shape.giant() ? 0.30 : 0.0);
        AABB area = new AABB(
                Math.min(pivot.x, tip.x) - width - 1.0, pivot.y - 2.5, Math.min(pivot.z, tip.z) - width - 1.0,
                Math.max(pivot.x, tip.x) + width + 1.0, pivot.y + 4.5, Math.max(pivot.z, tip.z) + width + 1.0);
        float amount = (float) (2.5 + shape.height() * 0.40 + shape.logCount() * 0.03);
        amount *= shape.type().crushScale();
        if (shape.giant()) {
            amount *= 1.3f;
        }
        amount = Math.clamp(amount, 3.0f, 18.0f);

        DamageSource source = new DamageSource(level.registryAccess()
                .lookupOrThrow(Registries.DAMAGE_TYPE)
                .getOrThrow(FallingTrees.TREE_CRUSH));
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, area,
                entity -> entity.isAlive() && !entity.isSpectator())) {
            double t = Math.clamp(
                    (entity.getX() - pivot.x) * direction.x + (entity.getZ() - pivot.z) * direction.z,
                    0.0, length);
            double x = pivot.x + direction.x * t;
            double z = pivot.z + direction.z * t;
            double dx = entity.getX() - x;
            double dz = entity.getZ() - z;
            if (dx * dx + dz * dz > width * width || entity.getY() > pivot.y + 2.5) {
                continue;
            }
            if (entity.hurtServer(level, source, amount)) {
                entity.knockback(0.7, direction.x, direction.z, source, amount);
            }
        }
    }

    private void crushPlants() {
        if (!shape.giant()) {
            return;
        }
        Set<BlockPos> handled = new HashSet<>();
        for (int i = 1; i <= shape.height() + 2; i++) {
            Vec3 at = pivot.add(direction.x * i, 0.0, direction.z * i);
            int x = (int) Math.floor(at.x);
            int z = (int) Math.floor(at.z);
            for (int dy = 0; dy <= 2; dy++) {
                BlockPos pos = new BlockPos(x, (int) Math.floor(pivot.y) + dy, z);
                if (!handled.add(pos)) {
                    continue;
                }
                BlockState state = level.getBlockState(pos);
                if (!isCrushablePlant(state)) {
                    continue;
                }
                List<ItemStack> items = Block.getDrops(state, level, pos, level.getBlockEntity(pos), owner, tool);
                level.removeBlock(pos, false);
                for (ItemStack stack : items) {
                    Block.popResource(level, pos, stack);
                }
            }
        }
    }

    private static boolean isCrushablePlant(BlockState state) {
        return state.is(BlockTags.FLOWERS) || state.is(BlockTags.SAPLINGS) || state.is(BlockTags.CROPS)
                || state.is(BlockTags.REPLACEABLE_BY_TREES)
                || state.is(Blocks.SHORT_GRASS) || state.is(Blocks.TALL_GRASS)
                || state.is(Blocks.FERN) || state.is(Blocks.LARGE_FERN) || state.is(Blocks.DEAD_BUSH);
    }

    private void applySurvivalEffects() {
        if (owner == null || !owner.isAlive() || owner.level() != level) {
            return;
        }
        var biome = level.getBiome(shape.base());
        if (level.isDarkOutside() && biome.is(BiomeTags.IS_FOREST)) {
            SanitySystem.addSanity(owner, -1.2f - shape.height() * 0.02f);
            SanitySystem.sync(owner);
        }
        if (biome.value().getBaseTemperature() < 0.3f) {
            ClimateSystem.warm(owner, shape.giant() ? 0.6f : 0.35f);
        }
    }

    private void chainReaction() {
        if (!FallingTreesConfig.chainReactions() || chainDepth >= 2) {
            return;
        }
        double length = shape.height() + 1.0;
        Vec3 tip = pivot.add(direction.x * length, 0.0, direction.z * length);
        int baseY = (int) Math.floor(pivot.y);

        for (int dy = 0; dy <= 7; dy++) {
            for (int dx = -4; dx <= 4; dx++) {
                for (int dz = -4; dz <= 4; dz++) {
                    BlockPos pos = new BlockPos((int) Math.floor(tip.x) + dx, baseY + dy,
                            (int) Math.floor(tip.z) + dz);
                    BlockState state = level.getBlockState(pos);
                    if (!TreeDetector.isNaturalLog(state)) {
                        continue;
                    }
                    BlockPos base = pos;
                    while (TreeDetector.isNaturalLog(level.getBlockState(base.below()))) {
                        base = base.below();
                    }
                    if (shape.logs().contains(base)
                            || !TreeDetector.isNaturalGround(level.getBlockState(base.below()))) {
                        continue;
                    }
                    TreeShape other = TreeDetector.detect(level, base, level.getBlockState(base));
                    if (other == null) {
                        continue;
                    }
                    FallingTrees.startChain(level, other, owner, tool, direction, chainDepth + 1);
                    return;
                }
            }
        }
    }

    private static Vec3 normalizeHorizontal(Vec3 value) {
        Vec3 horizontal = new Vec3(value.x, 0.0, value.z);
        return horizontal.lengthSqr() < 1.0E-6 ? new Vec3(0.0, 0.0, 1.0) : horizontal.normalize();
    }

    private record DisplayPart(Display.BlockDisplay display, Vec3 offset) {
    }

    private record BlockDrop(BlockPos pos, List<ItemStack> items) {
    }
}
