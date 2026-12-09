package com.carpetrepvp;

import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

public class PvPConfig {
    public static boolean showLogs = false;
    public static float aimlockSmoothness = 1.0f;
    public static boolean autoReturnSlot = true;

    public static void log(ServerPlayerEntity bot, String action) {
        if (!showLogs || bot.getEntityWorld().getServer() == null) return;
        Text msg = Text.literal("[CarpetREPVP] ").formatted(Formatting.DARK_AQUA)
            .append(Text.literal(bot.getName().getString()).formatted(Formatting.YELLOW))
            .append(Text.literal(" -> " + action).formatted(Formatting.GRAY));
        bot.getEntityWorld().getServer().getPlayerManager().broadcast(msg, false);
    }
}
