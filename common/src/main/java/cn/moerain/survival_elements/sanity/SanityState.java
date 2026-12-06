package cn.moerain.survival_elements.sanity;

import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

public final class SanityState {
    public static final float MAX = 100.0f;
    public static final float DEFAULT = 85.0f;

    private float value = DEFAULT;
    private boolean synced;

    // Only the value is saved. These samples describe the player's current surroundings.
    int darkSeconds;
    int aloneSeconds;
    boolean walkedThisSecond;
    private @Nullable Vec3 previousPosition;
    private @Nullable ResourceKey<Level> previousDimension;

    public float value() {
        return value;
    }

    public void setValue(float value) {
        this.value = Float.isFinite(value) ? Math.clamp(value, 0.0f, MAX) : DEFAULT;
    }

    public boolean isSynced() {
        return synced;
    }

    void receive(float value) {
        setValue(value);
        synced = true;
    }

    boolean sampleWalking(ServerPlayer player) {
        Vec3 previous = previousPosition;
        ResourceKey<Level> dimension = previousDimension;
        previousPosition = player.position();
        previousDimension = player.level().dimension();
        if (previous == null || dimension != previousDimension || !player.onGround() || player.isPassenger()
                || player.getAbilities().flying || player.isSleeping()) {
            return false;
        }

        double horizontalMotion = previousPosition.subtract(previous).horizontalDistanceSqr();
        // Ignore position noise and large instantaneous changes such as teleports.
        boolean walking = horizontalMotion > 0.000001 && horizontalMotion < 4.0;
        walkedThisSecond |= walking;
        return walking;
    }
}
