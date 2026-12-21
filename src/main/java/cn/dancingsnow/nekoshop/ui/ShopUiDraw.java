package cn.dancingsnow.nekoshop.ui;

import cn.dancingsnow.nekoshop.NekoShop;
import cn.dancingsnow.nekoshop.config.NekoShopConfig;
import cn.dancingsnow.nekoshop.config.NekoShopConfig.UiThemePreset;
import com.lowdragmc.lowdraglib.gui.texture.ColorBorderTexture;
import com.lowdragmc.lowdraglib.gui.texture.ColorRectTexture;
import com.lowdragmc.lowdraglib.gui.texture.GuiTextureGroup;
import com.lowdragmc.lowdraglib.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib.gui.texture.ResourceTexture;
import com.lowdragmc.lowdraglib.gui.texture.TextTexture;
import com.lowdragmc.lowdraglib.gui.util.DrawerHelper;
import com.lowdragmc.lowdraglib.utils.Position;
import com.lowdragmc.lowdraglib.utils.Rect;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Vector4f;

import java.util.Locale;

/**
 * Dynamic client-configurable rounded glass theme palette, SDM2-inspired elevation & sheen helpers,
 * LDLib SDF rounded texture builders, and anti-aliased rounded drawing primitives for NekoShop UI.
 */
public final class ShopUiDraw {
    public static final ResourceLocation CLOSE_ICON_TEX =
            ResourceLocation.fromNamespaceAndPath(NekoShop.MOD_ID, "textures/gui/close.png");

    // Base corner radius hierarchy (scaled by client cornerRadiusScale)
    public static final float R_SHELL = 8.0F;
    public static final float R_MODAL = 8.0F;
    public static final float R_PANEL = 6.0F;
    public static final float R_CARD = 5.0F;
    public static final float R_ROW = 4.5F;
    public static final float R_INPUT = 5.0F;
    public static final float R_BTN = 4.5F;
    public static final float R_BTN_SM = 4.0F;
    public static final float R_SCROLL = 2.0F;
    public static final float R_TOAST = 7.0F;

    // Shared semantic & SDM2-inspired status colors
    public static final int COL_BTN_HOVER = 0x2EFFFFFF;
    public static final int COL_DIVIDER = 0x26D8E4F8;
    public static final int COL_TOP_HIGHLIGHT = 0x16FFFFFF;
    public static final int COL_CTA_HIGHLIGHT = 0x52FFF4D2;
    public static final int COL_DANGER_BG = 0x2AEF5350;
    public static final int COL_DANGER_BORDER = 0x88EF5350;
    public static final int COL_TEXT_MAIN = 0xFFF2F6FC;
    public static final int COL_TEXT_DIM = 0xFFA6B0C2;
    public static final int COL_TEXT_ON_BRIGHT = 0xFF1E1605;
    public static final int COL_GOLD = 0xFFFFD54F;
    public static final int COL_RED = 0xFFFF5555;

    private record Palette(
            int shellBg,
            int shellBorder,
            int panelBg,
            int panelBorder,
            int wellBg,
            int inputBg,
            int inputBorder,
            int btnBg,
            int btnBorder,
            int scrollThumb,
            int modalBackdrop,
            int modalBg,
            int modalBorder,
            int cardReadyBg,
            int cardDimBg,
            int cardHoverBg,
            int catNormalBg,
            int catHoverBg,
            int catSelectedBg,
            int accentRgb
    ) {
    }

    // Airy dark glass (default translucent cyan)
    private static final Palette DARK_GLASS = new Palette(
            0x64090D14, 0x88627490,
            0x340A0E17, 0x36D6E2F5,
            0x56070A10,
            0x4C080C12, 0x585F6F88,
            0x56151C2A, 0x5E62738E,
            0x888090AA,
            0x4404060A, 0x9E0D121E, 0xBC7A8EA8,
            0x58161E2E, 0x300B0F17, 0x84222F47,
            0x3C121926, 0x6A1E293C, 0x78143040,
            0x55FFFF
    );

