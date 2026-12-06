package cn.moerain.survival_elements.sanity;

import net.minecraft.network.chat.Component;

public enum SanityStage {
    LUCID("lucid", 0xFF39756D),
    CALM("calm", 0xFF4C6C85),
    UNEASY("uneasy", 0xFF846234),
    AFRAID("afraid", 0xFF83456B),
    DERANGED("deranged", 0xFF8C3745);

    private final String name;
    private final int color;

    SanityStage(String name, int color) {
        this.name = name;
        this.color = color;
    }

    public static SanityStage at(float sanity) {
        if (sanity >= 80) return LUCID;
        if (sanity >= 60) return CALM;
        if (sanity >= 40) return UNEASY;
        if (sanity >= 20) return AFRAID;
        return DERANGED;
    }

    public Component title() {
        return Component.translatable("sanity.survival_elements." + name);
    }

    public int color() {
        return color;
    }
}
