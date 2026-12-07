package cn.moerain.survival_elements.climate;

import cn.moerain.survival_elements.addon.AddonRegistry;
import cn.moerain.survival_elements.api.SurvivalElementsApi.BiomeEffect;
import cn.moerain.survival_elements.api.SurvivalElementsApi.HeatSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Map;

record ClimateEnvironment(float airExposure, float nearbyHeat, Biome.Precipitation precipitation,
                          boolean arid, boolean inWater, float humidityOffset) {
    private static final float COMFORTABLE_BIOME_TEMPERATURE = 0.8f;
    private static final int HEAT_RADIUS = 4;
    private static final int DAY_LENGTH = 24_000;

    static ClimateEnvironment sample(ServerPlayer player, ServerLevel level, boolean iceCellar) {
        BlockPos head = BlockPos.containing(player.getEyePosition());
        var biomeHolder = level.getBiome(head);
        Biome biome = biomeHolder.value();
        BiomeEffect effect = biomeHolder.unwrapKey().map(key -> AddonRegistry.biomeEffect(key.identifier()))
                .orElse(BiomeEffect.NONE);
        Biome.Precipitation precipitation = level.precipitationAt(head);
        float exposure = biome.getBaseTemperature() - COMFORTABLE_BIOME_TEMPERATURE;

        if (level.dimensionType().hasSkyLight()) {
            int altitude = head.getY() - level.getSeaLevel() - 16;
            exposure -= Math.clamp(altitude * 0.005f, 0.0f, 0.50f);

            boolean covered = head.getY() < level.getHeight(Heightmap.Types.MOTION_BLOCKING, head.getX(), head.getZ());
            if (covered) {
                exposure *= 0.60f;
            } else if (level.dimensionType().defaultClock().isPresent()) {
                long timeOfDay = Math.floorMod(level.getDefaultClockTime(), DAY_LENGTH);
                float daylight = (float) Math.cos((timeOfDay - 6_000) * Math.TAU / DAY_LENGTH);
                exposure += daylight * (exposure > 0.0f ? 0.24f : 0.18f);
            }
        }

        if (precipitation != Biome.Precipitation.NONE) {
            exposure -= level.isThundering() ? 0.20f : 0.12f;
        }
        if (iceCellar) {
            // A sealed room with enough ice or snow acts as a strong, sustained cold source.
            // The cap keeps it cooling even when the surrounding biome is hot.
            exposure = Math.min(exposure - 0.90f, -0.70f);
        }
        return new ClimateEnvironment(exposure + effect.temperatureOffset(), nearbyHeat(player, level), precipitation,
                !biome.hasPrecipitation(), player.isInWater(), effect.humidityPerSecond() / 100.0f);
    }

    private static float nearbyHeat(ServerPlayer player, ServerLevel level) {
        Vec3 torso = player.position().add(0, player.getBbHeight() * 0.5, 0);
        BlockPos center = BlockPos.containing(torso);
        float strongest = 0.0f;
        Map<Identifier, HeatSource> extraSources = AddonRegistry.heatSources();

        // Use the strongest visible source so more blocks cannot stack unlimited heat.
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-HEAT_RADIUS, -HEAT_RADIUS, -HEAT_RADIUS),
                center.offset(HEAT_RADIUS, HEAT_RADIUS, HEAT_RADIUS))) {
            double distanceSquared = pos.distToCenterSqr(torso);
            if (distanceSquared > HEAT_RADIUS * HEAT_RADIUS || level.isOutsideBuildHeight(pos)) {
                continue;
            }
            LevelChunk chunk = level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(pos.getX()),
                    SectionPos.blockToSectionCoord(pos.getZ()));
            if (chunk == null) {
                continue;
            }

            float strength = heatStrength(chunk.getBlockState(pos), extraSources);
            if (strength <= strongest) {
                continue;
            }
            float falloff = (float) Math.min(1.0, (HEAT_RADIUS - Math.sqrt(distanceSquared)) / (HEAT_RADIUS - 1));
            float heat = strength * falloff;
            if (heat > strongest && canFeelHeat(level, player, torso, center, pos)) {
                strongest = heat;
            }
        }
        return strongest;
    }

    private static float heatStrength(BlockState state, Map<Identifier, HeatSource> extraSources) {
        if (!extraSources.isEmpty()) {
            HeatSource source = extraSources.get(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
            if (source != null) {
                return !source.litOnly() || state.getOptionalValue(BlockStateProperties.LIT).orElse(false)
                        ? source.strength() : 0.0f;
            }
        }
        if (state.is(BlockTags.CAMPFIRES) || state.getBlock() instanceof AbstractFurnaceBlock) {
            if (!state.getOptionalValue(BlockStateProperties.LIT).orElse(false)) {
                return 0.0f;
            }
            return state.is(BlockTags.CAMPFIRES) ? 0.82f : 0.68f;
        }
        if (state.is(BlockTags.FIRE)) {
            return 0.90f;
        }
        return state.getFluidState().is(FluidTags.LAVA) ? 1.15f : 0.0f;
    }

    private static boolean canFeelHeat(ServerLevel level, ServerPlayer player, Vec3 torso, BlockPos center, BlockPos source) {
        if (!level.hasChunksAt(center, source)) {
            return false;
        }
        BlockHitResult hit = level.clip(new ClipContext(torso, Vec3.atCenterOf(source), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(source);
    }
}
