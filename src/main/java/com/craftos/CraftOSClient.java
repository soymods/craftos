package com.craftos;

import com.craftos.screen.CraftOSMainMenuIntegration;
import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class CraftOSClient implements ClientModInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("craftos/client");

    @Override
    public void onInitializeClient() {
        CraftOSMainMenuIntegration.register();
        LOGGER.info("CraftOS client initialized");
    }
}
