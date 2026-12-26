package tierduel;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;
import java.io.*;
import java.nio.file.*;
import java.util.Properties;

public class TierDuel implements ClientModInitializer {
    static final Properties CONFIG = new Properties();

    @Override
    public void onInitializeClient() {
        loadConfig();
        KeyBinding key = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.tierduel.open", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_J, "category.tierduel"));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (key.wasPressed()) {
                if (client.player != null) client.setScreen(new TierScreen());
            }
        });
    }

    private static void loadConfig() {
        CONFIG.setProperty("msgCommand", "msg %player% %message%");
        CONFIG.setProperty("duelCommand", "duel %player%");
        Path file = FabricLoader.getInstance().getConfigDir().resolve("tierduel.properties");
        try {
            if (Files.exists(file)) {
                try (Reader r = Files.newBufferedReader(file)) { CONFIG.load(r); }
            } else {
                try (Writer w = Files.newBufferedWriter(file)) { CONFIG.store(w, "TierDuel commands"); }
            }
        } catch (IOException e) { e.printStackTrace(); }
    }
}
