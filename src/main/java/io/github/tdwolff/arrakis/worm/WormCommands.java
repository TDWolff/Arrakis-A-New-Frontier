package io.github.tdwolff.arrakis.worm;

import io.github.tdwolff.arrakis.registry.ArrakisAttachments;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Operator commands for testing and tuning worms. */
public final class WormCommands {
    private WormCommands() {}

    public static void onRegister(RegisterCommandsEvent event) {
        var worm = Commands.literal("worm");
        for (WormAge age : WormAge.values()) {
            var summon = Commands.literal(age.getSerializedName()).executes(context -> summon(context.getSource(), age, null))
                    .then(Commands.literal("ahead").executes(context -> summon(context.getSource(), age, false)));
            if (age.comesFromBelow) {
                summon.then(Commands.literal("below").executes(context -> summon(context.getSource(), age, true)));
            }
            worm.then(summon);
        }
        event.getDispatcher().register(Commands.literal("arrakis")
                .requires(source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(worm)
                .then(Commands.literal("noise").executes(context -> {
                    WormNoise noise = context.getSource().getPlayerOrException().getData(ArrakisAttachments.WORM_NOISE);
                    noise.showReadout = !noise.showReadout;
                    context.getSource().sendSuccess(() -> Component.translatable(
                            noise.showReadout ? "commands.arrakis.noise.on" : "commands.arrakis.noise.off"), false);
                    return 1;
                })));
    }

    /** Sends a worm to where the operator is standing, even in creative mode. */
    private static int summon(CommandSourceStack source, WormAge age, Boolean fromBelow) throws CommandSyntaxException {
        var player = source.getPlayerOrException();
        WormEntity worm = WormSpawner.summon(player.serverLevel(), player, age);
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