    // SDMShop-2 "Obsidian & Gold" elevation palette (translucent glass adaptation)
    private static final Palette OBSIDIAN_GOLD = new Palette(
            0x7C0B0D13, 0x986B5B34,
            0x480D1016, 0x423A445C,
            0x6A090B10,
            0x5C0A0C12, 0x62465068,
            0x66181D29, 0x6A4E5973,
            0x966B768F,
            0x4E050609, 0xB4131722, 0xC88A7235,
            0x6C181D2A, 0x3E10131C, 0x96232A3E,
            0x4A141824, 0x7620273A, 0x82302612,
            0xE3B341
    );

    private static final Palette MIDNIGHT = new Palette(
            0x74070B18, 0x985A79B8,
            0x400A1022, 0x42A8C6FF,
            0x5E060A16,
            0x56070C1B, 0x665B76A8,
            0x60121D38, 0x6C6482B8,
            0x947292CC,
            0x4C040712, 0xAE0B1226, 0xC86B89C2,
            0x6414203D, 0x340A1020, 0x8E20345E,
            0x44101A30, 0x741B2B4E, 0x8816355E,
            0x6CB4FF
    );

    private static final Palette SAKURA = new Palette(
            0x6A180E16, 0x92C984A8,
            0x381C101A, 0x42FFD6EC,
            0x58130912,
            0x50140A13, 0x66B47698,
            0x582B1828, 0x68BD7C9E,
            0x94D692B6,
            0x440E060C, 0xA61D111C, 0xC8DC92B8,
            0x5C2B1929, 0x30160C15, 0x88442640,
            0x40221320, 0x70361E33, 0x824D2242,
            0xFF8FD0
    );

    private static final Palette HIGH_CONTRAST = new Palette(
            0xCC0A0C10, 0xD8E2EBF8,
            0xA40E121A, 0x88C8D6EA,
            0xCC07090D,
            0xCC06080C, 0xAAB0C0D8,
            0xC018202E, 0xB09BB0CC,
            0xCCBCCAE0,
            0x74020306, 0xE40C1018, 0xE8D8E4F8,
            0xBC192130, 0x780D1118, 0xE0293852,
            0x98141B28, 0xC824324A, 0xD8153E52,
            0x55FFFF
    );

    private ShopUiDraw() {
    }

    private static Palette palette(UiThemePreset preset) {
        return switch (preset) {
            case OBSIDIAN_GOLD -> OBSIDIAN_GOLD;
            case MIDNIGHT -> MIDNIGHT;
            case SAKURA -> SAKURA;
            case HIGH_CONTRAST -> HIGH_CONTRAST;
            case DARK_GLASS -> DARK_GLASS;
        };
    }

    private static Palette palette() {
        return palette(NekoShopConfig.getClientThemePreset());
    }

    public static int presetPreviewBg(UiThemePreset preset) {
        return 0xCC000000 | (palette(preset).shellBg() & 0x00FFFFFF);
    }

    public static int presetPreviewAccent(UiThemePreset preset) {
        return 0xFF000000 | palette(preset).accentRgb();
    }

    public static int scaleOpacity(int argb) {
        int a = (argb >>> 24) & 0xFF;
        if (a == 0) {
            return argb;
        }
        float scale = NekoShopConfig.getClientUiOpacity();
        int scaled = Math.max(0x14, Math.min(0xF6, Math.round(a * scale)));
        return (scaled << 24) | (argb & 0x00FFFFFF);
    }

    public static float scaleRadius(float baseRadius) {
        return Math.max(0.0F, baseRadius * NekoShopConfig.getClientCornerRadiusScale());
    }

