package cn.moerain.survival_elements.food;

import cn.moerain.survival_elements.Survival_elements;
import com.mojang.serialization.Codec;
import dev.architectury.registry.registries.DeferredRegister;
import dev.architectury.registry.registries.RegistrySupplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;

/** Registers the persistent freshness counter used by the food spoilage add-on. */
public final class SpoilageContent {
    private static final DeferredRegister<DataComponentType<?>> DATA_COMPONENTS =
            DeferredRegister.create(Survival_elements.MOD_ID, Registries.DATA_COMPONENT_TYPE);

    /** Ticks the stack has spent outside cold storage. */
    public static final RegistrySupplier<DataComponentType<Integer>> SPOIL_AGE = DATA_COMPONENTS.register("spoil_age",
            () -> DataComponentType.<Integer>builder().persistent(Codec.INT)
                    .networkSynchronized(ByteBufCodecs.VAR_INT).build());

    private SpoilageContent() {
    }

    public static void init() {
        DATA_COMPONENTS.register();
    }
}
