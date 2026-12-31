package io.github.tdwolff.arrakis.test;

import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.character.Background;
import io.github.tdwolff.arrakis.character.Character;
import io.github.tdwolff.arrakis.character.Characters;
import io.github.tdwolff.arrakis.client.CharacterScreen;
import io.github.tdwolff.arrakis.worm.WormTerrain;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * Development only: ./gradlew runPhotos -Pphotos=character plays through the character builder as a new player would, by
 * pressing its buttons, then focuses as a Mentat, dies, and resets. It logs who the player is at every point.
 */
final class CharacterPhotographer {
    private static int moment;
    private static int next = 20;

    private CharacterPhotographer() {}

    static void tick(Minecraft minecraft, Vec3 scene, int step) {
        if (step < next) {
            return;
        }
        next = step + 12;
        var server = minecraft.getSingleplayerServer();
        report(minecraft, "moment " + moment);
        switch (moment++) {
            case 0 -> grab(minecraft, "join");
            case 1 -> press(minecraft, "Caladan");
            case 2 -> press(minecraft, "Continue");
            case 3 -> press(minecraft, "Mentat");
            case 4 -> grab(minecraft, "choosing");
            case 5 -> press(minecraft, "Continue");
            case 6 -> press(minecraft, "Continue");
            case 7 -> press(minecraft, "Spice-touched");
            case 8 -> press(minecraft, "Begin");
            case 9 -> {
                server.execute(() -> {
                    ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
                    server.overworld().setDayTime(2500);
                    player.setGameMode(GameType.SURVIVAL);
                    player.teleportTo(scene.x, WormTerrain.height(server.overworld(), scene.x, scene.z), scene.z);
                });
                next = step + 60;
            }
            case 10 -> {
                KeyMapping.set(key(minecraft, "key.arrakis.focus"), true);
                next = step + 45;
            }
            case 11 -> grab(minecraft, "focusing");
            case 12 -> {
                KeyMapping.releaseAll();
                minecraft.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
            }
            case 13 -> grab(minecraft, "spice_eyes");
            case 14 -> {
                minecraft.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
                server.execute(() -> server.getPlayerList().getPlayers().getFirst().kill());
                next = step + 30;
            }
            case 15 -> {
                minecraft.player.respawn();
                minecraft.setScreen(null);
                next = step + 60;
            }
            case 16 -> server.execute(() -> server.getCommands().performPrefixedCommand(
                    server.createCommandSourceStack(), "arrakis character reset @a"));
            case 17 -> {
                grab(minecraft, "reset");
                Arrakis.LOGGER.info("CHARACTER screen after reset: {}", minecraft.screen);
            }
            default -> minecraft.stop();
        }
    }

    private static void report(Minecraft minecraft, String when) {
        var server = minecraft.getSingleplayerServer();
        String screen = minecraft.screen == null ? "none" : minecraft.screen.getClass().getSimpleName();
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
            Character character = Characters.of(player);
            Arrakis.LOGGER.info("CHARACTER {}: screen {}, asking {}, {} {}, health {} of {}, items {}", when, screen, Characters.isAsking(player),
                    character, character != null && character.background() == Background.MENTAT ? "(Mentat)" : "", player.getHealth(),
                    player.getMaxHealth(), player.getInventory().items.stream().filter(stack -> !stack.isEmpty()).toList());
        });
    }

    private static com.mojang.blaze3d.platform.InputConstants.Key key(Minecraft minecraft, String name) {
        for (KeyMapping mapping : minecraft.options.keyMappings) {
            if (mapping.getName().equals(name)) {
                return mapping.getKey();
            }
        }
        throw new IllegalStateException("no key " + name);
    }

    private static void press(Minecraft minecraft, String text) {
        if (minecraft.screen instanceof CharacterScreen screen) {
            for (GuiEventListener widget : screen.children()) {
                if (widget instanceof AbstractButton button && button.getMessage().getString().equals(text)) {
                    button.onPress();
                    return;
                }
            }
        }
        Arrakis.LOGGER.error("CHARACTER could not press {} on {}", text, minecraft.screen);
    }

    private static void grab(Minecraft minecraft, String name) {
        Screenshot.grab(minecraft.gameDirectory, "flow_" + name + ".png", minecraft.getMainRenderTarget(), message -> {});
    }
}