    public static float rShell() { return scaleRadius(R_SHELL); }
    public static float rModal() { return scaleRadius(R_MODAL); }
    public static float rPanel() { return scaleRadius(R_PANEL); }
    public static float rCard() { return scaleRadius(R_CARD); }
    public static float rRow() { return scaleRadius(R_ROW); }
    public static float rInput() { return scaleRadius(R_INPUT); }
    public static float rBtn() { return scaleRadius(R_BTN); }
    public static float rBtnSm() { return scaleRadius(R_BTN_SM); }
    public static float rScroll() { return scaleRadius(R_SCROLL); }
    public static float rToast() { return scaleRadius(R_TOAST); }

    public static int accentRgb() {
        int custom = NekoShopConfig.getClientCustomAccentRgb();
        return custom >= 0 ? custom : palette().accentRgb();
    }

    public static int accent() {
        return 0xFF000000 | accentRgb();
    }

    public static int accentWithAlpha(int alpha) {
        return ((alpha & 0xFF) << 24) | accentRgb();
    }

    public static int brightenRgb(int rgb, float factor) {
        int r = Math.min(255, Math.round(((rgb >> 16) & 0xFF) * factor));
        int g = Math.min(255, Math.round(((rgb >> 8) & 0xFF) * factor));
        int b = Math.min(255, Math.round((rgb & 0xFF) * factor));
        return (r << 16) | (g << 8) | b;
    }

    /**
     * Picks high-contrast dark ink on bright CTA fills (like SDM2's Obsidian & Gold)
     * or pure white on darker accent colors.
     */
    public static int contrastTextOn(int rgb) {
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;
        double luminance = 0.299 * r + 0.587 * g + 0.114 * b;
        return luminance >= 148.0 ? COL_TEXT_ON_BRIGHT : 0xFFFFFFFF;
    }

    public static int shellBg() { return scaleOpacity(palette().shellBg()); }
    public static int shellBorder() { return palette().shellBorder(); }
    public static int panelBg() { return scaleOpacity(palette().panelBg()); }
    public static int panelBorder() { return palette().panelBorder(); }
    public static int showcaseWellBg() { return scaleOpacity(palette().wellBg()); }
    public static int inputBg() { return scaleOpacity(palette().inputBg()); }
    public static int inputBorder() { return palette().inputBorder(); }
    public static int inputFocus() { return accentWithAlpha(0xCC); }
    public static int btnBg() { return scaleOpacity(palette().btnBg()); }
    public static int btnBorder() { return palette().btnBorder(); }
    /** Transparent scrollbar track (SDM2 minimal floating thumb style). */
    public static int scrollTrack() { return 0x00000000; }
    public static int scrollThumb() { return palette().scrollThumb(); }
    public static int modalBackdrop() { return scaleOpacity(palette().modalBackdrop()); }
    public static int modalBg() { return scaleOpacity(palette().modalBg()); }
    public static int modalBorder() { return palette().modalBorder(); }
    public static int cardReadyBg() { return scaleOpacity(palette().cardReadyBg()); }
    public static int cardDimBg() { return scaleOpacity(palette().cardDimBg()); }
    public static int cardHoverBg() { return scaleOpacity(palette().cardHoverBg()); }
    public static int catNormalBg() { return scaleOpacity(palette().catNormalBg()); }
    public static int catHoverBg() { return scaleOpacity(palette().catHoverBg()); }
    public static int catSelectedBg() { return scaleOpacity(palette().catSelectedBg()); }

    // -------------------------------------------------------------------------
    // LDLib IGuiTexture rounded factories (safe to construct on either side)
    // -------------------------------------------------------------------------

    public static ColorRectTexture roundFill(int color, float radius) {
        return new ColorRectTexture(color).setRadius(radius);
    }

    public static ColorBorderTexture roundInnerBorder(int color, float radius) {
        if (radius <= 0.5F) {
            return new ColorBorderTexture(-1, color);
        }
        return new ColorBorderTexture(-1, color).setRadius(Math.max(0.5F, radius - 1.0F));
    }

