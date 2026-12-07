package cn.moerain.survival_elements.client;

import cn.moerain.survival_elements.climate.ClimateState;
import cn.moerain.survival_elements.climate.PlayerClimate;
import cn.moerain.survival_elements.sanity.SanityStage;
import cn.moerain.survival_elements.sanity.SanitySystem;
import dev.architectury.event.events.client.ClientTickEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

public final class SanityEffects {
    private static final int DISTURBANCE_TICKS = 44;
    private static final int WIND_TICKS = 26;
    private static final RandomSource RANDOM = RandomSource.create();
    private static final Map<Long, Boolean> KNOWN_DOORS = new HashMap<>();

    private static @Nullable LocalPlayer lastPlayer;
    private static SanityStage lastStage = SanityStage.LUCID;
    private static int soundDelay;
    private static int visualDelay;
    private static int disturbance;
    private static int windTicks;
    private static int windCooldown;
    private static int doorScanDelay;

    private SanityEffects() {
    }

    public static void init() {
        ClientTickEvent.CLIENT_POST.register(SanityEffects::tick);
    }

    private static void tick(Minecraft minecraft) {
        LocalPlayer player = ClimateHud.visiblePlayer();
        if (player == null) {
            reset();
            return;
        }
        tickSanity(minecraft, player);
        tickCellarWind(player);
    }

    private static void tickSanity(Minecraft minecraft, LocalPlayer player) {
        if (!HudConfig.sanityEffects()) {
            lastPlayer = null;
            disturbance = 0;
            return;
        }
        if (!SanitySystem.state(player).isSynced()) {
            lastPlayer = null;
            disturbance = 0;
            return;
        }
        SanityStage stage = SanityStage.at(SanitySystem.state(player).value());
        if (lastPlayer != player || stage != lastStage) {
            lastPlayer = player;
            lastStage = stage;
            soundDelay = delay(stage, 12, 25);
            visualDelay = delay(stage, 12, 24);
            disturbance = 0;
        }
        if (minecraft.isPaused() || minecraft.gui.screen() != null) {
            return;
        }
        if (stage.ordinal() >= SanityStage.UNEASY.ordinal() && --soundDelay <= 0) {
            var sound = stage == SanityStage.DERANGED && RANDOM.nextBoolean() ? SoundEvents.SOUL_ESCAPE : SoundEvents.AMBIENT_CAVE;
            player.playSound(sound.value(), 0.29f, 0.88f + RANDOM.nextFloat() * 0.22f);
            soundDelay = delay(stage, 15, 35);
        }
        if (disturbance > 0) {
            disturbance--;
        }
        if (stage.ordinal() >= SanityStage.AFRAID.ordinal() && --visualDelay <= 0) {
            visualDelay = delay(stage, 13, 27);
            if (minecraft.options.screenEffectScale().get() > 0) {
                disturbance = DISTURBANCE_TICKS;
                if (stage == SanityStage.DERANGED) {
                    var apparition = player.getEyePosition().add(player.getLookAngle().scale(2.3));
                    for (int i = 0; i < 4; i++) {
                        player.level().addParticle(ParticleTypes.SOUL, apparition.x + RANDOM.nextGaussian() * 0.32,
                                apparition.y - 0.5 + RANDOM.nextDouble(), apparition.z + RANDOM.nextGaussian() * 0.32,
                                0, 0.01, 0);
                    }
                }
            }
        }
    }

