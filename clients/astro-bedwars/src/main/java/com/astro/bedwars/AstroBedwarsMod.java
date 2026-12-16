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

@Mod(modid = AstroBedwarsMod.MOD_ID, name = "Astro Bedwars", version = "0.1.0-SNAPSHOT")
public final class AstroBedwarsMod {
    public static final String MOD_ID = "astro_bedwars";
    private static final Logger LOGGER = LogManager.getLogger("Astro Bedwars");

    @Mod.EventHandler
    public void onInitialize(FMLInitializationEvent event) {
        LOGGER.info("Astro Bedwars Forge foundation initialized.");
        if (event.getSide() == Side.CLIENT) MinecraftForge.EVENT_BUS.register(this);
    }

    @SideOnly(Side.CLIENT)
    @SubscribeEvent
    public void renderWatermark(RenderGameOverlayEvent.Post event) {
        if (event.type != RenderGameOverlayEvent.ElementType.ALL) return;
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft.thePlayer == null) return;

        String username = minecraft.getSession().getUsername();
        int width = minecraft.fontRendererObj.getStringWidth(username);
        Gui.drawRect(6, 6, 26 + width, 23, 0xA90B1020);
        Gui.drawRect(11, 12, 21, 14, 0xFFB796FF);
        Gui.drawRect(15, 8, 17, 18, 0xFFB796FF);
        minecraft.fontRendererObj.drawStringWithShadow(username, 26, 10, 0xFFFFFFFF);
    }
}
