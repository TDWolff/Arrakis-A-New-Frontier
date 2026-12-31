package io.github.tdwolff.arrakis.worm;

import io.github.tdwolff.arrakis.character.Characters;
import io.github.tdwolff.arrakis.character.Look;
import io.github.tdwolff.arrakis.registry.ArrakisAttachments;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.tdwolff.arrakis.water.Thirst;
import io.github.tdwolff.arrakis.water.ThirstData;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.Collection;
import java.util.List;

/** Operator commands for testing and tuning. */
public final class WormCommands {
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
        event.getDispatcher().register(Commands.literal("arrakis")
                .then(look())
                .then(operator("character").then(Commands.literal("reset")
                        .executes(context -> reset(context.getSource(), List.of(context.getSource().getPlayerOrException())))
                        .then(Commands.argument("players", EntityArgument.players())
                                .executes(context -> reset(context.getSource(), EntityArgument.getPlayers(context, "players"))))))
                .then(worm)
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
