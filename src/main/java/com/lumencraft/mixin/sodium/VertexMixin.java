package com.lumencraft.mixin.sodium;

import com.lumencraft.SwayVertex;
import net.caffeinemc.mods.sodium.client.render.chunk.vertex.format.ChunkVertexEncoder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ChunkVertexEncoder.Vertex.class)
public class VertexMixin implements SwayVertex {
    @Unique
    private int lumencraft$amount;

    @Override
    public int lumencraft$sway() {
        return lumencraft$amount;
    }

    @Override
    public void lumencraft$sway(int amount) {
        lumencraft$amount = amount;
    }
}