    public static IGuiTexture roundPanel(int bgColor, int borderColor, float radius) {
        return new GuiTextureGroup(
                roundFill(bgColor, radius),
                roundInnerBorder(borderColor, radius)
        );
    }

    public static IGuiTexture roundIconButton(int bgColor, int borderColor, float radius, IGuiTexture icon) {
        return new GuiTextureGroup(
                roundFill(bgColor, radius),
                roundInnerBorder(borderColor, radius),
                icon
        );
    }

    public static IGuiTexture roundFlatButton(String label, int bgColor, int borderColor, int textColor, float radius) {
        return new GuiTextureGroup(
                roundFill(bgColor, radius),
                roundInnerBorder(borderColor, radius),
                new TextTexture(label, textColor).setDropShadow(true)
        );
    }

    public static IGuiTexture roundHover(int color, float radius) {
        return roundFill(color, radius);
    }

    public static IGuiTexture closeIcon(int color) {
        return new ResourceTexture(NekoShop.MOD_ID + ":textures/gui/close.png").setColor(color);
    }

    public static IGuiTexture roundCloseButton(int bgColor, int borderColor, int iconColor, float radius) {
        return roundIconButton(bgColor, borderColor, radius, closeIcon(iconColor));
    }

    @OnlyIn(Dist.CLIENT)
    public static void drawCloseIcon(GuiGraphics graphics, int x, int y, int w, int h, int color) {
        float a = ((color >>> 24) & 0xFF) / 255.0F;
        if (a <= 0.0F) {
            return;
        }
        float r = ((color >>> 16) & 0xFF) / 255.0F;
        float g = ((color >>> 8) & 0xFF) / 255.0F;
        float b = (color & 0xFF) / 255.0F;
        int iconSize = 14;
        int ix = x + (w - iconSize) / 2;
        int iy = y + (h - iconSize) / 2;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(r, g, b, a);
        try {
            graphics.blit(CLOSE_ICON_TEX, ix, iy, 0, 0, iconSize, iconSize, iconSize, iconSize);
        } finally {
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        }
    }

    // -------------------------------------------------------------------------
    // Direct GPU-SDF anti-aliased rounded drawing (client only)
    // -------------------------------------------------------------------------

    @OnlyIn(Dist.CLIENT)
    public static void drawRoundFill(GuiGraphics graphics, int x, int y, int w, int h, float radius, int color) {
        if (w <= 0 || h <= 0 || (color >>> 24) == 0) {
            return;
        }
        float r = clampRadius(radius, w, h);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        if (r <= 0.1F) {
            graphics.fill(x, y, x + w, y + h, color);
            return;
        }
        DrawerHelper.drawRoundBox(graphics, Rect.ofRelative(x, w, y, h), new Vector4f(r, r, r, r), color);
    }

    @OnlyIn(Dist.CLIENT)
    public static void drawRoundBorder(GuiGraphics graphics,
                                       int x, int y, int w, int h,
                                       float radius,
                                       float thickness,
                                       int color) {
        if (w <= 0 || h <= 0 || thickness <= 0.0F || (color >>> 24) == 0) {
            return;
        }
        float r = clampRadius(radius, w, h);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        if (r <= 0.1F) {
            int t = Math.max(1, Math.round(thickness));
            graphics.fill(x, y, x + w, y + t, color);
            graphics.fill(x, y + h - t, x + w, y + h, color);
            graphics.fill(x, y + t, x + t, y + h - t, color);
            graphics.fill(x + w - t, y + t, x + w, y + h - t, color);
            return;
        }
        float innerR = Math.max(0.0F, r - thickness);
        DrawerHelper.drawFrameRoundBox(
                graphics,
                Rect.ofRelative(x, w, y, h),
                -thickness,
                new Vector4f(r, r, r, r),
                new Vector4f(innerR, innerR, innerR, innerR),
                color
        );
    }

