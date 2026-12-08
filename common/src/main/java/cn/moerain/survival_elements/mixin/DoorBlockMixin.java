package cn.moerain.survival_elements.mixin;

import cn.moerain.survival_elements.climate.StructureGust;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(DoorBlock.class)
abstract class DoorBlockMixin {
    @Inject(method = "useWithoutItem", at = @At("TAIL"))
    private void survivalElements$doorGust(BlockState state, Level level, BlockPos pos, Player player,
                                           BlockHitResult hitResult,
                                           CallbackInfoReturnable<InteractionResult> cir) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        // The state parameter is the pre-interaction snapshot, so read the
        // freshly toggled state to tell opening from closing.
        BlockState current = serverLevel.getBlockState(pos);
        if (current.getBlock() instanceof DoorBlock && current.getValue(DoorBlock.OPEN)) {
            StructureGust.onDoorOpened(serverLevel, pos, current, player);
        }
    }
}
