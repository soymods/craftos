package com.craftos.screen;

import com.craftos.util.TextCompatibilityBridge;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.util.math.MathHelper;

/**
 * Primary CraftOS shell screen.
 */
public final class CraftOSRootScreen extends Screen {
    private static final Module[] MODULES = new Module[] {
        new Module("mods", "Mods", 0xFFD6B55A),
        new Module("worlds", "Worlds", 0xFF72C38E),
        new Module("files", "Files", 0xFF73A7D8),
        new Module("logs", "Logs", 0xFFE48759),
        new Module("media", "Media", 0xFFB693D6),
        new Module("tools", "Tools", 0xFFE0BE63)
    };

    private final Screen parent;
    private final float[] moduleEmphasis = new float[MODULES.length];
    private int selectedModule = 0;
    private boolean sidebarCollapsed;
    private float openProgress;

    private int closeX;
    private int closeY;
    private int closeWidth;
    private int closeHeight;
    private int collapseX;
    private int collapseY;
    private int collapseSize;
    private int dockX;
    private int dockY;
    private int dockWidth;
    private int dockHeight;

    public CraftOSRootScreen(Screen parent) {
        super(TextCompatibilityBridge.translatableWithFallback("screen.craftos.desktop.title", "CraftOS"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        this.openProgress = 0.0f;
        this.closeWidth = 20;
        this.closeHeight = 20;
        this.collapseSize = 20;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        this.openProgress = approach(this.openProgress, 1.0f, 0.1f + delta * 0.04f);
        drawDarkGradientBackground(context);
        drawBackdropGrid(context);
        drawTopBar(context, mouseX, mouseY);
        drawDock(context, mouseX, mouseY);
        drawWorkspace(context, mouseX, mouseY);
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubleClick) {
        double mouseX = click.x();
        double mouseY = click.y();
        if (click.button() != 0) {
            return super.mouseClicked(click, doubleClick);
        }

        if (isInside(mouseX, mouseY, closeX, closeY, closeWidth, closeHeight)) {
            if (this.client != null) {
                this.client.setScreen(parent);
            }
            return true;
        }

        if (isInside(mouseX, mouseY, collapseX, collapseY, collapseSize, collapseSize)) {
            this.sidebarCollapsed = !this.sidebarCollapsed;
            return true;
        }

        int rowHeight = 22;
        int rowGap = 4;
        int startY = dockY + 10;
        for (int i = 0; i < MODULES.length; i++) {
            int rowY = startY + i * (rowHeight + rowGap);
            if (isInside(mouseX, mouseY, dockX + 6, rowY, dockWidth - 12, rowHeight)) {
                this.selectedModule = i;
                return true;
            }
        }
        return super.mouseClicked(click, doubleClick);
    }

    private void drawDarkGradientBackground(DrawContext context) {
        context.fillGradient(0, 0, this.width, this.height, 0xFF111827, 0xFF090C13);
        context.fillGradient(0, this.height / 2, this.width, this.height, 0x2205070B, 0x66000000);
    }

    private void drawBackdropGrid(DrawContext context) {
        int spacing = 18;
        int verticalColor = applyOpacity(0x33425266, 0.5f + 0.5f * this.openProgress);
        int horizontalColor = applyOpacity(0x223A465C, 0.5f + 0.5f * this.openProgress);
        for (int x = 0; x < this.width; x += spacing) {
            context.fill(x, 0, x + 1, this.height, verticalColor);
        }
        for (int y = 0; y < this.height; y += spacing) {
            context.fill(0, y, this.width, y + 1, horizontalColor);
        }
    }

    private void drawTopBar(DrawContext context, int mouseX, int mouseY) {
        int x = 8;
        int y = 8;
        int h = 24;
        int w = this.width - 16;

        drawPanel(context, x, y, w, h, 0xE61A202B, 0xFF3A4254, 0xFF000000);

        this.collapseX = x + 2;
        this.collapseY = y + 2;
        boolean collapseHovered = isInside(mouseX, mouseY, collapseX, collapseY, collapseSize, collapseSize);
        int collapseFill = collapseHovered ? 0xFF343C4A : 0xFF232A35;
        drawPanel(context, collapseX, collapseY, collapseSize, collapseSize, collapseFill, 0xFF4A5265, 0xFF000000);
        drawHamburgerIcon(context, collapseX + 6, collapseY + 6, 0xFFDCE4F2);

        String moduleLabel = MODULES[selectedModule].label;
        context.drawTextWithShadow(this.textRenderer, "CraftOS", x + 30, y + 8, 0xFFE7ECF4);
        context.drawTextWithShadow(this.textRenderer, moduleLabel, x + 88, y + 8, 0xFFB6C0CE);

        String stateLabel = this.client != null && this.client.world != null ? "World Active" : "Main Menu";
        drawStatusChip(context, this.width - 250, y + 5, stateLabel, 0xFF2C5239, 0xFF7EC494);
        drawStatusChip(context, this.width - 156, y + 5, "v0.1.0", 0xFF574425, 0xFFD8B767);

        this.closeX = this.width - 34;
        this.closeY = y + 2;
        boolean closeHovered = isInside(mouseX, mouseY, closeX, closeY, closeWidth, closeHeight);
        int closeFill = closeHovered ? 0xFF5A2A2A : 0xFF32262A;
        drawPanel(context, closeX, closeY, closeWidth, closeHeight, closeFill, 0xFF724048, 0xFF000000);
        drawCloseIcon(context, closeX + 6, closeY + 6, closeHovered ? 0xFFFFC8C8 : 0xFFE8B0B0);
    }

    private void drawDock(DrawContext context, int mouseX, int mouseY) {
        this.dockX = 8;
        this.dockY = 40;
        this.dockWidth = this.sidebarCollapsed ? 40 : 138;
        this.dockHeight = this.height - dockY - 8;

        drawPanel(context, dockX, dockY, dockWidth, dockHeight, 0xE6151A24, 0xFF384053, 0xFF000000);

        int rowHeight = 22;
        int rowGap = 4;
        int rowX = dockX + 6;
        int rowW = dockWidth - 12;
        int startY = dockY + 10;
        for (int i = 0; i < MODULES.length; i++) {
            int rowY = startY + i * (rowHeight + rowGap);
            boolean hovered = isInside(mouseX, mouseY, rowX, rowY, rowW, rowHeight);
            float target = i == selectedModule ? 1.0f : (hovered ? 0.55f : 0.0f);
            moduleEmphasis[i] = approach(moduleEmphasis[i], target, 0.14f);

            int fill = lerpColor(0xFF1E2531, 0xFF343C4A, moduleEmphasis[i]);
            int border = lerpColor(0xFF343D4E, MODULES[i].accent, moduleEmphasis[i] * 0.7f);
            drawPanel(context, rowX, rowY, rowW, rowHeight, fill, border, 0xFF000000);

            if (i == selectedModule) {
                context.fill(rowX + 1, rowY + 2, rowX + 3, rowY + rowHeight - 2, MODULES[i].accent);
            }

            drawModuleGlyph(context, MODULES[i], rowX + 6, rowY + 5, i == selectedModule || hovered);
            if (!sidebarCollapsed) {
                context.drawTextWithShadow(this.textRenderer, MODULES[i].label, rowX + 20, rowY + 7, 0xFFE1E8F3);
            }
        }
    }

    private void drawWorkspace(DrawContext context, int mouseX, int mouseY) {
        int x = dockX + dockWidth + 8;
        int y = 40;
        int w = this.width - x - 8;
        int h = this.height - y - 8;
        drawPanel(context, x, y, w, h, 0xD1141923, 0xFF3A4255, 0xFF000000);

        int innerX = x + 8;
        int innerY = y + 8;
        int innerW = w - 16;
        int summaryH = 58;
        int gap = 8;
        int bottomH = Math.min(112, Math.max(88, h / 4));
        int midH = h - 16 - summaryH - bottomH - gap * 2;
        int leftW = (innerW * 58) / 100;
        int rightW = innerW - leftW - gap;

        drawSummaryBar(context, innerX, innerY, innerW, summaryH);

        int midY = innerY + summaryH + gap;
        drawPrimaryList(context, innerX, midY, leftW, midH, mouseX, mouseY);
        drawInspector(context, innerX + leftW + gap, midY, rightW, midH);

        int bottomY = midY + midH + gap;
        drawLogPanel(context, innerX, bottomY, innerW, bottomH);
    }

    private void drawSummaryBar(DrawContext context, int x, int y, int w, int h) {
        drawPanel(context, x, y, w, h, 0xE1181E2A, 0xFF3D465A, 0xFF000000);
        context.drawTextWithShadow(
            this.textRenderer,
            "Workspace: " + MODULES[selectedModule].label,
            x + 10,
            y + 8,
            0xFFE8EDF5
        );
        context.drawTextWithShadow(this.textRenderer, "System Surface", x + 10, y + 24, 0xFFA7B2C2);

        int cardW = 110;
        int cardH = 30;
        int gap = 6;
        int startX = x + w - (cardW * 3 + gap * 2) - 10;
        drawStatCard(context, startX, y + 14, cardW, cardH, "Modules", Integer.toString(MODULES.length), 0xFFD1B45F);
        drawStatCard(context, startX + cardW + gap, y + 14, cardW, cardH, "Panels", "4", 0xFF77B5DC);
        drawStatCard(context, startX + (cardW + gap) * 2, y + 14, cardW, cardH, "State", "Ready", 0xFF73C392);
    }

    private void drawPrimaryList(DrawContext context, int x, int y, int w, int h, int mouseX, int mouseY) {
        drawPanel(context, x, y, w, h, 0xD7181E28, 0xFF3A4458, 0xFF000000);
        drawSectionHeader(context, x + 8, y + 8, w - 16, "Primary View", MODULES[selectedModule].accent);

        String[] rows = getModuleRows();
        int rowY = y + 30;
        int rowH = 20;
        int rowGap = 3;
        for (int i = 0; i < rows.length; i++) {
            int currentY = rowY + i * (rowH + rowGap);
            if (currentY + rowH > y + h - 8) {
                break;
            }
            boolean hovered = isInside(mouseX, mouseY, x + 8, currentY, w - 16, rowH);
            int fill = hovered ? 0xFF2C3442 : (i % 2 == 0 ? 0xFF1F2733 : 0xFF1B2330);
            drawPanel(context, x + 8, currentY, w - 16, rowH, fill, 0xFF334056, 0xFF000000);
            context.fill(x + 11, currentY + 4, x + 13, currentY + rowH - 4, MODULES[selectedModule].accent);
            context.drawTextWithShadow(this.textRenderer, rows[i], x + 18, currentY + 6, 0xFFDCE4EF);
        }
    }

    private void drawInspector(DrawContext context, int x, int y, int w, int h) {
        drawPanel(context, x, y, w, h, 0xD7181E28, 0xFF3A4458, 0xFF000000);
        drawSectionHeader(context, x + 8, y + 8, w - 16, "Inspector", 0xFFCEAB5A);

        String[] lines = getInspectorLines();
        int textY = y + 34;
        for (String line : lines) {
            if (textY > y + h - 16) {
                break;
            }
            context.drawTextWithShadow(this.textRenderer, line, x + 10, textY, 0xFFC9D3DF);
            textY += 13;
        }

        int toggleY = y + h - 40;
        context.drawTextWithShadow(this.textRenderer, "Module Enabled", x + 10, toggleY, 0xFFA8B3C3);
        drawToggle(context, x + w - 70, toggleY - 2, 56, 14, true);
    }

    private void drawLogPanel(DrawContext context, int x, int y, int w, int h) {
        drawPanel(context, x, y, w, h, 0xD7181E28, 0xFF3A4458, 0xFF000000);
        drawSectionHeader(context, x + 8, y + 8, w - 16, "System Log", 0xFFE1915E);

        String[] lines = new String[] {
            "[info] shell: desktop session started",
            "[info] module: " + MODULES[selectedModule].label.toLowerCase() + " mounted",
            "[ok] ui: panel graph initialized",
            "[ok] diagnostics: heartbeat stable",
            "[ready] craftos: control surface responsive"
        };
        int textY = y + 32;
        for (String line : lines) {
            context.drawTextWithShadow(this.textRenderer, line, x + 10, textY, 0xFFB9C5D4);
            textY += 13;
            if (textY > y + h - 10) {
                break;
            }
        }
    }

    private void drawSectionHeader(DrawContext context, int x, int y, int w, String label, int accent) {
        int h = this.textRenderer.fontHeight + 6;
        drawPanel(context, x, y, w, h, 0xFF101621, 0xFF3A4459, 0xFF000000);
        context.fill(x + 2, y + 2, x + 5, y + h - 2, accent);
        context.drawTextWithShadow(this.textRenderer, label, x + 9, y + 3, 0xFFE2EAF3);
    }

    private void drawStatCard(DrawContext context, int x, int y, int w, int h, String label, String value, int accent) {
        drawPanel(context, x, y, w, h, 0xE1212835, 0xFF3A4458, 0xFF000000);
        context.fill(x + 2, y + 2, x + w - 2, y + 3, accent);
        context.drawTextWithShadow(this.textRenderer, label, x + 6, y + 7, 0xFFAAB6C6);
        context.drawTextWithShadow(this.textRenderer, value, x + w - 6 - this.textRenderer.getWidth(value), y + 7, 0xFFEAF0F8);
    }

    private void drawStatusChip(DrawContext context, int x, int y, String label, int fill, int accent) {
        int w = Math.max(54, this.textRenderer.getWidth(label) + 14);
        int h = 14;
        drawPanel(context, x, y, w, h, fill, accent, 0xFF000000);
        context.drawTextWithShadow(this.textRenderer, label, x + 7, y + 3, 0xFFE7EEF8);
    }

    private void drawToggle(DrawContext context, int x, int y, int w, int h, boolean enabled) {
        drawPanel(context, x, y, w, h, 0xFF1E2531, 0xFF48536A, 0xFF000000);
        int knob = h - 4;
        int knobX = enabled ? x + w - knob - 2 : x + 2;
        int knobColor = enabled ? 0xFF73C392 : 0xFFE28A6A;
        drawPanel(context, knobX, y + 2, knob, knob, knobColor, 0xFF000000, 0x55000000);
    }

    private void drawPanel(DrawContext context, int x, int y, int w, int h, int fill, int borderTop, int borderBottom) {
        if (w <= 0 || h <= 0) {
            return;
        }
        context.fill(x, y, x + w, y + h, applyOpacity(fill, this.openProgress));
        context.fill(x, y, x + w, y + 1, applyOpacity(borderTop, this.openProgress));
        context.fill(x, y, x + 1, y + h, applyOpacity(borderTop, this.openProgress));
        context.fill(x, y + h - 1, x + w, y + h, applyOpacity(borderBottom, this.openProgress));
        context.fill(x + w - 1, y, x + w, y + h, applyOpacity(borderBottom, this.openProgress));
    }

    private void drawHamburgerIcon(DrawContext context, int x, int y, int color) {
        context.fill(x, y, x + 8, y + 1, color);
        context.fill(x, y + 3, x + 8, y + 4, color);
        context.fill(x, y + 6, x + 8, y + 7, color);
    }

    private void drawCloseIcon(DrawContext context, int x, int y, int color) {
        for (int i = 0; i < 8; i++) {
            context.fill(x + i, y + i, x + i + 1, y + i + 1, color);
            context.fill(x + i, y + 7 - i, x + i + 1, y + 8 - i, color);
        }
    }

    private void drawModuleGlyph(DrawContext context, Module module, int x, int y, boolean emphasized) {
        int color = emphasized ? module.accent : 0xFF97A4B7;
        String id = module.id;
        if ("mods".equals(id)) {
            context.fill(x, y + 1, x + 8, y + 2, color);
            context.fill(x + 1, y, x + 7, y + 1, color);
            context.fill(x + 1, y + 2, x + 7, y + 3, color);
            context.fill(x + 3, y + 3, x + 5, y + 6, color);
            return;
        }
        if ("worlds".equals(id)) {
            context.fill(x, y + 4, x + 8, y + 5, color);
            context.fill(x + 1, y + 3, x + 7, y + 4, color);
            context.fill(x + 2, y + 2, x + 6, y + 3, color);
            context.fill(x + 3, y + 1, x + 5, y + 2, color);
            return;
        }
        if ("files".equals(id)) {
            context.fill(x + 1, y, x + 7, y + 6, color);
            context.fill(x + 2, y + 1, x + 6, y + 2, 0xFF1B2330);
            return;
        }
        if ("logs".equals(id)) {
            context.fill(x, y + 5, x + 8, y + 6, color);
            context.fill(x + 1, y + 3, x + 7, y + 4, color);
            context.fill(x + 2, y + 1, x + 6, y + 2, color);
            return;
        }
        if ("media".equals(id)) {
            context.fill(x, y, x + 8, y + 6, color);
            context.fill(x + 2, y + 2, x + 6, y + 4, 0xFF1B2330);
            return;
        }
        context.fill(x, y + 2, x + 8, y + 3, color);
        context.fill(x + 3, y, x + 5, y + 6, color);
    }

    private String[] getModuleRows() {
        return switch (MODULES[selectedModule].id) {
            case "mods" -> new String[] {
                "Installed Mods",
                "Load Order",
                "Dependency Health",
                "Update Channels",
                "Profiles"
            };
            case "worlds" -> new String[] {
                "World Browser",
                "Backups",
                "Snapshots",
                "Performance Profiles",
                "Seed Metadata"
            };
            case "files" -> new String[] {
                "Workspace Root",
                "Config Directory",
                "Screenshots",
                "Crash Reports",
                "Exports"
            };
            case "logs" -> new String[] {
                "Live Console",
                "Crash Analysis",
                "Event Filters",
                "Search + Bookmark",
                "Retention"
            };
            case "media" -> new String[] {
                "Screenshot Gallery",
                "Capture Metadata",
                "Sort + Tag",
                "Quick Share",
                "Archive"
            };
            default -> new String[] {
                "Pathmind Bridge",
                "Visual Keystrokes Bridge",
                "Task Runner",
                "Automation Queue",
                "Diagnostics"
            };
        };
    }

    private String[] getInspectorLines() {
        String module = MODULES[selectedModule].label;
        return new String[] {
            "Module: " + module,
            "Scope: Local Session",
            "Mode: Interactive",
            "Surface: Dock + Panels",
            "Focus Color: " + Integer.toHexString(MODULES[selectedModule].accent).toUpperCase(),
            "Extensible: Yes"
        };
    }

    private static int applyOpacity(int color, float progress) {
        int alpha = (color >>> 24) & 0xFF;
        int scaledAlpha = MathHelper.ceil(alpha * MathHelper.clamp(progress, 0.0f, 1.0f));
        return (scaledAlpha << 24) | (color & 0x00FFFFFF);
    }

    private static float approach(float current, float target, float step) {
        if (current < target) {
            return Math.min(target, current + step);
        }
        return Math.max(target, current - step);
    }

    private static int lerpColor(int from, int to, float t) {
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

    private static boolean isInside(double mouseX, double mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    private record Module(String id, String label, int accent) {}

    @Override
    public boolean shouldPause() {
        return false;
    }
}
