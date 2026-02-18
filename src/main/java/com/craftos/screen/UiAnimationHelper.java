package com.craftos.screen;

import net.minecraft.util.math.MathHelper;

/**
 * Shared UI animation math helpers.
 */
final class UiAnimationHelper {
    private UiAnimationHelper() {
    }

    static float approach(float current, float target, float step) {
        if (current < target) {
            return Math.min(target, current + step);
        }
        return Math.max(target, current - step);
    }

    static float easeOutCubic(float t) {
        float clamped = MathHelper.clamp(t, 0.0f, 1.0f);
        float a = clamped - 1.0f;
        return a * a * a + 1.0f;
    }
}
