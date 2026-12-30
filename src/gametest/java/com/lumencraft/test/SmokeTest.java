package com.lumencraft.test;

import com.lumencraft.Config;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

public class SmokeTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            String at = "execute as @a at @s run ";
            world.getServer().runCommand("time set 13200");
            world.getServer().runCommand("weather clear");
            world.getServer().runCommand(at + "tp @s ~ ~ ~ 0 25");
            world.getServer().runCommand(at + "setblock ~0 ~ ~3 torch");
            world.getServer().runCommand(at + "setblock ~-3 ~ ~5 torch");
            world.getServer().runCommand(at + "setblock ~3 ~ ~5 torch");
            context.waitTicks(100);
            context.takeScreenshot("torches");
            // A wall in front of the right-hand torch must hide its halo.
            world.getServer().runCommand(at + "fill ~2 ~ ~4 ~4 ~2 ~4 stone_bricks");
            context.waitTicks(60);
            context.takeScreenshot("wall");
            // Exaggerated glow, seen from a low angle, to show where a halo ends.
            world.getServer().runCommand(at + "tp @s ~ ~ ~ 0 12");
            context.runOnClient(client -> {
                Config.get().bloomStrength = 1.5f;
                Config.get().bloomSize = 2.2f;
            });
            context.waitTicks(30);
            context.takeScreenshot("strong");
        }
    }
}
