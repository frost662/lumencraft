package com.lumencraft.mixin;

import com.lumencraft.Config;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawableHelper;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Screen tint and vignette, drawn under the HUD so hearts and hotbar stay clear. */
@Mixin(InGameHud.class)
public class HudMixin {
    private static final Identifier LUMENCRAFT$VIGNETTE =
            new Identifier("lumencraft", "textures/vignette.png");

    @Inject(method = "render", at = @At("HEAD"))
    private void lumencraft$screen(MatrixStack matrices, float tickDelta, CallbackInfo ci) {
        Config c = Config.get();
        if (!c.enabled) {
            return;
        }
        int width = MinecraftClient.getInstance().getWindow().getScaledWidth();
        int height = MinecraftClient.getInstance().getWindow().getScaledHeight();

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        if (c.warmTint > 0) {
            DrawableHelper.fill(matrices, 0, 0, width, height, (int) (c.warmTint * 40) << 24 | 0xFF8A20);
        }
        if (c.coolTint > 0) {
            DrawableHelper.fill(matrices, 0, 0, width, height, (int) (c.coolTint * 40) << 24 | 0x2060FF);
        }
        if (c.vignette > 0) {
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShader(GameRenderer::getPositionTexShader);
            RenderSystem.setShaderTexture(0, LUMENCRAFT$VIGNETTE);
            RenderSystem.setShaderColor(1, 1, 1, c.vignette);
            DrawableHelper.drawTexture(matrices, 0, 0, width, height, 0, 0, 256, 256, 256, 256);
            RenderSystem.setShaderColor(1, 1, 1, 1);
        }
        RenderSystem.disableBlend();
    }
}
