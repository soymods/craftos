package com.craftos.screen;

import com.craftos.util.TextCompatibilityBridge;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.MutableText;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

/**
 * Small title-screen icon button used to open the CraftOS desktop.
 */
public final class CraftOSMainMenuButton extends ButtonWidget {
    private static final Identifier ICON_TEXTURE = Identifier.of("craftos", "textures/gui/button_logo.png");
    private static final int ICON_PADDING = 2;
    private static final int BUTTON_FILL = 0xFF1F232C;
    private static final int BUTTON_HOVER = 0xFF2A2F3A;
    private static final int BUTTON_DISABLED = 0xFF252A33;
    private static final int EDGE_LIGHT = 0xFF3A3F4C;
    private static final int EDGE_DARK = 0xFF000000;
    private static final String OPEN_DESKTOP_KEY = "gui.craftos.open_desktop";
    private static final String OPEN_DESKTOP_FALLBACK = "Open CraftOS";
    private float hoverEmphasis;

    public CraftOSMainMenuButton(int x, int y, int size, PressAction pressAction) {
        super(x, y, size, size, TextCompatibilityBridge.empty(), pressAction, DEFAULT_NARRATION_SUPPLIER);
        this.setTooltip(Tooltip.of(resolveOpenDesktopText()));
    }

    // 1.21.11+ calls drawIcon from final renderWidget.
    protected void drawIcon(DrawContext context, int mouseX, int mouseY, float delta) {
        renderButtonIcon(context);
    }

    // 1.21.10 and below call drawMessage from renderWidget.
    public void drawMessage(DrawContext context, TextRenderer textRenderer, int color) {
        renderButtonIcon(context);
    }

    @Override
    protected MutableText getNarrationMessage() {
        return TextCompatibilityBridge.copy(resolveOpenDesktopText());
    }

    private void renderButtonIcon(DrawContext context) {
        this.setTooltip(Tooltip.of(resolveOpenDesktopText()));

        boolean hovered = this.isHovered();
        this.hoverEmphasis = UiAnimationHelper.approach(this.hoverEmphasis, hovered && this.active ? 1.0f : 0.0f, hovered ? 0.24f : 0.17f);
        int animatedFill = UiStyleHelper.lerpColor(BUTTON_FILL, BUTTON_HOVER, this.hoverEmphasis);
        int baseFill = !this.active ? BUTTON_DISABLED : animatedFill;
        int fill = UiStyleHelper.scaleAlphaCeil(baseFill, this.alpha);
        int borderTopBase = UiStyleHelper.lerpColor(EDGE_LIGHT, 0xFF5A6276, this.hoverEmphasis * 0.65f);
        int borderTop = UiStyleHelper.scaleAlphaCeil(borderTopBase, this.alpha);
        int borderBottom = UiStyleHelper.scaleAlphaCeil(EDGE_DARK, this.alpha);

        context.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, fill);
        UiStyleHelper.drawFrame(context, this.getX(), this.getY(), this.width, this.height, borderTop, borderBottom);

        int iconSize = this.width - ICON_PADDING * 2;
        int iconX = this.getX() + ICON_PADDING;
        int iconY = this.getY() + ICON_PADDING;

        int rgb = this.active ? 0xFFFFFF : 0xA0A0A0;
        int alphaComponent = MathHelper.ceil(this.alpha * 255.0F);
        if (alphaComponent <= 0) {
            return;
        }
        int tint = (alphaComponent << 24) | rgb;
        GuiTextureRenderer.drawIcon(context, ICON_TEXTURE, iconX, iconY, iconSize, tint);
    }

    private static MutableText resolveOpenDesktopText() {
        return TextCompatibilityBridge.translatableWithFallback(OPEN_DESKTOP_KEY, OPEN_DESKTOP_FALLBACK);
    }
}
