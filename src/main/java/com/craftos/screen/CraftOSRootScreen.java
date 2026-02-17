package com.craftos.screen;

import com.craftos.util.TextCompatibilityBridge;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/**
 * Placeholder root desktop screen for the CraftOS skeleton.
 */
public final class CraftOSRootScreen extends Screen {
    private final Screen parent;

    public CraftOSRootScreen(Screen parent) {
        super(TextCompatibilityBridge.translatableWithFallback("screen.craftos.desktop.title", "CraftOS"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int closeWidth = 120;
        int closeHeight = 20;
        int closeX = this.width - closeWidth - 12;
        int closeY = 10;
        this.addDrawableChild(ButtonWidget.builder(
            TextCompatibilityBridge.translatableWithFallback("screen.craftos.close", "Close"),
            button ->
            this.client.setScreen(parent)
        ).dimensions(closeX, closeY, closeWidth, closeHeight).build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        this.renderBackground(context, mouseX, mouseY, delta);
        drawDarkGradientBackground(context);
        context.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, 14, 0xE7ECF4);
        context.drawCenteredTextWithShadow(
            this.textRenderer,
            TextCompatibilityBridge.translatableWithFallback(
                "screen.craftos.desktop.subtitle",
                "Operating System for Minecraft"
            ),
            this.width / 2,
            34,
            0x9FA9B8
        );
        super.render(context, mouseX, mouseY, delta);
    }

    private void drawDarkGradientBackground(DrawContext context) {
        context.fillGradient(0, 0, this.width, this.height, 0xFF0F1726, 0xFF0B0E15);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
