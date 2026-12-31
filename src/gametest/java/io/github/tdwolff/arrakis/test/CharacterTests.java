package io.github.tdwolff.arrakis.test;

import com.mojang.authlib.GameProfile;
import com.mojang.serialization.JsonOps;
import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.character.Allegiance;
import io.github.tdwolff.arrakis.character.Background;
import io.github.tdwolff.arrakis.character.Character;
import io.github.tdwolff.arrakis.character.CharacterData;
import io.github.tdwolff.arrakis.character.Characters;
import io.github.tdwolff.arrakis.character.Homeworld;
import io.github.tdwolff.arrakis.character.Look;
import io.github.tdwolff.arrakis.character.MentalPlace;
import io.github.tdwolff.arrakis.character.Recollection;
import io.github.tdwolff.arrakis.registry.ArrakisAttachments;
import io.github.tdwolff.arrakis.registry.ArrakisBlocks;
import io.github.tdwolff.arrakis.water.DewCollectorBlockEntity;
import io.github.tdwolff.arrakis.water.Thirst;
import io.github.tdwolff.arrakis.water.ThirstData;
import io.github.tdwolff.arrakis.worm.WormHearing;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

@GameTestHolder(Arrakis.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CharacterTests {
    private static final BlockPos MIDDLE = new BlockPos(1, 2, 1);

    private static Character who(Homeworld homeworld, Background background) {
        return new Character(homeworld, background, Allegiance.UNALIGNED, Look.NEWCOMER);
    }

    private static Player player(GameTestHelper helper, Homeworld homeworld, Background background) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(helper.absolutePos(MIDDLE).getCenter());
        Characters.choose(player, who(homeworld, background));
        return player;
    }

    private static ServerPlayer pretend(GameTestHelper helper) {
        return new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "character-test"));
    }

    @GameTest(template = "empty")
    public static void outlivesDeathAndReset(GameTestHelper helper) {
        // One whose connection quietly drops everything, so that syncing works as it would for a real player.
        ServerPlayer player = pretend(helper);
        Characters.choose(player, new Character(Homeworld.CALADAN, Background.TROOPER, Allegiance.FREMEN, Look.SPICE_TOUCHED));
        helper.assertTrue(player.getMaxHealth() == 24 && player.getHealth() == 24, "a trooper has " + player.getHealth() + " health");
        helper.assertTrue(player.getInventory().countItem(ArrakisBlocks.WATER_JUG.get()) == 1, "no starting jug");
        player.getInventory().clearContent();

        // What the game does when a dead player comes back.
        ServerPlayer again = pretend(helper);
        again.restoreFrom(player, false);
        Characters.onRespawn(new PlayerEvent.PlayerRespawnEvent(again, false));
        Character kept = Characters.of(again);
        helper.assertTrue(kept != null && kept.background() == Background.TROOPER && kept.look() == Look.SPICE_TOUCHED, "forgotten after death: " + kept);
        helper.assertTrue(!Characters.isAsking(again), "asked again after death");
        helper.assertTrue(again.getMaxHealth() == 24 && again.getHealth() == 24, "came back with " + again.getHealth() + " health");
        helper.assertTrue(again.getInventory().isEmpty(), "starting items came back after death");

        again.getInventory().add(new ItemStack(Items.DIAMOND, 5));
        again.giveExperienceLevels(7);
        Characters.reset(again);
        helper.assertTrue(Characters.of(again) == null && Characters.isAsking(again), "the reset did not ask again");
        helper.assertTrue(again.getMaxHealth() == 20 && again.getHealth() == 20, "the reset left " + again.getMaxHealth() + " health");
        helper.assertTrue(again.getInventory().countItem(Items.DIAMOND) == 5 && again.experienceLevel == 7, "the reset took items or experience");
        again.hurt(helper.getLevel().damageSources().fall(), 10);
        helper.assertTrue(again.getHealth() == 20, "hurt while choosing");
        Characters.choose(again, who(Homeworld.TRADER, Background.MENTAT));
        helper.assertTrue(again.getInventory().countItem(Items.LEATHER) == 6, "no starting items after a reset");
        helper.assertTrue(again.getInventory().countItem(Items.DIAMOND) == 5 && again.experienceLevel == 7, "choosing again took items or experience");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void isSaved(GameTestHelper helper) {
        for (Homeworld homeworld : Homeworld.values()) {
            for (Background background : Background.values()) {
                Player player = player(helper, homeworld, background);
                CharacterData data = player.getData(ArrakisAttachments.CHARACTER);
                var saved = CharacterData.CODEC.encodeStart(JsonOps.INSTANCE, data).getOrThrow();
                helper.assertTrue(CharacterData.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow().equals(data), "changed by saving: " + saved);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void knifeFollowsOrigin(GameTestHelper helper) {
        for (Homeworld homeworld : Homeworld.values()) {
            for (Allegiance allegiance : Allegiance.values()) {
                boolean desert = homeworld == Homeworld.ARRAKIS || allegiance == Allegiance.FREMEN;
                var knife = new Character(homeworld, Background.SWORDMASTER, allegiance, Look.NEWCOMER).kit().getFirst();
                helper.assertTrue(knife.is(desert ? ArrakisBlocks.FREMEN_CRYSKNIFE : ArrakisBlocks.OFFWORLD_CRYSKNIFE), "wrong knife for " + homeworld + ", " + allegiance);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void homeworldsChangeTheBody(GameTestHelper helper) {
        helper.assertTrue(player(helper, Homeworld.GIEDI_PRIME, Background.MENTAT).getAttributeValue(Attributes.BLOCK_BREAK_SPEED) == 1.2, "Giedi Prime mines no faster");
        double usual = waterLost(helper, Homeworld.CALADAN);
        double arrakis = waterLost(helper, Homeworld.ARRAKIS) / usual;
        double giedi = waterLost(helper, Homeworld.GIEDI_PRIME) / usual;
        helper.assertTrue(Math.abs(arrakis - 0.85) < 0.06, "Arrakis loses " + arrakis + " times the water");
        helper.assertTrue(Math.abs(giedi - 1.1) < 0.06, "Giedi Prime loses " + giedi + " times the water");
        helper.assertTrue(who(Homeworld.CALADAN, Background.MENTAT).heatGain() == 1.2, "Caladan heats up as usual");
        helper.succeed();
    }

    /** Half drops lost per tick, measured in the shade so that heat plays no part. */
    private static double waterLost(GameTestHelper helper, Homeworld homeworld) {
        helper.setBlock(MIDDLE.above(3), ArrakisBlocks.DESERT_ROCK.get());
        Player player = player(helper, homeworld, Background.MENTAT);
        ThirstData data = player.getData(ArrakisAttachments.THIRST);
        int ticks = 0;
        while (data.water() > 4 && ticks < 200_000) {
            Thirst.setHeat(player, 0);
            Thirst.tick(player, data);
            ticks++;
        }
        return 16.0 / ticks;
    }

    @GameTest(template = "empty")
    public static void swordmasterHitsHarderWithBlades(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.getInventory().setItem(0, ArrakisBlocks.FREMEN_CRYSKNIFE.toStack());
        Characters.choose(player, who(Homeworld.TRADER, Background.SWORDMASTER));
        double armed = player.getAttributeValue(Attributes.ATTACK_DAMAGE);
        player.getInventory().setItem(0, ItemStack.EMPTY);
        Characters.choose(player, who(Homeworld.TRADER, Background.SWORDMASTER));
        double empty = player.getAttributeValue(Attributes.ATTACK_DAMAGE);
        helper.assertTrue(armed - empty == 2, "a blade adds " + (armed - empty));
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void beneGesseritWalksSoftly(GameTestHelper helper) {
        double usual = noiseOfWalking(helper, Background.MENTAT);
        double soft = noiseOfWalking(helper, Background.BENE_GESSERIT);
        helper.assertTrue(Math.abs(soft / usual - 0.75) < 0.01, "a soft step is " + soft / usual + " as loud");
        helper.succeed();
    }

    private static double noiseOfWalking(GameTestHelper helper, Background background) {
        helper.setBlock(MIDDLE.below(), ArrakisBlocks.DUNE_SAND.get());
        helper.setBlock(MIDDLE.below(2), ArrakisBlocks.DESERT_ROCK.get());
        Player player = player(helper, Homeworld.TRADER, background);
        player.setPos(helper.absoluteVec(new Vec3(1.5, 2, 1.5)));
        for (int i = 0; i < 100; i++) {
            player.setPos(player.position().add(i % 2 == 0 ? 0.2 : -0.2, 0, 0));
            player.setOnGround(true);
            WormHearing.listen(player);
        }
        return player.getData(ArrakisAttachments.WORM_NOISE).loudness();
    }

    @GameTest(template = "empty", skyAccess = true)
    public static void planetologistGetsMoreFromPlantsAndDew(GameTestHelper helper) {
        Player player = player(helper, Homeworld.TRADER, Background.PLANETOLOGIST);
        for (int i = 0; i < 200; i++) {
            int count = Block.getDrops(ArrakisBlocks.SCRUB_BUSH.get().defaultBlockState(), helper.getLevel(), helper.absolutePos(MIDDLE), null, player, ItemStack.EMPTY)
                    .stream().mapToInt(ItemStack::getCount).sum();
            helper.assertTrue(count == 3, "a bush gave " + count);
        }
        helper.setBlock(MIDDLE.below(), ArrakisBlocks.DESERT_ROCK.get());
        helper.setBlock(MIDDLE, ArrakisBlocks.DEW_COLLECTOR.get());
        BlockPos pos = helper.absolutePos(MIDDLE);
        var state = helper.getBlockState(MIDDLE);
        ArrakisBlocks.DEW_COLLECTOR.get().setPlacedBy(helper.getLevel(), pos, state, player, ItemStack.EMPTY);
        DewCollectorBlockEntity collector = helper.getBlockEntity(MIDDLE);
        collector.gather(0, DewCollectorBlockEntity.DUSK, 0);
        collector.gather(8000, DewCollectorBlockEntity.DUSK + 8000, 0);
        helper.assertTrue(collector.drinks() == 4, "eight tenths of a night gave " + collector.drinks() + " drinks");
        helper.assertTrue(player.getData(ArrakisAttachments.CHARACTER).collectors().size() == 1, "the collector was not remembered");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void mentatRecallsRealRocks(GameTestHelper helper) {
        var router = TerrainTests.router(helper, 42);
        for (Vec3 from : new Vec3[]{new Vec3(400, 70, 900), new Vec3(3000, 70, 200), new Vec3(-2600, 70, 2600)}) {
            long start = System.nanoTime();
            var rocks = Recollection.rocks(router.continents(), router.veinGap(), from);
            long took = (System.nanoTime() - start) / 1_000_000;
            helper.assertTrue(!rocks.isEmpty(), "no rocks recalled from " + from);
            helper.assertTrue(took < 200, "recalling took " + took + " ms");
            for (MentalPlace place : rocks) {
                boolean found = false;
                double angle = Math.toRadians(place.bearing());
                for (int out = 0; out < 1700 && !found; out += 4) {
                    int x = (int) (from.x - Math.sin(angle) * out);
                    int z = (int) (from.z + Math.cos(angle) * out);
                    found = TerrainTests.at(router.continents(), x, z) > 0.28
                            || router.veinGap().compute(new net.minecraft.world.level.levelgen.DensityFunction.SinglePointContext(x, 66, z)) > -2.5;
                }
                helper.assertTrue(found, "nothing lies towards " + place);
            }
        }
        helper.succeed();
    }
}