    @OnlyIn(Dist.CLIENT)
    public static void drawRoundPanel(GuiGraphics graphics,
                                      int x, int y, int w, int h,
                                      float radius,
                                      int bgColor,
                                      int borderColor) {
        drawRoundFill(graphics, x, y, w, h, radius, bgColor);
        drawRoundBorder(graphics, x, y, w, h, radius, 1.0F, borderColor);
    }

    /**
     * Draws a crisp 1px top-edge glass sheen inside a rounded panel/card/CTA button (SDM2 {@code topHighlight}).
     */
    @OnlyIn(Dist.CLIENT)
    public static void drawTopHighlight(GuiGraphics graphics, int x, int y, int w, float radius, int color) {
        if (w <= 6 || (color >>> 24) == 0) {
            return;
        }
        int inset = Math.max(2, Math.min(w / 3, Math.round(radius) + 1));
        int x1 = x + inset;
        int x2 = x + w - inset;
        if (x2 > x1) {
            graphics.fill(x1, y + 1, x2, y + 2, color);
        }
    }

    /**
     * Soft multi-ring radial spotlight glow behind showcase items (SDM2 {@code ShowcaseWell} glow).
     */
    @OnlyIn(Dist.CLIENT)
    public static void drawRadialGlow(GuiGraphics graphics, int cx, int cy, float maxRadius, int rgb, int peakAlpha) {
        if (maxRadius <= 1.0F || peakAlpha <= 0) {
            return;
        }
        int cleanRgb = rgb & 0x00FFFFFF;
        int a1 = Math.max(2, peakAlpha / 3);
        int a2 = Math.max(3, (peakAlpha * 2) / 3);
        int a3 = Math.min(255, peakAlpha);
        drawDot(graphics, cx, cy, maxRadius, (a1 << 24) | cleanRgb);
        drawDot(graphics, cx, cy, maxRadius * 0.68F, (a2 << 24) | cleanRgb);
        drawDot(graphics, cx, cy, maxRadius * 0.38F, (a3 << 24) | cleanRgb);
    }

    /**
     * Draws an SDM1-Modern paired key-value rounded pill bar ({@code [ Label ] [ Value ]}).
     */
    @OnlyIn(Dist.CLIENT)
    public static void drawKeyValuePill(GuiGraphics graphics, Font font,
                                        int x, int y, int w, int h,
                                        Component label, String value,
                                        int valueColor, int borderColor) {
        drawRoundPanel(graphics, x, y, w, h, rBtnSm(), panelBg(), borderColor);
        drawTopHighlight(graphics, x, y, w, rBtnSm(), 0x0EFFFFFF);
        int innerW = Math.max(8, w - 10);
        int rawLabelW = font.width(label);
        int rawValW = font.width(value);
        int gap = 4;
        int textY = y + (h - 8) / 2;

        int minLabelW = Math.min(rawLabelW, Math.max(16, innerW / 3));
        int maxValW = Math.max(16, innerW - minLabelW - gap);

        if (rawValW <= maxValW) {
            int maxLabelW = Math.max(12, innerW - rawValW - gap);
            graphics.drawString(font, clipText(font, label, maxLabelW), x + 5, textY, COL_TEXT_DIM, false);
            graphics.drawString(font, value, x + w - 5 - rawValW, textY, valueColor, true);
        } else {
            float scale = Math.max(0.65F, (float) maxValW / rawValW);
            String fittedVal = font.plainSubstrByWidth(value, Math.max(8, (int) (maxValW / scale)));
            int scaledValW = Math.round(font.width(fittedVal) * scale);
            int maxLabelW = Math.max(12, innerW - scaledValW - gap);
            graphics.drawString(font, clipText(font, label, maxLabelW), x + 5, textY, COL_TEXT_DIM, false);
            float valY = y + (h - 8.0F * scale) / 2.0F;
            DrawerHelper.drawStringSized(graphics, fittedVal, x + w - 5 - scaledValW, valY, valueColor, true, scale, false);
        }
    }

