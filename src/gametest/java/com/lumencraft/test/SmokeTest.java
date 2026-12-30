package com.lumencraft.test;

import com.lumencraft.Config;
import com.lumencraft.SettingsScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

public class SmokeTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            String at = "execute as @a at @s run ";
            world.getServer().runCommand("time set 11000");
            world.getServer().runCommand("weather clear");
            world.getServer().runCommand(at + "tp @s ~ ~ ~ 90 -8");
            // Posts and a canopy between the player and the evening sun.
            for (int z = -8; z <= 8; z += 3) {
                world.getServer().runCommand(at + "fill ~-14 ~ ~" + z + " ~-14 ~7 ~" + z + " oak_log");
            }
            world.getServer().runCommand(at + "fill ~-15 ~5 ~-9 ~-13 ~7 ~9 oak_leaves[persistent=true]");
            world.getServer().runCommand(at + "fill ~-7 ~ ~-5 ~-3 ~ ~-1 short_grass");
            world.getServer().runCommand(at + "fill ~-6 ~ ~1 ~-4 ~ ~2 poppy");
            world.getServer().runCommand(at + "fill ~-6 ~ ~3 ~-6 ~2 ~4 oak_leaves[persistent=true]");
            world.getServer().runCommand(at + "setblock ~-4 ~ ~5 tall_grass[half=lower]");
            world.getServer().runCommand(at + "setblock ~-4 ~1 ~5 tall_grass[half=upper]");
            world.getServer().runCommand(at + "setblock ~-3 ~ ~0 torch");
            context.waitTicks(120);
            context.takeScreenshot("shafts");
            context.runOnClient(client -> Config.get().sunShafts = 0);
            context.waitTicks(10);
            context.takeScreenshot("noshafts");
            context.runOnClient(client -> Config.get().sunShafts = 0.6f);

            world.getServer().runCommand(at + "tp @s ~ ~ ~ 90 28");
            context.waitTicks(30);
            context.takeScreenshot("wave1");
            context.waitTicks(17);
            context.takeScreenshot("wave2");
            context.runOnClient(client -> {
                Config.get().waving = false;
                client.levelExtractor.allChanged();
            });
            context.waitTicks(60);
            context.takeScreenshot("still1");
            context.waitTicks(17);
            context.takeScreenshot("still2");

            context.runOnClient(client -> client.options.improvedTransparency().set(true));
            context.waitTicks(40);
            context.takeScreenshot("improved");
            context.setScreen(() -> new SettingsScreen(null));
            context.waitTicks(10);
            context.clickScreenButton("Nature");
            context.waitTicks(5);
            context.takeScreenshot("tab");
            context.setScreen(() -> null);
            context.waitTicks(10);
        }
    }
}
