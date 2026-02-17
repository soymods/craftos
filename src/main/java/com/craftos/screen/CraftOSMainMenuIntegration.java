package com.craftos.screen;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screen.TitleScreen;

public final class CraftOSMainMenuIntegration {
    private static final int BUTTON_SIZE = 20;
    private static final int BUTTON_MARGIN = 8;
    private static final int BUTTON_SPACING = 4;

    private CraftOSMainMenuIntegration() {
    }

    public static void register() {
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (!(screen instanceof TitleScreen)) {
                return;
            }

            int x = BUTTON_MARGIN;
            int y = BUTTON_MARGIN + resolveButtonIndex() * (BUTTON_SIZE + BUTTON_SPACING);
            Screens.getButtons(screen).add(new CraftOSMainMenuButton(x, y, BUTTON_SIZE, button ->
                client.setScreen(new CraftOSRootScreen(screen))
            ));
        });
    }

    private static int resolveButtonIndex() {
        int index = 0;
        if (FabricLoader.getInstance().isModLoaded("pathmind")) {
            index++;
        }
        if (FabricLoader.getInstance().isModLoaded("visualkeystrokes")) {
            index++;
        }
        return index;
    }
}
