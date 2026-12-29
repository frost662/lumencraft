package com.lumencraft.test;

import com.lumencraft.Config;
import com.lumencraft.Presets;
import com.lumencraft.SettingsScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

public class SmokeTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getServer().runCommand("time set 13000");
            world.getServer().runCommand("execute as @a at @s run tp @s ~ ~3 ~ 0 35");
            world.getServer().runCommand("execute as @a at @s run fill ~-9 ~-5 ~-2 ~9 ~-4 ~16 stone");
            world.getServer().runCommand("execute as @a at @s run fill ~-9 ~-3 ~-2 ~9 ~4 ~16 air");
            world.getServer().runCommand("execute as @a at @s run fill ~-4 ~-4 ~4 ~2 ~-4 ~9 water");
            world.getServer().runCommand("execute as @a at @s run setblock ~-1 ~-4 ~5 stone");
            world.getServer().runCommand("execute as @a at @s run tp @s ~ ~ ~");
            world.getServer().runCommand("execute as @a at @s run setblock ~-1 ~-3 ~5 torch");
            world.getServer().runCommand("execute as @a at @s run fill ~3 ~-3 ~5 ~3 ~-2 ~5 white_wool");
            world.getServer().runCommand("execute as @a at @s run setblock ~4 ~-3 ~5 torch");
            context.waitTicks(100);
            context.takeScreenshot("water");

            // Many lights, to compare the cost of a frame.
            for (int x = -8; x <= 8; x += 4) {
                for (int z = 10; z <= 14; z += 2) {
                    world.getServer().runCommand("execute as @a at @s run setblock ~" + x + " ~-3 ~" + z + " torch");
                }
            }
            context.waitTicks(100);
            context.takeScreenshot("many");
            for (int round = 1; round <= 2; round++) {
                time(context, "vanilla" + round, () -> Presets.VANILLA.apply());
                time(context, "balanced" + round, () -> Presets.BALANCED.apply());
            }

            context.runOnClient(client -> Presets.LOW_END.apply());
            context.waitTicks(20);
            context.takeScreenshot("lowend");
            context.runOnClient(client -> {
                Presets.BALANCED.apply();
                client.options.improvedTransparency().set(true);
            });
            context.waitTicks(40);
            context.takeScreenshot("improved");
            context.runOnClient(client -> client.options.improvedTransparency().set(false));

            // Do the block shading settings reach Sodium's renderer?
            world.getServer().runCommand("time set 6000");
            for (float strength : new float[]{0f, 2f}) {
                context.runOnClient(client -> {
                    Presets.VANILLA.apply();
                    Config.get().faceShading = strength;
                    Config.get().cornerShadows = strength;
                    client.levelExtractor.allChanged();
                });
                context.waitTicks(60);
                context.takeScreenshot("shading" + (int) strength);
            }
            context.setScreen(() -> new SettingsScreen(null));
            context.waitTicks(10);
            context.takeScreenshot("menu");
            context.setScreen(() -> null);
            context.waitTicks(10);
        }
    }

    private static void time(ClientGameTestContext context, String name, Runnable preset) {
        context.runOnClient(client -> preset.run());
        context.waitTicks(60);
        long start = System.nanoTime();
        context.waitTicks(200);
        System.out.println("TIMING " + name + " " + (System.nanoTime() - start) / 200_000_000.0 + " ms per tick");
    }
}