    /**
     * A draft rolls out when the player opens a door in a cellar or other covered space.
     * The scan is cheap (a few block lookups twice a second) and only compares door
     * states, so it does not affect normal play.
     */
    private static void tickCellarWind(LocalPlayer player) {
        if (windTicks > 0) {
            windTicks--;
        }
        if (!HudConfig.cellarWind()) {
            if (!KNOWN_DOORS.isEmpty()) {
                KNOWN_DOORS.clear();
            }
            return;
        }
        if (windCooldown > 0) {
            windCooldown--;
        }
        if (--doorScanDelay > 0) {
            return;
        }
        doorScanDelay = 10;

        BlockPos origin = player.blockPosition();
        boolean draft = false;
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-8, -5, -8), origin.offset(8, 5, 8))) {
            BlockState state = player.level().getBlockState(pos);
            boolean open;
            if (state.getBlock() instanceof DoorBlock) {
                open = state.getValue(DoorBlock.OPEN);
            } else if (state.getBlock() instanceof TrapDoorBlock) {
                open = state.getValue(TrapDoorBlock.OPEN);
            } else {
                continue;
            }
            Boolean previous = KNOWN_DOORS.put(pos.asLong(), open);
            if (open && previous != null && !previous
                    && !player.level().canSeeSky(pos)
                    && player.distanceToSqr(Vec3.atCenterOf(pos)) < 25.0) {
                draft = true;
            }
        }
        Iterator<Map.Entry<Long, Boolean>> doors = KNOWN_DOORS.entrySet().iterator();
        while (doors.hasNext()) {
            BlockPos pos = BlockPos.of(doors.next().getKey());
            if (pos.distSqr(origin) > 256) {
                doors.remove();
            }
        }
        if (draft && windCooldown == 0) {
            player.playSound(SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 0.45f, 0.68f);
            windTicks = WIND_TICKS;
            windCooldown = 50;
        }
    }

    private static void reset() {
        lastPlayer = null;
        disturbance = 0;
        windTicks = 0;
    }

    private static int delay(SanityStage stage, int minSeconds, int maxSeconds) {
        int ticks = 20 * (minSeconds + RANDOM.nextInt(maxSeconds - minSeconds + 1));
        return stage == SanityStage.DERANGED ? ticks * 2 / 3 : ticks;
    }

    public static void extract(GuiGraphicsExtractor graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.gui.screen() != null || ClimateHud.visiblePlayer() == null) {
            return;
        }
        float scale = minecraft.options.screenEffectScale().get().floatValue();
        if (scale <= 0) {
            return;
        }
        if (HudConfig.sanityEffects() && disturbance > 0 && ClimateHud.visiblePlayer() == lastPlayer) {
            double fade = Math.sin(Math.PI * disturbance / DISTURBANCE_TICKS);
            int alpha = (int) ((lastStage == SanityStage.DERANGED ? 80 : 48) * fade * scale);
            int color = 0x00221636 | (alpha << 24);
            drawEdges(graphics, color);
        }
        if (windTicks > 0) {
            double fade = Math.sin(Math.PI * windTicks / WIND_TICKS);
            int alpha = (int) (26 * fade * scale);
            drawEdges(graphics, 0x003B659C | (alpha << 24));
        }
        extractClimate(graphics, scale);
    }

    private static void extractClimate(GuiGraphicsExtractor graphics, float scale) {
        LocalPlayer player = ClimateHud.visiblePlayer();
        if (player == null) {
            return;
        }
        ClimateState climate = ((PlayerClimate) player).survivalElements$getClimate();
        if (climate == null) {
            return;
        }
        double pulse = 0.45 + 0.55 * (0.5 + 0.5 * Math.sin(System.currentTimeMillis() / 420.0));
        if (HudConfig.freezingEffect() && climate.isFreezing()) {
            int alpha = (int) (34 * pulse * scale);
            drawEdges(graphics, 0x003B659C | (alpha << 24));
        }
        if (HudConfig.heatEffect() && climate.hasHeatstroke()) {
            int alpha = (int) (38 * pulse * scale);
            drawEdges(graphics, 0x00B53729 | (alpha << 24));
        }
    }

    private static void drawEdges(GuiGraphicsExtractor graphics, int color) {
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        int edge = Math.min(22, height / 7);
        graphics.fillGradient(0, 0, width, edge, color, 0x00101010);
        graphics.fillGradient(0, height - edge, width, height, 0x00101010, color);
        graphics.fillGradient(0, 0, edge, height, color, 0x00101010);
        graphics.fillGradient(width - edge, 0, width, height, 0x00101010, color);
    }
}
