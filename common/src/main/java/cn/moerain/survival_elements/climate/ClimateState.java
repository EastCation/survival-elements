package cn.moerain.survival_elements.climate;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public record ClimateState(float temperature, float humidity) {
    public static final float MIN_TEMPERATURE = 28.0f;
    public static final float MAX_TEMPERATURE = 46.0f;
    public static final float NORMAL_TEMPERATURE = 37.0f;
    public static final float FREEZING_TEMPERATURE = 34.0f;
    public static final float HEATSTROKE_TEMPERATURE = 40.5f;
    public static final ClimateState DEFAULT = new ClimateState(NORMAL_TEMPERATURE, 0.0f);

    public static final Codec<ClimateState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.FLOAT.optionalFieldOf("temperature", NORMAL_TEMPERATURE).forGetter(ClimateState::temperature),
            Codec.FLOAT.optionalFieldOf("humidity", 0.0f).forGetter(ClimateState::humidity)
    ).apply(instance, ClimateState::new));

    public ClimateState {
        temperature = Float.isFinite(temperature)
                ? Math.clamp(temperature, MIN_TEMPERATURE, MAX_TEMPERATURE) : NORMAL_TEMPERATURE;
        humidity = Float.isFinite(humidity) ? Math.clamp(humidity, 0.0f, 1.0f) : 0.0f;
    }

    ClimateState step(ClimateEnvironment environment, ArmorProtection protection) {
        float nextHumidity = Math.clamp(humidity + humidityChange(environment) + environment.humidityOffset(), 0.0f, 1.0f);

        float exposure = environment.airExposure() + environment.nearbyHeat() - nextHumidity * 0.42f;
        if (environment.inWater()) {
            exposure -= 0.32f;
        }

        // Ordinary weather stays within a comfort band. Armor widens it on the side it protects.
        float resistance = exposure < 0 ? protection.cold() : protection.heat();
        float stress = Math.max(0.0f, Math.abs(exposure) - 0.25f - resistance);
        float target = Math.clamp(NORMAL_TEMPERATURE + Math.copySign(stress * 4.5f, exposure),
                MIN_TEMPERATURE, MAX_TEMPERATURE);
        float change = Math.clamp((target - temperature) * 0.05f, -0.09f, 0.09f);
        return new ClimateState(temperature + change, nextHumidity);
    }

    private static float humidityChange(ClimateEnvironment environment) {
        if (environment.inWater()) {
            return 0.20f;
        }

        float precipitation = switch (environment.precipitation()) {
            case RAIN -> 0.046f;
            case SNOW -> 0.022f;
            case NONE -> 0.0f;
        };
        float drying = 0.010f + Math.max(0.0f, environment.airExposure()) * 0.008f
                + environment.nearbyHeat() * 0.055f;
        if (environment.arid()) {
            drying += 0.012f;
        }
        return precipitation - drying;
    }

    public boolean isFreezing() {
        return temperature <= FREEZING_TEMPERATURE;
    }

    public boolean hasHeatstroke() {
        return temperature >= HEATSTROKE_TEMPERATURE;
    }
}
