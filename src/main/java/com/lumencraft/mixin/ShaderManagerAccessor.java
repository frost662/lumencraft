package com.lumencraft.mixin;

import net.minecraft.client.renderer.Projection;
import net.minecraft.client.renderer.ProjectionMatrixBuffer;
import net.minecraft.client.renderer.ShaderManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ShaderManager.class)
public interface ShaderManagerAccessor {
    /** The cache type is private, so it is only used to notice reloads. */
    @Accessor("postChains")
    Object lumencraft$postChains();

    @Accessor("postChainProjection")
    Projection lumencraft$projection();

    @Accessor("postChainProjectionMatrixBuffer")
    ProjectionMatrixBuffer lumencraft$projectionBuffer();
}
