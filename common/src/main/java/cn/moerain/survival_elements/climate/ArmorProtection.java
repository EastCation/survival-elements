package cn.moerain.survival_elements.climate;

import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.item.equipment.Equippable;

import java.util.Map;

record ArmorProtection(float cold, float heat) {
    private static final ArmorProtection NONE = new ArmorProtection(0.0f, 0.0f);
    private static final EquipmentSlot[] SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    // Protection is per piece and follows the equipment material of the worn item.
    private static final Map<ResourceKey<EquipmentAsset>, ArmorProtection> MATERIALS = Map.of(
            EquipmentAssets.LEATHER, new ArmorProtection(0.20f, 0.02f),
            EquipmentAssets.COPPER, new ArmorProtection(0.04f, 0.06f),
            EquipmentAssets.CHAINMAIL, new ArmorProtection(0.05f, 0.16f),
            EquipmentAssets.IRON, new ArmorProtection(0.07f, 0.07f),
            EquipmentAssets.GOLD, new ArmorProtection(0.05f, 0.10f),
            EquipmentAssets.DIAMOND, new ArmorProtection(0.11f, 0.11f),
            EquipmentAssets.NETHERITE, new ArmorProtection(0.10f, 0.18f),
            EquipmentAssets.TURTLE_SCUTE, new ArmorProtection(0.06f, 0.09f)
    );

    static ArmorProtection wornBy(Player player) {
        float cold = 0.0f;
        float heat = 0.0f;
        for (EquipmentSlot slot : SLOTS) {
            Equippable item = player.getItemBySlot(slot).get(DataComponents.EQUIPPABLE);
            if (item != null && item.slot() == slot) {
                ArmorProtection protection = item.assetId().map(MATERIALS::get).orElse(NONE);
                cold += protection.cold();
                heat += protection.heat();
            }
        }
        return new ArmorProtection(cold, heat);
    }
}
