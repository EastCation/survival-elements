package cn.moerain.survival_elements.tree;

import cn.moerain.survival_elements.Survival_elements;
import com.mojang.serialization.Codec;
import dev.architectury.registry.registries.DeferredRegister;
import dev.architectury.registry.registries.RegistrySupplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

/** Registry entries owned by the Falling Trees module. */
public final class TreeContent {
    private static final DeferredRegister<DataComponentType<?>> DATA_COMPONENTS =
            DeferredRegister.create(Survival_elements.MOD_ID, Registries.DATA_COMPONENT_TYPE);

    /**
     * Marks wood that was felled during rain. The component is persistent so the
     * state survives a restart and can be used by add-ons or future drying recipes.
     */
    public static final RegistrySupplier<DataComponentType<Boolean>> WET_WOOD = DATA_COMPONENTS.register("wet_wood",
            () -> DataComponentType.<Boolean>builder()
                    .persistent(Codec.BOOL)
                    .networkSynchronized(ByteBufCodecs.BOOL)
                    .build());

    private TreeContent() {
    }

    public static void init() {
        DATA_COMPONENTS.register();
    }

    public static void markWet(ItemStack stack) {
        stack.set(WET_WOOD.get(), true);
        ItemLore lore = stack.get(DataComponents.LORE);
        if (lore != null && lore.lines().size() >= ItemLore.MAX_LINES) {
            return;
        }
        Component line = Component.translatable("item.survival_elements.wet_wood");
        stack.set(DataComponents.LORE, lore == null ? ItemLore.EMPTY.withLineAdded(line) : lore.withLineAdded(line));
    }
}
