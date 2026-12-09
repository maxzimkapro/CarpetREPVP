package com.carpetrepvp;

import carpet.CarpetExtension;
import carpet.CarpetServer;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ModInitializer;
import net.minecraft.command.CommandRegistryAccess;
import net.minecraft.command.argument.EntityArgumentType;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

public class CarpetREPVPMod implements ModInitializer, CarpetExtension {
    @Override
    public void onInitialize() {
        CarpetServer.manageExtension(this);
    }

    @Override
    public void registerCommands(CommandDispatcher<ServerCommandSource> dispatcher, CommandRegistryAccess registryAccess) {
        dispatcher.register(literal("carpetrepvp")
            .then(literal("updlink").executes(ctx -> {
                ctx.getSource().sendFeedback(() -> Text.literal("[CarpetREPVP] Releases: ")
                    .formatted(Formatting.GREEN)
                    .append(Text.literal("https://github.com").formatted(Formatting.AQUA, Formatting.UNDERLINE)), false);
                return 1;
            }))
            .then(literal("export")
                .then(argument("name", StringArgumentType.word()).executes(ctx -> {
                    String name = StringArgumentType.getString(ctx, "name");
                    String json = FunctionManager.exportToJson(name);
                    if (json.isEmpty()) ctx.getSource().sendError(Text.literal("Function not found: " + name));
                    else ctx.getSource().sendFeedback(() -> Text.literal(json).formatted(Formatting.GRAY), false);
                    return 1;
                }))
            )
            .then(literal("import")
                .then(argument("json", StringArgumentType.greedyString()).executes(ctx -> {
                    boolean ok = FunctionManager.importFromJson(StringArgumentType.getString(ctx, "json"));
                    if (ok) ctx.getSource().sendFeedback(() -> Text.literal("Function imported!").formatted(Formatting.GREEN), false);
                    else ctx.getSource().sendError(Text.literal("Invalid JSON format."));
                    return 1;
                }))
            )
            .then(literal("configure")
                .then(literal("showlogs")
                    .then(argument("value", BoolArgumentType.bool()).executes(ctx -> {
                        PvPConfig.showLogs = BoolArgumentType.getBool(ctx, "value");
                        ctx.getSource().sendFeedback(() -> Text.literal("showlogs = " + PvPConfig.showLogs).formatted(Formatting.YELLOW), false);
                        return 1;
                    }))
                )
                .then(literal("aimlockSmoothness")
                    .then(argument("value", FloatArgumentType.floatArg(0.1f, 1.0f)).executes(ctx -> {
                        PvPConfig.aimlockSmoothness = FloatArgumentType.getFloat(ctx, "value");
                        ctx.getSource().sendFeedback(() -> Text.literal("aimlockSmoothness = " + PvPConfig.aimlockSmoothness).formatted(Formatting.YELLOW), false);
                        return 1;
                    }))
                )
                .then(literal("autoReturnSlot")
                    .then(argument("value", BoolArgumentType.bool()).executes(ctx -> {
                        PvPConfig.autoReturnSlot = BoolArgumentType.getBool(ctx, "value");
                        ctx.getSource().sendFeedback(() -> Text.literal("autoReturnSlot = " + PvPConfig.autoReturnSlot).formatted(Formatting.YELLOW), false);
                        return 1;
                    }))
                )
            )
        );

        dispatcher.register(literal("player")
            .then(argument("player", StringArgumentType.word())
                .then(literal("runfunc")
                    .then(argument("func", StringArgumentType.word()).executes(ctx -> {
                        ServerPlayerEntity bot = getBot(ctx.getSource(), StringArgumentType.getString(ctx, "player"));
                        if (bot != null) PvPController.runCustomFunction(bot, StringArgumentType.getString(ctx, "func"));
                        return 1;
                    }))
                )
                .then(literal("macetracker").executes(ctx -> {
                    ServerPlayerEntity bot = getBot(ctx.getSource(), StringArgumentType.getString(ctx, "player"));
                    if (bot == null) return 0;
                    int res = PvPController.predictMaceHit(bot);
                    ctx.getSource().sendFeedback(() -> Text.literal("MaceTracker [" + bot.getName().getString() + "]: " + res).formatted(Formatting.AQUA), false);
                    return res;
                }))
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
                .then(literal("cobweb").executes(ctx -> {
                    ServerPlayerEntity bot = getBot(ctx.getSource(), StringArgumentType.getString(ctx, "player"));
                    if (bot != null) PvPController.startCobweb(bot);
                    return 1;
                }))
                .then(literal("pearlback").executes(ctx -> {
                    ServerPlayerEntity bot = getBot(ctx.getSource(), StringArgumentType.getString(ctx, "player"));
                    if (bot != null) PvPController.startPearlBack(bot);
                    return 1;
                }))
                .then(literal("heal")
                    .then(literal("healingpot").executes(ctx -> { ServerPlayerEntity b = getBot(ctx.getSource(), StringArgumentType.getString(ctx, "player")); if (b != null) PvPController.startHeal(b, "healingpot"); return 1; }))
                    .then(literal("healingpot2").executes(ctx -> { ServerPlayerEntity b = getBot(ctx.getSource(), StringArgumentType.getString(ctx, "player")); if (b != null) PvPController.startHeal(b, "healingpot2"); return 1; }))
                    .then(literal("splashhealing").executes(ctx -> { ServerPlayerEntity b = getBot(ctx.getSource(), StringArgumentType.getString(ctx, "player")); if (b != null) PvPController.startHeal(b, "splashhealing"); return 1; }))
                    .then(literal("splashhealing2").executes(ctx -> { ServerPlayerEntity b = getBot(ctx.getSource(), StringArgumentType.getString(ctx, "player")); if (b != null) PvPController.startHeal(b, "splashhealing2"); return 1; }))
                )
                .then(literal("autoaxe")
                    .then(literal("on").executes(ctx -> { ServerPlayerEntity b = getBot(ctx.getSource(), StringArgumentType.getString(ctx, "player")); if (b != null) PvPController.getState(b).autoAxe = true; return 1; }))
                    .then(literal("off").executes(ctx -> { ServerPlayerEntity b = getBot(ctx.getSource(), StringArgumentType.getString(ctx, "player")); if (b != null) PvPController.getState(b).autoAxe = false; return 1; }))
                )
                .then(literal("wtap")
                    .then(literal("on").executes(ctx -> { ServerPlayerEntity b = getBot(ctx.getSource(), StringArgumentType.getString(ctx, "player")); if (b != null) PvPController.getState(b).wTap = true; return 1; }))
                    .then(literal("off").executes(ctx -> { ServerPlayerEntity b = getBot(ctx.getSource(), StringArgumentType.getString(ctx, "player")); if (b != null) PvPController.getState(b).wTap = false; return 1; }))
                )
                .then(literal("strafe")
                    .then(literal("on").executes(ctx -> { ServerPlayerEntity b = getBot(ctx.getSource(), StringArgumentType.getString(ctx, "player")); if (b != null) PvPController.getState(b).strafe = true; return 1; }))
                    .then(literal("off").executes(ctx -> {
                        ServerPlayerEntity b = getBot(ctx.getSource(), StringArgumentType.getString(ctx, "player"));
                        if (b != null) PvPController.getState(b).strafe = false;
                        return 1;
                    }))
                )
                .then(literal("shield")
                    .then(literal("hold").executes(ctx -> {
                        ServerPlayerEntity b = getBot(ctx.getSource(), StringArgumentType.getString(ctx, "player"));
                        if (b != null) PvPController.holdShield(b, 999999);
                        return 1;
                    }))
                    .then(literal("release").executes(ctx -> {
                        ServerPlayerEntity b = getBot(ctx.getSource(), StringArgumentType.getString(ctx, "player"));
                        if (b != null) PvPController.releaseShield(b);
                        return 1;
                    }))
                    .then(argument("ticks", IntegerArgumentType.integer(1, 1200)).executes(ctx -> {
                        ServerPlayerEntity b = getBot(ctx.getSource(), StringArgumentType.getString(ctx, "player"));
                        if (b != null) PvPController.holdShield(b, IntegerArgumentType.getInteger(ctx, "ticks"));
                        return 1;
                    }))
                )
                .then(literal("aimlock")
                    .then(literal("off").executes(ctx -> {
                        ServerPlayerEntity b = getBot(ctx.getSource(), StringArgumentType.getString(ctx, "player"));
                        if (b != null) PvPController.getState(b).aimTargetUuid = null;
                        return 1;
                    }))
                    .then(argument("target", EntityArgumentType.entity()).executes(ctx -> {
                        ServerPlayerEntity b = getBot(ctx.getSource(), StringArgumentType.getString(ctx, "player"));
                        if (b != null) PvPController.getState(b).aimTargetUuid = EntityArgumentType.getEntity(ctx, "target").getUuid();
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
