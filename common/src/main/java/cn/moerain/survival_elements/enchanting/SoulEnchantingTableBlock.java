package cn.moerain.survival_elements.enchanting;

import cn.moerain.survival_elements.api.SurvivalElementsApi.SoulEnchantment;
import dev.architectury.registry.menu.ExtendedMenuDataProvider;
import dev.architectury.registry.menu.MenuRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

final class SoulEnchantingTableBlock extends Block {
    private static final VoxelShape SHAPE = box(0, 0, 0, 16, 12, 16);

    SoulEnchantingTableBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer serverPlayer && !player.isSpectator()) {
            List<SoulEnchantment> offers = SoulEnchantingMenu.offersFor(serverPlayer);
            var access = ContainerLevelAccess.create(level, pos);
            MenuRegistry.openExtendedMenu(serverPlayer, new ExtendedMenuDataProvider<List<SoulEnchantment>>() {
                @Override
                public List<SoulEnchantment> getExtraData(ServerPlayer ignored) {
                    return offers;
                }

                @Override
                public StreamCodec<RegistryFriendlyByteBuf, List<SoulEnchantment>> getExtraDataCodec() {
                    return SoulEnchantingMenu.OFFER_CODEC;
                }

                @Override
                public Component getDisplayName() {
                    return SoulEnchantingTableBlock.this.getName();
                }

                @Override
                public AbstractContainerMenu createMenu(int id, Inventory inventory, Player opener) {
                    return new SoulEnchantingMenu(id, inventory, offers, access);
                }
            });
        }
        return InteractionResult.SUCCESS;
    }
}
