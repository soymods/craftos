package com.craftos.screen;

import com.craftos.util.TextCompatibilityBridge;
import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.EditBoxWidget;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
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
    private final List<UiAction> actions = new ArrayList<>();
    private final Map<ButtonAnimKey, Float> buttonHover = new HashMap<>();
    private final Map<ButtonAnimKey, Float> buttonPress = new HashMap<>();
    private final Set<ButtonAnimKey> renderedButtons = new HashSet<>();

    private final List<Path> mods = new ArrayList<>();
    private final List<Path> worlds = new ArrayList<>();
    private final List<Path> files = new ArrayList<>();
    private final List<Path> logs = new ArrayList<>();
    private final List<Path> media = new ArrayList<>();
    private final List<String> selectedLogPreview = new ArrayList<>();

    private int selectedModule;
    private float openProgress;

    private int closeX;
    private int closeY;
    private int closeWidth;
    private int closeHeight;
    private float closeButtonEmphasis;
    private int dockX;
    private int dockY;
    private int dockWidth;
    private int dockHeight;

    private int workspaceX;
    private int workspaceY;
    private int workspaceW;
    private int workspaceH;
    private int workspaceScroll;
    private int workspaceMaxScroll;
    private int importBoxX;
    private int importBoxY;
    private int importBoxW;
    private int importBoxH;
    private boolean hasImportBox;
    private double lastMouseX;
    private double lastMouseY;

    private Path mcRoot;
    private Path filesDir;
    private Path selectedLog;
    private Path selectedMedia;

    private String statusMessage = "";
    private boolean editorOpen;
    private Path editorPath;
    private EditBoxWidget editorWidget;
    private String editorInitialText = "";
    private boolean editorDirty;
    private float editorPopupProgress;
    private boolean editorPopupTargetVisible;

    public CraftOSRootScreen(Screen parent) {
        super(TextCompatibilityBridge.translatableWithFallback("screen.craftos.desktop.title", "CraftOS"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        this.openProgress = 0.0f;
        this.closeWidth = 20;
        this.closeHeight = 20;
        this.workspaceScroll = 0;
        if (this.client != null) {
            this.mcRoot = this.client.runDirectory.toPath();
            if (this.filesDir == null) {
                this.filesDir = this.mcRoot;
            }
        }
        refreshCurrentModule();
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        this.openProgress = UiAnimationHelper.approach(this.openProgress, 1.0f, 0.1f + delta * 0.04f);
        this.actions.clear();
        this.renderedButtons.clear();
        this.hasImportBox = false;
        this.lastMouseX = mouseX;
        this.lastMouseY = mouseY;

        drawDarkGradientBackground(context);
        drawBackdropGrid(context);
        drawTopBar(context, mouseX, mouseY);
        drawDock(context, mouseX, mouseY);
        drawWorkspace(context, mouseX, mouseY);
        if (editorOpen) {
            tickEditorPopupAnimation();
            drawEditorModal(context, mouseX, mouseY);
            if (!editorPopupTargetVisible && editorPopupProgress <= 0.001f) {
                finishEditorClose();
            }
        }
        pruneButtonAnimations();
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

        if (editorOpen) {
            if (editorWidget != null && editorWidget.mouseClicked(click, doubleClick)) {
                return true;
            }
            for (int i = this.actions.size() - 1; i >= 0; i--) {
                UiAction action = this.actions.get(i);
                if (!isEditorAction(action.type)) {
                    continue;
                }
                if (isInside(mouseX, mouseY, action.x, action.y, action.w, action.h)) {
                    animateButtonPress(action.buttonKey);
                    runAction(action);
                    return true;
                }
            }
            return true;
        }

        int rowHeight = 22;
        int rowGap = 4;
        int startY = dockY + 10;
        for (int i = 0; i < MODULES.length; i++) {
            int rowY = startY + i * (rowHeight + rowGap);
            if (isInside(mouseX, mouseY, dockX + 6, rowY, dockWidth - 12, rowHeight)) {
                if (this.selectedModule != i) {
                    this.selectedModule = i;
                    this.workspaceScroll = 0;
                    this.selectedMedia = null;
                    refreshCurrentModule();
                }
                return true;
            }
        }

        for (int i = this.actions.size() - 1; i >= 0; i--) {
            UiAction action = this.actions.get(i);
            if (isInside(mouseX, mouseY, action.x, action.y, action.w, action.h)) {
                animateButtonPress(action.buttonKey);
                runAction(action);
                return true;
            }
        }

        return super.mouseClicked(click, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (editorOpen) {
            if (editorWidget != null && editorWidget.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount)) {
                return true;
            }
            return true;
        }
        if (verticalAmount == 0.0d) {
            return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
        }
        if (isInside(mouseX, mouseY, workspaceX, workspaceY, workspaceW, workspaceH) && workspaceMaxScroll > 16) {
            this.workspaceScroll = adjustScroll(this.workspaceScroll, verticalAmount, this.workspaceMaxScroll);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (!editorOpen) {
            return super.keyPressed(input);
        }
        if (input.getKeycode() == 256) {
            closeEditor();
            return true;
        }
        if (editorWidget != null && editorWidget.keyPressed(input)) {
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (!editorOpen) {
            return super.charTyped(input);
        }
        if (editorWidget != null && editorWidget.charTyped(input)) {
            return true;
        }
        return super.charTyped(input);
    }

    @Override
    public void onFilesDropped(List<Path> paths) {
        if (paths.isEmpty()) {
            return;
        }

        String moduleId = MODULES[selectedModule].id;
        boolean importModule = "mods".equals(moduleId) || "worlds".equals(moduleId) || "files".equals(moduleId) || "media".equals(moduleId);
        if (importModule && (!hasImportBox || !isInside(lastMouseX, lastMouseY, importBoxX, importBoxY, importBoxW, importBoxH))) {
            statusMessage = "Drop files on the import panel.";
            return;
        }

        try {
            int imported = switch (moduleId) {
                case "mods" -> importMods(paths);
                case "worlds" -> importWorlds(paths);
                case "files" -> importIntoFiles(paths);
                case "media" -> importMedia(paths);
                default -> 0;
            };
            if (imported > 0) {
                statusMessage = "Imported " + imported + " item" + (imported == 1 ? "" : "s") + ".";
                refreshCurrentModule();
            } else {
                statusMessage = "No compatible files dropped for " + MODULES[selectedModule].label + ".";
            }
        } catch (IOException exception) {
            statusMessage = "Import failed: " + exception.getClass().getSimpleName();
        }
    }

    private void drawDarkGradientBackground(DrawContext context) {
        context.fillGradient(0, 0, this.width, this.height, 0xFF111827, 0xFF090C13);
        context.fillGradient(0, this.height / 2, this.width, this.height, 0x2205070B, 0x66000000);
    }

    private void drawBackdropGrid(DrawContext context) {
        int spacing = 18;
        int verticalColor = UiStyleHelper.scaleAlphaCeil(0x33425266, 0.5f + 0.5f * this.openProgress);
        int horizontalColor = UiStyleHelper.scaleAlphaCeil(0x223A465C, 0.5f + 0.5f * this.openProgress);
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

        int titleX = x + 10;
        context.drawTextWithShadow(this.textRenderer, "CraftOS", titleX, y + 8, 0xFFE7ECF4);
        int versionX = titleX + this.textRenderer.getWidth("CraftOS") + 10;
        drawStatusChip(context, versionX, y + 5, "v0.1.0", 0xFF574425, 0xFFD8B767);

        this.closeX = this.width - 34;
        this.closeY = y + 2;
        boolean closeHovered = isInside(mouseX, mouseY, closeX, closeY, closeWidth, closeHeight);
        this.closeButtonEmphasis = UiAnimationHelper.approach(this.closeButtonEmphasis, closeHovered ? 1.0f : 0.0f, 0.22f);
        int closeFill = UiStyleHelper.lerpColor(0xFF32262A, 0xFF5A2A2A, this.closeButtonEmphasis);
        int closeBorder = UiStyleHelper.lerpColor(0xFF724048, 0xFF9F5F6B, this.closeButtonEmphasis * 0.7f);
        drawPanel(context, closeX, closeY, closeWidth, closeHeight, closeFill, closeBorder, 0xFF000000);
        int closeIcon = UiStyleHelper.lerpColor(0xFFE8B0B0, 0xFFFFD8D8, this.closeButtonEmphasis);
        drawCloseIcon(context, closeX + 6, closeY + 6, closeIcon);
    }

    private void drawDock(DrawContext context, int mouseX, int mouseY) {
        this.dockX = 8;
        this.dockY = 40;
        this.dockWidth = 96;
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
            moduleEmphasis[i] = UiAnimationHelper.approach(moduleEmphasis[i], target, 0.14f);

            int fill = UiStyleHelper.lerpColor(0xFF1E2531, 0xFF343C4A, moduleEmphasis[i]);
            int border = UiStyleHelper.lerpColor(0xFF343D4E, MODULES[i].accent, moduleEmphasis[i] * 0.7f);
            drawPanel(context, rowX, rowY, rowW, rowHeight, fill, border, 0xFF000000);

            drawModuleGlyph(context, MODULES[i], rowX + 6, rowY + 5, i == selectedModule || hovered);
            context.drawTextWithShadow(this.textRenderer, MODULES[i].label, rowX + 20, rowY + 7, 0xFFE1E8F3);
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
        int summaryH = 24;
        int gap = 8;
        int viewportH = h - 16;

        int moduleContentH = getModuleContentHeight(innerW);
        int contentH = summaryH + gap + moduleContentH;

        this.workspaceX = innerX;
        this.workspaceY = innerY;
        this.workspaceW = innerW;
        this.workspaceH = Math.max(0, viewportH);
        this.workspaceMaxScroll = Math.max(0, contentH - this.workspaceH);
        this.workspaceScroll = MathHelper.clamp(this.workspaceScroll, 0, this.workspaceMaxScroll);

        if (innerW <= 0 || this.workspaceH <= 0) {
            this.workspaceScroll = 0;
            this.workspaceMaxScroll = 0;
            return;
        }

        context.enableScissor(this.workspaceX, this.workspaceY, this.workspaceX + this.workspaceW, this.workspaceY + this.workspaceH);
        int contentY = innerY - this.workspaceScroll;
        drawSummaryBar(context, innerX, contentY, innerW, summaryH);

        int moduleY = contentY + summaryH + gap;
        drawModuleContent(context, innerX, moduleY, innerW, mouseX, mouseY);
        context.disableScissor();

        drawWorkspaceScrollIndicator(context, x + w - 5, innerY, 2, this.workspaceH, contentH);

        if (selectedMedia != null && "media".equals(MODULES[selectedModule].id)) {
            drawMediaPopup(context, innerX, innerY, innerW, this.workspaceH, mouseX, mouseY);
        }
    }

    private void drawSummaryBar(DrawContext context, int x, int y, int w, int h) {
        Module module = MODULES[selectedModule];
        drawPanel(context, x, y, w, h, 0xE1181E2A, 0xFF3D465A, 0xFF000000);
        context.fill(x + 2, y + 2, x + 6, y + h - 2, module.accent);
        context.drawTextWithShadow(this.textRenderer, module.label + " Workspace", x + 12, y + 8, 0xFFE8EDF5);
    }

    private int getModuleContentHeight(int width) {
        String id = MODULES[selectedModule].id;
        if ("mods".equals(id)) {
            return 176 + mods.size() * 24;
        }
        if ("worlds".equals(id)) {
            return 166 + worlds.size() * 26;
        }
        if ("files".equals(id)) {
            int statusHeight = statusMessage.isEmpty() ? 0 : 12;
            return Math.max(120, files.size() * 24 + 48 + statusHeight);
        }
        if ("logs".equals(id)) {
            return Math.max(260, 146 + logs.size() * 20);
        }
        if ("media".equals(id)) {
            int columns = Math.max(2, width / 120);
            int rows = Math.max(1, (media.size() + columns - 1) / columns);
            return 170 + rows * 80;
        }
        return 220;
    }

    private void drawModuleContent(DrawContext context, int x, int y, int w, int mouseX, int mouseY) {
        String id = MODULES[selectedModule].id;
        switch (id) {
            case "mods" -> drawModsModule(context, x, y, w, mouseX, mouseY);
            case "worlds" -> drawWorldsModule(context, x, y, w, mouseX, mouseY);
            case "files" -> drawFilesModule(context, x, y, w, mouseX, mouseY);
            case "logs" -> drawLogsModule(context, x, y, w, mouseX, mouseY);
            case "media" -> drawMediaModule(context, x, y, w, mouseX, mouseY);
            default -> drawToolsPlaceholder(context, x, y, w);
        }
    }

    private void drawModsModule(DrawContext context, int x, int y, int w, int mouseX, int mouseY) {
        this.hasImportBox = true;
        this.importBoxX = x;
        this.importBoxY = y;
        this.importBoxW = w;
        this.importBoxH = 86;
        drawPanel(context, x, y, w, importBoxH, 0xD2282115, 0xFF7A6037, 0xFF000000);
        int insetX = x + 8;
        int insetY = y + 8;
        int insetW = w - 16;
        int insetH = importBoxH - 16;
        context.fill(insetX, insetY, insetX + insetW, insetY + 1, 0xAA9A7A46);
        context.fill(insetX, insetY, insetX + 1, insetY + insetH, 0xAA9A7A46);
        context.fill(insetX, insetY + insetH - 1, insetX + insetW, insetY + insetH, 0xAA3E3120);
        context.fill(insetX + insetW - 1, insetY, insetX + insetW, insetY + insetH, 0xAA3E3120);
        String dropLabel = "Click or drag files to import mods";
        context.drawTextWithShadow(
            this.textRenderer,
            dropLabel,
            x + (w - this.textRenderer.getWidth(dropLabel)) / 2,
            y + (importBoxH - this.textRenderer.fontHeight) / 2,
            0xFFE4D5B1
        );

        int listY = y + importBoxH + 10;
        int statusHeight = statusMessage.isEmpty() ? 0 : 12;
        drawPanel(context, x, listY, w, Math.max(92, mods.size() * 24 + 34 + statusHeight), 0xD0161B24, 0xFF3F4A5B, 0xFF000000);
        drawSectionHeader(context, x + 8, listY + 8, w - 16, "Installed Mods", 0xFFD2B464);
        drawSecondaryStatus(context, x + 12, listY + 24, statusMessage, 0xFFB1BED1);

        int rowY = listY + 34 + statusHeight;
        if (mods.isEmpty()) {
            context.drawTextWithShadow(this.textRenderer, "No mods found in .minecraft/mods", x + 12, rowY + 2, 0xFF99A5B8);
            return;
        }
        for (Path mod : mods) {
            drawPanel(context, x + 8, rowY, w - 16, 20, 0xFF1D2530, 0xFF354258, 0xFF000000);
            context.drawTextWithShadow(this.textRenderer, trimToWidth(mod.getFileName().toString(), w - 140), x + 12, rowY + 6, 0xFFE6EDF7);
            drawActionButton(context, x + w - 70, rowY + 2, 56, 16, "Remove", 0xFF4E272D, 0xFF8E4A55, 0xFFFFD4DA, ActionType.MOD_DELETE, mod, mouseX, mouseY);
            rowY += 24;
        }
    }

    private void drawWorldsModule(DrawContext context, int x, int y, int w, int mouseX, int mouseY) {
        this.hasImportBox = true;
        this.importBoxX = x;
        this.importBoxY = y;
        this.importBoxW = w;
        this.importBoxH = 48;
        drawPanel(context, x, y, w, importBoxH, 0xD1172A1F, 0xFF3E6A4E, 0xFF000000);
        int insetX = x + 8;
        int insetY = y + 8;
        int insetW = w - 16;
        int insetH = importBoxH - 16;
        context.fill(insetX, insetY, insetX + insetW, insetY + 1, 0xAA4B8A65);
        context.fill(insetX, insetY, insetX + 1, insetY + insetH, 0xAA4B8A65);
        context.fill(insetX, insetY + insetH - 1, insetX + insetW, insetY + insetH, 0xAA234734);
        context.fill(insetX + insetW - 1, insetY, insetX + insetW, insetY + insetH, 0xAA234734);
        String dropLabel = "Drag world folders here to import";
        context.drawTextWithShadow(
            this.textRenderer,
            dropLabel,
            x + (w - this.textRenderer.getWidth(dropLabel)) / 2,
            y + (importBoxH - this.textRenderer.fontHeight) / 2,
            0xFFD2F0DE
        );

        int listY = y + importBoxH + 10;
        int statusHeight = statusMessage.isEmpty() ? 0 : 12;
        drawPanel(context, x, listY, w, Math.max(108, worlds.size() * 26 + 42 + statusHeight), 0xD115202B, 0xFF3A5262, 0xFF000000);
        drawSectionHeader(context, x + 8, listY + 8, w - 16, "Saved Worlds", 0xFF7CCB95);
        drawActionButton(context, x + w - 144, listY + 26, 130, 16, "Import World Folder", 0xFF1F4A33, 0xFF4A9B6E, 0xFFCFF4E0, ActionType.WORLD_IMPORT, null, mouseX, mouseY);
        drawSecondaryStatus(context, x + 12, listY + 26, statusMessage, 0xFFAED1BC);

        int rowY = listY + 42 + statusHeight;
        if (worlds.isEmpty()) {
            context.drawTextWithShadow(this.textRenderer, "No worlds found in .minecraft/saves", x + 12, rowY + 2, 0xFF9BB9A9);
            return;
        }
        for (Path world : worlds) {
            drawPanel(context, x + 8, rowY, w - 16, 22, 0xFF1A2A22, 0xFF355448, 0xFF000000);
            context.drawTextWithShadow(this.textRenderer, trimToWidth(world.getFileName().toString(), w - 180), x + 12, rowY + 7, 0xFFE1F2E8);
            int buttonX = x + w - 142;
            drawActionButton(context, buttonX, rowY + 3, 74, 16, "Duplicate", 0xFF264B3A, 0xFF4E9D79, 0xFFDBF4E7, ActionType.WORLD_DUPLICATE, world, mouseX, mouseY);
            drawActionButton(context, buttonX + 78, rowY + 3, 52, 16, "Delete", 0xFF4C2A2F, 0xFF93515D, 0xFFFFD9DD, ActionType.WORLD_DELETE, world, mouseX, mouseY);
            rowY += 26;
        }
    }

    private void drawFilesModule(DrawContext context, int x, int y, int w, int mouseX, int mouseY) {
        this.hasImportBox = true;
        int listY = y;
        int statusHeight = statusMessage.isEmpty() ? 0 : 12;
        drawPanel(context, x, listY, w, Math.max(120, files.size() * 24 + 48 + statusHeight), 0xD1141D28, 0xFF334B63, 0xFF000000);
        drawSectionHeader(context, x + 8, listY + 8, w - 16, "Folders", 0xFF7AB7E1);
        this.importBoxX = x + w - 114;
        this.importBoxY = listY + 26;
        this.importBoxW = 100;
        this.importBoxH = 16;
        drawActionButton(context, x + w - 114, listY + 26, 48, 16, "Parent", 0xFF214361, 0xFF4D89BD, 0xFFD5EDFF, ActionType.FILE_UP, null, mouseX, mouseY);
        drawActionButton(context, x + w - 62, listY + 26, 48, 16, "Import", 0xFF26405A, 0xFF4A7EA9, 0xFFD8E9FA, ActionType.FILE_IMPORT, null, mouseX, mouseY);
        drawSecondaryStatus(context, x + 12, listY + 28, statusMessage, 0xFFAAC8E0);
        String pathLabel = filesDir == null ? ".minecraft" : mcRoot.relativize(filesDir).toString();
        context.drawTextWithShadow(this.textRenderer, pathLabel.isEmpty() ? ".minecraft" : ".minecraft/" + pathLabel, x + 12, listY + 28 + statusHeight, 0xFFC9E6FA);

        int rowY = listY + 46 + statusHeight;
        if (files.isEmpty()) {
            context.drawTextWithShadow(this.textRenderer, "Folder is empty", x + 12, rowY + 2, 0xFF9CB2C8);
            return;
        }
        for (Path entry : files) {
            boolean dir = Files.isDirectory(entry);
            int rowHeight = 20;
            drawPanel(context, x + 8, rowY, w - 16, rowHeight, dir ? 0xFF1A2735 : 0xFF171F29, 0xFF30485F, 0xFF000000);
            String prefix = dir ? "[DIR] " : "[FILE] ";
            int titleX = x + 12;
            int titleY = rowY + (rowHeight - this.textRenderer.fontHeight) / 2;
            int buttonX = x + w - 210;
            int buttonY = rowY + (rowHeight - 16) / 2;
            context.drawTextWithShadow(this.textRenderer, trimToWidth(prefix + entry.getFileName(), w - 220), titleX, titleY, 0xFFE0ECF8);
            if (dir) {
                drawActionButton(context, buttonX, buttonY, 38, 16, "Open", 0xFF214766, 0xFF4A8CBD, 0xFFD7EDFF, ActionType.FILE_OPEN, entry, mouseX, mouseY);
            } else if (isEditableFile(entry)) {
                drawActionButton(context, buttonX, buttonY, 38, 16, "Edit", 0xFF2F4056, 0xFF6385B5, 0xFFE1EDFD, ActionType.FILE_EDIT, entry, mouseX, mouseY);
            }
            drawActionButton(context, buttonX + 42, buttonY, 38, 16, "Copy", 0xFF23435A, 0xFF4C80A8, 0xFFD8EBFA, ActionType.FILE_DUPLICATE, entry, mouseX, mouseY);
            drawActionButton(context, buttonX + 84, buttonY, 52, 16, "Delete", 0xFF4A2B35, 0xFF915165, 0xFFF9DCE3, ActionType.FILE_DELETE, entry, mouseX, mouseY);
            rowY += rowHeight + 4;
        }
    }

    private void drawLogsModule(DrawContext context, int x, int y, int w, int mouseX, int mouseY) {
        this.hasImportBox = false;
        int leftW = (w * 45) / 100;
        int rightW = w - leftW - 8;

        int statusHeight = statusMessage.isEmpty() ? 0 : 12;
        drawPanel(context, x, y, leftW, Math.max(180, logs.size() * 20 + 44 + statusHeight), 0xD1231A15, 0xFF7A4A34, 0xFF000000);
        drawSectionHeader(context, x + 8, y + 8, leftW - 16, "Log Files", 0xFFE39260);
        drawSecondaryStatus(context, x + 12, y + 24, statusMessage, 0xFFCDB0A3);

        int rowY = y + 34 + statusHeight;
        if (logs.isEmpty()) {
            context.drawTextWithShadow(this.textRenderer, "No logs found", x + 12, rowY + 2, 0xFFBC9E94);
        }
        for (Path log : logs) {
            boolean selected = log.equals(selectedLog);
            drawPanel(context, x + 8, rowY, leftW - 16, 20, selected ? 0xFF3B2821 : 0xFF241C18, 0xFF694636, 0xFF000000);
            context.drawTextWithShadow(this.textRenderer, trimToWidth(log.getFileName().toString(), leftW - 78), x + 12, rowY + 6, selected ? 0xFFFFDFC7 : 0xFFD9B4A2);
            drawActionButton(context, x + leftW - 66, rowY + 2, 50, 16, "Delete", 0xFF532B2E, 0xFF9A545A, 0xFFFFDEE2, ActionType.LOG_DELETE, log, mouseX, mouseY);
            addAction(x + 8, rowY, leftW - 56, 20, ActionType.LOG_SELECT, log);
            rowY += 24;
        }

        int previewX = x + leftW + 8;
        drawPanel(context, previewX, y, rightW, Math.max(200, logs.size() * 20 + 44 + statusHeight), 0xD1191B22, 0xFF5A4A3C, 0xFF000000);
        drawSectionHeader(context, previewX + 8, y + 8, rightW - 16, "Log Preview", 0xFFE2905D);

        int lineY = y + 34;
        if (selectedLog == null) {
            context.drawTextWithShadow(this.textRenderer, "Select a log to preview", previewX + 12, lineY + 2, 0xFFB7A59B);
            return;
        }
        context.drawTextWithShadow(this.textRenderer, trimToWidth(selectedLog.getFileName().toString(), rightW - 24), previewX + 12, lineY, 0xFFFFD8C1);
        lineY += 14;
        for (String line : selectedLogPreview) {
            context.drawTextWithShadow(this.textRenderer, trimToWidth(line, rightW - 24), previewX + 12, lineY, 0xFFCDB8AE);
            lineY += 12;
            if (lineY > y + Math.max(200, logs.size() * 20 + 44 + statusHeight) - 10) {
                break;
            }
        }
    }

    private void drawMediaModule(DrawContext context, int x, int y, int w, int mouseX, int mouseY) {
        this.hasImportBox = true;
        this.importBoxX = x;
        this.importBoxY = y;
        this.importBoxW = w;
        this.importBoxH = 48;
        drawPanel(context, x, y, w, importBoxH, 0xD1221831, 0xFF6B4A8C, 0xFF000000);
        int insetX = x + 8;
        int insetY = y + 8;
        int insetW = w - 16;
        int insetH = importBoxH - 16;
        context.fill(insetX, insetY, insetX + insetW, insetY + 1, 0xAA8B67AD);
        context.fill(insetX, insetY, insetX + 1, insetY + insetH, 0xAA8B67AD);
        context.fill(insetX, insetY + insetH - 1, insetX + insetW, insetY + insetH, 0xAA3E2E54);
        context.fill(insetX + insetW - 1, insetY, insetX + insetW, insetY + insetH, 0xAA3E2E54);
        String dropLabel = "Drag screenshots here to import";
        context.drawTextWithShadow(
            this.textRenderer,
            dropLabel,
            x + (w - this.textRenderer.getWidth(dropLabel)) / 2,
            y + (importBoxH - this.textRenderer.fontHeight) / 2,
            0xFFE6D9F3
        );

        int gridPanelY = y + importBoxH + 10;
        int statusHeight = statusMessage.isEmpty() ? 0 : 12;
        int columns = Math.max(2, w / 120);
        int tileW = (w - 8 - (columns - 1) * 8) / columns;
        int tileH = 72;
        int rows = Math.max(1, (media.size() + columns - 1) / columns);
        int gridPanelH = Math.max(120, rows * (tileH + 8) + 44 + statusHeight);
        drawPanel(context, x, gridPanelY, w, gridPanelH, 0xD1161722, 0xFF3C4259, 0xFF000000);
        drawSectionHeader(context, x + 8, gridPanelY + 8, w - 16, "Gallery", 0xFFBEA2E2);
        drawActionButton(context, x + w - 132, gridPanelY + 26, 118, 16, "Import Images", 0xFF3B2A53, 0xFF8363AC, 0xFFEADAF8, ActionType.MEDIA_IMPORT, null, mouseX, mouseY);
        drawSecondaryStatus(context, x + 12, gridPanelY + 26, statusMessage, 0xFFCABBE0);
        int gridY = gridPanelY + 42 + statusHeight;

        if (media.isEmpty()) {
            context.drawTextWithShadow(this.textRenderer, "No screenshots found in .minecraft/screenshots", x + 12, gridY + 10, 0xFFB8BFD2);
            return;
        }

        int i = 0;
        for (Path image : media) {
            int col = i % columns;
            int row = i / columns;
            int tileX = x + col * (tileW + 8);
            int tileY = gridY + row * (tileH + 8);

            boolean selected = image.equals(selectedMedia);
            int fill = selected ? 0xFF3A2A4D : 0xFF1A1F2A;
            int border = selected ? 0xFFBB8EE3 : 0xFF48536A;
            drawPanel(context, tileX, tileY, tileW, tileH, fill, border, 0xFF000000);
            context.fill(tileX + 6, tileY + 8, tileX + tileW - 6, tileY + 44, 0x663A4861);
            context.drawTextWithShadow(this.textRenderer, trimToWidth(image.getFileName().toString(), tileW - 14), tileX + 6, tileY + 50, 0xFFDCE3F2);
            addAction(tileX, tileY, tileW, tileH, ActionType.MEDIA_SELECT, image);
            i++;
        }
    }

    private void drawMediaPopup(DrawContext context, int workspaceInnerX, int workspaceInnerY, int workspaceInnerW, int workspaceInnerH, int mouseX, int mouseY) {
        int popupW = Math.min(420, workspaceInnerW - 20);
        int popupH = Math.min(260, workspaceInnerH - 20);
        int popupX = workspaceInnerX + (workspaceInnerW - popupW) / 2;
        int popupY = workspaceInnerY + (workspaceInnerH - popupH) / 2;

        context.fill(workspaceInnerX, workspaceInnerY, workspaceInnerX + workspaceInnerW, workspaceInnerY + workspaceInnerH, 0x88000000);
        drawPanel(context, popupX, popupY, popupW, popupH, 0xEE1A1F2C, 0xFF6D5A88, 0xFF000000);
        drawSectionHeader(context, popupX + 8, popupY + 8, popupW - 16, "Screenshot", 0xFFBA94DE);

        if (selectedMedia != null) {
            context.fill(popupX + 16, popupY + 36, popupX + popupW - 16, popupY + popupH - 56, 0x77384A67);
            context.drawTextWithShadow(this.textRenderer, trimToWidth(selectedMedia.getFileName().toString(), popupW - 30), popupX + 16, popupY + popupH - 46, 0xFFE7DCF5);
            context.drawTextWithShadow(this.textRenderer, "Select actions below", popupX + 16, popupY + popupH - 34, 0xFFBAA8CF);
        }

        int buttonY = popupY + popupH - 22;
        drawActionButton(context, popupX + 14, buttonY, 44, 16, "Close", 0xFF2A3141, 0xFF5E738F, 0xFFE3ECF9, ActionType.MEDIA_CLOSE, null, mouseX, mouseY);
        drawActionButton(context, popupX + 62, buttonY, 74, 16, "Duplicate", 0xFF32405E, 0xFF6B8FC5, 0xFFDFECFD, ActionType.MEDIA_DUPLICATE, selectedMedia, mouseX, mouseY);
        drawActionButton(context, popupX + 140, buttonY, 58, 16, "Delete", 0xFF512A37, 0xFF96566C, 0xFFFDDDE6, ActionType.MEDIA_DELETE, selectedMedia, mouseX, mouseY);
    }

    private void drawEditorModal(DrawContext context, int mouseX, int mouseY) {
        int popupW = Math.min(620, Math.max(360, this.width - 120));
        int popupH = Math.min(380, Math.max(240, this.height - 100));
        float eased = UiAnimationHelper.easeOutCubic(this.editorPopupProgress);
        int scaledW = Math.max(260, MathHelper.floor(popupW * (0.92f + 0.08f * eased)));
        int scaledH = Math.max(180, MathHelper.floor(popupH * (0.92f + 0.08f * eased)));
        int popupX = (this.width - scaledW) / 2;
        int popupY = (this.height - scaledH) / 2;

        int scrimAlpha = MathHelper.floor(0xAA * eased);
        context.fill(0, 0, this.width, this.height, (scrimAlpha << 24));
        drawPanel(context, popupX, popupY, scaledW, scaledH, UiStyleHelper.scaleAlphaFloor(0xFF151D2A, eased), UiStyleHelper.scaleAlphaFloor(0xFF4A5972, eased), UiStyleHelper.scaleAlphaFloor(0xFF000000, eased));
        drawSectionHeader(context, popupX + 8, popupY + 8, scaledW - 16, "File Editor", 0xFF7DAFE0);

        String name = editorPath == null ? "" : editorPath.getFileName().toString();
        int metaY = popupY + 30;
        String stateText = editorDirty ? "Unsaved changes" : "Saved";
        context.drawTextWithShadow(this.textRenderer, trimToWidth(name, scaledW - 26), popupX + 12, metaY, UiStyleHelper.scaleAlphaFloor(0xFFD9E9FB, eased));
        context.drawTextWithShadow(this.textRenderer, stateText, popupX + scaledW - 12 - this.textRenderer.getWidth(stateText), metaY, UiStyleHelper.scaleAlphaFloor(0xFFAFC4DF, eased));

        int textX = popupX + 12;
        int textY = popupY + 46;
        int textW = scaledW - 24;
        int textH = scaledH - 82;
        drawPanel(context, textX, textY, textW, textH, UiStyleHelper.scaleAlphaFloor(0xFF121926, eased), UiStyleHelper.scaleAlphaFloor(0xFF41506A, eased), UiStyleHelper.scaleAlphaFloor(0xFF000000, eased));
        ensureEditorWidget(textX + 2, textY + 2, textW - 4, textH - 4);
        if (editorWidget != null) {
            editorWidget.render(context, mouseX, mouseY, 0.0f);
        }

        int buttonY = popupY + scaledH - 22;
        drawActionButton(context, popupX + scaledW - 130, buttonY, 56, 16, "Cancel", 0xFF3A2F45, 0xFF7B678F, 0xFFECDEF8, ActionType.FILE_EDITOR_CANCEL, null, mouseX, mouseY);
        drawActionButton(context, popupX + scaledW - 70, buttonY, 56, 16, "Save", 0xFF23445F, 0xFF4E8CBD, 0xFFDCEEFE, ActionType.FILE_EDITOR_SAVE, null, mouseX, mouseY);
    }

    private void drawToolsPlaceholder(DrawContext context, int x, int y, int w) {
        this.hasImportBox = false;
        drawPanel(context, x, y, w, 140, 0xD91F2027, 0xFF4F5360, 0xFF000000);
        drawSectionHeader(context, x + 8, y + 8, w - 16, "Tools", 0xFFDAC176);
        context.drawTextWithShadow(this.textRenderer, "Tools module is unchanged for now.", x + 12, y + 38, 0xFFCFD5E2);
        context.drawTextWithShadow(this.textRenderer, "We'll wire tool actions in a follow-up pass.", x + 12, y + 52, 0xFF9CA8BD);
    }

    private void drawSectionHeader(DrawContext context, int x, int y, int w, String label, int accent) {
        int h = this.textRenderer.fontHeight + 6;
        drawPanel(context, x, y, w, h, 0xFF101621, 0xFF3A4459, 0xFF000000);
        context.fill(x + 2, y + 2, x + 5, y + h - 2, accent);
        context.drawTextWithShadow(this.textRenderer, label, x + 9, y + 3, 0xFFE2EAF3);
    }

    private void drawSecondaryStatus(DrawContext context, int x, int y, String message, int color) {
        if (!message.isEmpty()) {
            context.drawTextWithShadow(this.textRenderer, message, x, y, color);
        }
    }

    private void drawStatusChip(DrawContext context, int x, int y, String label, int fill, int accent) {
        int w = Math.max(54, this.textRenderer.getWidth(label) + 14);
        int h = 14;
        drawPanel(context, x, y, w, h, fill, accent, 0xFF000000);
        context.drawTextWithShadow(this.textRenderer, label, x + 7, y + 3, 0xFFE7EEF8);
    }

    private void drawActionButton(
        DrawContext context,
        int x,
        int y,
        int w,
        int h,
        String label,
        int fill,
        int border,
        int text,
        ActionType action,
        Path payload,
        int mouseX,
        int mouseY
    ) {
        boolean popupAllowsHover = !editorOpen || isEditorAction(action);
        boolean hovered = popupAllowsHover && isInside(mouseX, mouseY, x, y, w, h);
        String payloadKey = payload == null ? "" : payload.toAbsolutePath().normalize().toString();
        ButtonAnimKey key = new ButtonAnimKey(action, payloadKey);
        this.renderedButtons.add(key);

        float hoverProgress = UiAnimationHelper.approach(this.buttonHover.getOrDefault(key, 0.0f), hovered ? 1.0f : 0.0f, hovered ? 0.22f : 0.16f);
        this.buttonHover.put(key, hoverProgress);
        float pressProgress = UiAnimationHelper.approach(this.buttonPress.getOrDefault(key, 0.0f), 0.0f, 0.18f);
        this.buttonPress.put(key, pressProgress);

        float fillMix = MathHelper.clamp(0.06f + hoverProgress * 0.16f + pressProgress * 0.24f, 0.0f, 1.0f);
        float borderMix = MathHelper.clamp(0.08f + hoverProgress * 0.18f + pressProgress * 0.32f, 0.0f, 1.0f);
        float textMix = MathHelper.clamp(hoverProgress * 0.22f + pressProgress * 0.48f, 0.0f, 1.0f);

        int appliedFill = UiStyleHelper.lerpColor(fill, 0xFFFFFFFF, fillMix);
        int appliedBorder = UiStyleHelper.lerpColor(border, 0xFFFFFFFF, borderMix);
        int appliedText = UiStyleHelper.lerpColor(text, 0xFFFFFFFF, textMix);

        drawPanel(context, x, y, w, h, appliedFill, appliedBorder, 0xFF000000);
        if (hoverProgress > 0.0f || pressProgress > 0.0f) {
            int sheenAlpha = MathHelper.floor(36.0f * hoverProgress + 78.0f * pressProgress);
            if (sheenAlpha > 0) {
                context.fill(x + 1, y + 1, x + w - 1, y + 2, (sheenAlpha << 24) | 0x00FFFFFF);
            }
        }
        context.drawTextWithShadow(this.textRenderer, label, x + (w - this.textRenderer.getWidth(label)) / 2, y + 4, appliedText);
        addAction(x, y, w, h, action, payload, key);
    }

    private void drawWorkspaceScrollIndicator(DrawContext context, int x, int y, int w, int viewportH, int contentH) {
        if (this.workspaceMaxScroll <= 16 || viewportH <= 0 || contentH <= viewportH) {
            return;
        }

        int trackBottom = y + viewportH;
        context.fill(x, y, x + w, trackBottom, UiStyleHelper.scaleAlphaCeil(0x442A3242, this.openProgress));

        int thumbH = Math.max(14, MathHelper.floor((viewportH * (double) viewportH) / contentH));
        thumbH = Math.min(thumbH, viewportH);
        int travel = Math.max(0, viewportH - thumbH);
        int thumbY = y + (this.workspaceMaxScroll == 0
            ? 0
            : MathHelper.floor((this.workspaceScroll * (double) travel) / this.workspaceMaxScroll));

        context.fill(x, thumbY, x + w, thumbY + thumbH, UiStyleHelper.scaleAlphaCeil(0xC39AA8BE, this.openProgress));
    }

    private void drawPanel(DrawContext context, int x, int y, int w, int h, int fill, int borderTop, int borderBottom) {
        UiStyleHelper.drawPanel(context, x, y, w, h, fill, borderTop, borderBottom, this.openProgress);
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

    private void runAction(UiAction action) {
        try {
            switch (action.type) {
                case MOD_IMPORT -> statusMessage = "";
                case MOD_DELETE -> deletePath(action.path, false, "Deleted mod");
                case WORLD_IMPORT -> statusMessage = "";
                case WORLD_DELETE -> deletePath(action.path, true, "Deleted world");
                case WORLD_DUPLICATE -> duplicatePath(action.path, true, "Duplicated world");
                case FILE_IMPORT -> statusMessage = "";
                case FILE_UP -> navigateUp();
                case FILE_OPEN -> {
                    if (action.path != null && Files.isDirectory(action.path)) {
                        filesDir = action.path;
                        statusMessage = "Opened " + filesDir.getFileName();
                    }
                }
                case FILE_DELETE -> deletePath(action.path, true, "Deleted entry");
                case FILE_DUPLICATE -> duplicatePath(action.path, true, "Duplicated entry");
                case FILE_EDIT -> openEditor(action.path);
                case FILE_EDITOR_SAVE -> saveEditor();
                case FILE_EDITOR_CANCEL -> closeEditor();
                case LOG_SELECT -> selectLog(action.path);
                case LOG_DELETE -> deletePath(action.path, false, "Deleted log");
                case MEDIA_IMPORT -> statusMessage = "";
                case MEDIA_SELECT -> {
                    selectedMedia = action.path;
                    statusMessage = selectedMedia == null ? statusMessage : "Selected " + selectedMedia.getFileName();
                }
                case MEDIA_DELETE -> {
                    Path deleting = action.path;
                    if (deleting != null) {
                        deletePath(deleting, false, "Deleted screenshot");
                        if (deleting.equals(selectedMedia)) {
                            selectedMedia = null;
                        }
                    }
                }
                case MEDIA_DUPLICATE -> duplicatePath(action.path, false, "Duplicated screenshot");
                case MEDIA_CLOSE -> selectedMedia = null;
            }
            refreshCurrentModule();
        } catch (IOException exception) {
            statusMessage = "Action failed: " + exception.getClass().getSimpleName();
        }
    }

    private void openEditor(Path path) throws IOException {
        if (path == null || !Files.exists(path) || !Files.isRegularFile(path) || !isEditableFile(path)) {
            statusMessage = "This file cannot be edited in-app.";
            return;
        }
        String content = Files.readString(path, StandardCharsets.UTF_8);
        editorPath = path;
        editorOpen = true;
        editorPopupTargetVisible = true;
        editorDirty = false;
        editorWidget = null;
        editorInitialText = content;
        statusMessage = "Editing " + path.getFileName();
    }

    private void saveEditor() throws IOException {
        if (!editorOpen || editorPath == null || editorWidget == null) {
            return;
        }
        Files.writeString(editorPath, editorWidget.getText(), StandardCharsets.UTF_8);
        editorDirty = false;
        statusMessage = "Saved " + editorPath.getFileName();
        refreshCurrentModule();
    }

    private void closeEditor() {
        editorPopupTargetVisible = false;
    }

    private void finishEditorClose() {
        editorOpen = false;
        editorPath = null;
        editorWidget = null;
        editorInitialText = "";
        editorDirty = false;
    }

    private void navigateUp() {
        if (filesDir == null || mcRoot == null) {
            return;
        }
        if (filesDir.equals(mcRoot)) {
            statusMessage = "Already at .minecraft root.";
            return;
        }
        Path parentDir = filesDir.getParent();
        if (parentDir != null && parentDir.startsWith(mcRoot)) {
            filesDir = parentDir;
            statusMessage = "Moved up to " + relPath(filesDir);
        }
    }

    private void deletePath(Path path, boolean recursive, String messagePrefix) throws IOException {
        if (path == null || !Files.exists(path)) {
            return;
        }
        if (Files.isDirectory(path) && recursive) {
            deleteRecursive(path);
        } else {
            Files.deleteIfExists(path);
        }
        statusMessage = messagePrefix + ": " + path.getFileName();
    }

    private void duplicatePath(Path path, boolean recursiveDir, String messagePrefix) throws IOException {
        if (path == null || !Files.exists(path)) {
            return;
        }
        Path parentDir = path.getParent();
        if (parentDir == null) {
            return;
        }
        Path target = uniqueSibling(path, "_copy");
        if (Files.isDirectory(path) && recursiveDir) {
            copyRecursive(path, target);
        } else {
            Files.copy(path, target, StandardCopyOption.COPY_ATTRIBUTES);
        }
        statusMessage = messagePrefix + ": " + target.getFileName();
    }

    private int importMods(List<Path> dropped) throws IOException {
        Path modsDir = ensureModuleDir("mods");
        int imported = 0;
        for (Path path : dropped) {
            if (!Files.isRegularFile(path) || !path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".jar")) {
                continue;
            }
            copyIntoDirectory(path, modsDir);
            imported++;
        }
        return imported;
    }

    private int importWorlds(List<Path> dropped) throws IOException {
        Path savesDir = ensureModuleDir("saves");
        int imported = 0;
        for (Path path : dropped) {
            if (!Files.isDirectory(path)) {
                continue;
            }
            Path target = uniqueTarget(savesDir, path.getFileName().toString());
            copyRecursive(path, target);
            imported++;
        }
        return imported;
    }

    private int importIntoFiles(List<Path> dropped) throws IOException {
        if (filesDir == null) {
            filesDir = mcRoot;
        }
        if (filesDir == null) {
            return 0;
        }
        int imported = 0;
        for (Path path : dropped) {
            copyIntoDirectory(path, filesDir);
            imported++;
        }
        return imported;
    }

    private int importMedia(List<Path> dropped) throws IOException {
        Path shotsDir = ensureModuleDir("screenshots");
        int imported = 0;
        for (Path path : dropped) {
            if (!Files.isRegularFile(path) || !isImage(path)) {
                continue;
            }
            copyIntoDirectory(path, shotsDir);
            imported++;
        }
        return imported;
    }

    private void refreshCurrentModule() {
        String id = MODULES[selectedModule].id;
        switch (id) {
            case "mods" -> refreshMods();
            case "worlds" -> refreshWorlds();
            case "files" -> refreshFiles();
            case "logs" -> refreshLogs();
            case "media" -> refreshMedia();
            default -> {
            }
        }
    }

    private void refreshMods() {
        mods.clear();
        Path dir = ensureModuleDirQuiet("mods");
        if (dir == null) {
            return;
        }
        scanDirectory(mods, dir, false, path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".jar"));
    }

    private void refreshWorlds() {
        worlds.clear();
        Path dir = ensureModuleDirQuiet("saves");
        if (dir == null) {
            return;
        }
        scanDirectory(worlds, dir, true, path -> true);
    }

    private void refreshFiles() {
        files.clear();
        if (mcRoot == null) {
            return;
        }
        if (filesDir == null || !filesDir.startsWith(mcRoot) || !Files.isDirectory(filesDir)) {
            filesDir = mcRoot;
        }
        scanDirectory(files, filesDir, true, path -> true);
    }

    private void refreshLogs() {
        logs.clear();
        Path logsDir = ensureModuleDirQuiet("logs");
        Path crashDir = ensureModuleDirQuiet("crash-reports");
        if (logsDir != null) {
            scanDirectory(logs, logsDir, false, path -> {
                String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
                return name.endsWith(".log") || name.endsWith(".txt");
            });
        }
        if (crashDir != null) {
            scanDirectory(logs, crashDir, false, path -> {
                String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
                return name.endsWith(".txt") || name.endsWith(".log");
            });
        }
        logs.sort(Comparator.comparing((Path p) -> lastModifiedSafe(p)).reversed());
        if (selectedLog != null && !logs.contains(selectedLog)) {
            selectedLog = null;
            selectedLogPreview.clear();
        }
        if (selectedLog == null && !logs.isEmpty()) {
            selectLog(logs.get(0));
        }
    }

    private void refreshMedia() {
        media.clear();
        Path dir = ensureModuleDirQuiet("screenshots");
        if (dir == null) {
            return;
        }
        scanDirectory(media, dir, false, this::isImage);
    }

    private void selectLog(Path logPath) {
        if (logPath == null || !Files.exists(logPath)) {
            return;
        }
        selectedLog = logPath;
        loadLogPreview(logPath);
    }

    private void loadLogPreview(Path logPath) {
        selectedLogPreview.clear();
        try (BufferedReader reader = Files.newBufferedReader(logPath)) {
            String line;
            int count = 0;
            while ((line = reader.readLine()) != null && count < 70) {
                selectedLogPreview.add(line);
                count++;
            }
        } catch (IOException exception) {
            selectedLogPreview.add("<Unable to read file>");
        }
    }

    private Path ensureModuleDir(String folder) throws IOException {
        if (mcRoot == null) {
            throw new IOException("Minecraft root unavailable");
        }
        Path dir = mcRoot.resolve(folder);
        Files.createDirectories(dir);
        return dir;
    }

    private Path ensureModuleDirQuiet(String folder) {
        try {
            return ensureModuleDir(folder);
        } catch (IOException exception) {
            return null;
        }
    }

    private void scanDirectory(List<Path> target, Path dir, boolean includeDirs, PathFilter filter) {
        if (dir == null || !Files.isDirectory(dir)) {
            return;
        }
        try {
            try (var stream = Files.list(dir)) {
                stream
                    .filter(path -> includeDirs || Files.isRegularFile(path))
                    .filter(path -> filter.accept(path))
                    .sorted(Comparator.comparing(path -> path.getFileName().toString().toLowerCase(Locale.ROOT)))
                    .forEach(target::add);
            }
        } catch (IOException ignored) {
        }
    }

    private void copyIntoDirectory(Path source, Path targetDir) throws IOException {
        if (!Files.exists(source)) {
            return;
        }
        String baseName = source.getFileName().toString();
        Path target = uniqueTarget(targetDir, baseName);
        if (Files.isDirectory(source)) {
            copyRecursive(source, target);
            return;
        }
        Files.copy(source, target, StandardCopyOption.COPY_ATTRIBUTES);
    }

    private void copyRecursive(Path source, Path target) throws IOException {
        Files.walkFileTree(source, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) throws IOException {
                Path relative = source.relativize(dir);
                Files.createDirectories(target.resolve(relative));
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                Path relative = source.relativize(file);
                Files.copy(file, target.resolve(relative), StandardCopyOption.COPY_ATTRIBUTES);
                return FileVisitResult.CONTINUE;
            }
        });
    }

    private void deleteRecursive(Path root) throws IOException {
        Files.walkFileTree(root, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                Files.deleteIfExists(file);
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult postVisitDirectory(Path dir, IOException exc) throws IOException {
                Files.deleteIfExists(dir);
                return FileVisitResult.CONTINUE;
            }
        });
    }

    private Path uniqueTarget(Path dir, String fileName) {
        Path candidate = dir.resolve(fileName);
        if (!Files.exists(candidate)) {
            return candidate;
        }

        String base = fileName;
        String ext = "";
        int dot = fileName.lastIndexOf('.');
        if (dot > 0) {
            base = fileName.substring(0, dot);
            ext = fileName.substring(dot);
        }
        int n = 1;
        while (Files.exists(candidate)) {
            candidate = dir.resolve(base + "_" + n + ext);
            n++;
        }
        return candidate;
    }

    private Path uniqueSibling(Path source, String suffix) {
        Path parent = source.getParent();
        if (parent == null) {
            return source;
        }

        String fileName = source.getFileName().toString();
        String base = fileName;
        String ext = "";
        int dot = fileName.lastIndexOf('.');
        if (dot > 0 && Files.isRegularFile(source)) {
            base = fileName.substring(0, dot);
            ext = fileName.substring(dot);
        }

        Path candidate = parent.resolve(base + suffix + ext);
        int n = 1;
        while (Files.exists(candidate)) {
            candidate = parent.resolve(base + suffix + "_" + n + ext);
            n++;
        }
        return candidate;
    }

    private boolean isImage(Path path) {
        String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
        return name.endsWith(".png") || name.endsWith(".jpg") || name.endsWith(".jpeg") || name.endsWith(".webp");
    }

    private boolean isEditableFile(Path path) {
        if (path == null || !Files.isRegularFile(path)) {
            return false;
        }
        try {
            long size = Files.size(path);
            if (size > 1_500_000L) {
                return false;
            }
        } catch (IOException exception) {
            return false;
        }
        String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
        return name.endsWith(".txt")
            || name.endsWith(".log")
            || name.endsWith(".json")
            || name.endsWith(".cfg")
            || name.endsWith(".conf")
            || name.endsWith(".ini")
            || name.endsWith(".md")
            || name.endsWith(".xml")
            || name.endsWith(".toml")
            || name.endsWith(".yaml")
            || name.endsWith(".yml")
            || name.endsWith(".properties")
            || name.endsWith(".csv")
            || name.endsWith(".java")
            || name.endsWith(".mcmeta")
            || name.endsWith(".lang");
    }

    private FileTime lastModifiedSafe(Path path) {
        try {
            return Files.getLastModifiedTime(path);
        } catch (IOException exception) {
            return FileTime.fromMillis(0L);
        }
    }

    private String relPath(Path path) {
        if (mcRoot == null || path == null) {
            return "";
        }
        if (!path.startsWith(mcRoot)) {
            return path.toString();
        }
        Path relative = mcRoot.relativize(path);
        if (relative.toString().isEmpty()) {
            return ".minecraft";
        }
        return ".minecraft/" + relative;
    }

    private String trimToWidth(String text, int maxWidth) {
        if (maxWidth <= 10) {
            return "";
        }
        if (this.textRenderer.getWidth(text) <= maxWidth) {
            return text;
        }
        String ellipsis = "...";
        int target = maxWidth - this.textRenderer.getWidth(ellipsis);
        if (target <= 0) {
            return ellipsis;
        }
        int i = text.length();
        while (i > 0 && this.textRenderer.getWidth(text.substring(0, i)) > target) {
            i--;
        }
        return text.substring(0, Math.max(0, i)) + ellipsis;
    }

    private void addAction(int x, int y, int w, int h, ActionType type, Path path, ButtonAnimKey buttonKey) {
        actions.add(new UiAction(x, y, w, h, type, path, buttonKey));
    }

    private void addAction(int x, int y, int w, int h, ActionType type, Path path) {
        addAction(x, y, w, h, type, path, null);
    }

    private void animateButtonPress(ButtonAnimKey key) {
        if (key == null) {
            return;
        }
        this.buttonPress.put(key, 1.0f);
    }

    private void pruneButtonAnimations() {
        pruneAnimationMap(this.buttonHover);
        pruneAnimationMap(this.buttonPress);
    }

    private void pruneAnimationMap(Map<ButtonAnimKey, Float> values) {
        Iterator<ButtonAnimKey> keys = values.keySet().iterator();
        while (keys.hasNext()) {
            ButtonAnimKey key = keys.next();
            if (!this.renderedButtons.contains(key)) {
                keys.remove();
            }
        }
    }

    private boolean isEditorAction(ActionType type) {
        return type == ActionType.FILE_EDITOR_SAVE || type == ActionType.FILE_EDITOR_CANCEL;
    }

    private void ensureEditorWidget(int x, int y, int w, int h) {
        if (editorWidget == null) {
            editorWidget = EditBoxWidget.builder()
                .x(x)
                .y(y)
                .textColor(0xFFD3DEEE)
                .cursorColor(0xFFF3F7FF)
                .textShadow(true)
                .hasBackground(false)
                .hasOverlay(false)
                .build(this.textRenderer, Math.max(10, w), Math.max(10, h), Text.empty());
            editorWidget.setMaxLength(1_500_000);
            editorWidget.setMaxLines(20_000);
            editorWidget.setChangeListener(value -> editorDirty = true);
            editorWidget.setText(editorInitialText == null ? "" : editorInitialText);
            editorDirty = false;
        }
        editorWidget.setDimensions(Math.max(10, w), Math.max(10, h));
        editorWidget.setX(x);
        editorWidget.setY(y);
        editorWidget.setFocused(true);
    }

    private void tickEditorPopupAnimation() {
        float target = this.editorPopupTargetVisible ? 1.0f : 0.0f;
        this.editorPopupProgress = UiAnimationHelper.approach(this.editorPopupProgress, target, this.editorPopupTargetVisible ? 0.14f : 0.18f);
    }

    private static boolean isInside(double mouseX, double mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    private static int adjustScroll(int current, double verticalAmount, int max) {
        int magnitude = Math.max(1, MathHelper.floor(Math.abs(verticalAmount) * 12.0d));
        int delta = (verticalAmount > 0.0d ? magnitude : -magnitude);
        return MathHelper.clamp(current - delta, 0, max);
    }

    private interface PathFilter {
        boolean accept(Path path);
    }

    private record Module(String id, String label, int accent) {}

    private record UiAction(int x, int y, int w, int h, ActionType type, Path path, ButtonAnimKey buttonKey) {}

    private record ButtonAnimKey(ActionType type, String payloadKey) {}

    private enum ActionType {
        MOD_IMPORT,
        MOD_DELETE,
        WORLD_IMPORT,
        WORLD_DELETE,
        WORLD_DUPLICATE,
        FILE_IMPORT,
        FILE_UP,
        FILE_OPEN,
        FILE_EDIT,
        FILE_DELETE,
        FILE_DUPLICATE,
        FILE_EDITOR_SAVE,
        FILE_EDITOR_CANCEL,
        LOG_SELECT,
        LOG_DELETE,
        MEDIA_IMPORT,
        MEDIA_SELECT,
        MEDIA_DELETE,
        MEDIA_DUPLICATE,
        MEDIA_CLOSE
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
