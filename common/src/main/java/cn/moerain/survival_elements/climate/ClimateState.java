package cn.moerain.survival_elements.climate;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public record ClimateState(float temperature, float humidity, float holdTemperature, int holdTicks, boolean warmHold) {
    public static final float MIN_TEMPERATURE = 28.0f;
    public static final float MAX_TEMPERATURE = 46.0f;
    public static final float NORMAL_TEMPERATURE = 37.0f;
    public static final float FREEZING_TEMPERATURE = 34.0f;
    public static final float HEATSTROKE_TEMPERATURE = 40.5f;
    public static final ClimateState DEFAULT = new ClimateState(NORMAL_TEMPERATURE, 0.0f);

    public static final Codec<ClimateState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.FLOAT.optionalFieldOf("temperature", NORMAL_TEMPERATURE).forGetter(ClimateState::temperature),
            Codec.FLOAT.optionalFieldOf("humidity", 0.0f).forGetter(ClimateState::humidity),
            Codec.FLOAT.optionalFieldOf("hold_temperature", 0.0f).forGetter(ClimateState::holdTemperature),
            Codec.INT.optionalFieldOf("hold_ticks", 0).forGetter(ClimateState::holdTicks),
            Codec.BOOL.optionalFieldOf("warm_hold", false).forGetter(ClimateState::warmHold)
    ).apply(instance, ClimateState::new));

    public ClimateState(float temperature, float humidity) {
        this(temperature, humidity, 0.0f, 0, false);
    }

    public ClimateState {
        temperature = Float.isFinite(temperature)
                ? Math.clamp(temperature, MIN_TEMPERATURE, MAX_TEMPERATURE) : NORMAL_TEMPERATURE;
        humidity = Float.isFinite(humidity) ? Math.clamp(humidity, 0.0f, 1.0f) : 0.0f;
        holdTicks = Math.max(0, holdTicks);
        if (holdTicks > 0) {
            holdTemperature = Float.isFinite(holdTemperature)
                    ? Math.clamp(holdTemperature, MIN_TEMPERATURE, MAX_TEMPERATURE) : temperature;
            temperature = holdTemperature;
        } else {
            holdTemperature = 0.0f;
            warmHold = false;
        }
    }

    ClimateState step(ClimateEnvironment environment, ArmorProtection protection, int elapsedTicks) {
        float nextHumidity = Math.clamp(humidity + humidityChange(environment) + environment.humidityOffset(), 0.0f, 1.0f);

        if (holdTicks > 0) {
            int remaining = holdTicks - Math.max(1, elapsedTicks);
            if (remaining > 0) {
                return new ClimateState(holdTemperature, nextHumidity, holdTemperature, remaining, warmHold);
            }
            return new ClimateState(holdTemperature, nextHumidity);
        }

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

    public boolean hasHold() {
        return holdTicks > 0;
    }

    public int holdSeconds() {
        return hasHold() ? (holdTicks + 19) / 20 : 0;
    }

    ClimateState withHold(float target, int ticks, boolean warm) {
        return new ClimateState(target, humidity, target, ticks, warm);
    }

    public boolean isFreezing() {
        return temperature <= FREEZING_TEMPERATURE;
    }

    public boolean hasHeatstroke() {
        return temperature >= HEATSTROKE_TEMPERATURE;
    }
}
