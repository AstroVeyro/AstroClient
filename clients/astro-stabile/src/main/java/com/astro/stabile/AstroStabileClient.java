package com.astro.stabile;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;
import net.fabricmc.loader.api.FabricLoader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class AstroStabileClient implements ClientModInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("Astro Stabile");
    private static final Properties HUD = new Properties();

    @Override
    public void onInitializeClient() {
        LOGGER.info("Astro Stabile Fabric foundation initialized.");
        loadHudSettings();
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("astro_stabile", "watermark"), AstroStabileClient::renderWatermark);
    }

    private static void loadHudSettings() {
        Path config = FabricLoader.getInstance().getConfigDir().resolve("astro-stabile-hud.properties");
        HUD.setProperty("watermark", "true");
        HUD.setProperty("fps", "true");
        HUD.setProperty("coordinates", "true");
        HUD.setProperty("ping", "true");
        HUD.setProperty("keystrokes", "true");
        if (Files.exists(config)) {
            try (var input = Files.newInputStream(config)) {
                Properties saved = new Properties();
                saved.load(input);
                saved.forEach((key, value) -> HUD.setProperty(key.toString(), value.toString()));
            } catch (IOException error) {
                LOGGER.warn("Could not read Astro Stabile HUD settings at {}", config, error);
            }
        } else {
            try {
                Files.createDirectories(config.getParent());
                try (var output = Files.newOutputStream(config)) {
                    HUD.store(output, "Set any widget to false to hide it. Restart Minecraft after editing.");
                }
            } catch (IOException error) {
                LOGGER.warn("Could not create Astro Stabile HUD settings at {}", config, error);
            }
        }
    }

    private static void renderWatermark(GuiGraphics graphics, DeltaTracker tickCounter) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) return;

        if (enabled("watermark")) {
            String username = minecraft.player.getName().getString();
            int width = minecraft.font.width(username);
            graphics.fill(6, 6, 26 + width, 23, 0xA90B1020);
            graphics.fill(11, 12, 21, 14, 0xFFB796FF);
            graphics.fill(15, 8, 17, 18, 0xFFB796FF);
            graphics.drawString(minecraft.font, username, 26, 10, 0xFFFFFFFF, true);
        }
        int y = 30;
        if (enabled("fps")) {
            graphics.drawString(minecraft.font, "FPS  " + minecraft.getFps(), 8, y, 0xFF9FC7FF, true);
            y += 12;
        }
        if (enabled("coordinates")) {
            graphics.drawString(minecraft.font, "XYZ  " + minecraft.player.blockPosition().getX() + "  " + minecraft.player.blockPosition().getY() + "  " + minecraft.player.blockPosition().getZ(), 8, y, 0xFFFFFFFF, true);
            y += 12;
        }
        if (enabled("ping") && minecraft.getConnection() != null) {
            var playerInfo = minecraft.getConnection().getPlayerInfo(minecraft.player.getUUID());
            if (playerInfo != null) graphics.drawString(minecraft.font, "PING  " + playerInfo.getLatency() + " ms", 8, y, 0xFF9FC7FF, true);
        }
        if (enabled("keystrokes")) drawKeystrokes(graphics, minecraft);
    }

    private static boolean enabled(String name) { return Boolean.parseBoolean(HUD.getProperty(name, "true")); }

    private static void drawKeystrokes(GuiGraphics graphics, Minecraft minecraft) {
        int left = 12;
        int top = minecraft.getWindow().getGuiScaledHeight() - 66;
        drawKey(graphics, minecraft, "W", minecraft.options.keyUp.isDown(), left + 22, top);
        drawKey(graphics, minecraft, "A", minecraft.options.keyLeft.isDown(), left, top + 22);
        drawKey(graphics, minecraft, "S", minecraft.options.keyDown.isDown(), left + 22, top + 22);
        drawKey(graphics, minecraft, "D", minecraft.options.keyRight.isDown(), left + 44, top + 22);
    }

    private static void drawKey(GuiGraphics graphics, Minecraft minecraft, String label, boolean pressed, int x, int y) {
        graphics.fill(x, y, x + 20, y + 18, pressed ? 0xCC7756D9 : 0xA90B1020);
        graphics.drawCenteredString(minecraft.font, label, x + 10, y + 5, 0xFFFFFFFF);
    }
}
