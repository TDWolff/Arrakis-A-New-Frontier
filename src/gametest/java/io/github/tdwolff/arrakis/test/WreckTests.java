package io.github.tdwolff.arrakis.test;

import io.github.tdwolff.arrakis.Arrakis;
import io.github.tdwolff.arrakis.registry.ArrakisAttachments;
import io.github.tdwolff.arrakis.registry.ArrakisBlocks;
import io.github.tdwolff.arrakis.registry.ArrakisEntities;
import io.github.tdwolff.arrakis.registry.ArrakisGear;
import io.github.tdwolff.arrakis.registry.WreckBlocks;
import io.github.tdwolff.arrakis.worm.SinkholeEntity;
import io.github.tdwolff.arrakis.worm.WormAge;
import io.github.tdwolff.arrakis.worm.WormEntity;
import io.github.tdwolff.arrakis.wreck.LockerBlock;
import io.github.tdwolff.arrakis.wreck.NearestWrecks;
import io.github.tdwolff.arrakis.wreck.SafeZones;
import io.github.tdwolff.arrakis.wreck.WreckPiece;
import io.github.tdwolff.arrakis.wreck.WreckShape;
import io.github.tdwolff.arrakis.wreck.WreckStructure;
import io.github.tdwolff.arrakis.wreck.WreckTier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.presets.WorldPreset;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@GameTestHolder(Arrakis.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WreckTests {
    private static final int LENGTH = 40;
    private static final int WIDTH = 16;

    @GameTest(template = "empty")
    public static void wrecksAreWhole(GameTestHelper helper) {
        for (WreckTier tier : WreckTier.values()) {
            int[] scrapRange = switch (tier) {
                case SMALL -> new int[] {3, 5};
                case MEDIUM -> new int[] {10, 14};
                case LARGE -> new int[] {30, 40};
            };
            int[] lockerRange = switch (tier) {
                case SMALL -> new int[] {1, 1};
                case MEDIUM -> new int[] {3, 4};
                case LARGE -> new int[] {9, 12};
            };
            long building = 0;
            int seeds = tier == WreckTier.LARGE ? 6 : 24;
            for (int seed = 0; seed < seeds; seed++) {
                String name = tier + " " + seed;
                WreckShape shape = new WreckShape(tier, seed, seed);
                long started = System.nanoTime();
                var blocks = shape.blocks();
                building += System.nanoTime() - started;
                helper.assertTrue(blocks.equals(new WreckShape(tier, seed, seed).blocks()), name + " is different the second time");
                int lockers = 0;
                int loose = 0;
                Set<BlockPos> solid = new HashSet<>();
                for (var entry : blocks.long2ObjectEntrySet()) {
                    BlockPos pos = BlockPos.of(entry.getLongKey());
                    BlockState state = entry.getValue();
                    if (state.isAir()) {
                        continue;
                    }
                    solid.add(pos);
                    lockers += state.is(WreckBlocks.LOCKER.get()) ? 1 : 0;
                    loose += state.is(WreckBlocks.LOOSE_PLATING.get()) ? 1 : 0;
                    helper.assertTrue(Math.hypot(pos.getX(), pos.getZ()) <= tier.reach + 0.5, name + " sticks out at " + pos.toShortString());
                    helper.assertTrue(shape.distance(pos.getX(), pos.getZ()) < 2.5, name + " has a block outside its outline at " + pos.toShortString());
                    helper.assertTrue(pos.getY() > -12 && pos.getY() < 20, name + " is cut off at " + pos.toShortString());
                }
                helper.assertTrue(lockers >= lockerRange[0] && lockers <= lockerRange[1], name + " has " + lockers + " lockers");
                helper.assertTrue(loose >= scrapRange[0] && loose <= scrapRange[1], name + " has " + loose + " scrap");
                int floating = floating(solid);
                helper.assertTrue(floating == 0, name + " has " + floating + " blocks in the air");
            }
            Arrakis.LOGGER.info("WRECK SHAPE {}: {} ms", tier, building / 1_000_000 / seeds);
        }
        helper.succeed();
    }

    private static int floating(Set<BlockPos> solid) {
        var queue = new java.util.ArrayDeque<BlockPos>();
        var held = new HashSet<BlockPos>();
        solid.stream().filter(pos -> pos.getY() <= 0).forEach(pos -> {
            held.add(pos);
            queue.add(pos);
        });
        while (!queue.isEmpty()) {
            for (BlockPos next : BlockPos.betweenClosed(queue.peek().offset(-1, -1, -1), queue.remove().offset(1, 1, 1))) {
                if (solid.contains(next) && !held.contains(next)) {
                    held.add(next.immutable());
                    queue.add(next.immutable());
                }
            }
        }
        return solid.size() - held.size();
    }

    /** Builds each wreck far from the other tests, compares it with its design, and walks in to every locker. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void wrecksCanBeWalkedInto(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (WreckTier tier : WreckTier.values()) {
            for (int turns = 0; turns < (tier == WreckTier.LARGE ? 1 : 4); turns++) {
                String name = tier + " turned " + turns;
                BlockPos corner = helper.absolutePos(BlockPos.ZERO).offset(3000 + turns * 200, 0, 3000 + tier.ordinal() * 400);
                BlockPos middle = new BlockPos(corner.getX(), level.getMinBuildHeight() + 20, corner.getZ());
                WreckPiece piece = new WreckPiece(tier, middle, 11 + turns, turns);
                var box = piece.getBoundingBox();
                BlockState sand = ArrakisBlocks.DUNE_SAND.get().defaultBlockState();
                for (int x = box.minX(); x <= box.maxX(); x++) {
                    for (int z = box.minZ(); z <= box.maxZ(); z++) {
                        for (int y = 14; y < 20; y++) {
                            level.setBlock(new BlockPos(x, level.getMinBuildHeight() + y, z), sand, net.minecraft.world.level.block.Block.UPDATE_KNOWN_SHAPE);
                        }
                    }
                }
                long started = System.nanoTime();
                piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), level.random, box, new ChunkPos(middle), middle);
                Arrakis.LOGGER.info("WRECK BUILT {}: {} ms", name, (System.nanoTime() - started) / 1_000_000);
                List<BlockPos> lockers = new java.util.ArrayList<>();
                for (var entry : piece.shape().blocks().long2ObjectEntrySet()) {
                    BlockPos pos = BlockPos.of(entry.getLongKey());
                    if (pos.getY() >= -12) {
                        BlockState there = level.getBlockState(middle.offset(pos));
                        helper.assertTrue(there == entry.getValue(), name + " has " + there + " at " + pos.toShortString() + ", not " + entry.getValue());
                    }
                    if (entry.getValue().is(WreckBlocks.LOCKER.get())) {
                        lockers.add(middle.offset(pos));
                    }
                }
                Set<BlockPos> reached = walk(level, new BlockPos(box.minX() + 1, middle.getY(), box.minZ() + 1), box);
                for (BlockPos locker : lockers) {
                    BlockPos front = locker.relative(level.getBlockState(locker).getValue(LockerBlock.FACING));
                    helper.assertTrue(reached.contains(front) || reached.contains(front.below()), name + ": nobody can get to the locker at " + locker.subtract(middle).toShortString());
                }
            }
        }
        helper.succeed();
    }

    /** Everywhere someone can get to on foot, stepping up one block at a time and dropping at most three. */
    private static Set<BlockPos> walk(ServerLevel level, BlockPos start, net.minecraft.world.level.levelgen.structure.BoundingBox box) {
        BlockPos from = start;
        while (!isClear(level, from)) {
            from = from.above();
        }
        var queue = new java.util.ArrayDeque<BlockPos>(List.of(from));
        Set<BlockPos> reached = new HashSet<>(queue);
        while (!queue.isEmpty()) {
            BlockPos at = queue.remove();
            for (net.minecraft.core.Direction side : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                for (int up = 1; up >= -3; up--) {
                    BlockPos next = at.relative(side).above(up);
                    boolean stands = box.isInside(next) && isClear(level, next) && isClear(level, next.above()) && !isClear(level, next.below());
                    boolean fits = up <= 0 ? isClear(level, at.relative(side)) && isClear(level, at.relative(side).above()) : isClear(level, at.above(2));
                    if (stands && fits && reached.add(next)) {
                        queue.add(next);
                        break;
                    }
                }
            }
        }
        return reached;
    }

    private static boolean isClear(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    @GameTest(template = "field", skyAccess = true)
    public static void wormsStayOutOfSafeZones(GameTestHelper helper) {
        field(helper);
        WreckPiece wreck = wreck(helper, new BlockPos(34, 2, 8));
        WormEntity worm = new WormEntity(ArrakisEntities.WORM.get(), helper.getLevel());
        worm.setAge(WormAge.JUVENILE);
        worm.setPos(helper.absoluteVec(new Vec3(2, 2, 8)));
        worm.strikeFromBelow(false);
        worm.headFor(helper.absoluteVec(new Vec3(34, 2, 8)));
        double nearest = Double.MAX_VALUE;
        for (int i = 0; i < 1000 && !worm.isDiving(); i++) {
            worm.tick();
            nearest = Math.min(nearest, wreck.distance(worm.getX(), worm.getZ()));
        }
        helper.assertTrue(worm.isDiving(), "the worm did not give up");
        helper.assertTrue(nearest >= WreckShape.SAFE + WormAge.JUVENILE.width * 0.5 - 0.01 && nearest < 16, "it came within " + nearest);
        remove(helper, wreck);
        helper.succeed();
    }

    @GameTest(template = "field", skyAccess = true)
    public static void safeZonesFollowTheWreck(GameTestHelper helper) {
        field(helper);
        WreckPiece wreck = wreck(helper, new BlockPos(20, 2, 8));
        ServerLevel level = helper.getLevel();
        for (int x = 0; x < LENGTH; x++) {
            for (int z = 0; z < WIDTH; z++) {
                Vec3 at = helper.absoluteVec(new Vec3(x + 0.5, 2, z + 0.5));
                helper.assertTrue(SafeZones.covers(level, at.x, at.z) == wreck.distance(at.x, at.z) <= WreckShape.SAFE, "wrong at " + x + ", " + z);
            }
        }
        Vec3 inside = helper.absoluteVec(new Vec3(20, 2, 8));
        Vec3 outside = helper.absoluteVec(new Vec3(1, 2, 8));
        helper.assertTrue(SafeZones.covers(level, inside.x, inside.z) && !SafeZones.covers(level, outside.x, outside.z), "the zone is in the wrong place");
        helper.assertTrue(!SinkholeEntity.hasRoom(level, inside, WormAge.JUVENILE), "a sinkhole could open under the wreck");
        remove(helper, wreck);
        helper.assertTrue(!SafeZones.covers(level, inside.x, inside.z), "the test left its wreck behind");
        helper.succeed();
    }

    @GameTest(template = "field", skyAccess = true)
    public static void thumpersAreNotHeardAtWrecks(GameTestHelper helper) {
        field(helper);
        WreckPiece wreck = wreck(helper, new BlockPos(20, 2, 8));
        BlockPos place = new BlockPos(20, 2, 8);
        helper.setBlock(place, ArrakisBlocks.THUMPER.get());
        var thumper = (io.github.tdwolff.arrakis.worm.ThumperBlockEntity) helper.getBlockEntity(place);
        for (int i = 0; i < 4; i++) {
            thumper.wind();
        }
        var ticker = helper.getBlockState(place).getTicker(helper.getLevel(), ArrakisBlocks.THUMPER_ENTITY.get());
        for (int i = 0; i < 1000; i++) {
            ticker.tick(helper.getLevel(), helper.absolutePos(place), helper.getBlockState(place), thumper);
        }
        double noise = thumper.saveWithoutMetadata(helper.getLevel().registryAccess()).getDouble("Noise");
        helper.assertTrue(thumper.isPounding() && noise == 0, "it built up " + noise + " noise");
        remove(helper, wreck);
        helper.succeed();
    }

    @GameTest(template = "field", skyAccess = true)
    public static void lockersOpenOnce(GameTestHelper helper) {
        field(helper);
        BlockPos place = new BlockPos(8, 2, 8);
        helper.setBlock(place, WreckBlocks.LOCKER.get());
        helper.useBlock(place);
        helper.assertTrue(helper.getBlockState(place).getValue(LockerBlock.OPEN), "it stayed shut");
        helper.assertItemEntityCountIs(ArrakisGear.SEALING_RESIN.get(), place, 3, 1);
        helper.useBlock(place);
        helper.getLevel().destroyBlock(helper.absolutePos(place), true);
        helper.assertItemEntityCountIs(ArrakisGear.SEALING_RESIN.get(), place, 3, 1);
        helper.succeed();
    }

    /** Finds every wreck in part of a few made-up worlds. Counts them, checks where they lie, and measures how far apart they are. */
    @GameTest(template = "empty")
    public static void wrecksAreAsCommonAndAsFarApartAsPlanned(GameTestHelper helper) {
        record Found(WreckTier tier, BlockPos at) {}
        // In chunks from the middle of the world. Takes in the start of the deep desert.
        int edge = 240;
        var registries = helper.getLevel().registryAccess();
        var generator = registries.registryOrThrow(Registries.WORLD_PRESET)
                .getOrThrow(ResourceKey.<WorldPreset>create(Registries.WORLD_PRESET, Arrakis.id("arrakis"))).createWorldDimensions().overworld();
        var settings = ((net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator) generator).generatorSettings().value();
        int[] counts = new int[WreckTier.values().length];
        double[][] nearest = new double[counts.length][counts.length];
        for (double[] row : nearest) {
            java.util.Arrays.fill(row, Double.MAX_VALUE);
        }
        long[] seeds = {1, 42, 20261230};
        long started = System.nanoTime();
        for (long seed : seeds) {
            var random = RandomState.create(settings, registries.lookupOrThrow(Registries.NOISE), seed);
            List<Found> wrecks = new java.util.ArrayList<>();
            for (WreckTier tier : WreckTier.values()) {
                var set = registries.registryOrThrow(Registries.STRUCTURE_SET).get(ResourceKey.<StructureSet>create(Registries.STRUCTURE_SET, Arrakis.id(tier.getSerializedName() + "_wrecks")));
                var structure = (WreckStructure) set.structures().getFirst().structure().value();
                var placement = (RandomSpreadStructurePlacement) set.placement();
                int half = edge / placement.spacing() + 1;
                for (int i = -half; i < half; i++) {
                    for (int j = -half; j < half; j++) {
                        ChunkPos chunk = placement.getPotentialStructureChunk(seed, i * placement.spacing(), j * placement.spacing());
                        if (Math.abs(chunk.x) > edge || Math.abs(chunk.z) > edge) {
                            continue;
                        }
                        structure.findValidGenerationPoint(new Structure.GenerationContext(registries, generator, generator.getBiomeSource(), random,
                                helper.getLevel().getStructureManager(), seed, chunk, helper.getLevel(), structure.biomes()::contains))
                                .ifPresent(point -> wrecks.add(new Found(tier, point.position())));
                    }
                }
            }
            for (Found wreck : wrecks) {
                counts[wreck.tier.ordinal()]++;
                BlockPos at = wreck.at;
                double islands = random.router().continents().compute(new DensityFunction.SinglePointContext(at.getX(), 0, at.getZ()));
                helper.assertTrue(islands < 0.2, "a wreck lies on rock");
                helper.assertTrue(wreck.tier != WreckTier.LARGE || Math.hypot(at.getX(), at.getZ()) > 1900, "a large wreck lies outside the deep desert");
                for (Found other : wrecks) {
                    if (other != wreck) {
                        double gap = (Math.hypot(at.getX() - other.at.getX(), at.getZ() - other.at.getZ()) - wreck.tier.reach - other.tier.reach) / 16;
                        int wanted = Math.max(wreck.tier.space, other.tier.space);
                        helper.assertTrue(gap >= wanted, "seed " + seed + ": " + wreck.tier + " and " + other.tier + " are only " + gap + " chunks apart");
                        nearest[wreck.tier.ordinal()][other.tier.ordinal()] = Math.min(nearest[wreck.tier.ordinal()][other.tier.ordinal()], gap);
                    }
                }
            }
        }
        Arrakis.LOGGER.info("WRECKS nearest, in chunks: {}, {} ms", java.util.Arrays.deepToString(nearest), (System.nanoTime() - started) / 1_000_000);
        for (WreckTier tier : WreckTier.values()) {
            // A view of 36 chunks is a square of 73.
            double inView = counts[tier.ordinal()] / (double) seeds.length * 73 * 73 / Math.pow(edge * 2 + 1, 2);
            Arrakis.LOGGER.info("WRECKS {}: {} in view of 36 chunks", tier, Math.round(inView * 100) / 100.0);
            double least = tier == WreckTier.SMALL ? 1.6 : tier == WreckTier.MEDIUM ? 0.75 : 0.2;
            double most = tier == WreckTier.SMALL ? 2.5 : tier == WreckTier.MEDIUM ? 1.35 : 0.75;
            helper.assertTrue(inView >= least && inView <= most, tier + " wrecks: " + inView + " in view");
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void ourToolsReplaceStoneOnes(GameTestHelper helper) {
        ItemStack stone = ArrakisBlocks.LOOSE_STONE.toStack();
        ItemStack rock = ArrakisBlocks.DESERT_ROCK.toStack();
        ItemStack stick = new ItemStack(Items.STICK);
        ItemStack fibre = ArrakisBlocks.DESERT_FIBRE.toStack();
        ItemStack metal = ArrakisGear.SALVAGED_METAL.toStack();
        ItemStack resin = ArrakisGear.SEALING_RESIN.toStack();
        ItemStack none = ItemStack.EMPTY;
        for (ItemStack head : List.of(stone, rock)) {
            helper.assertTrue(craft(helper, 3, head, head, head, none, stick, none, none, stick, none).isEmpty(), "a Minecraft pickaxe can be made");
            helper.assertTrue(craft(helper, 1, head, head, stick).isEmpty(), "a Minecraft sword can be made");
            assertCrafts(helper, ArrakisGear.STONE_PICK.get(), craft(helper, 3, head, head, head, fibre, stick, none, none, stick, none));
        }
        assertCrafts(helper, ArrakisGear.SALVAGED_PICK.get(), craft(helper, 3, metal, metal, metal, resin, stick, none, none, stick, none));
        assertCrafts(helper, ArrakisBlocks.THUMPER.asItem(), craft(helper, 3, metal, metal, metal, metal, resin, metal, none, metal, none));
        ItemStack boots = ArrakisBlocks.SUITS.stream().filter(item -> item.getId().getPath().equals("patchwork_boots")).findFirst().orElseThrow().toStack();
        helper.assertTrue(!craft(helper, 3, resin, boots, resin, none, metal, none).isEmpty(), "the stillsuit boots can't be made");
        assertCrafts(helper, ArrakisGear.SCRUB_TORCH_ITEM.get(), craft(helper, 1, fibre, stick));
        BlockState plating = WreckBlocks.LOOSE_PLATING.get().defaultBlockState();
        BlockState hull = WreckBlocks.HULL.get().defaultBlockState();
        helper.assertTrue(ArrakisGear.STONE_PICK.toStack().isCorrectToolForDrops(plating) && !ArrakisGear.STONE_PICK.toStack().isCorrectToolForDrops(hull)
                && ArrakisGear.SALVAGED_PICK.toStack().isCorrectToolForDrops(hull), "the picks are too strong or too weak");
        helper.succeed();
    }

    private static void assertCrafts(GameTestHelper helper, Item expected, ItemStack made) {
        helper.assertTrue(made.is(expected), "expected " + expected + ", made " + made);
    }

    private static ItemStack craft(GameTestHelper helper, int width, ItemStack... items) {
        var input = CraftingInput.of(width, items.length / width, List.of(items));
        var level = helper.getLevel();
        return level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level)
                .map(recipe -> recipe.value().assemble(input, level.registryAccess())).orElse(ItemStack.EMPTY);
    }

    private static void field(GameTestHelper helper) {
        for (int x = 0; x < LENGTH; x++) {
            for (int z = 0; z < WIDTH; z++) {
                helper.setBlock(new BlockPos(x, 0, z), ArrakisBlocks.DARK_DESERT_ROCK.get());
                helper.setBlock(new BlockPos(x, 1, z), ArrakisBlocks.DUNE_SAND.get());
            }
        }
    }

    /** Records a wreck in the world's chunks, as if it had been there from the start, without building it. Its wings lie across the field. */
    private static WreckPiece wreck(GameTestHelper helper, BlockPos middle) {
        ServerLevel level = helper.getLevel();
        WreckPiece piece = new WreckPiece(WreckTier.SMALL, helper.absolutePos(middle), 7, 1);
        Structure structure = structure(level);
        ChunkPos home = new ChunkPos(piece.middle());
        level.getChunk(home.x, home.z).setStartForStructure(structure, new StructureStart(structure, home, 0, new PiecesContainer(List.of(piece))));
        var box = piece.getBoundingBox();
        ChunkPos.rangeClosed(new ChunkPos(box.minX() >> 4, box.minZ() >> 4), new ChunkPos(box.maxX() >> 4, box.maxZ() >> 4))
                .forEach(chunk -> level.getChunk(chunk.x, chunk.z).addReferenceForStructure(structure, home.toLong()));
        return piece;
    }

    private static void remove(GameTestHelper helper, WreckPiece piece) {
        ServerLevel level = helper.getLevel();
        level.getChunkAt(piece.middle()).setStartForStructure(structure(level), StructureStart.INVALID_START);
    }

    private static Structure structure(ServerLevel level) {
        return level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(Arrakis.id("small_wreck"));
    }

    /** What a Mentat recalls must be the same as what a search of every place around them finds. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void nearestWrecksAreFound(GameTestHelper helper) {
        long seed = 42;
        int furthest = 1600;
        var level = helper.getLevel();
        var registries = level.registryAccess();
        var generator = registries.registryOrThrow(Registries.WORLD_PRESET)
                .getOrThrow(ResourceKey.<WorldPreset>create(Registries.WORLD_PRESET, Arrakis.id("arrakis"))).createWorldDimensions().overworld();
        var settings = ((net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator) generator).generatorSettings().value();
        var random = RandomState.create(settings, registries.lookupOrThrow(Registries.NOISE), seed);
        NearestWrecks.Lookup lookup = (wreck, placement, chunk) -> wreck.findValidGenerationPoint(new Structure.GenerationContext(registries, generator,
                generator.getBiomeSource(), random, level.getStructureManager(), seed, chunk, level, wreck.biomes()::contains)).map(point -> point.position());
        var sets = registries.registryOrThrow(Registries.STRUCTURE_SET);
        Set<WreckTier> seen = new HashSet<>();
        for (Vec3 from : new Vec3[] {new Vec3(0, 70, 0), new Vec3(1500, 70, -900), new Vec3(3000, 70, 200), new Vec3(-3500, 70, 2600)}) {
            int[] looks = {0};
            long started = System.nanoTime();
            var found = NearestWrecks.of(sets, seed, from, furthest, (wreck, placement, chunk) -> {
                looks[0]++;
                return lookup.middle(wreck, placement, chunk);
            });
            Arrakis.LOGGER.info("NEAREST WRECKS from {}: {} ms, {} looks, {}", from, (System.nanoTime() - started) / 1_000_000, looks[0], found);
            for (StructureSet set : sets) {
                if (!(set.structures().getFirst().structure().value() instanceof WreckStructure wreck)) {
                    continue;
                }
                var placement = (RandomSpreadStructurePlacement) set.placement();
                double closest = Double.MAX_VALUE;
                for (int i = -5; i <= 5; i++) {
                    for (int j = -5; j <= 5; j++) {
                        ChunkPos chunk = placement.getPotentialStructureChunk(seed, ((int) from.x >> 4) + i * placement.spacing(), ((int) from.z >> 4) + j * placement.spacing());
                        BlockPos middle = Math.hypot(chunk.getMiddleBlockX() - from.x, chunk.getMiddleBlockZ() - from.z) > furthest + 100 ? null
                                : lookup.middle(wreck, placement, chunk).orElse(null);
                        double away = middle == null ? Double.MAX_VALUE : Math.hypot(middle.getX() + 0.5 - from.x, middle.getZ() + 0.5 - from.z);
                        if (away > wreck.tier.reach && away <= furthest) {
                            closest = Math.min(closest, away);
                        }
                    }
                }
                BlockPos recalled = found.get(wreck.tier);
                double away = recalled == null ? Double.MAX_VALUE : Math.hypot(recalled.getX() + 0.5 - from.x, recalled.getZ() + 0.5 - from.z);
                helper.assertTrue(away == closest, "from " + from + " the nearest " + wreck.tier + " wreck is " + closest + " away, not " + away);
                if (recalled != null) {
                    seen.add(wreck.tier);
                }
            }
        }
        helper.assertTrue(seen.size() == WreckTier.values().length, "only these sizes were ever found: " + seen);
        helper.succeed();
    }
}
