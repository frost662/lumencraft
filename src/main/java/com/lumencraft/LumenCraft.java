package com.lumencraft;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.fabric.api.resource.v1.pack.PackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;

public class LumenCraft implements ClientModInitializer {
    public static final String ID = "lumencraft";

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(ID, path);
    }

    @Override
    public void onInitializeClient() {
        Config.get();

        FabricLoader.getInstance().getModContainer(ID).ifPresent(container ->
                ResourceLoader.registerBuiltinPack(id("lumen_sky"), container, PackActivationType.DEFAULT_ENABLED));

        KeyMapping.Category category = KeyMapping.Category.register(id("main"));
        KeyMapping openKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.lumencraft.settings", InputConstants.Type.KEYBOARD, InputConstants.KEY_O, category));
        KeyMapping shadowKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.lumencraft.shadows", InputConstants.Type.KEYBOARD, InputConstants.KEY_K, category));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openKey.consumeClick()) {
                if (client.gui.screen() == null) {
                    client.gui.setScreen(new SettingsScreen(null));
                }
            }
            while (shadowKey.consumeClick()) {
                LightShadows.toggle();
                if (client.player != null) {
                    client.player.sendOverlayMessage(Component.literal(
                            "Light shadows: " + (LightShadows.isOn() ? "ON" : "OFF")));
                }
            }
            GlowRenderer.tick(client);
            LightShadows.tick(client);
        });

        ResourceLoader.get(PackType.CLIENT_RESOURCES).registerReloadListener(id("color_pass"),
                (ResourceManagerReloadListener) manager -> {
                    ColorPass.reset();
                    SunShafts.reset();
                    SunDimmer.reset();
                    ShadowMap.reset();
                    ShadowApply.reset();
                    LightGrade.reset();
                    Reflections.reset();
                });

        LevelRenderEvents.COLLECT_SUBMITS.register(context -> {
            LightShadows.submit(context);
            GlowRenderer.submit(context);
        });
    }
}
