package com.lumencraft.mixin;

import com.lumencraft.Reflections;
import com.lumencraft.LightGrade;
import com.lumencraft.ShadowApply;
import com.lumencraft.ShadowMap;
import com.lumencraft.SunDimmer;
import com.lumencraft.SunShafts;
import com.lumencraft.VolumetricClouds;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.resource.CrossFrameResourcePool;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.GameRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Runs between the world and the hand, while the depth buffer holds only the world. */
@Mixin(GameRenderer.class)
public class LevelShaftsMixin {
    @Shadow
    @Final
    private RenderTarget mainRenderTarget;

    @Shadow
    @Final
    private CrossFrameResourcePool resourcePool;

    @Shadow
    @Final
    private GameRenderState gameRenderState;

    @Inject(method = "renderLevel", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/client/renderer/LevelRenderer;render(Lcom/mojang/blaze3d/resource/GraphicsResourceAllocator;ZLnet/minecraft/client/renderer/state/level/CameraRenderState;Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;Z)V"))
    private void lumencraft$shafts(CallbackInfo ci) {
        Reflections.render(mainRenderTarget, resourcePool, gameRenderState.levelRenderState.cameraRenderState,
                1f - gameRenderState.levelRenderState.skyRenderState.rainBrightness);
        VolumetricClouds.render(mainRenderTarget, resourcePool, gameRenderState.levelRenderState.cameraRenderState,
                gameRenderState.levelRenderState.skyRenderState, gameRenderState.levelRenderState.cloudHeight);
        SunDimmer.render(mainRenderTarget, resourcePool, gameRenderState.levelRenderState.cameraRenderState,
                gameRenderState.levelRenderState.skyRenderState);
        // Sun or moon depth map, then the shadows it casts onto the frame. Both stay off unless enabled.
        if (ShadowMap.render(gameRenderState.levelRenderState.cameraRenderState,
                gameRenderState.levelRenderState.skyRenderState)) {
            ShadowApply.render(mainRenderTarget, resourcePool, gameRenderState.levelRenderState.cameraRenderState);
        }
        SunShafts.render(mainRenderTarget, resourcePool, gameRenderState.levelRenderState.cameraRenderState,
                gameRenderState.levelRenderState.skyRenderState);
        // Last step: the bright day and night grade applies to the whole frame, including the god rays.
        LightGrade.render(mainRenderTarget, resourcePool, gameRenderState.levelRenderState.skyRenderState);
    }
}
