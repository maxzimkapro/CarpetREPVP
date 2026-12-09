package com.carpetrepvp;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.fabricmc.loader.api.FabricLoader;

import java.io.InputStreamReader;
import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Type;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class FunctionManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_DIR = FabricLoader.getInstance().getConfigDir().resolve("carpetrepvp");
    private static final Path SAVE_FILE = CONFIG_DIR.resolve("functions.json");
    private static final Path PUBLISHED_FILE = CONFIG_DIR.resolve("published_presets.json");
    public static final String GITHUB_PRESETS_URL = "https://githubusercontent.com";

    public static final Map<String, List<FuncStep>> FUNCTIONS = new LinkedHashMap<>();

    public static class FuncStep {
        public String type;
        public String arg;
        public int ticks;
        public String note;

        public FuncStep() {}

        public FuncStep(String type, String arg, int ticks, String note) {
            this.type = type;
            this.arg = arg;
            this.ticks = ticks;
            this.note = note == null ? "" : note;
        }

        public FuncStep copy() {
            return new FuncStep(type, arg, ticks, note);
        }

        public String displayText() {
            String base = switch (type) {
                case "WIND_CHARGE" -> "Wind Charge";
                case "MACE_ATTACK" -> "Mace Attack";
                case "CRIT" -> "Crit Attack";
                case "BREACH_SWAP" -> "Breach Swap (Crit)";
                case "LUNGE_SWAP" -> "Lunge Swap (Spear)";
                case "CART" -> "Cart PvP";
                case "COBWEB" -> "Place Cobweb";
                case "PEARL_BACK" -> "Pearl Back";
                case "HEAL" -> "Heal (" + arg + ")";
                case "SHIELD" -> ticks > 0 ? "Shield (" + ticks + "t)" : "Shield Release";
                case "AUTO_AXE" -> "AutoAxe (" + arg + ")";
                case "WTAP" -> "W-Tap (" + arg + ")";
                case "STRAFE" -> "Strafe (" + arg + ")";
                case "ATTACK" -> "Attack Once";
                case "USE" -> "Use Item";
                case "JUMP" -> "Jump";
                case "SNEAK" -> ticks > 0 ? "Sneak (" + ticks + "t)" : "Unsneak";
                case "SWAP_OFFHAND" -> "Swap Offhand (F)";
                case "SLOT" -> "Hotbar Slot " + arg;
                case "MOVE" -> "Move " + arg + (ticks > 0 ? " (" + ticks + "t)" : "");
                case "LOOK" -> "Look " + arg + (ticks > 0 ? " (" + ticks + "t)" : "");
                case "LOOK_PITCH" -> "Look Pitch " + arg + "°";
                case "AIMLOCK" -> "Aimlock " + arg + (ticks > 0 ? " (" + ticks + "t)" : "");
                case "AVOID" -> "Avoid " + arg + (ticks > 0 ? " (" + ticks + "t)" : "");
                case "WAIT" -> "Wait " + ticks + "t";
                case "REPEAT" -> "Repeat (" + ticks + " times)";
                case "REPEAT_FOREVER" -> "Repeat Forever";
                case "REPEAT_UNTIL" -> "Repeat Until (" + arg + ")";
                case "WHILE" -> "While (" + arg + ")";
                case "IF_DIST" -> "If Target Dist < " + arg;
                case "END_BLOCK" -> "End Loop / If";
                case "BREAK_LOOP" -> "Break Loop";
                case "END_FUNC" -> "End Function";
                default -> type;
            };
            return (note != null && !note.isEmpty()) ? base + "  §7// " + note : base;
        }
    }

    static {
        load();
        if (FUNCTIONS.isEmpty()) {
            installDefaultTemplates();
            save();
        }
    }

    public static void installDefaultTemplates() {
        List<FuncStep> windMace = new ArrayList<>();
        windMace.add(new FuncStep("WIND_CHARGE", "", 0, "Подброс ветром"));
        windMace.add(new FuncStep("WAIT", "", 2, ""));
        windMace.add(new FuncStep("MACE_ATTACK", "", 0, "Удар булавой"));
        windMace.add(new FuncStep("END_FUNC", "", 0, ""));
        FUNCTIONS.put("WindMaceCombo", windMace);

        List<FuncStep> cartTrap = new ArrayList<>();
        cartTrap.add(new FuncStep("COBWEB", "", 0, "Фиксация в паутине"));
        cartTrap.add(new FuncStep("WAIT", "", 2, ""));
        cartTrap.add(new FuncStep("CART", "", 0, "Подрыв вагонетки"));
        cartTrap.add(new FuncStep("END_FUNC", "", 0, ""));
        FUNCTIONS.put("CartTrap", cartTrap);
    }

    public static void load() {
        try {
            if (Files.exists(SAVE_FILE)) {
                try (Reader r = Files.newBufferedReader(SAVE_FILE, StandardCharsets.UTF_8)) {
                    Type type = new TypeToken<LinkedHashMap<String, List<FuncStep>>>() {}.getType();
                    Map<String, List<FuncStep>> loaded = GSON.fromJson(r, type);
                    if (loaded != null) {
                        FUNCTIONS.clear();
                        FUNCTIONS.putAll(loaded);
                    }
                }
            }
        } catch (Exception ignored) {}
    }

    public static void save() {
        try {
            Files.createDirectories(CONFIG_DIR);
            try (Writer w = Files.newBufferedWriter(SAVE_FILE, StandardCharsets.UTF_8)) {
                GSON.toJson(FUNCTIONS, w);
            }
        } catch (Exception ignored) {}
    }

    public static String publishSelection(String publishName, List<FuncStep> selectedSteps) {
        try {
            Files.createDirectories(CONFIG_DIR);
            Map<String, List<FuncStep>> published = new LinkedHashMap<>();
            if (Files.exists(PUBLISHED_FILE)) {
                try (Reader r = Files.newBufferedReader(PUBLISHED_FILE, StandardCharsets.UTF_8)) {
                    Type type = new TypeToken<LinkedHashMap<String, List<FuncStep>>>() {}.getType();
                    Map<String, List<FuncStep>> existing = GSON.fromJson(r, type);
                    if (existing != null) published.putAll(existing);
                }
            }
            List<FuncStep> cleanCopy = new ArrayList<>();
            for (FuncStep s : selectedSteps) cleanCopy.add(s.copy());
            published.put(publishName, cleanCopy);
            try (Writer w = Files.newBufferedWriter(PUBLISHED_FILE, StandardCharsets.UTF_8)) {
                GSON.toJson(published, w);
            }
            Map<String, List<FuncStep>> single = new LinkedHashMap<>();
            single.put(publishName, cleanCopy);
            return GSON.toJson(single);
        } catch (Exception e) {
            return "{}";
        }
    }

    public static int importFromGitHub() {
        try (Reader r = new InputStreamReader(URI.create(GITHUB_PRESETS_URL).toURL().openStream(), StandardCharsets.UTF_8)) {
            Type type = new TypeToken<LinkedHashMap<String, List<FuncStep>>>() {}.getType();
            Map<String, List<FuncStep>> remote = GSON.fromJson(r, type);
            if (remote != null && !remote.isEmpty()) {
                FUNCTIONS.putAll(remote);
                save();
                return remote.size();
            }
        } catch (Exception ignored) {}
        return 0;
    }

    public static String exportToJson(String name) {
        List<FuncStep> steps = FUNCTIONS.get(name);
        if (steps == null) return "";
        Map<String, List<FuncStep>> map = new LinkedHashMap<>();
        map.put(name, steps);
        return GSON.toJson(map);
    }

    public static boolean importFromJson(String json) {
        try {
            Type type = new TypeToken<LinkedHashMap<String, List<FuncStep>>>() {}.getType();
            Map<String, List<FuncStep>> imported = GSON.fromJson(json, type);
            if (imported != null && !imported.isEmpty()) {
                FUNCTIONS.putAll(imported);
                save();
                return true;
            }
        } catch (Exception ignored) {}
        return false;
    }
}
