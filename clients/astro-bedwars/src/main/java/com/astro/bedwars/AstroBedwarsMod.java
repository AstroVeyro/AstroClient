package com.astro.bedwars;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod(modid = AstroBedwarsMod.MOD_ID, name = "Astro Bedwars", version = "0.1.0-SNAPSHOT")
public final class AstroBedwarsMod {
    public static final String MOD_ID = "astro_bedwars";
    private static final Logger LOGGER = LogManager.getLogger("Astro Bedwars");

    @Mod.EventHandler
    public void onInitialize(FMLInitializationEvent event) {
        LOGGER.info("Astro Bedwars Forge foundation initialized.");
    }
}
