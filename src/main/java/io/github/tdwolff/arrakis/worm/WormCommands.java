package io.github.tdwolff.arrakis.worm;

import io.github.tdwolff.arrakis.character.Characters;
import io.github.tdwolff.arrakis.character.Look;
import io.github.tdwolff.arrakis.registry.ArrakisAttachments;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.tdwolff.arrakis.spice.SpiceBlow;
import io.github.tdwolff.arrakis.spice.SpiceBlows;
import io.github.tdwolff.arrakis.spice.SpiceSize;
import io.github.tdwolff.arrakis.storm.Sandstorm;
import io.github.tdwolff.arrakis.storm.Sandstorms;
import io.github.tdwolff.arrakis.water.Thirst;
import io.github.tdwolff.arrakis.water.ThirstData;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.Collection;
import java.util.List;

/** Operator commands for testing and tuning. */
public final class WormCommands {
    /** Ticks until a storm arrives that nobody wants to wait for. */
    private static final int SOON = 200;
    private static final int SPICE_AHEAD = 40;

    private WormCommands() {}

    public static void onRegister(RegisterCommandsEvent event) {
        var worm = operator("worm");
        for (WormAge age : WormAge.values()) {
            var summon = Commands.literal(age.getSerializedName()).executes(context -> summon(context.getSource(), age, null))
                    .then(Commands.literal("ahead").executes(context -> summon(context.getSource(), age, false)));
            if (age.comesFromBelow) {
                summon.then(Commands.literal("below").executes(context -> summon(context.getSource(), age, true)));
            }
            worm.then(summon);
        }
        var passing = Commands.literal("passing").executes(context -> pass(context.getSource(), null));
        for (WormAge age : WormAge.values()) {
            passing.then(Commands.literal(age.getSerializedName()).executes(context -> pass(context.getSource(), age)));
        }
        worm.then(passing);
        event.getDispatcher().register(Commands.literal("arrakis")
                .then(look())
                .then(operator("character").then(Commands.literal("reset")
                        .executes(context -> reset(context.getSource(), List.of(context.getSource().getPlayerOrException())))
                        .then(Commands.argument("players", EntityArgument.players())
                                .executes(context -> reset(context.getSource(), EntityArgument.getPlayers(context, "players"))))))
                .then(worm)
                .then(operator("storm").executes(context -> storm(context.getSource(), Sandstorm.WARNING))
                        .then(Commands.literal("now").executes(context -> storm(context.getSource(), SOON)))
                        .then(Commands.literal("stop").executes(context -> {
                            boolean stopped = Sandstorms.of(context.getSource().getLevel()).stop(context.getSource().getLevel());
                            context.getSource().sendSuccess(() -> Component.translatable(stopped ? "commands.arrakis.storm.stopped" : "commands.arrakis.storm.none"), true);
                            return stopped ? 1 : 0;
                        })))
                .then(spice()
                        .then(Commands.literal("stop").executes(context -> {
                            boolean stopped = SpiceBlows.of(context.getSource().getLevel()).stop(context.getSource().getLevel());
                            context.getSource().sendSuccess(() -> Component.translatable(stopped ? "commands.arrakis.spice.stopped" : "commands.arrakis.spice.none"), true);
                            return stopped ? 1 : 0;
                        })))
                .then(operator("water").then(Commands.argument("amount", IntegerArgumentType.integer(0, ThirstData.FULL)).executes(context -> {
                    int amount = IntegerArgumentType.getInteger(context, "amount");
                    Thirst.setWater(context.getSource().getPlayerOrException(), amount);
                    context.getSource().sendSuccess(() -> Component.translatable("commands.arrakis.water.set", amount), false);
                    return amount;
                })))
                .then(operator("heat").then(Commands.argument("percent", IntegerArgumentType.integer(0, 100)).executes(context -> {
                    int percent = IntegerArgumentType.getInteger(context, "percent");
                    Thirst.setHeat(context.getSource().getPlayerOrException(), percent / 100.0);
                    context.getSource().sendSuccess(() -> Component.translatable("commands.arrakis.heat.set", percent), false);
                    return percent;
                })))
                .then(operator("noise").executes(context -> {
                    WormNoise noise = context.getSource().getPlayerOrException().getData(ArrakisAttachments.WORM_NOISE);
                    noise.showReadout = !noise.showReadout;
                    context.getSource().sendSuccess(() -> Component.translatable(
                            noise.showReadout ? "commands.arrakis.noise.on" : "commands.arrakis.noise.off"), false);
                    return 1;
                })));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> operator(String name) {
        return Commands.literal(name).requires(source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS));
    }

