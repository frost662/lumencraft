package com.lumencraft.mixin;

import com.google.common.collect.ImmutableMap;
import com.lumencraft.Sway;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.io.IOException;

@Mixin(ShaderManager.class)
public class ShaderSourceMixin {
    @Redirect(method = "loadShader", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/packs/resources/Resource;readAllAsString()Ljava/lang/String;"))
    private static String lumencraft$patch(Resource resource, Identifier id, Resource sameResource,
                                           ShaderType type, ImmutableMap.Builder<?, ?> builder) throws IOException {
        String source = resource.readAllAsString();
        if (id.getNamespace().equals("sodium") && id.getPath().endsWith("block_layer_opaque.vsh")) {
            return Sway.patchVertex(source);
        }
        if (id.getNamespace().equals("sodium") && id.getPath().endsWith("block_layer_opaque.fsh")) {
            return Sway.patchFragment(source);
        }
        if (id.getPath().endsWith("core/blit_clouds.fsh")) {
            // Clouds write depth 0, which the god rays read as open sky, so clouds no longer block them.
            return source.replace("gl_FragDepth = cloudDepth;", "gl_FragDepth = 0.0;");
        }
        return source;
    }
}
