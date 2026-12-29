package com.lumencraft.mixin;

import com.lumencraft.Config;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockBehaviour.BlockStateBase.class)
public class AmbientOcclusionMixin {
    @Inject(method = "getShadeBrightness", at = @At("RETURN"), cancellable = true)
    private void lumencraft$corners(BlockGetter level, BlockPos pos, CallbackInfoReturnable<Float> cir) {
        Config c = Config.get();
        if (c.enabled && c.cornerShadows != 1) {
            float v = 1 - (1 - cir.getReturnValueF()) * c.cornerShadows;
            cir.setReturnValue(Math.max(0, Math.min(1, v)));
        }
    }
}
