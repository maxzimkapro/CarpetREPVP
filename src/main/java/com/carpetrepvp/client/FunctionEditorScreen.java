package com.carpetrepvp.client;

import com.carpetrepvp.FunctionManager;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class FunctionEditorScreen extends Screen {
    private String currentFunc;
    private String activeCategory = "MOVEMENT";
    private int selectedIdx = -1;
    private int draggingIdx = -1;
    private int dragOffX = 0;
    private int dragOffY = 0;

    private float zoom = 1.0f;
    private int panX = 0;
    private int panY = 0;
    private boolean panningCanvas = false;
    private int panStartX = 0;
    private int panStartY = 0;

    private int ctxMenuIdx = -1;
    private int ctxMenuX = 0;
    private int ctxMenuY = 0;

    private int editingNoteIdx = -1;
    private boolean publishMode = false;
    private final Set<Integer> publishSelected = new HashSet<>();
    private int funcListScroll = 0;

    private TextFieldWidget nameField;
    private TextFieldWidget customTicksField;
    private TextFieldWidget varNameField;
    private TextFieldWidget noteOrPublishField;
    private String statusText = "+/-: Zoom | Drag: Move | RMB: Note/Del | Shift+LMB: Del";

    public FunctionEditorScreen() {
        super(Text.literal("CarpetREPVP Scratch Studio"));
        FunctionManager.load();
        if (FunctionManager.FUNCTIONS.isEmpty()) {
            FunctionManager.installDefaultTemplates();
            FunctionManager.save();
        }
        this.currentFunc = FunctionManager.FUNCTIONS.keySet().iterator().next();
    }

    @Override
    protected void init() {
        clearChildren();
        int w = this.width;
        int h = this.height;

        // Верхняя левая панель: имя функции, Rename, + Page
        nameField = new TextFieldWidget(this.textRenderer, 8, 8, 96, 16, Text.literal("Name"));
        nameField.setText(currentFunc);
        addDrawableChild(nameField);

        addDrawableChild(ButtonWidget.builder(Text.literal("Ren"), b -> {
            String newName = nameField.getText().trim().replace(" ", "_");
            if (!newName.isEmpty() && !newName.equals(currentFunc) && !FunctionManager.FUNCTIONS.containsKey(newName)) {
                List<FunctionManager.FuncStep> steps = FunctionManager.FUNCTIONS.remove(currentFunc);
                FunctionManager.FUNCTIONS.put(newName, steps);
                currentFunc = newName;
                FunctionManager.save();
                init();
            }
        }).dimensions(106, 8, 28, 16).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("+"), b -> {
            String newName = "Func_" + (FunctionManager.FUNCTIONS.size() + 1);
            List<FunctionManager.FuncStep> list = new ArrayList<>();
            list.add(new FunctionManager.FuncStep("END_FUNC", "", 0, "", 24, 16));
            FunctionManager.FUNCTIONS.put(newName, list);
            currentFunc = newName;
            selectedIdx = -1;
            publishSelected.clear();
            FunctionManager.save();
            init();
        }).dimensions(136, 8, 18, 16).build());

        // Левый прокручиваемый список функций
        List<String> allFuncs = new ArrayList<>(FunctionManager.FUNCTIONS.keySet());
        int listMax = Math.max(1, (h - 62) / 18);
        for (int i = 0; i < listMax && (funcListScroll + i) < allFuncs.size(); i++) {
            String fname = allFuncs.get(funcListScroll + i);
            String label = fname.equals(currentFunc) ? "§e> " + fname : fname;
            addDrawableChild(ButtonWidget.builder(Text.literal(label), b -> {
                currentFunc = fname;
                selectedIdx = -1;
                editingNoteIdx = -1;
                ctxMenuIdx = -1;
                publishSelected.clear();
                init();
            }).dimensions(8, 28 + i * 18, 146, 16).build());
        }

        // 5 вкладок категорий вверху справа
        int catX = 162;
        addCatTab(catX, 8, 52, "Movement", "MOVEMENT");
        addCatTab(catX + 54, 8, 42, "Attack", "ATTACK");
        addCatTab(catX + 98, 8, 62, "Utility/Food", "UTILITY");
        addCatTab(catX + 162, 8, 62, "Logic/Loops", "LOGIC");
        addCatTab(catX + 226, 8, 50, "Variables", "VARS");

        // Кнопки масштаба workspace (+/-)
        addDrawableChild(ButtonWidget.builder(Text.literal("-"), b -> {
            zoom = Math.max(0.5f, Math.round((zoom - 0.1f) * 10f) / 10f);
            statusText = "Workspace Zoom: " + Math.round(zoom * 100) + "%";
        }).dimensions(w - 44, 8, 18, 16).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("+"), b -> {
            zoom = Math.min(2.0f, Math.round((zoom + 0.1f) * 10f) / 10f);
            statusText = "Workspace Zoom: " + Math.round(zoom * 100) + "%";
        }).dimensions(w - 24, 8, 18, 16).build());

        // Поле ввода количества тиков (для всех блоков с (_) ticks)
        int px = w - 122;
        int bw = 114;
        int bh = 15;
        String prevTicks = (customTicksField != null && !customTicksField.getText().isEmpty()) ? customTicksField.getText() : "10";
        customTicksField = new TextFieldWidget(this.textRenderer, px + 44, 28, bw - 44, 15, Text.literal("Ticks"));
        customTicksField.setText(prevTicks);
        addDrawableChild(customTicksField);

        int py = 47;
        switch (activeCategory) {
            case "MOVEMENT" -> {
                addBlockBtn(px, py, bw, bh, "Move Fwd (10t)", "MOVE", "FORWARD", 10, false); py += 16;
                addCustomTickBtn(px, py, bw, bh, "Move Fwd (_)t", "MOVE", "FORWARD"); py += 17;
                addCustomTickBtn(px, py, bw, bh, "Move Back (_)t", "MOVE", "BACKWARD"); py += 17;
                addCustomTickBtn(px, py, bw, bh, "Move Left (_)t", "MOVE", "LEFT"); py += 17;
                addCustomTickBtn(px, py, bw, bh, "Move Right (_)t", "MOVE", "RIGHT"); py += 17;
                addBlockBtn(px, py, bw, bh, "Jump", "JUMP", "", 0, false); py += 16;
                addCustomTickBtn(px, py, bw, bh, "Sneak (_)t", "SNEAK", ""); py += 17;
                addBlockBtn(px, py, bw, bh, "Strafe ON", "STRAFE", "ON", 0, false); py += 16;
                addBlockBtn(px, py, bw, bh, "Look Target", "LOOK", "TARGET", 0, false); py += 16;
                addCustomTickBtn(px, py, bw, bh, "Look Away (_)t", "LOOK", "AWAY"); py += 17;
                addCustomTickBtn(px, py, bw, bh, "Aimlock OFF (_)t", "AIMLOCK", "OFF"); py += 17;
                addBlockBtn(px, py, bw, bh, "Aimlock ON", "AIMLOCK", "ON", 0, false);
            }
            case "ATTACK" -> {
                addBlockBtn(px, py, bw, bh, "Mace Attack", "MACE_ATTACK", "", 0, false); py += 17;
                addBlockBtn(px, py, bw, bh, "Crit Attack", "CRIT", "", 0, false); py += 17;
                addBlockBtn(px, py, bw, bh, "Breach Swap", "BREACH_SWAP", "", 0, false); py += 17;
                addBlockBtn(px, py, bw, bh, "Lunge Swap", "LUNGE_SWAP", "", 0, false); py += 17;
                addBlockBtn(px, py, bw, bh, "Attack Once", "ATTACK", "", 0, false); py += 17;
                addBlockBtn(px, py, bw, bh, "AutoAxe ON", "AUTO_AXE", "ON", 0, false); py += 17;
                addBlockBtn(px, py, bw, bh, "W-Tap ON", "WTAP", "ON", 0, false);
            }
            case "UTILITY" -> {
                addBlockBtn(px, py, bw, bh, "Wind Charge", "WIND_CHARGE", "", 0, false); py += 16;
                addBlockBtn(px, py, bw, bh, "Cart PvP", "CART", "", 0, false); py += 16;
                addBlockBtn(px, py, bw, bh, "Place Cobweb", "COBWEB", "", 0, false); py += 16;
                addBlockBtn(px, py, bw, bh, "Pearl Back", "PEARL_BACK", "", 0, false); py += 16;
                addBlockBtn(px, py, bw, bh, "Splash Heal II", "HEAL", "splashhealing2", 0, false); py += 16;
                addBlockBtn(px, py, bw, bh, "Drink Heal II", "HEAL", "healingpot2", 0, false); py += 16;
                addBlockBtn(px, py, bw, bh, "Shield (20t)", "SHIELD", "", 20, false); py += 16;
                addCustomTickBtn(px, py, bw, bh, "Shield (_)t", "SHIELD", ""); py += 17;
                addCustomTickBtn(px, py, bw, bh, "Avoid Web (_)t", "AVOID", "cobweb"); py += 17;
                addBlockBtn(px, py, bw, bh, "Swap Offhand", "SWAP_OFFHAND", "", 0, false);
            }
            case "LOGIC" -> {
                addBlockBtn(px, py, bw, bh, "Wait +2t", "WAIT", "", 2, false); py += 16;
                addCustomTickBtn(px, py, bw, bh, "Wait (_)t", "WAIT", ""); py += 17;
                addBlockBtn(px, py, bw, bh, "Repeat (3x)", "REPEAT", "", 3, false); py += 16;
                addCustomTickBtn(px, py, bw, bh, "Repeat (_)x", "REPEAT", ""); py += 17;
                addBlockBtn(px, py, bw, bh, "Repeat Forever", "REPEAT_FOREVER", "", 0, false); py += 16;
                addBlockBtn(px, py, bw, bh, "Repeat Until Mace", "REPEAT_UNTIL", "MACE_READY", 0, false); py += 16;
                addBlockBtn(px, py, bw, bh, "While Dist < 4", "WHILE", "DIST<4.0", 0, false); py += 16;
                addBlockBtn(px, py, bw, bh, "If Dist < 4", "IF_DIST", "4.0", 0, false); py += 16;
                addBlockBtn(px, py, bw, bh, "Break Loop", "BREAK_LOOP", "", 0, false); py += 16;
                addBlockBtn(px, py, bw, bh, "End Loop / If", "END_BLOCK", "", 0, false); py += 16;
                addBlockBtn(px, py, bw, bh, "End Function", "END_FUNC", "", 0, false);
            }
            case "VARS" -> {
                varNameField = new TextFieldWidget(this.textRenderer, px, py, 78, 15, Text.literal("Var"));
                varNameField.setText("myVar");
                addDrawableChild(varNameField);
                addDrawableChild(ButtonWidget.builder(Text.literal("+Var"), b -> {
                    String vn = varNameField.getText().trim().replace(" ", "_");
                    if (!vn.isEmpty() && !FunctionManager.VARIABLES.contains(vn)) {
                        FunctionManager.VARIABLES.add(vn);
                        init();
                    }
                }).dimensions(px + 80, py, 34, 15).build());
                py += 19;
                for (String v : FunctionManager.VARIABLES) {
                    if (py + 51 > h - 30) break;
                    addCustomTickBtn(px, py, bw, bh, "Set " + v + " = (_)", "SET_VAR", v); py += 16;
                    addCustomTickBtn(px, py, bw, bh, "Add " + v + " +(_)", "ADD_VAR", v); py += 16;
                    addCustomTickBtn(px, py, bw, bh, "If " + v + " >= (_)", "IF_VAR", v); py += 19;
                }
            }
        }

        noteOrPublishField = new TextFieldWidget(this.textRenderer, 162, h - 46, 200, 16, Text.literal("Input"));
        noteOrPublishField.setVisible(editingNoteIdx != -1 || publishMode);
        if (editingNoteIdx != -1) {
            List<FunctionManager.FuncStep> list = getSteps();
            if (editingNoteIdx >= 0 && editingNoteIdx < list.size()) {
                noteOrPublishField.setText(list.get(editingNoteIdx).note);
            }
        } else if (publishMode) {
            noteOrPublishField.setText(currentFunc + "_Pub");
        }
        addDrawableChild(noteOrPublishField);

        if (editingNoteIdx != -1) {
            addDrawableChild(ButtonWidget.builder(Text.literal("Save Note"), b -> {
                List<FunctionManager.FuncStep> list = getSteps();
                if (editingNoteIdx >= 0 && editingNoteIdx < list.size()) {
                    list.get(editingNoteIdx).note = noteOrPublishField.getText();
                    FunctionManager.save();
                }
                editingNoteIdx = -1;
                init();
            }).dimensions(366, h - 46, 66, 16).build());
        }

        if (publishMode) {
            addDrawableChild(ButtonWidget.builder(Text.literal("Confirm Publish"), b -> {
                List<FunctionManager.FuncStep> all = getSteps();
                List<FunctionManager.FuncStep> chosen = new ArrayList<>();
                for (int i = 0; i < all.size(); i++) {
                    if (publishSelected.isEmpty() || publishSelected.contains(i)) chosen.add(all.get(i));
                }
                String pubName = noteOrPublishField.getText().trim().replace(" ", "_");
                if (pubName.isEmpty()) pubName = currentFunc;
                String json = FunctionManager.publishSelection(pubName, chosen);
                if (this.client != null) this.client.keyboard.setClipboard(json);
                statusText = "§aPublished '" + pubName + "' (" + chosen.size() + " blocks) & copied JSON!";
                publishMode = false;
                publishSelected.clear();
                init();
            }).dimensions(366, h - 46, 92, 16).build());
        }

        int by = h - 24;
        addDrawableChild(ButtonWidget.builder(Text.literal("Save"), b -> {
            FunctionManager.save();
            statusText = "§aSaved & sorted by Y!";
        }).dimensions(8, by, 44, 16).build());

        addDrawableChild(ButtonWidget.builder(Text.literal(publishMode ? "§eCancel" : "Publish"), b -> {
            publishMode = !publishMode;
            editingNoteIdx = -1;
            ctxMenuIdx = -1;
            publishSelected.clear();
            statusText = publishMode ? "§eClick blocks (Shift+Click multi) then Confirm Publish" : "+/-: Zoom | Drag: Move | RMB: Note/Del | Shift+LMB: Del";
            init();
        }).dimensions(54, by, 54, 16).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Cloud"), b -> {
            int count = FunctionManager.importFromGitHub();
            statusText = count > 0 ? "§aImported " + count + " presets!" : "§cNo presets.json on GitHub.";
            init();
        }).dimensions(110, by, 44, 16).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("▶ Test Bot"), b -> {
            FunctionManager.save();
            if (this.client != null && this.client.player != null && this.client.player.networkHandler != null) {
                this.client.player.networkHandler.sendChatCommand("execute as @e[type=player,distance=0.1..25,limit=1,sort=nearest] run player @s runfunc " + currentFunc);
                statusText = "§bRunning '" + currentFunc + "'!";
            }
        }).dimensions(162, by, 68, 16).build());
    }
    private void addCatTab(int x, int y, int w, String label, String catId) {
        String txt = activeCategory.equals(catId) ? "§e" + label : label;
        addDrawableChild(ButtonWidget.builder(Text.literal(txt), b -> {
            activeCategory = catId;
            ctxMenuIdx = -1;
            init();
        }).dimensions(x, y, w, 16).build());
    }

    private void addCustomTickBtn(int x, int y, int w, int h, String title, String type, String arg) {
        addBlockBtn(x, y, w, h, title, type, arg, 0, true);
    }

    private void addBlockBtn(int x, int y, int w, int h, String title, String type, String arg, int defaultTicks, boolean useCustomInput) {
        addDrawableChild(ButtonWidget.builder(Text.literal(title), b -> {
            int val = defaultTicks;
            if (useCustomInput && customTicksField != null) {
                try {
                    val = Math.max(0, Integer.parseInt(customTicksField.getText().trim()));
                } catch (Exception ignored) {
                    val = 10;
                }
            }
            List<FunctionManager.FuncStep> list = getSteps();
            int nextY = 14 + list.size() * 24;
            if (nextY > this.height - 85) nextY = 14 + (list.size() % 8) * 24;
            list.add(new FunctionManager.FuncStep(type, arg, val, "", 18, nextY));
            selectedIdx = list.size() - 1;
            FunctionManager.save();
        }).dimensions(x, y, w, h).build());
    }

    private List<FunctionManager.FuncStep> getSteps() {
        return FunctionManager.FUNCTIONS.computeIfAbsent(currentFunc, k -> new ArrayList<>());
    }

    private boolean isShiftDown() {
        if (this.client == null) return false;
        var win = this.client.getWindow();
        return InputUtil.isKeyPressed(win, GLFW.GLFW_KEY_LEFT_SHIFT) || InputUtil.isKeyPressed(win, GLFW.GLFW_KEY_RIGHT_SHIFT);
    }

    private boolean anyTextFocused() {
        return (nameField != null && nameField.isFocused())
            || (customTicksField != null && customTicksField.isFocused())
            || (varNameField != null && varNameField.isFocused())
            || (noteOrPublishField != null && noteOrPublishField.isFocused());
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (!anyTextFocused()) {
            int key = input.key();
            if (key == GLFW.GLFW_KEY_EQUAL || key == GLFW.GLFW_KEY_KP_ADD) {
                zoom = Math.min(2.0f, Math.round((zoom + 0.1f) * 10f) / 10f);
                statusText = "Workspace Zoom: " + Math.round(zoom * 100) + "%";
                return true;
            }
            if (key == GLFW.GLFW_KEY_MINUS || key == GLFW.GLFW_KEY_KP_SUBTRACT) {
                zoom = Math.max(0.5f, Math.round((zoom - 0.1f) * 10f) / 10f);
                statusText = "Workspace Zoom: " + Math.round(zoom * 100) + "%";
                return true;
            }
        }
        return super.keyPressed(input);
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (!anyTextFocused()) {
            int cp = input.codepoint();
            if (cp == '+') {
                zoom = Math.min(2.0f, Math.round((zoom + 0.1f) * 10f) / 10f);
                statusText = "Workspace Zoom: " + Math.round(zoom * 100) + "%";
                return true;
            }
            if (cp == '-') {
                zoom = Math.max(0.5f, Math.round((zoom - 0.1f) * 10f) / 10f);
                statusText = "Workspace Zoom: " + Math.round(zoom * 100) + "%";
                return true;
            }
        }
        return super.charTyped(input);
    }
    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mx = click.x();
        double my = click.y();
        int button = click.button();

        int canvasX = 162;
        int canvasY = 28;
        int canvasW = this.width - 290;
        int canvasH = this.height - 56;

        if (ctxMenuIdx != -1) {
            if (mx >= ctxMenuX && mx <= ctxMenuX + 86 && my >= ctxMenuY && my <= ctxMenuY + 34) {
                List<FunctionManager.FuncStep> list = getSteps();
                if (ctxMenuIdx >= 0 && ctxMenuIdx < list.size()) {
                    if (my < ctxMenuY + 17) {
                        editingNoteIdx = ctxMenuIdx;
                        publishMode = false;
                        ctxMenuIdx = -1;
                        init();
                    } else {
                        list.remove(ctxMenuIdx);
                        selectedIdx = -1;
                        ctxMenuIdx = -1;
                        FunctionManager.save();
                        statusText = "§cBlock deleted.";
                    }
                }
                return true;
            }
            ctxMenuIdx = -1;
        }

        if (mx >= canvasX && mx <= canvasX + canvasW && my >= canvasY && my <= canvasY + canvasH) {
            if (button == 2) {
                panningCanvas = true;
                panStartX = (int) mx - panX;
                panStartY = (int) my - panY;
                return true;
            }
            List<FunctionManager.FuncStep> list = getSteps();
            for (int i = list.size() - 1; i >= 0; i--) {
                FunctionManager.FuncStep st = list.get(i);
                int bx = canvasX + panX + Math.round(st.x * zoom);
                int by = canvasY + panY + Math.round(st.y * zoom);
                int bw = Math.round(Math.max(115, this.textRenderer.getWidth((i + 1) + ". " + st.displayText()) + 14) * zoom);
                int bh = Math.max(12, Math.round(18 * zoom));
                if (mx >= bx && mx <= bx + bw && my >= by && my <= by + bh) {
                    boolean shift = isShiftDown();
                    if (button == 1) {
                        ctxMenuIdx = i;
                        ctxMenuX = (int) mx;
                        ctxMenuY = (int) my;
                        return true;
                    } else if (button == 0) {
                        if (shift) {
                            list.remove(i);
                            selectedIdx = -1;
                            FunctionManager.save();
                            statusText = "§cBlock deleted (Shift+LMB).";
                            return true;
                        }
                        if (publishMode) {
                            if (publishSelected.contains(i)) publishSelected.remove(i);
                            else publishSelected.add(i);
                        } else {
                            selectedIdx = i;
                            draggingIdx = i;
                            dragOffX = (int) mx - bx;
                            dragOffY = (int) my - by;
                        }
                        return true;
                    }
                }
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseDragged(Click click, double offsetX, double offsetY) {
        if (panningCanvas && click.button() == 2) {
            panX = (int) click.x() - panStartX;
            panY = (int) click.y() - panStartY;
            return true;
        }
        if (draggingIdx != -1 && click.button() == 0) {
            List<FunctionManager.FuncStep> list = getSteps();
            if (draggingIdx >= 0 && draggingIdx < list.size()) {
                int canvasX = 162;
                int canvasY = 28;
                FunctionManager.FuncStep st = list.get(draggingIdx);
                st.x = Math.max(0, Math.round(((float) click.x() - dragOffX - canvasX - panX) / zoom));
                st.y = Math.max(0, Math.round(((float) click.y() - dragOffY - canvasY - panY) / zoom));
                return true;
            }
        }
        return super.mouseDragged(click, offsetX, offsetY);
    }

    @Override
    public boolean mouseReleased(Click click) {
        panningCanvas = false;
        if (draggingIdx != -1) {
            draggingIdx = -1;
            FunctionManager.save();
        }
        return super.mouseReleased(click);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (mouseX < 158) {
            int total = FunctionManager.FUNCTIONS.size();
            if (verticalAmount < 0 && funcListScroll + 1 < total) { funcListScroll++; init(); }
            if (verticalAmount > 0 && funcListScroll > 0) { funcListScroll--; init(); }
            return true;
        }
        if (mouseX >= 162 && mouseX <= this.width - 128) {
            if (verticalAmount > 0) zoom = Math.min(2.0f, Math.round((zoom + 0.1f) * 10f) / 10f);
            if (verticalAmount < 0) zoom = Math.max(0.5f, Math.round((zoom - 0.1f) * 10f) / 10f);
            statusText = "Workspace Zoom: " + Math.round(zoom * 100) + "%";
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, this.width, this.height, 0xCC12131A);

        int canvasX = 162;
        int canvasY = 28;
        int canvasW = this.width - 290;
        int canvasH = this.height - 56;
        context.fill(canvasX, canvasY, canvasX + canvasW, canvasY + canvasH, 0xFF07070A);

        super.render(context, mouseX, mouseY, delta);
        context.drawTextWithShadow(this.textRenderer, "Ticks:", this.width - 120, 32, 0xFFAAAAAA);

        context.enableScissor(canvasX, canvasY, canvasX + canvasW, canvasY + canvasH);
        List<FunctionManager.FuncStep> list = getSteps();
        for (int i = 0; i < list.size(); i++) {
            FunctionManager.FuncStep st = list.get(i);
            int bx = canvasX + panX + Math.round(st.x * zoom);
            int by = canvasY + panY + Math.round(st.y * zoom);
            String label = (i + 1) + ". " + st.displayText();
            int bw = Math.round(Math.max(115, this.textRenderer.getWidth(label) + 14) * zoom);
            int bh = Math.max(12, Math.round(18 * zoom));

            int color = st.categoryColor();
            if (publishMode && publishSelected.contains(i)) color = 0xFF22A047;
            else if (i == selectedIdx) color = 0xFFE09F1F;

            context.fill(bx, by, bx + bw, by + bh, color);
            context.fill(bx, by + bh - 2, bx + bw, by + bh, 0x55000000);
            context.drawTextWithShadow(this.textRenderer, label, bx + 5, by + Math.max(2, (bh - 8) / 2), 0xFFFFFFFF);
        }
        context.disableScissor();

        if (ctxMenuIdx != -1) {
            context.fill(ctxMenuX, ctxMenuY, ctxMenuX + 86, ctxMenuY + 34, 0xF020222E);
            context.drawTextWithShadow(this.textRenderer, "Add / Edit Note", ctxMenuX + 6, ctxMenuY + 4, 0xFFFFFFFF);
            context.drawTextWithShadow(this.textRenderer, "§cDelete Block", ctxMenuX + 6, ctxMenuY + 21, 0xFFFF6666);
        }

        context.drawTextWithShadow(this.textRenderer, statusText, 236, this.height - 20, 0xFFCCCCCC);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
