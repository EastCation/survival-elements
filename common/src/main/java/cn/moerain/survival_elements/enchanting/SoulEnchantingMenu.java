package cn.moerain.survival_elements.enchanting;

import cn.moerain.survival_elements.Survival_elements;
import cn.moerain.survival_elements.addon.AddonRegistry;
import cn.moerain.survival_elements.api.SurvivalElementsApi.SoulEnchantment;
import cn.moerain.survival_elements.progress.ModProgress;
import cn.moerain.survival_elements.sanity.SanitySystem;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

public final class SoulEnchantingMenu extends AbstractContainerMenu {
    public static final int WIDTH = 220;
    public static final int HEIGHT = 217;
    public static final int INPUT_X = 13;
    public static final int INPUT_Y = 57;
    public static final int INVENTORY_X = 30;
    public static final int INVENTORY_Y = 135;

    private static final int MAX_OFFERS = 128;
    private static final List<SoulEnchantment> BUILTIN = List.of(
            new SoulEnchantment(Enchantments.SHARPNESS.identifier(), 10, 3, 4),
            new SoulEnchantment(Enchantments.EFFICIENCY.identifier(), 10, 3, 4),
            new SoulEnchantment(Enchantments.UNBREAKING.identifier(), 15, 0, 3),
            new SoulEnchantment(Enchantments.LOOTING.identifier(), 20, 3, 3),
            new SoulEnchantment(Enchantments.PROTECTION.identifier(), 15, 3, 4),
            new SoulEnchantment(Enchantments.FORTUNE.identifier(), 25, 3, 3),
            new SoulEnchantment(Survival_elements.id("fortunate"), 20, 3, 3));
    private static final StreamCodec<RegistryFriendlyByteBuf, SoulEnchantment> ENCHANTMENT_CODEC = StreamCodec.composite(
            Identifier.STREAM_CODEC, SoulEnchantment::id,
            ByteBufCodecs.VAR_INT, SoulEnchantment::sanityCost,
            ByteBufCodecs.VAR_INT, SoulEnchantment::xpCost,
            ByteBufCodecs.VAR_INT, SoulEnchantment::xpFromLevel,
            SoulEnchantment::new);
    static final StreamCodec<RegistryFriendlyByteBuf, List<SoulEnchantment>> OFFER_CODEC =
            ENCHANTMENT_CODEC.apply(ByteBufCodecs.list(MAX_OFFERS));

    private final Player player;
    private final ContainerLevelAccess access;
    private final SimpleContainer input = new SimpleContainer(1);
    private final List<SoulEnchantment> offers;
    private final DataSlot sanity = addDataSlot(new DataSlot() {
        private int synced;

        @Override
        public int get() {
            return player instanceof ServerPlayer ? (int) (SanitySystem.state(player).value() * 100) : synced;
        }

        @Override
        public void set(int value) {
            synced = value;
        }
    });

    public SoulEnchantingMenu(int id, Inventory inventory, List<SoulEnchantment> offers) {
        this(id, inventory, offers, ContainerLevelAccess.NULL);
    }

    SoulEnchantingMenu(int id, Inventory inventory, List<SoulEnchantment> offers, ContainerLevelAccess access) {
        super(SurvivalContent.SOUL_MENU.get(), id);
        this.player = inventory.player;
        this.offers = List.copyOf(offers);
        this.access = access;
        addSlot(new Slot(input, 0, INPUT_X, INPUT_Y, Slot.Section.INPUT) {
            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });
        addStandardInventorySlots(inventory, INVENTORY_X, INVENTORY_Y);
    }

    static List<SoulEnchantment> offersFor(ServerPlayer player) {
        var enchantments = player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        List<SoulEnchantment> extra = AddonRegistry.enchantments();
        return Stream.concat(BUILTIN.stream(), extra.stream().filter(offer -> BUILTIN.stream()
                        .noneMatch(base -> base.id().equals(offer.id()))))
                .filter(offer -> lookup(enchantments, offer).isPresent())
                .limit(MAX_OFFERS).toList();
    }

    public List<SoulEnchantment> offers() {
        return offers;
    }

    public float sanity() {
        return sanity.get() / 100.0f;
    }

    public Optional<Holder.Reference<Enchantment>> enchantment(int index) {
        return lookup(player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT), offers.get(index));
    }

    private static Optional<Holder.Reference<Enchantment>> lookup(HolderGetter<Enchantment> enchantments,
                                                                  SoulEnchantment offer) {
        return enchantments.get(ResourceKey.create(Registries.ENCHANTMENT, offer.id()));
    }

    public @Nullable Upgrade upgrade(int index) {
        var enchantment = enchantment(index).orElse(null);
        ItemStack item = input.getItem(0);
        if (enchantment == null || item.getCount() != 1 || !enchantment.value().isSupportedItem(item)
                || !EnchantmentHelper.canStoreEnchantments(item)) {
            return null;
        }
        var existing = EnchantmentHelper.getEnchantmentsForCrafting(item);
        int nextLevel = existing.getLevel(enchantment) + 1;
        if (nextLevel > enchantment.value().getMaxLevel() || existing.keySet().stream()
                .anyMatch(other -> !other.equals(enchantment) && !Enchantment.areCompatible(enchantment, other))) {
            return null;
        }
        SoulEnchantment offer = offers.get(index);
        return new Upgrade(enchantment, nextLevel, offer.sanityCost(), offer.xpCostAt(nextLevel));
    }

    public boolean canPay(Upgrade upgrade) {
        return sanity() >= upgrade.sanityCost() && player.experienceLevel >= upgrade.xpCost();
    }

    @Override
    public boolean clickMenuButton(Player player, int index) {
        if (!(player instanceof ServerPlayer serverPlayer) || this.player != player || !player.isAlive()
                || player.isSpectator() || index < 0 || index >= offers.size() || !stillValid(player)) {
            return false;
        }
        Upgrade upgrade = upgrade(index);
        if (upgrade == null || !canPay(upgrade)) {
            return false;
        }

        ItemStack result = input.getItem(0).copy();
        EnchantmentHelper.updateEnchantments(result, enchantments -> enchantments.set(upgrade.enchantment(), upgrade.level()));
        SanitySystem.addSanity(serverPlayer, -upgrade.sanityCost());
        if (upgrade.xpCost() > 0) {
            player.giveExperienceLevels(-upgrade.xpCost());
        }
        input.setItem(0, result);
        access.execute((level, pos) -> level.playSound(null, pos, SoundEvents.ENCHANTMENT_TABLE_USE,
                SoundSource.BLOCKS, 0.8f, 0.85f));
        ModProgress.award(serverPlayer, ModProgress.SOUL_ENCHANT);
        SanitySystem.sync(serverPlayer);
        return true;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, SurvivalContent.SOUL_TABLE.get());
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        boolean moved = index == 0 ? moveItemStackTo(stack, 1, slots.size(), true) : moveItemStackTo(stack, 0, 1, false);
        if (!moved) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        slot.onTake(player, stack);
        return original;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        access.execute((level, pos) -> clearContainer(player, input));
    }

    public record Upgrade(Holder<Enchantment> enchantment, int level, int sanityCost, int xpCost) {
    }
}
