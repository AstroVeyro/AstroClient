package com.astro.stabile;

import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class AstroStabileClient implements ClientModInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("Astro Stabile");

    @Override
    public void onInitializeClient() {
        LOGGER.info("Astro Stabile Fabric foundation initialized.");
    }
}
