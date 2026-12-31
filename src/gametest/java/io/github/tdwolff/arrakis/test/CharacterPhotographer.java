package io.github.tdwolff.arrakis.test;

import io.github.tdwolff.arrakis.character.Allegiance;
import io.github.tdwolff.arrakis.character.Background;
import io.github.tdwolff.arrakis.character.Character;
import io.github.tdwolff.arrakis.character.Homeworld;
import io.github.tdwolff.arrakis.character.Look;
import io.github.tdwolff.arrakis.client.CharacterScreen;
import io.github.tdwolff.arrakis.client.MentalMap;
import io.github.tdwolff.arrakis.worm.WormTerrain;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Development only: ./gradlew runPhotos -Pphotos=character photographs the character builder and the mental map. */
final class CharacterPhotographer {
    private static final int SHOT = 24;
    private static final List<Character> PEOPLE = List.of(
            new Character(Homeworld.CALADAN, Background.TROOPER, Allegiance.ATREIDES, Look.NEWCOMER),
            new Character(Homeworld.ARRAKIS, Background.SWORDMASTER, Allegiance.FREMEN, Look.NEWCOMER),
            new Character(Homeworld.CALADAN, Background.SWORDMASTER, Allegiance.ATREIDES, Look.NEWCOMER),
            new Character(Homeworld.TRADER, Background.MENTAT, Allegiance.SMUGGLERS, Look.NEWCOMER),
            new Character(Homeworld.GIEDI_PRIME, Background.PLANETOLOGIST, Allegiance.HARKONNEN, Look.NEWCOMER),
            new Character(Homeworld.ARRAKIS, Background.BENE_GESSERIT, Allegiance.FREMEN, Look.SPICE_TOUCHED));
    private static final int[] STEPS = {0, 1, 1, 1, 2, 3};

    private static List<MentalMap.Place> places;

    private CharacterPhotographer() {}

    static void tick(Minecraft minecraft, Vec3 scene, int step) {
        var server = minecraft.getSingleplayerServer();
        if (step == 0) {
            server.execute(() -> {
                var level = server.overworld();
                level.setDayTime(2500);
                places = recall(level.getChunkSource().randomState().router().continents(), scene);
                server.getPlayerList().getPlayers().getFirst().teleportTo(scene.x, WormTerrain.height(level, scene.x, scene.z) + 2, scene.z);
            });
            return;
        }
        minecraft.player.setXRot(2);
        if (step < 100 || places == null) {
            return;
        }
        int shot = (step - 100) / SHOT;
        int time = (step - 100) % SHOT;
        if (shot < PEOPLE.size()) {
            if (time == 0) {
                CharacterScreen screen = new CharacterScreen(PEOPLE.get(shot), character -> {});
                minecraft.setScreen(screen);
                screen.goTo(STEPS[shot]);
            } else if (time == SHOT - 2) {
                grab(minecraft, "character_" + shot);
            }
            return;
        }
        int look = shot - PEOPLE.size();
        if (look < 3 && minecraft.screen != null) {
            minecraft.setScreen(null);
        }
        if (look >= 2) {
            // Last, the smallest window the game lays out for, with the most text.
            if (look == 2 && time == 0) {
                MentalMap.show(0, places);
                minecraft.getWindow().setWindowed(640, 480);
            } else if (look == 3 && time == 0) {
                CharacterScreen screen = new CharacterScreen(PEOPLE.get(3), character -> {});
                minecraft.setScreen(screen);
                screen.goTo(1);
            } else if (look == 3 && time == SHOT - 2) {
                grab(minecraft, "character_small");
            } else if (look == 4) {
                minecraft.stop();
            }
            return;
        }
        // Towards the nearest rocks, then a little to one side of the next place.
        minecraft.player.setYRot(places.get(look).bearing() + 22);
        MentalMap.show(Math.min(1, time / 14F), places);
        if (time == SHOT - 2) {
            grab(minecraft, "mental_map_" + look);
        }
    }

    private static List<MentalMap.Place> recall(DensityFunction rock, Vec3 from) {
        List<MentalMap.Place> found = new ArrayList<>();
        for (int distance = 32; distance < 1200 && found.size() < 3; distance += 16) {
            for (int angle = 0; angle < 360 && found.size() < 3; angle += 6) {
                double x = from.x - Mth.sin(angle * Mth.DEG_TO_RAD) * distance;
                double z = from.z + Mth.cos(angle * Mth.DEG_TO_RAD) * distance;
                if (rock.compute(new DensityFunction.SinglePointContext((int) x, 0, (int) z)) > 0.3
                        && found.stream().allMatch(place -> Math.abs(Mth.wrapDegrees(place.bearing() - angle(from, x, z))) > 35)) {
                    found.add(new MentalMap.Place("rocks", angle(from, x, z), MentalMap.Distance.of(distance), 0xD98A5C));
                }
            }
        }
        found.add(new MentalMap.Place("home", angle(from, 0, 0), MentalMap.Distance.of(from.horizontalDistance()), 0xF3DCB4));
        found.add(new MentalMap.Place("deep_desert", angle(from, from.x * 3, from.z * 3), MentalMap.Distance.of(2000 - from.horizontalDistance()), 0xB7A0E0));
        return found;
    }

    private static float angle(Vec3 from, double x, double z) {
        return (float) (Mth.atan2(-(x - from.x), z - from.z) * Mth.RAD_TO_DEG);
    }

    private static void grab(Minecraft minecraft, String name) {
        Screenshot.grab(minecraft.gameDirectory, name + ".png", minecraft.getMainRenderTarget(), message -> {});
    }
}
