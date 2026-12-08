package cn.moerain.survival_elements.tree;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

/**
 * Per-species behaviour of a falling tree. The numbers are deliberately close to
 * each other so the feature stays predictable, while the big species still feel
 * heavier and take longer to topple.
 */
public enum TreeType {
    OAK(30, 1.075f, 1.00f, false, false, false),
    BIRCH(28, 1.075f, 0.95f, false, false, false),
    SPRUCE(36, 1.065f, 1.05f, true, false, false),
    JUNGLE(46, 1.050f, 1.20f, true, false, false),
    DARK_OAK(50, 1.050f, 1.25f, false, true, false),
    ACACIA(28, 1.080f, 1.00f, false, false, true),
    CHERRY(30, 1.075f, 1.00f, false, false, false),
    MANGROVE(34, 1.070f, 1.00f, false, false, false),
    PALE_OAK(34, 1.070f, 1.00f, false, false, false),
    OTHER(30, 1.075f, 1.00f, false, false, false);

    private final int tiltTicks;
    private final float acceleration;
    private final float crushScale;
    private final boolean large;
    private final boolean thick;
    private final boolean leans;

    TreeType(int tiltTicks, float acceleration, float crushScale, boolean large, boolean thick, boolean leans) {
        this.tiltTicks = tiltTicks;
        this.acceleration = acceleration;
        this.crushScale = crushScale;
        this.large = large;
        this.thick = thick;
        this.leans = leans;
    }

    public int tiltTicks() {
        return tiltTicks;
    }

    public float acceleration() {
        return acceleration;
    }

    public float crushScale() {
        return crushScale;
    }

    /** Spruce and jungle trees have a wider crown and a louder impact. */
    public boolean large() {
        return large;
    }

    /** Dark oak trunks are 2x2 and need a wider crush corridor. */
    public boolean thick() {
        return thick;
    }

    /** Acacia falls along the natural lean of its trunk instead of the player's look direction. */
    public boolean leans() {
        return leans;
    }

    public SoundEvent tiltSound() {
        return (this == CHERRY ? SoundEvents.CHERRY_WOOD.hitSound() : SoundEvents.WOOD.hitSound())
                .orElseThrow().value();
    }

    public SoundEvent crackSound() {
        return (this == CHERRY ? SoundEvents.CHERRY_WOOD.breakSound() : SoundEvents.WOOD.breakSound())
                .orElseThrow().value();
    }

    public static TreeType of(String path) {
        if (path.startsWith("dark_oak_")) {
            return DARK_OAK;
        }
        if (path.startsWith("pale_oak_")) {
            return PALE_OAK;
        }
        if (path.startsWith("oak_")) {
            return OAK;
        }
        if (path.startsWith("birch_")) {
            return BIRCH;
        }
        if (path.startsWith("spruce_")) {
            return SPRUCE;
        }
        if (path.startsWith("jungle_")) {
            return JUNGLE;
        }
        if (path.startsWith("acacia_")) {
            return ACACIA;
        }
        if (path.startsWith("cherry_")) {
            return CHERRY;
        }
        if (path.startsWith("mangrove_")) {
            return MANGROVE;
        }
        return OTHER;
    }
}
