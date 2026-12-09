package com.carpetrepvp.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public class CarpetREPVPClient implements ClientModInitializer {
    private static KeyBinding openEditorKey;

    @Override
    public void onInitializeClient() {
        openEditorKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.carpetrepvp.editor",
            InputUtil.Type.KEYSYM,
            GLFW.GLFW_KEY_I,
            KeyBinding.Category.MISC
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openEditorKey.wasPressed()) {
                if (client.player != null && client.currentScreen == null) {
                    client.setScreen(new FunctionEditorScreen());
                }
            }
        });
    }
}
