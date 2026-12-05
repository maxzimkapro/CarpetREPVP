package com.carpetrepvp;

import carpet.CarpetExtension;
import carpet.CarpetServer;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ModInitializer;
import net.minecraft.command.CommandRegistryAccess;
import net.minecraft.command.argument.EntityArgumentType;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

public class CarpetREPVPMod implements ModInitializer, CarpetExtension {
    @Override
    public void onInitialize() {
        CarpetServer.manageExtension(this);
    }

    @Override
    public void registerCommands(CommandDispatcher<ServerCommandSource> dispatcher, CommandRegistryAccess registryAccess) {
        dispatcher.register(literal("player")
            .then(argument("player", StringArgumentType.word())
                .then(literal("crit").executes(ctx -> {
                    ServerPlayerEntity bot = getBot(ctx.getSource(), StringArgumentType.getString(ctx, "player"));
                    if (bot != null) PvPController.startCrit(bot);
                    return 1;
                }))
                .then(literal("maceattack").executes(ctx -> {
                    ServerPlayerEntity bot = getBot(ctx.getSource(), StringArgumentType.getString(ctx, "player"));
                    if (bot != null) PvPController.startMaceAttack(bot);
                    return 1;
                }))
                .then(literal("breachswap").executes(ctx -> {
                      ServerPlayerEntity bot = getBot(ctx.getSource(), StringArgumentType.getString(ctx, "player"));
                    if (bot != null) PvPController.startBreachSwap(bot);
                    return 1;
                }))
                .then(literal("lungeswap").executes(ctx -> {
                    ServerPlayerEntity bot = getBot(ctx.getSource(), StringArgumentType.getString(ctx, "player"));
                    if (bot != null) PvPController.startLungeSwap(bot);
                    return 1;
                }))
                .then(literal("windcharge").executes(ctx -> {
                    ServerPlayerEntity bot = getBot(ctx.getSource(), StringArgumentType.getString(ctx, "player"));
                    if (bot != null) PvPController.startWindCharge(bot);
                    return 1;
                }))
                .then(literal("cart").executes(ctx -> {
                    ServerPlayerEntity bot = getBot(ctx.getSource(), StringArgumentType.getString(ctx, "player"));
                    if (bot != null) PvPController.startCart(bot);
                    return 1;
                }))
                .then(literal("shield")
                    .then(literal("hold").executes(ctx -> {
                        ServerPlayerEntity bot = getBot(ctx.getSource(), StringArgumentType.getString(ctx, "player"));
                        if (bot != null) PvPController.holdShield(bot, 999999);
                        return 1;
                    }))
                    .then(literal("release").executes(ctx -> {
                        ServerPlayerEntity bot = getBot(ctx.getSource(), StringArgumentType.getString(ctx, "player"));
                        if (bot != null) PvPController.releaseShield(bot);
                        return 1;
                    }))
                    .then(argument("ticks", IntegerArgumentType.integer(1, 1200)).executes(ctx -> {
                        ServerPlayerEntity bot = getBot(ctx.getSource(), StringArgumentType.getString(ctx, "player"));
                        if (bot != null) PvPController.holdShield(bot, IntegerArgumentType.getInteger(ctx, "ticks"));
                        return 1;
                    }))
                )
                .then(literal("aimlock")
                    .then(literal("off").executes(ctx -> {
                        ServerPlayerEntity bot = getBot(ctx.getSource(), StringArgumentType.getString(ctx, "player"));
                        if (bot != null) PvPController.getState(bot).aimTargetUuid = null;
                        return 1;
                    }))
                    .then(argument("target", EntityArgumentType.entity()).executes(ctx -> {
                        ServerPlayerEntity bot = getBot(ctx.getSource(), StringArgumentType.getString(ctx, "player"));
                        if (bot != null) PvPController.getState(bot).aimTargetUuid = EntityArgumentType.getEntity(ctx, "target").getUuid();
                        return 1;
                    }))
                )
            )
        );
    }

    private ServerPlayerEntity getBot(ServerCommandSource src, String name) {
        ServerPlayerEntity p = src.getServer().getPlayerManager().getPlayer(name);
        if (p == null) src.sendError(Text.literal("Bot not found: " + name));
        return p;
    }
}
