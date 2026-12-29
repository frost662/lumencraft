package com.lumencraft.test;

import com.lumencraft.Presets;
import com.lumencraft.SettingsScreen;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

public class SmokeTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            String at = "execute as @a at @s run ";
            world.getServer().runCommand("time set 18000");
            world.getServer().runCommand(at + "tp @s ~ ~3 ~ 0 25");
            // A closed room with lanterns in different places, pillars and a ledge.
            world.getServer().runCommand(at + "fill ~-7 ~-5 ~-2 ~7 ~2 ~13 oak_planks hollow");
            world.getServer().runCommand(at + "fill ~-6 ~-4 ~-1 ~6 ~-4 ~12 white_concrete");
            world.getServer().runCommand(at + "fill ~-6 ~-3 ~12 ~6 ~1 ~12 stone_bricks");
            world.getServer().runCommand(at + "tp @s ~ ~ ~");
            world.getServer().runCommand(at + "fill ~-2 ~-3 ~6 ~-2 ~-1 ~6 stone_bricks");
            world.getServer().runCommand(at + "fill ~2 ~-3 ~8 ~3 ~-2 ~8 yellow_concrete");
            world.getServer().runCommand(at + "setblock ~-5 ~-3 ~5 lantern");
            world.getServer().runCommand(at + "setblock ~5 ~-3 ~6 lantern");
            world.getServer().runCommand(at + "setblock ~0 ~-3 ~11 lantern");
            world.getServer().runCommand(at + "setblock ~-5 ~-3 ~10 torch");
            world.getServer().runCommand(at + "setblock ~4 ~-3 ~2 torch");
            context.waitTicks(120);
            context.takeScreenshot("room");
            context.getInput().pressKey(InputConstants.KEY_K);
            context.waitTicks(20);
            context.takeScreenshot("toggled");
            context.getInput().pressKey(InputConstants.KEY_K);
            context.waitTicks(40);
            context.takeScreenshot("again");
            // Leave only the torch by the entrance.
            world.getServer().runCommand(at + "fill ~-8 ~-6 ~3 ~8 ~2 ~14 air replace lantern");
            world.getServer().runCommand(at + "fill ~-8 ~-6 ~9 ~8 ~2 ~14 air replace torch");
            context.waitTicks(100);
            context.takeScreenshot("onelight");
            context.runOnClient(client -> Presets.BALANCED.apply());
            context.setScreen(() -> new SettingsScreen(null));
            context.waitTicks(10);
            context.takeScreenshot("menu");
            context.clickScreenButton("Shadows");
            context.waitTicks(5);
            context.takeScreenshot("tab");
            context.setScreen(() -> null);
            context.waitTicks(10);
        }
    }
}