    /** Anyone may change how they look, whenever they like. */
    private static LiteralArgumentBuilder<CommandSourceStack> look() {
        var command = Commands.literal("look");
        for (Look look : Look.values()) {
            command.then(Commands.literal(look.getSerializedName()).executes(context -> {
                Characters.setLook(context.getSource().getPlayerOrException(), look);
                context.getSource().sendSuccess(() -> Component.translatable("commands.arrakis.look.set", look.title()), false);
                return 1;
            }));
        }
        return command;
    }

    private static int reset(CommandSourceStack source, Collection<ServerPlayer> players) {
        players.forEach(Characters::reset);
        source.sendSuccess(() -> players.size() == 1
                ? Component.translatable("commands.arrakis.character.reset", players.iterator().next().getDisplayName())
                : Component.translatable("commands.arrakis.character.reset.many", players.size()), true);
        return players.size();
    }

    private static int storm(CommandSourceStack source, int arrival) throws CommandSyntaxException {
        var player = source.getPlayerOrException();
        if (!player.level().dimensionTypeRegistration().is(Sandstorms.STORMY) || !player.level().getGameRules().getBoolean(Sandstorms.rule)) {
            source.sendFailure(Component.translatable("commands.arrakis.storm.never"));
            return 0;
        }
        Sandstorms.of(player.serverLevel()).start(player.serverLevel(), player, arrival);
        source.sendSuccess(() -> Component.translatable("commands.arrakis.storm.coming", arrival / 20), true);
        return 1;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> spice() {
        var command = operator("spice");
        for (SpiceSize size : SpiceSize.values()) {
            command.then(Commands.literal(size.getSerializedName()).executes(context -> spice(context.getSource(), size, SpiceBlow.BUILDS))
                    .then(Commands.literal("now").executes(context -> spice(context.getSource(), size, SOON))));
        }
        return command;
    }

    /** Makes spice blow a safe distance ahead of the operator, in any biome. */
    private static int spice(CommandSourceStack source, SpiceSize size, int builds) throws CommandSyntaxException {
        var player = source.getPlayerOrException();
        if (!player.level().dimensionTypeRegistration().is(SpiceBlows.SPICY) || !player.level().getGameRules().getBoolean(SpiceBlows.rule)) {
            source.sendFailure(Component.translatable("commands.arrakis.spice.never"));
            return 0;
        }
        var place = player.position().add(Vec3.directionFromRotation(0, player.getYRot()).scale(SPICE_AHEAD));
        SpiceBlows.of(player.serverLevel()).start(player.serverLevel(), Mth.floor(place.x), Mth.floor(place.z), size, builds);
        source.sendSuccess(() -> Component.translatable("commands.arrakis.spice.coming", size.getSerializedName(), SPICE_AHEAD, builds / 20), true);
        return 1;
    }

    /** Sends a harmless worm past the operator. */
    private static int pass(CommandSourceStack source, WormAge age) throws CommandSyntaxException {
        var player = source.getPlayerOrException();
        boolean sent = PassingWorms.send(player.serverLevel(), player, age) != null;
        if (sent) {
            source.sendSuccess(() -> Component.translatable("commands.arrakis.worm.passing"), true);
        } else {
            source.sendFailure(Component.translatable("commands.arrakis.worm.no_room"));
        }
        return sent ? 1 : 0;
    }

    /** Sends a worm to where the operator is standing, even in creative mode. */
    private static int summon(CommandSourceStack source, WormAge age, Boolean fromBelow) throws CommandSyntaxException {
        var player = source.getPlayerOrException();
        WormEntity worm = WormSpawner.summon(player.serverLevel(), player.position(), age);
        if (worm == null) {
            source.sendFailure(Component.translatable("commands.arrakis.worm.no_room"));
            return 0;
        }
        worm.stopListening();
        if (fromBelow != null) {
            worm.strikeFromBelow(fromBelow);
        }
        source.sendSuccess(() -> Component.translatable("commands.arrakis.worm.coming"), true);
        return 1;
    }
}
