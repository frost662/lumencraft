package com.lumencraft.mixin;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.renderer.PostPass;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

@Mixin(PostPass.class)
public interface PostPassAccessor {
    @Accessor("pipeline")
    RenderPipeline lumencraft$pipeline();

    @Accessor("outputTargetId")
    Identifier lumencraft$output();

    @Accessor("inputs")
    List<PostPass.Input> lumencraft$inputs();
}
