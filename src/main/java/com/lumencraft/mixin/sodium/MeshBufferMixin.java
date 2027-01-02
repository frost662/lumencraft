package com.lumencraft.mixin.sodium;

import com.lumencraft.Sway;
import com.lumencraft.SwayVertex;
import net.caffeinemc.mods.sodium.client.render.chunk.vertex.builder.ChunkMeshBufferBuilder;
import net.caffeinemc.mods.sodium.client.render.chunk.vertex.format.ChunkVertexEncoder;
import org.lwjgl.system.MemoryUtil;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Sodium's vertex has a spare byte (byte 18 of 20) beside its material flags. The wind amount and the
 * water flag are stored there.
 */
@Mixin(value = ChunkMeshBufferBuilder.class, remap = false)
public class MeshBufferMixin {
    @Shadow
    @Final
    private int stride;

    @Redirect(method = "push([Lnet/caffeinemc/mods/sodium/client/render/chunk/vertex/format/ChunkVertexEncoder$Vertex;I)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/caffeinemc/mods/sodium/client/render/chunk/vertex/format/ChunkVertexEncoder;write(JI[Lnet/caffeinemc/mods/sodium/client/render/chunk/vertex/format/ChunkVertexEncoder$Vertex;I)J"))
    private long lumencraft$write(ChunkVertexEncoder encoder, long ptr, int material,
                                  ChunkVertexEncoder.Vertex[] vertices, int section) {
        long end = encoder.write(ptr, material, vertices, section);
        if (stride == 20) {
            boolean fluid = Sway.FLUID.get();
            for (int i = 0; i < 4; i++) {
                int amount = fluid ? Sway.waterAmount() : ((SwayVertex) (Object) vertices[i]).lumencraft$sway();
                long at = ptr + i * 20L + 18;
                int flags = MemoryUtil.memGetByte(at) & 7;
                MemoryUtil.memPutByte(at, (byte) (flags | amount << 3 | (fluid ? 128 : 0)));
            }
        }
        return end;
    }
}
