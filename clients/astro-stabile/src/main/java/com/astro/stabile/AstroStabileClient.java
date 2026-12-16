package com.astro.stabile;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class AstroStabileClient implements ClientModInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("Astro Stabile");

    @Override
    public void onInitializeClient() {
        LOGGER.info("Astro Stabile Fabric foundation initialized.");
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("astro_stabile", "watermark"), AstroStabileClient::renderWatermark);
    }

    private static void renderWatermark(GuiGraphics graphics, DeltaTracker tickCounter) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) return;

        String username = minecraft.player.getName().getString();
        int width = minecraft.font.width(username);
        graphics.fill(6, 6, 26 + width, 23, 0xA90B1020);
        graphics.fill(11, 12, 21, 14, 0xFFB796FF);
        graphics.fill(15, 8, 17, 18, 0xFFB796FF);
        graphics.drawString(minecraft.font, username, 26, 10, 0xFFFFFFFF, true);
    }
}
