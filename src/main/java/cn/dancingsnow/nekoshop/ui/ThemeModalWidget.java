package cn.dancingsnow.nekoshop.ui;

import cn.dancingsnow.nekoshop.config.NekoShopConfig;
import cn.dancingsnow.nekoshop.config.NekoShopConfig.UiThemePreset;
import cn.dancingsnow.nekoshop.config.NekoShopConfig.WindowSizeMode;
import com.lowdragmc.lowdraglib.gui.widget.WidgetGroup;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Locale;

/**
 * In-game live theme & visual appearance switcher modal.
 * Every click or slider drag updates the entire shop immediately and persists to {@code nekoshop-client.toml}.
 */
public final class ThemeModalWidget extends WidgetGroup {
    private static final int MODAL_W = 256;
    private static final int MODAL_H = 166;

    private static final int CLOSE_X = 234, CLOSE_Y = 6, CLOSE_S = 14;

    private static final int PRESET_Y = 38, PRESET_H = 22, PRESET_GAP = 3;
    private static final int SWATCH_Y = 77, SWATCH_SIZE = 16;

    private static final int OPACITY_SLIDER_X = 56, OPACITY_SLIDER_Y = 101, SLIDER_W = 152, SLIDER_H = 12;
    private static final int RADIUS_SLIDER_X = 56, RADIUS_SLIDER_Y = 119;

    private static final int FOOTER_Y = 141, FOOTER_H = 16;
    private static final int SIZE_BTN_X = 10, SIZE_BTN_W = 156;
    private static final int RESET_BTN_X = 172, RESET_BTN_W = 74;

    private record AccentSwatch(String hex, int previewRgb, String langKey) {
    }

    private static final AccentSwatch[] ACCENT_SWATCHES = new AccentSwatch[]{
            new AccentSwatch("", -1, "nekoshop.ui.theme_accent_default"),
            new AccentSwatch("#55FFFF", 0x55FFFF, "nekoshop.ui.theme_accent_cyan"),
            new AccentSwatch("#6CB4FF", 0x6CB4FF, "nekoshop.ui.theme_accent_blue"),
            new AccentSwatch("#F5A9B8", 0xF5A9B8, "nekoshop.ui.theme_accent_sakura"),
            new AccentSwatch("#55FF99", 0x55FF99, "nekoshop.ui.theme_accent_mint"),
            new AccentSwatch("#FFD54F", 0xFFD54F, "nekoshop.ui.theme_accent_gold"),
            new AccentSwatch("#C78BFF", 0xC78BFF, "nekoshop.ui.theme_accent_violet"),
            new AccentSwatch("#FF8B6B", 0xFF8B6B, "nekoshop.ui.theme_accent_coral")
    };

    public interface Host {
        void onThemeChanged();

        void onWindowSizeChanged(WindowSizeMode mode);

        void onThemeModalClosed();
    }

    private final Host host;
    private final int rootWidth;
    private final int rootHeight;
    private final ModalPanel panel;

    public ThemeModalWidget(Host host, int rootWidth, int rootHeight) {
        super(0, 0, rootWidth, rootHeight);
        this.host = host;
        this.rootWidth = rootWidth;
        this.rootHeight = rootHeight;
        setClientSideWidget();
        setBackground(ShopUiDraw.roundFill(ShopUiDraw.modalBackdrop(), ShopUiDraw.rShell()));
        setVisible(false);
        setActive(false);

        int initX = (rootWidth - MODAL_W) / 2;
        int initY = (rootHeight - MODAL_H) / 2;
        this.panel = new ModalPanel(initX, initY, MODAL_W, MODAL_H);
        this.panel.setClientSideWidget();
        addWidget(this.panel);
    }

    public boolean isOpen() {
        return isVisible();
    }

    public void applyTheme() {
        setBackground(ShopUiDraw.roundFill(ShopUiDraw.modalBackdrop(), ShopUiDraw.rShell()));
    }

    public void open() {
        this.panel.resetToCenter();
        this.panel.stopAllDragging();
        applyTheme();
        setVisible(true);
        setActive(true);
    }

