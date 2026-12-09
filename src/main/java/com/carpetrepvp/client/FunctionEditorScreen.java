package com.carpetrepvp.client;

import com.carpetrepvp.FunctionManager;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class FunctionEditorScreen extends Screen {
    private String currentFunc;
    private int selectedIdx = -1;
    private int editingNoteIdx = -1;
    private boolean publishMode = false;
    private final Set<Integer> publishSelected = new HashSet<>();
    private int scrollOffset = 0;

    private TextFieldWidget nameField;
    private TextFieldWidget noteOrPublishField;
    private String statusText = "LMB: Select | RMB: Note | Shift+RMB: Delete";

    public FunctionEditorScreen() {
        super(Text.literal("CarpetREPVP Function Studio"));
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

        nameField = new TextFieldWidget(this.textRenderer, 12, 10, 130, 18, Text.literal("Function Name"));
        nameField.setText(currentFunc);
        addDrawableChild(nameField);

        addDrawableChild(ButtonWidget.builder(Text.literal("Rename"), b -> {
            String newName = nameField.getText().trim().replace(" ", "_");
            if (!newName.isEmpty() && !newName.equals(currentFunc) && !FunctionManager.FUNCTIONS.containsKey(newName)) {
                List<FunctionManager.FuncStep> steps = FunctionManager.FUNCTIONS.remove(currentFunc);
                FunctionManager.FUNCTIONS.put(newName, steps);
                currentFunc = newName;
                FunctionManager.save();
                init();
            }
        }).dimensions(146, 10, 52, 18).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("+ Page"), b -> {
            String newName = "Func_" + (FunctionManager.FUNCTIONS.size() + 1);
            List<FunctionManager.FuncStep> list = new ArrayList<>();
            list.add(new FunctionManager.FuncStep("END_FUNC", "", 0, ""));
            FunctionManager.FUNCTIONS.put(newName, list);
            currentFunc = newName;
            selectedIdx = -1;
            publishSelected.clear();
            FunctionManager.save();
            init();
        }).dimensions(202, 10, 52, 18).build());

        int tabX = 260;
        for (String fname : FunctionManager.FUNCTIONS.keySet()) {
            if (tabX + 75 > w - 10) break;
            String label = fname.equals(currentFunc) ? "§e[" + fname + "]" : fname;
            addDrawableChild(ButtonWidget.builder(Text.literal(label), b -> {
                currentFunc = fname;
                selectedIdx = -1;
                editingNoteIdx = -1;
                publishSelected.clear();
                scrollOffset = 0;
                init();
            }).dimensions(tabX, 10, 72, 18).build());
            tabX += 75;
        }

        noteOrPublishField = new TextFieldWidget(this.textRenderer, 12, h - 48, 220, 18, Text.literal("Note / Publish Name"));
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
            }).dimensions(236, h - 48, 70, 18).build());
        }

        if (publishMode) {
            addDrawableChild(ButtonWidget.builder(Text.literal("Confirm Publish"), b -> {
                List<FunctionManager.FuncStep> all = getSteps();
                List<FunctionManager.FuncStep> chosen = new ArrayList<>();
                for (int i = 0; i < all.size(); i++) {
                    if (publishSelected.isEmpty() || publishSelected.contains(i)) {
                        chosen.add(all.get(i));
                    }
                }
                String pubName = noteOrPublishField.getText().trim().replace(" ", "_");
                if (pubName.isEmpty()) pubName = currentFunc;
                String json = FunctionManager.publishSelection(pubName, chosen);
                if (this.client != null) this.client.keyboard.setClipboard(json);
                statusText = "§aPublished '" + pubName + "' (" + chosen.size() + " blocks) & copied JSON!";
                publishMode = false;
                publishSelected.clear();
                init();
            }).dimensions(236, h - 48, 95, 18).build());
        }

        int px = w - 188;
        int py = 36;
        int bw = 88;
        int bh = 16;

        addBlockBtn(px, py, bw, bh, "Wind Charge", "WIND_CHARGE", "", 0);
        addBlockBtn(px + 92, py, bw, bh, "Mace Attack", "MACE_ATTACK", "", 0);
        py += 18;
        addBlockBtn(px, py, bw, bh, "Crit Attack", "CRIT", "", 0);
        addBlockBtn(px + 92, py, bw, bh, "Breach Swap", "BREACH_SWAP", "", 0);
        py += 18;
        addBlockBtn(px, py, bw, bh, "Lunge Swap", "LUNGE_SWAP", "", 0);
        addBlockBtn(px + 92, py, bw, bh, "Cart PvP", "CART", "", 0);
        py += 18;
        addBlockBtn(px, py, bw, bh, "Cobweb", "COBWEB", "", 0);
        addBlockBtn(px + 92, py, bw, bh, "Pearl Back", "PEARL_BACK", "", 0);
        py += 18;
        addBlockBtn(px, py, bw, bh, "Splash Heal II", "HEAL", "splashhealing2", 0);
        addBlockBtn(px + 92, py, bw, bh, "Shield 20t", "SHIELD", "", 20);
        py += 18;
        addBlockBtn(px, py, bw, bh, "Move Fwd 10t", "MOVE", "FORWARD", 10);
        addBlockBtn(px + 92, py, bw, bh, "Move Left 10t", "MOVE", "LEFT", 10);
        py += 18;
        addBlockBtn(px, py, bw, bh, "Look Target", "LOOK", "TARGET", 0);
        addBlockBtn(px + 92, py, bw, bh, "Look Away", "LOOK", "AWAY", 0);
        py += 18;
        addBlockBtn(px, py, bw, bh, "Aimlock OFF 5t", "AIMLOCK", "OFF", 5);
        addBlockBtn(px + 92, py, bw, bh, "Aimlock ON", "AIMLOCK", "ON", 0);
        py += 18;
        addBlockBtn(px, py, bw, bh, "Avoid Cobweb", "AVOID", "cobweb", 20);
        addBlockBtn(px + 92, py, bw, bh, "Sneak 10t", "SNEAK", "", 10);
        py += 18;
        addBlockBtn(px, py, bw, bh, "Attack Once", "ATTACK", "", 0);
        addBlockBtn(px + 92, py, bw, bh, "Jump", "JUMP", "", 0);
        py += 18;
        addBlockBtn(px, py, bw, bh, "Wait +2t", "WAIT", "", 2);
        addBlockBtn(px + 92, py, bw, bh, "Swap Offhand", "SWAP_OFFHAND", "", 0);
        py += 18;
        addBlockBtn(px, py, bw, bh, "Repeat (3x)", "REPEAT", "", 3);
        addBlockBtn(px + 92, py, bw, bh, "Repeat Forever", "REPEAT_FOREVER", "", 0);
        py += 18;
        addBlockBtn(px, py, bw, bh, "Repeat Until", "REPEAT_UNTIL", "MACE_READY", 0);
        addBlockBtn(px + 92, py, bw, bh, "While Dist<4", "WHILE", "DIST<4.0", 0);
        py += 18;
        addBlockBtn(px, py, bw, bh, "End Loop/If", "END_BLOCK", "", 0);
        addBlockBtn(px + 92, py, bw, bh, "End Function", "END_FUNC", "", 0);
        int by = h - 24;
        addDrawableChild(ButtonWidget.builder(Text.literal("Save"), b -> {
            FunctionManager.save();
            statusText = "§aSaved to functions.json!";
        }).dimensions(12, by, 50, 18).build());

        addDrawableChild(ButtonWidget.builder(Text.literal(publishMode ? "§eCancel Pub" : "Publish Function"), b -> {
            publishMode = !publishMode;
            editingNoteIdx = -1;
            publishSelected.clear();
            statusText = publishMode ? "§eClick blocks (Shift+Click for multi) then Confirm Publish" : "LMB: Select | RMB: Note | Shift+RMB: Delete";
            init();
        }).dimensions(66, by, 102, 18).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Cloud Presets"), b -> {
            int count = FunctionManager.importFromGitHub();
            statusText = count > 0 ? "§aImported " + count + " presets from GitHub!" : "§cNo presets.json found on GitHub yet.";
            init();
        }).dimensions(172, by, 86, 18).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("▶ Test Bot"), b -> {
            FunctionManager.save();
            if (this.client != null && this.client.player != null && this.client.player.networkHandler != null) {
                this.client.player.networkHandler.sendChatCommand("execute as @e[type=player,distance=0.1..25,limit=1,sort=nearest] run player @s runfunc " + currentFunc);
                statusText = "§bRunning '" + currentFunc + "' on nearest bot!";
            }
        }).dimensions(262, by, 76, 18).build());
    }

    private void addBlockBtn(int x, int y, int w, int h, String title, String type, String arg, int ticks) {
        addDrawableChild(ButtonWidget.builder(Text.literal(title), b -> {
            List<FunctionManager.FuncStep> list = getSteps();
            FunctionManager.FuncStep step = new FunctionManager.FuncStep(type, arg, ticks, "");
            if (selectedIdx >= 0 && selectedIdx < list.size()) {
                list.add(selectedIdx + 1, step);
                selectedIdx++;
            } else {
                list.add(step);
                selectedIdx = list.size() - 1;
            }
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

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mx = click.x();
        double my = click.y();
        int button = click.button();

        int listX = 12;
        int listY = 36;
        int listW = this.width - 210;
        int rowH = 18;

        List<FunctionManager.FuncStep> list = getSteps();
        if (mx >= listX && mx <= listX + listW && my >= listY && my <= this.height - 54) {
            int idx = scrollOffset + (int) ((my - listY) / rowH);
            if (idx >= 0 && idx < list.size()) {
                boolean shift = isShiftDown();
                if (button == 1) {
                    if (shift) {
                        list.remove(idx);
                        if (selectedIdx >= list.size()) selectedIdx = list.size() - 1;
                        publishSelected.remove(idx);
                        FunctionManager.save();
                        statusText = "§cBlock deleted.";
                    } else {
                        editingNoteIdx = idx;
                        publishMode = false;
                        init();
                    }
                    return true;
                } else if (button == 0) {
                    if (publishMode) {
                        if (shift) {
                            if (publishSelected.contains(idx)) publishSelected.remove(idx);
                            else publishSelected.add(idx);
                        } else {
                            publishSelected.clear();
                            publishSelected.add(idx);
                        }
                    } else {
                        selectedIdx = idx;
                    }
                    return true;
                }
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        List<FunctionManager.FuncStep> list = getSteps();
        if (verticalAmount < 0 && scrollOffset + 1 < list.size()) scrollOffset++;
        if (verticalAmount > 0 && scrollOffset > 0) scrollOffset--;
        return true;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, this.width, this.height, 0xB0101018);
        super.render(context, mouseX, mouseY, delta);

        int listX = 12;
        int listY = 36;
        int listW = this.width - 210;
        int rowH = 18;
        List<FunctionManager.FuncStep> list = getSteps();

        int maxRows = Math.max(1, (this.height - 92) / rowH);
        for (int i = 0; i < maxRows && (scrollOffset + i) < list.size(); i++) {
            int idx = scrollOffset + i;
            FunctionManager.FuncStep step = list.get(idx);
            int y = listY + i * rowH;

            int bg = 0x90222533;
            if (publishMode && publishSelected.contains(idx)) bg = 0xB02A6F37;
            else if (idx == selectedIdx) bg = 0xB03A4B7A;
            else if (step.type.equals("END_FUNC") || step.type.equals("END_BLOCK")) bg = 0x903A2228;

            context.fill(listX, y, listX + listW, y + rowH - 2, bg);
            context.drawTextWithShadow(this.textRenderer, (idx + 1) + ". " + step.displayText(), listX + 6, y + 4, 0xFFFFFFFF);
        }

        context.drawTextWithShadow(this.textRenderer, statusText, 344, this.height - 20, 0xFFCCCCCC);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
