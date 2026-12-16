package com.astro.bedwars;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraft.client.gui.Gui;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import org.lwjgl.input.Keyboard;

@Mod(modid = AstroBedwarsMod.MOD_ID, name = "Astro Bedwars", version = "0.1.0-SNAPSHOT")
public final class AstroBedwarsMod {
    public static final String MOD_ID = "astro_bedwars";
    private static final Logger LOGGER = LogManager.getLogger("Astro Bedwars");
    private static final Properties HUD = new Properties();

    @Mod.EventHandler
    public void onInitialize(FMLInitializationEvent event) {
        LOGGER.info("Astro Bedwars Forge foundation initialized.");
        if (event.getSide() == Side.CLIENT) {
            loadHudSettings();
            MinecraftForge.EVENT_BUS.register(this);
        }
    }

    private static void loadHudSettings() {
        Path config = Minecraft.getMinecraft().mcDataDir.toPath().resolve("config").resolve("astro-bedwars-hud.properties");
        HUD.setProperty("watermark", "true");
        HUD.setProperty("fps", "true");
        HUD.setProperty("coordinates", "true");
        HUD.setProperty("ping", "true");
        HUD.setProperty("keystrokes", "true");
        if (Files.exists(config)) {
            try (java.io.InputStream input = Files.newInputStream(config)) {
                Properties saved = new Properties();
                saved.load(input);
                saved.forEach((key, value) -> HUD.setProperty(key.toString(), value.toString()));
            } catch (IOException error) {
                LOGGER.warn("Could not read Astro Bedwars HUD settings at {}", config, error);
            }
        } else {
            try {
                Files.createDirectories(config.getParent());
                try (java.io.OutputStream output = Files.newOutputStream(config)) {
                    HUD.store(output, "Set any widget to false to hide it. Restart Minecraft after editing.");
                }
            } catch (IOException error) {
                LOGGER.warn("Could not create Astro Bedwars HUD settings at {}", config, error);
            }
        }
    }

    @SideOnly(Side.CLIENT)
    @SubscribeEvent
    public void renderWatermark(RenderGameOverlayEvent.Post event) {
        if (event.type != RenderGameOverlayEvent.ElementType.ALL) return;
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft.thePlayer == null) return;

        if (enabled("watermark")) {
            String username = minecraft.getSession().getUsername();
            int width = minecraft.fontRendererObj.getStringWidth(username);
            Gui.drawRect(6, 6, 26 + width, 23, 0xA90B1020);
            Gui.drawRect(11, 12, 21, 14, 0xFFB796FF);
            Gui.drawRect(15, 8, 17, 18, 0xFFB796FF);
            minecraft.fontRendererObj.drawStringWithShadow(username, 26, 10, 0xFFFFFFFF);
        }
        int y = 30;
        if (enabled("fps")) {
            minecraft.fontRendererObj.drawStringWithShadow("FPS  " + Minecraft.getDebugFPS(), 8, y, 0xFF9FC7FF);
            y += 12;
        }
        if (enabled("coordinates")) {
            minecraft.fontRendererObj.drawStringWithShadow(String.format("XYZ  %.1f  %.1f  %.1f", minecraft.thePlayer.posX, minecraft.thePlayer.posY, minecraft.thePlayer.posZ), 8, y, 0xFFFFFFFF);
            y += 12;
        }
        if (enabled("ping") && minecraft.getNetHandler() != null) {
            net.minecraft.client.network.NetworkPlayerInfo info = minecraft.getNetHandler().getPlayerInfo(minecraft.thePlayer.getUniqueID());
            if (info != null) minecraft.fontRendererObj.drawStringWithShadow("PING  " + info.getResponseTime() + " ms", 8, y, 0xFF9FC7FF);
        }
        if (enabled("keystrokes")) drawKeystrokes(minecraft, event.resolution.getScaledHeight());
    }

    private static boolean enabled(String name) { return Boolean.parseBoolean(HUD.getProperty(name, "true")); }

    private static void drawKeystrokes(Minecraft minecraft, int screenHeight) {
        int left = 12;
        int top = screenHeight - 66;
        drawKey(minecraft, "W", Keyboard.isKeyDown(Keyboard.KEY_W), left + 22, top);
        drawKey(minecraft, "A", Keyboard.isKeyDown(Keyboard.KEY_A), left, top + 22);
        drawKey(minecraft, "S", Keyboard.isKeyDown(Keyboard.KEY_S), left + 22, top + 22);
        drawKey(minecraft, "D", Keyboard.isKeyDown(Keyboard.KEY_D), left + 44, top + 22);
    }

    private static void drawKey(Minecraft minecraft, String label, boolean pressed, int x, int y) {
        Gui.drawRect(x, y, x + 20, y + 18, pressed ? 0xCC7756D9 : 0xA90B1020);
        minecraft.fontRendererObj.drawStringWithShadow(label, x + 7, y + 5, 0xFFFFFFFF);
    }
}