    public void close() {
        if (!isOpen()) {
            return;
        }
        this.panel.stopAllDragging();
        setVisible(false);
        setActive(false);
        host.onThemeModalClosed();
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (!isOpen()) {
            return false;
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }
        return true;
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!isOpen()) {
            return false;
        }
        if (panel.isMouseOverElement(mouseX, mouseY)) {
            return panel.mouseClicked(mouseX, mouseY, button);
        }
        if (button == 0 && isMouseOverElement(mouseX, mouseY)) {
            close();
            return true;
        }
        return true;
    }

    public static Component getPresetLabel(UiThemePreset preset) {
        return switch (preset) {
            case DARK_GLASS -> Component.translatable("nekoshop.ui.theme_dark_glass");
            case OBSIDIAN_GOLD -> Component.translatable("nekoshop.ui.theme_obsidian_gold");
            case MIDNIGHT -> Component.translatable("nekoshop.ui.theme_midnight");
            case SAKURA -> Component.translatable("nekoshop.ui.theme_sakura");
            case HIGH_CONTRAST -> Component.translatable("nekoshop.ui.theme_high_contrast");
        };
    }

    private static Component getWindowSizeLabel(WindowSizeMode mode) {
        return switch (mode) {
            case AUTO -> Component.translatable("nekoshop.ui.size_auto");
            case COMPACT -> Component.translatable("nekoshop.ui.size_compact");
            case LARGE -> Component.translatable("nekoshop.ui.size_large");
        };
    }

    private final class ModalPanel extends WidgetGroup {
        private boolean draggingPanel = false;
        private boolean draggingOpacity = false;
        private boolean draggingRadius = false;
        private double dragAccumX = 0.0;
        private double dragAccumY = 0.0;

        ModalPanel(int x, int y, int width, int height) {
            super(x, y, width, height);
        }

        void resetToCenter() {
            int targetX = (rootWidth - MODAL_W) / 2;
            int targetY = (rootHeight - MODAL_H) / 2;
            int dx = targetX - getSelfPositionX();
            int dy = targetY - getSelfPositionY();
            if (dx != 0 || dy != 0) {
                addSelfPosition(dx, dy);
            }
        }

        void stopAllDragging() {
            if (draggingOpacity || draggingRadius) {
                NekoShopConfig.saveClientConfig();
            }
            draggingPanel = false;
            draggingOpacity = false;
            draggingRadius = false;
            dragAccumX = 0.0;
            dragAccumY = 0.0;
        }

        private boolean inRect(double mx, double my, int lx, int ly, int lw, int lh) {
            int x = getPositionX() + lx;
            int y = getPositionY() + ly;
            return mx >= x && mx < x + lw && my >= y && my < y + lh;
        }

        private int getPresetCardW() {
            int count = UiThemePreset.values().length;
            return (MODAL_W - 20 - PRESET_GAP * (count - 1)) / count;
        }

        private int getPresetCardX(int index) {
            return 10 + index * (getPresetCardW() + PRESET_GAP);
        }

        private int getSwatchX(int index) {
            int totalW = MODAL_W - 20;
            int step = (totalW - SWATCH_SIZE) / (ACCENT_SWATCHES.length - 1);
            return 10 + index * step;
        }

        private void updateOpacityFromMouse(double mouseX) {
            double left = getPositionX() + OPACITY_SLIDER_X + 4;
            double span = Math.max(1.0, SLIDER_W - 8);
            double ratio = Math.max(0.0, Math.min(1.0, (mouseX - left) / span));
            double val = 0.35 + ratio * (1.50 - 0.35);
            NekoShopConfig.setClientUiOpacity(val, false);
            applyTheme();
            host.onThemeChanged();
        }

        private void updateRadiusFromMouse(double mouseX) {
            double left = getPositionX() + RADIUS_SLIDER_X + 4;
            double span = Math.max(1.0, SLIDER_W - 8);
            double ratio = Math.max(0.0, Math.min(1.0, (mouseX - left) / span));
            double val = ratio * 1.50;
            NekoShopConfig.setClientCornerRadiusScale(val, false);
            applyTheme();
            host.onThemeChanged();
        }

        @Override
        @OnlyIn(Dist.CLIENT)
        public void drawInBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
            Font font = Minecraft.getInstance().font;
            int px = getPositionX();
            int py = getPositionY();
            int pw = getSizeWidth();
            int ph = getSizeHeight();

            float rModal = ShopUiDraw.rModal();
            ShopUiDraw.drawRoundFill(graphics, px - 4, py - 1, pw + 8, ph + 8, rModal > 0 ? rModal + 3.0F : 0.0F, 0x22000000);
            ShopUiDraw.drawRoundFill(graphics, px - 2, py, pw + 4, ph + 4, rModal > 0 ? rModal + 1.5F : 0.0F, 0x2C000000);
            ShopUiDraw.drawRoundPanel(graphics, px, py, pw, ph, rModal, ShopUiDraw.modalBg(), ShopUiDraw.modalBorder());
            ShopUiDraw.drawTopHighlight(graphics, px, py, pw, rModal, 0x1AFFFFFF);

            // Header
            graphics.drawString(font, Component.translatable("nekoshop.ui.theme_modal_title"),
                    px + 10, py + 9, ShopUiDraw.accent(), true);

            boolean closeHover = inRect(mouseX, mouseY, CLOSE_X, CLOSE_Y, CLOSE_S, CLOSE_S);
            ShopUiDraw.drawRoundPanel(graphics, px + CLOSE_X, py + CLOSE_Y, CLOSE_S, CLOSE_S, ShopUiDraw.rBtnSm(),
                    closeHover ? 0x8A421D26 : 0x622A161D,
                    closeHover ? 0xEEFF8080 : 0xAAFF6B6B);
            ShopUiDraw.drawCloseIcon(graphics, px + CLOSE_X, py + CLOSE_Y, CLOSE_S, CLOSE_S,
                    closeHover ? 0xFFFFD0D0 : 0xFFFFA8A8);

            graphics.fill(px + 10, py + 23, px + pw - 10, py + 24,
                    draggingPanel ? ShopUiDraw.accentWithAlpha(0x88) : ShopUiDraw.COL_DIVIDER);

            // Section 1: Theme Presets
            graphics.drawString(font, Component.translatable("nekoshop.ui.theme_section_presets"),
                    px + 10, py + 28, ShopUiDraw.COL_TEXT_DIM, false);

            UiThemePreset activePreset = NekoShopConfig.getClientThemePreset();
            UiThemePreset[] presets = UiThemePreset.values();
            int cardW = getPresetCardW();
            for (int i = 0; i < presets.length; i++) {
                UiThemePreset preset = presets[i];
                int cx = px + getPresetCardX(i);
                int cy = py + PRESET_Y;
                boolean selected = preset == activePreset;
                boolean hovered = inRect(mouseX, mouseY, getPresetCardX(i), PRESET_Y, cardW, PRESET_H);

                int previewBg = ShopUiDraw.presetPreviewBg(preset);
                int previewAccent = ShopUiDraw.presetPreviewAccent(preset);
                int border = selected ? ShopUiDraw.accent()
                        : (hovered ? (0xAA000000 | (previewAccent & 0x00FFFFFF)) : ShopUiDraw.panelBorder());

                ShopUiDraw.drawRoundPanel(graphics, cx, cy, cardW, PRESET_H, ShopUiDraw.rBtn(), previewBg, border);
                ShopUiDraw.drawDot(graphics, cx + cardW / 2, cy + 6, 2.6F, previewAccent);

                Component lbl = getPresetLabel(preset);
                graphics.drawCenteredString(font, ShopUiDraw.clipText(font, lbl, cardW - 4),
                        cx + cardW / 2, cy + 12, selected ? 0xFFFFFFFF : ShopUiDraw.COL_TEXT_DIM);
            }

            // Section 2: Accent Color Swatches
            graphics.drawString(font, Component.translatable("nekoshop.ui.theme_section_accent"),
                    px + 10, py + 66, ShopUiDraw.COL_TEXT_DIM, false);

            int customAccent = NekoShopConfig.getClientCustomAccentRgb();
            for (int i = 0; i < ACCENT_SWATCHES.length; i++) {
                AccentSwatch sw = ACCENT_SWATCHES[i];
                int sx = px + getSwatchX(i);
                int sy = py + SWATCH_Y;
                boolean selected = (sw.previewRgb() < 0 && customAccent < 0)
                        || (sw.previewRgb() >= 0 && sw.previewRgb() == customAccent);
                boolean hovered = inRect(mouseX, mouseY, getSwatchX(i), SWATCH_Y, SWATCH_SIZE, SWATCH_SIZE);

                int fillColor = sw.previewRgb() < 0
                        ? ShopUiDraw.presetPreviewAccent(activePreset)
                        : (0xFF000000 | sw.previewRgb());
                int centerX = sx + SWATCH_SIZE / 2;
                int centerY = sy + SWATCH_SIZE / 2;

                if (selected) {
                    ShopUiDraw.drawDot(graphics, centerX, centerY, 7.6F, 0xFFFFFFFF);
                    ShopUiDraw.drawDot(graphics, centerX, centerY, 6.2F, 0xFF0B0F17);
                } else if (hovered) {
                    ShopUiDraw.drawDot(graphics, centerX, centerY, 7.2F, 0xAAFFFFFF);
                }
                ShopUiDraw.drawDot(graphics, centerX, centerY, selected ? 4.8F : 5.4F, fillColor);
                if (sw.previewRgb() < 0) {
                    // Subtle "A" auto-mark inside the default swatch
                    graphics.drawCenteredString(font, "A", centerX, centerY - 3, 0xFF0A0D14);
                }
            }

            // Section 3: Opacity Slider
            float opacity = NekoShopConfig.getClientUiOpacity();
            float opacityRatio = (opacity - 0.35F) / (1.50F - 0.35F);
            drawSliderRow(graphics, font, px, py + OPACITY_SLIDER_Y,
                    Component.translatable("nekoshop.ui.theme_opacity"),
                    opacityRatio,
                    Math.round(opacity * 100.0F) + "%",
                    draggingOpacity || inRect(mouseX, mouseY, OPACITY_SLIDER_X, OPACITY_SLIDER_Y, SLIDER_W, SLIDER_H),
                    draggingOpacity);

            // Section 4: Corner Radius Slider
            float radiusScale = NekoShopConfig.getClientCornerRadiusScale();
            float radiusRatio = radiusScale / 1.50F;
            drawSliderRow(graphics, font, px, py + RADIUS_SLIDER_Y,
                    Component.translatable("nekoshop.ui.theme_roundness"),
                    radiusRatio,
                    String.format(Locale.ROOT, "%.1fx", radiusScale),
                    draggingRadius || inRect(mouseX, mouseY, RADIUS_SLIDER_X, RADIUS_SLIDER_Y, SLIDER_W, SLIDER_H),
                    draggingRadius);

            // Footer: Window Size toggle + Reset button
            graphics.fill(px + 10, py + 136, px + pw - 10, py + 137, ShopUiDraw.COL_DIVIDER);

            WindowSizeMode sizeMode = NekoShopConfig.getClientWindowSizeMode();
            boolean sizeHover = inRect(mouseX, mouseY, SIZE_BTN_X, FOOTER_Y, SIZE_BTN_W, FOOTER_H);
            ShopUiDraw.drawRoundPanel(graphics, px + SIZE_BTN_X, py + FOOTER_Y, SIZE_BTN_W, FOOTER_H, ShopUiDraw.rBtn(),
                    sizeHover ? ShopUiDraw.cardHoverBg() : ShopUiDraw.btnBg(),
                    sizeHover ? ShopUiDraw.accentWithAlpha(0xBB) : ShopUiDraw.btnBorder());
            Component sizeText = Component.translatable("nekoshop.ui.theme_window_size", getWindowSizeLabel(sizeMode));
            graphics.drawCenteredString(font, ShopUiDraw.clipText(font, sizeText, SIZE_BTN_W - 8),
                    px + SIZE_BTN_X + SIZE_BTN_W / 2, py + FOOTER_Y + 4, ShopUiDraw.COL_TEXT_MAIN);

            boolean resetHover = inRect(mouseX, mouseY, RESET_BTN_X, FOOTER_Y, RESET_BTN_W, FOOTER_H);
            ShopUiDraw.drawRoundPanel(graphics, px + RESET_BTN_X, py + FOOTER_Y, RESET_BTN_W, FOOTER_H, ShopUiDraw.rBtn(),
                    resetHover ? 0x7A2F1C22 : ShopUiDraw.btnBg(),
                    resetHover ? 0xCCFF8080 : ShopUiDraw.btnBorder());
            graphics.drawCenteredString(font, Component.translatable("nekoshop.ui.theme_reset"),
                    px + RESET_BTN_X + RESET_BTN_W / 2, py + FOOTER_Y + 4,
                    resetHover ? 0xFFFFB0B0 : ShopUiDraw.COL_TEXT_DIM);

            super.drawInBackground(graphics, mouseX, mouseY, partialTicks);
        }

        @OnlyIn(Dist.CLIENT)
        private void drawSliderRow(GuiGraphics graphics, Font font, int px, int y,
                                   Component label, float ratio, String valueText,
                                   boolean hovered, boolean dragging) {
            graphics.drawString(font, ShopUiDraw.clipText(font, label, 44), px + 10, y + 2, ShopUiDraw.COL_TEXT_DIM, false);

            int trackX = px + OPACITY_SLIDER_X;
            int trackY = y + 3;
            int trackH = 6;
            float clamped = Math.max(0.0F, Math.min(1.0F, ratio));

            ShopUiDraw.drawRoundPanel(graphics, trackX, trackY, SLIDER_W, trackH, ShopUiDraw.scaleRadius(3.0F),
                    ShopUiDraw.inputBg(), hovered ? ShopUiDraw.accentWithAlpha(0x88) : 0x40687892);

            int thumbX = trackX + 4 + Math.round(clamped * (SLIDER_W - 8));
            int filledW = Math.max(trackH, thumbX - trackX + 2);
            ShopUiDraw.drawPill(graphics, trackX, trackY, Math.min(SLIDER_W, filledW), trackH,
                    ShopUiDraw.accentWithAlpha(dragging ? 0xDD : 0xB0));

            int thumbY = trackY + trackH / 2;
            float knobR = hovered ? 4.6F : 3.9F;
            if (hovered) {
                ShopUiDraw.drawDot(graphics, thumbX, thumbY, knobR + 1.6F, ShopUiDraw.accentWithAlpha(0x3C));
            }
            ShopUiDraw.drawDot(graphics, thumbX, thumbY, knobR, 0xFFF2F8FF);
            ShopUiDraw.drawDot(graphics, thumbX, thumbY, knobR - 1.4F, ShopUiDraw.accent());

            int vw = font.width(valueText);
            graphics.drawString(font, valueText, px + MODAL_W - 10 - vw, y + 2, ShopUiDraw.COL_TEXT_MAIN, true);
        }

        @Override
        @OnlyIn(Dist.CLIENT)
        public void drawInForeground(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
            super.drawInForeground(graphics, mouseX, mouseY, partialTicks);
            if (!isOpen() || gui == null || gui.getModularUIGui() == null) {
                return;
            }
            for (int i = 0; i < ACCENT_SWATCHES.length; i++) {
                if (inRect(mouseX, mouseY, getSwatchX(i), SWATCH_Y, SWATCH_SIZE, SWATCH_SIZE)) {
                    gui.getModularUIGui().setHoverTooltip(
                            List.of(Component.translatable(ACCENT_SWATCHES[i].langKey()).withStyle(ChatFormatting.AQUA)),
                            net.minecraft.world.item.ItemStack.EMPTY, null, null);
                    return;
                }
            }
            if (inRect(mouseX, mouseY, SIZE_BTN_X, FOOTER_Y, SIZE_BTN_W, FOOTER_H)) {
                gui.getModularUIGui().setHoverTooltip(
                        List.of(Component.translatable("nekoshop.ui.theme_window_size_tip").withStyle(ChatFormatting.GRAY)),
                        net.minecraft.world.item.ItemStack.EMPTY, null, null);
            }
        }

        @Override
        @OnlyIn(Dist.CLIENT)
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            stopAllDragging();
            if (!isOpen() || button != 0) {
                return true;
            }
            if (inRect(mouseX, mouseY, CLOSE_X, CLOSE_Y, CLOSE_S, CLOSE_S)) {
                playButtonClickSound();
                close();
                return true;
            }
            // Presets
            UiThemePreset[] presets = UiThemePreset.values();
            int cardW = getPresetCardW();
            for (int i = 0; i < presets.length; i++) {
                if (inRect(mouseX, mouseY, getPresetCardX(i), PRESET_Y, cardW, PRESET_H)) {
                    playButtonClickSound();
                    NekoShopConfig.setClientThemePreset(presets[i]);
                    applyTheme();
                    host.onThemeChanged();
                    return true;
                }
            }
            // Accent swatches
            for (int i = 0; i < ACCENT_SWATCHES.length; i++) {
                if (inRect(mouseX, mouseY, getSwatchX(i), SWATCH_Y, SWATCH_SIZE, SWATCH_SIZE)) {
                    playButtonClickSound();
                    NekoShopConfig.setClientAccentColor(ACCENT_SWATCHES[i].hex());
                    applyTheme();
                    host.onThemeChanged();
                    return true;
                }
            }
            // Sliders
            if (inRect(mouseX, mouseY, OPACITY_SLIDER_X, OPACITY_SLIDER_Y, SLIDER_W, SLIDER_H)) {
                draggingOpacity = true;
                updateOpacityFromMouse(mouseX);
                return true;
            }
            if (inRect(mouseX, mouseY, RADIUS_SLIDER_X, RADIUS_SLIDER_Y, SLIDER_W, SLIDER_H)) {
                draggingRadius = true;
                updateRadiusFromMouse(mouseX);
                return true;
            }
            // Window size cycle
            if (inRect(mouseX, mouseY, SIZE_BTN_X, FOOTER_Y, SIZE_BTN_W, FOOTER_H)) {
                playButtonClickSound();
                WindowSizeMode cur = NekoShopConfig.getClientWindowSizeMode();
                WindowSizeMode[] vals = WindowSizeMode.values();
                WindowSizeMode next = vals[(cur.ordinal() + 1) % vals.length];
                NekoShopConfig.setClientWindowSizeMode(next);
                host.onWindowSizeChanged(next);
                return true;
            }
            // Reset
            if (inRect(mouseX, mouseY, RESET_BTN_X, FOOTER_Y, RESET_BTN_W, FOOTER_H)) {
                playButtonClickSound();
                NekoShopConfig.resetClientThemeDefaults();
                applyTheme();
                host.onThemeChanged();
                return true;
            }
            draggingPanel = true;
            dragAccumX = 0.0;
            dragAccumY = 0.0;
            return true;
        }

        @Override
        @OnlyIn(Dist.CLIENT)
        public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
            if (button == 0) {
                if (draggingOpacity) {
                    updateOpacityFromMouse(mouseX);
                    return true;
                }
                if (draggingRadius) {
                    updateRadiusFromMouse(mouseX);
                    return true;
                }
                if (draggingPanel) {
                    dragAccumX += dragX;
                    dragAccumY += dragY;
                    int dx = (int) dragAccumX;
                    int dy = (int) dragAccumY;
                    if (dx != 0 || dy != 0) {
                        dragAccumX -= dx;
                        dragAccumY -= dy;
                        if (gui != null) {
                            int minX = 4;
                            int minY = 4;
                            int maxX = Math.max(minX, gui.getScreenWidth() - getSizeWidth() - 4);
                            int maxY = Math.max(minY, gui.getScreenHeight() - getSizeHeight() - 4);
                            int curX = getPositionX();
                            int curY = getPositionY();
                            int targetX = Math.max(minX, Math.min(maxX, curX + dx));
                            int targetY = Math.max(minY, Math.min(maxY, curY + dy));
                            dx = targetX - curX;
                            dy = targetY - curY;
                        }
                        if (dx != 0 || dy != 0) {
                            addSelfPosition(dx, dy);
                        }
                    }
                    return true;
                }
            }
            return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        }

        @Override
        @OnlyIn(Dist.CLIENT)
        public boolean mouseReleased(double mouseX, double mouseY, int button) {
            if (draggingOpacity || draggingRadius || draggingPanel) {
                stopAllDragging();
                return true;
            }
            return super.mouseReleased(mouseX, mouseY, button);
        }
    }
}
