package com.lumencraft.test;

import com.lumencraft.Presets;
import com.lumencraft.SettingsScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

public class SmokeTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getServer().runCommand("time set 14000");
            world.getServer().runCommand("execute as @a at @s run tp @s ~ ~3 ~ 0 35");
            world.getServer().runCommand("execute as @a at @s run fill ~-7 ~-4 ~-2 ~7 ~-4 ~12 stone");
            world.getServer().runCommand("execute as @a at @s run fill ~-7 ~-3 ~-2 ~7 ~4 ~12 air");
            world.getServer().runCommand("execute as @a at @s run tp @s ~ ~ ~");
            world.getServer().runCommand("execute as @a at @s run setblock ~-1 ~-3 ~5 torch");
            world.getServer().runCommand("execute as @a at @s run fill ~1 ~-3 ~5 ~1 ~-2 ~5 white_wool");
            world.getServer().runCommand("execute as @a at @s run summon pig ~-3 ~-3 ~6 {NoAI:1b}");
            context.waitTicks(100);
            context.takeScreenshot("night");
            context.runOnClient(client -> Presets.VANILLA.apply());
            context.waitTicks(40);
            context.takeScreenshot("vanilla");
            context.runOnClient(client -> Presets.DREAMY.apply());
            world.getServer().runCommand("time set 6000");
            context.waitTicks(40);
            context.takeScreenshot("dreamy");
            context.setScreen(() -> new SettingsScreen(null));
            context.waitTicks(10);
            context.takeScreenshot("menu");
            context.setScreen(() -> null);
            context.waitTicks(10);
        }
    }
}
