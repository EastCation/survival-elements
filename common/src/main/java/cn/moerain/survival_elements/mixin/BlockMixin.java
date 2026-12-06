package cn.moerain.survival_elements.mixin;

import cn.moerain.survival_elements.luck.LuckSystem;
import cn.moerain.survival_elements.tree.FallingTrees;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Block.class)
abstract class BlockMixin {
    @Inject(method = "playerDestroy", at = @At("TAIL"))
    private void survivalElements$miningReward(ServerLevel level, ServerPlayer player, BlockPos pos,
                                               BlockState state, BlockEntity blockEntity, ItemStack tool, CallbackInfo ci) {
        LuckSystem.miningReward(level, player, pos, state, tool);
        FallingTrees.onPlayerDestroy(level, player, pos, state, tool);
    }
}
