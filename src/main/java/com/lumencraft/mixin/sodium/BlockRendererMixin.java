package com.lumencraft.mixin.sodium;

import com.lumencraft.Sway;
import com.lumencraft.SwayVertex;
import net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.BlockRenderer;
import net.caffeinemc.mods.sodium.client.render.chunk.terrain.material.Material;
import net.caffeinemc.mods.sodium.client.render.chunk.vertex.format.ChunkVertexEncoder;
import net.caffeinemc.mods.sodium.client.render.model.MutableQuadViewImpl;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Marks the corners of plants and leaves while Sodium builds a chunk. */
@Mixin(value = BlockRenderer.class, remap = false)
public class BlockRendererMixin {
    @Shadow
    @Final
    private ChunkVertexEncoder.Vertex[] vertices;

    @Unique
    private BlockState lumencraft$state;

    @Inject(method = "renderModel", at = @At("HEAD"))
    private void lumencraft$remember(BlockStateModel model, BlockState state, BlockPos pos, BlockPos origin,
                                     CallbackInfo ci) {
        lumencraft$state = state;
    }

    @Inject(method = "bufferQuad", at = @At("HEAD"))
    private void lumencraft$mark(MutableQuadViewImpl quad, float[] brightnesses, Material material,
                                 CallbackInfo ci) {
        for (int i = 0; i < 4; i++) {
            int amount = lumencraft$state == null ? 0 : Sway.amount(lumencraft$state, quad.sodium$getY(i));
            ((SwayVertex) (Object) vertices[i]).lumencraft$sway(amount);
        }
    }
}
