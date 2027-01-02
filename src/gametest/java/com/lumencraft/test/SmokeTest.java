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
            world.getServer().runCommand("time set 6000");
            world.getServer().runCommand("weather clear");
            world.getServer().runCommand(at + "tp @s ~ ~ ~ 0 20");
            world.getServer().runCommand(at + "fill ~-8 ~-1 ~4 ~8 ~-1 ~16 water");
            world.getServer().runCommand(at + "fill ~-3 ~-1 ~8 ~3 ~-1 ~10 stone");
            world.getServer().runCommand(at + "fill ~-3 ~ ~-2 ~3 ~ ~-2 oak_log");
            context.waitTicks(120);
            context.takeScreenshot("water1");
            context.waitTicks(17);
            context.takeScreenshot("water2");
            world.getServer().runCommand(at + "tp @s ~ ~ ~ 0 55");
            context.waitTicks(60);
            context.takeScreenshot("down1");
            context.waitTicks(17);
            context.takeScreenshot("down2");

            context.runOnClient(client -> Config.get().shadowTint = 0.6f);
            context.waitTicks(20);
            context.takeScreenshot("lilac");
            context.runOnClient(client -> Config.get().shadowTint = 0f);
            context.waitTicks(20);
            context.takeScreenshot("neutral");
            context.runOnClient(client -> Config.get().reflections = true);
            world.getServer().runCommand(at + "tp @s ~ ~ ~ 0 20");
            context.waitTicks(60);
            context.takeScreenshot("refl1");
            world.getServer().runCommand(at + "tp @s ~ ~ ~ 0 38");
            context.waitTicks(40);
            context.takeScreenshot("waves");
            world.getServer().runCommand(at + "tp @s ~ ~ ~ 0 -35");
            context.waitTicks(40);
            context.takeScreenshot("clouds");
        }
    }
}