    @OnlyIn(Dist.CLIENT)
    public static void drawPill(GuiGraphics graphics, int x, int y, int w, int h, int color) {
        float r = NekoShopConfig.getClientCornerRadiusScale() <= 0.05F ? 0.0F : Math.min(w, h) / 2.0F;
        drawRoundFill(graphics, x, y, w, h, r, color);
    }

    @OnlyIn(Dist.CLIENT)
    public static void drawDot(GuiGraphics graphics, int centerX, int centerY, float radius, int color) {
        if (radius <= 0.0F || (color >>> 24) == 0) {
            return;
        }
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        DrawerHelper.drawRound(graphics, color, radius, new Position(centerX, centerY));
    }

    @OnlyIn(Dist.CLIENT)
    public static String pickFittingText(Font font, String full, String compact, int maxWidth, float preferredScale) {
        if (compact == null || compact.isEmpty() || compact.equals(full)) {
            return full;
        }
        if (font.width(full) * preferredScale <= maxWidth) {
            return full;
        }
        return compact;
    }

    @OnlyIn(Dist.CLIENT)
    public static String formatNumberToFit(Font font, long amount, int maxWidth, float preferredScale) {
        String full = NekoShopConfig.formatNumber(amount);
        if (Math.abs(amount) < 1_000L || font.width(full) * preferredScale <= maxWidth) {
            return full;
        }
        return NekoShopConfig.formatCompactNumber(amount);
    }

    @OnlyIn(Dist.CLIENT)
    public static String formatCurrencyToFit(Font font, long amount, int maxWidth, float preferredScale) {
        return formatCurrencyToFit(font, amount, "", "", maxWidth, preferredScale);
    }

    @OnlyIn(Dist.CLIENT)
    public static String formatCurrencyToFit(Font font, long amount, String prefix, String suffix,
                                             int maxWidth, float preferredScale) {
        String sym = NekoShopConfig.getCurrencySymbol();
        String symPart = (sym == null || sym.isBlank()) ? "" : " " + sym;
        String full = prefix + NekoShopConfig.formatNumber(amount) + suffix + symPart;
        if (Math.abs(amount) < 1_000L || font.width(full) * preferredScale <= maxWidth) {
            return full;
        }
        return prefix + NekoShopConfig.formatCompactNumber(amount) + suffix + symPart;
    }

    @OnlyIn(Dist.CLIENT)
    public static FormattedCharSequence clipText(Font font, Component text, int maxWidth) {
        if (font.width(text) <= maxWidth) {
            return text.getVisualOrderText();
        }
        int ellipsisW = font.width("..");
        return Language.getInstance().getVisualOrder(FormattedText.composite(
                font.substrByWidth(text, Math.max(4, maxWidth - ellipsisW)),
                FormattedText.of("..")
        ));
    }

    public static String formatDuration(long totalSeconds) {
        if (totalSeconds < 60L) {
            return totalSeconds + "s";
        }
        long hours = totalSeconds / 3600L;
        long mins = (totalSeconds % 3600L) / 60L;
        long secs = totalSeconds % 60L;
        if (hours >= 24L) {
            long days = hours / 24L;
            long remH = hours % 24L;
            return remH == 0L ? days + "d" : days + "d " + remH + "h";
        }
        if (hours > 0L) {
            return mins == 0L && secs == 0L
                    ? hours + "h"
                    : String.format(Locale.ROOT, "%dh %02dm", hours, mins);
        }
        return secs == 0L
                ? mins + "m"
                : String.format(Locale.ROOT, "%dm %02ds", mins, secs);
    }

    private static float clampRadius(float radius, int w, int h) {
        return Math.max(0.0F, Math.min(radius, Math.min(w, h) / 2.0F));
    }
}
