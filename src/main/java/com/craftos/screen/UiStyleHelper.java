package com.craftos.screen;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.MathHelper;

/**
 * Shared color and frame/panel rendering helpers.
 */
final class UiStyleHelper {
    private UiStyleHelper() {
    }

    static int scaleAlphaCeil(int color, float alphaMultiplier) {
        int alpha = (color >>> 24) & 0xFF;
        int scaledAlpha = MathHelper.ceil(alpha * MathHelper.clamp(alphaMultiplier, 0.0f, 1.0f));
        return (scaledAlpha << 24) | (color & 0x00FFFFFF);
    }

    static int scaleAlphaFloor(int color, float alphaMultiplier) {
        int alpha = (color >>> 24) & 0xFF;
        int scaledAlpha = MathHelper.floor(alpha * MathHelper.clamp(alphaMultiplier, 0.0f, 1.0f));
        return (scaledAlpha << 24) | (color & 0x00FFFFFF);
    }

    static int lerpColor(int from, int to, float t) {
        float clamped = MathHelper.clamp(t, 0.0f, 1.0f);
        int a1 = (from >>> 24) & 0xFF;
        int r1 = (from >>> 16) & 0xFF;
        int g1 = (from >>> 8) & 0xFF;
        int b1 = from & 0xFF;
        int a2 = (to >>> 24) & 0xFF;
        int r2 = (to >>> 16) & 0xFF;
        int g2 = (to >>> 8) & 0xFF;
        int b2 = to & 0xFF;
        int a = (int) (a1 + (a2 - a1) * clamped);
        int r = (int) (r1 + (r2 - r1) * clamped);
        int g = (int) (g1 + (g2 - g1) * clamped);
        int b = (int) (b1 + (b2 - b1) * clamped);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    static void drawFrame(DrawContext context, int x, int y, int w, int h, int borderTop, int borderBottom) {
        if (w <= 0 || h <= 0) {
            return;
        }
        context.fill(x, y, x + w, y + 1, borderTop);
        context.fill(x, y, x + 1, y + h, borderTop);
        context.fill(x, y + h - 1, x + w, y + h, borderBottom);
        context.fill(x + w - 1, y, x + w, y + h, borderBottom);
    }

    static void drawPanel(DrawContext context, int x, int y, int w, int h, int fill, int borderTop, int borderBottom, float opacity) {
        if (w <= 0 || h <= 0) {
            return;
        }
        context.fill(x, y, x + w, y + h, scaleAlphaCeil(fill, opacity));
        drawFrame(
            context,
            x,
            y,
            w,
            h,
            scaleAlphaCeil(borderTop, opacity),
            scaleAlphaCeil(borderBottom, opacity)
        );
    }
}
