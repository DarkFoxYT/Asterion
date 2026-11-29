package net.krodark.asterion.test;

import net.krodark.asterion.Asterion;
import net.krodark.asterion.port.client.ShaderCompatibility;
import net.krodark.asterion.worldgen.WorldGenerator;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

final class PortalAndRecipeRegression {
    private int worldTicks;
    private int mazeTicks;
    private boolean returning;
    private int overworldTicks;
    private volatile boolean checkedRecipes;

    void tick(Minecraft client) {
        if (client.level == null || client.getSingleplayerServer() == null || client.player == null) return;
        int ticks = ++worldTicks;
        if (ticks == 1 && Boolean.getBoolean("asterion.nullVrSmoke")) {
            client.options.pauseOnLostFocus = false;
            client.setScreen(null);
        }
        if (ticks == 20) {
            if (!ShaderCompatibility.externalShadersActive() || ShaderCompatibility.canIsolateMazeShaders())
                throw new AssertionError("Expected an active Iris pack and the Distant Horizons compatibility path");
            if (ShaderCompatibility.vrActive() != Boolean.getBoolean("asterion.nullVrSmoke"))
                throw new AssertionError("Vivecraft VR state does not match the test profile");
            GameplaySmoke.server(client, player -> {
                var server = client.getSingleplayerServer();
                var foreignRecipe = ResourceLocation.fromNamespaceAndPath("stellarity", "chorus_plant_from_fruit");
                if (server.getRecipeManager().byKey(foreignRecipe).isEmpty())
                    throw new AssertionError("Stellarity fixture recipe is missing");
                if (player.getRecipeBook().contains(foreignRecipe))
                    throw new AssertionError("Asterion unlocked a Stellarity recipe");
                if (!player.getRecipeBook().contains(Asterion.id("ancient_brick_stairs")))
                    throw new AssertionError("Asterion did not unlock its own recipe");
                checkedRecipes = true;
                Asterion.LOGGER.info("ASTERION_STELLARITY PASS: Asterion recipe unlocked, Stellarity recipe locked");

                var level = player.serverLevel();
                BlockPos portal = player.blockPosition();
                WorldGenerator.summonPortal(level, portal, portal.getY() + 26);
                player.teleportTo(level, portal.getX() + .5, portal.getY() + .1, portal.getZ() + .5,
                        java.util.Set.of(), 0, 0);
            });
        }
        if (ticks >= 1500) throw new AssertionError("Portal round trip did not complete");
        if (!returning && client.level.dimension().equals(Asterion.ASTERION_LEVEL) && ++mazeTicks == 80) {
            if (!checkedRecipes || !ShaderCompatibility.externalShadersActive())
                throw new AssertionError("Iris stopped rendering after portal entry");
            returning = true;
            GameplaySmoke.server(client, player -> {
                var server = client.getSingleplayerServer();
                server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),
                        "execute in minecraft:overworld run tp @a 0 120 0");
            });
        }
        if (returning && client.level.dimension().equals(Level.OVERWORLD) && ++overworldTicks == 60) {
            if (!ShaderCompatibility.externalShadersActive())
                throw new AssertionError("Iris stopped rendering after returning from the Labyrinth");
            ClientSmokeTest.verifyGraphicsAndTaa();
            Asterion.LOGGER.info("ASTERION_PORTAL PASS: entered the portal and returned while Iris and Distant Horizons stayed active");
            client.stop();
        }
    }
}
