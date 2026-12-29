package com.lumencraft;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.ResourcePackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.resource.ResourceType;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public class LumenCraft implements ClientModInitializer {
    public static final String ID = "lumencraft";

    @Override
    public void onInitializeClient() {
        Config.get();

        FabricLoader.getInstance().getModContainer(ID).ifPresent(container ->
                ResourceManagerHelper.registerBuiltinResourcePack(
                        new Identifier(ID, "lumen_sky"), container, ResourcePackActivationType.DEFAULT_ENABLED));

        KeyBinding openKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.lumencraft.settings", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_O, "category.lumencraft"));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openKey.wasPressed()) {
                if (client.currentScreen == null) {
                    client.setScreen(new SettingsScreen(null));
                }
            }
            GlowRenderer.tick(client);
            LightShadows.tick(client);
        });

        WorldRenderEvents.AFTER_TRANSLUCENT.register(context -> {
            LightShadows.render(context);
            GlowRenderer.render(context);
        });

        ResourceManagerHelper.get(ResourceType.CLIENT_RESOURCES)
                .registerReloadListener(new ColorPass.Reloader());
    }
}
