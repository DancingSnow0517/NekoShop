package cn.dancingsnow.nekoshop.ui;

import cn.dancingsnow.nekoshop.NekoShop;
import cn.dancingsnow.nekoshop.config.NekoShopConfig.DisplayMode;
import com.lowdragmc.lowdraglib.gui.util.DrawerHelper;
import com.lowdragmc.lowdraglib.gui.widget.Widget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import javax.annotation.Nullable;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

public class OfferEntryWidget extends Widget {
    private static final ResourceLocation STAR_TEX = ResourceLocation.fromNamespaceAndPath(NekoShop.MOD_ID, "textures/gui/star_gold.png");

    private static final int BORDER_READY = 0x32D6E2F5;
    private static final int BORDER_FAV = 0xAAFFD54F;
    private static final int BORDER_BLOCKED = 0x62FF5555;

    private final ResourceLocation offerId;
    private final DisplayMode displayMode;
    private final ItemStack icon;
    private final int itemCount;
    private final Component title;
    private final String priceText;
    private final String compactPriceText;
    private final int priceColor;
    private final ItemStack barterInputIcon;
    private final String limitHint;
    private final boolean favorite;
    private final boolean affordable;
    private final boolean blocked;
    @Nullable
    private final ResourceLocation groupId;
    private final int groupHighlightColor;
    private final Supplier<Boolean> isGroupHighlighted;
    private final Supplier<String> cooldownOverlaySupplier;
    private final Runnable onToggleFavorite;
    private final Consumer<Boolean> onExchange;
    private final Supplier<List<Component>> tooltipSupplier;

    public OfferEntryWidget(ResourceLocation offerId,
                            int x, int y, int width, int height,
                            DisplayMode displayMode,
                            ItemStack icon,
                            int itemCount,
                            Component title,
                            String priceText,
                            String compactPriceText,
                            int priceColor,
                            ItemStack barterInputIcon,
                            String limitHint,
                            boolean favorite,
                            boolean affordable,
                            boolean blocked,
                            @Nullable ResourceLocation groupId,
                            int groupHighlightColor,
                            Supplier<Boolean> isGroupHighlighted,
                            Supplier<String> cooldownOverlaySupplier,
                            Runnable onToggleFavorite,
                            Consumer<Boolean> onExchange,
                            Supplier<List<Component>> tooltipSupplier) {
        super(x, y, width, height);
        this.offerId = offerId;
        this.displayMode = displayMode == null ? DisplayMode.LIST : displayMode;
        this.icon = icon.copyWithCount(1);
        this.itemCount = Math.max(1, itemCount);
        this.title = title == null ? Component.empty() : title;
        this.priceText = priceText;
        this.compactPriceText = (compactPriceText == null || compactPriceText.isEmpty()) ? priceText : compactPriceText;
        this.priceColor = priceColor;
        this.barterInputIcon = barterInputIcon.isEmpty() ? ItemStack.EMPTY : barterInputIcon.copyWithCount(1);
        this.limitHint = limitHint;
        this.favorite = favorite;
        this.affordable = affordable;
        this.blocked = blocked;
        this.groupId = groupId;
        this.groupHighlightColor = groupHighlightColor;
        this.isGroupHighlighted = isGroupHighlighted;
        this.cooldownOverlaySupplier = cooldownOverlaySupplier;
        this.onToggleFavorite = onToggleFavorite;
        this.onExchange = onExchange;
        this.tooltipSupplier = tooltipSupplier;
        setClientSideWidget();
    }

    public ResourceLocation getOfferId() {
        return offerId;
    }

    @Nullable
    public ResourceLocation getGroupId() {
        return groupId;
    }

    private boolean isEffectivelyActive() {
        return isActive() && (parent == null || parent.isActive());
    }

    private boolean isHoveredInBounds(double mouseX, double mouseY) {
        return isEffectivelyActive()
                && isMouseOverElement(mouseX, mouseY)
                && (parent == null || parent.isMouseOverElement(mouseX, mouseY));
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void drawInBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        int x = getPositionX();
        int y = getPositionY();
        int w = getSizeWidth();
        int h = getSizeHeight();
        boolean hovered = isHoveredInBounds(mouseX, mouseY);
        boolean groupLit = groupId != null && Boolean.TRUE.equals(isGroupHighlighted.get());

        int bg = hovered ? ShopUiDraw.cardHoverBg() : (affordable && !blocked ? ShopUiDraw.cardReadyBg() : ShopUiDraw.cardDimBg());
        int border;
        if (groupLit) {
            int alpha = hovered ? 0xEE : 0xCC;
            border = (alpha << 24) | (groupHighlightColor & 0x00FFFFFF);
        } else {
            border = hovered ? ShopUiDraw.accentWithAlpha(0xD8) : (blocked ? BORDER_BLOCKED : (favorite ? BORDER_FAV : BORDER_READY));
        }

        float radius = displayMode == DisplayMode.LIST ? ShopUiDraw.rRow() : ShopUiDraw.rCard();

        // Soft outer hover glow (SDM2 elevation glow)
        if (hovered && !blocked) {
            int glowCol = groupLit ? ((0x34 << 24) | (groupHighlightColor & 0x00FFFFFF)) : ShopUiDraw.accentWithAlpha(0x2E);
            ShopUiDraw.drawRoundBorder(graphics, x - 1, y - 1, w + 2, h + 2, radius + 1.0F, 1.5F, glowCol);
        }

        ShopUiDraw.drawRoundPanel(graphics, x, y, w, h, radius, bg, border);
        ShopUiDraw.drawTopHighlight(graphics, x, y, w, radius, hovered ? 0x22FFFFFF : ShopUiDraw.COL_TOP_HIGHLIGHT);

        // Synchronized group hover glow overlay + smooth rounded inner halo
        if (groupLit) {
            int rgb = groupHighlightColor & 0x00FFFFFF;
            int glowFill = ((hovered ? 0x34 : 0x24) << 24) | rgb;
            int innerHalo = ((hovered ? 0x60 : 0x40) << 24) | rgb;
            ShopUiDraw.drawRoundFill(graphics, x + 1, y + 1, w - 2, h - 2, Math.max(1.0F, radius - 1.0F), glowFill);
            ShopUiDraw.drawRoundBorder(graphics, x + 1, y + 1, w - 2, h - 2, Math.max(1.0F, radius - 1.0F), 1.0F, innerHalo);
        }

        Font font = Minecraft.getInstance().font;
        switch (displayMode) {
            case SHOWCASE -> drawShowcaseContent(graphics, font, x, y, w, h, hovered, groupLit);
            case CARD -> drawCompactCardContent(graphics, font, x, y, w, h, groupLit);
            case LIST -> drawListContent(graphics, font, x, y, w, h, hovered, groupLit);
        }

        // Smooth rounded dark glass overlay + centered countdown for offers in cooldown or awaiting quota reset
        String overlayText = cooldownOverlaySupplier.get();
        if (overlayText != null && !overlayText.isEmpty()) {
            float innerR = Math.max(1.0F, radius - 1.0F);
            RenderSystem.disableDepthTest();
            try {
                ShopUiDraw.drawRoundFill(graphics, x + 1, y + 1, w - 2, h - 2, innerR, 0xBC080B12);
                if (groupLit) {
                    int halo = 0x44000000 | (groupHighlightColor & 0x00FFFFFF);
                    ShopUiDraw.drawRoundBorder(graphics, x + 1, y + 1, w - 2, h - 2, innerR, 1.0F, halo);
                }
                PoseStack pose = graphics.pose();
                pose.pushPose();
                pose.translate(0.0F, 0.0F, 120.0F);
                if (displayMode == DisplayMode.CARD) {
                    int maxW = w - 6;
                    int rawW = font.width(overlayText);
                    float scale = rawW > maxW ? Math.max(0.5F, (float) maxW / rawW) : 0.78F;
                    float textY = y + (h - 8.0F * scale) / 2.0F;
                    DrawerHelper.drawStringSized(graphics, overlayText, x + w / 2.0F, textY, 0xFFF2F6FC, true, scale, true);
                } else {
                    int maxW = w - 8;
                    int rawW = font.width(overlayText);
                    float scale = rawW > maxW ? Math.max(0.65F, (float) maxW / rawW) : 1.0F;
                    float textY = y + (h - 8.0F * scale) / 2.0F;
                    DrawerHelper.drawStringSized(graphics, overlayText, x + w / 2.0F, textY, 0xFFF2F6FC, true, scale, true);
                }
                pose.popPose();
            } finally {
                RenderSystem.enableDepthTest();
            }
        }
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void drawInForeground(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        super.drawInForeground(graphics, mouseX, mouseY, partialTicks);
        if (isHoveredInBounds(mouseX, mouseY)
                && gui != null && gui.getModularUIGui() != null) {
            List<Component> tips = tooltipSupplier.get();
            if (tips != null && !tips.isEmpty()) {
                gui.getModularUIGui().setHoverTooltip(tips, ItemStack.EMPTY, null, null);
            }
        }
    }

    /**
     * SDM2-inspired 3-tier Showcase card:
     * 1) Recessed ShowcaseWell with soft radial spotlight behind the item + badges
     * 2) Single-line clipped offer title
     * 3) Dedicated rounded price capsule (accent-tinted when affordable, danger-red when not)
     */
    @OnlyIn(Dist.CLIENT)
    private void drawShowcaseContent(GuiGraphics graphics, Font font, int x, int y, int w, int h,
                                     boolean hovered, boolean groupLit) {
        // 1. Recessed ShowcaseWell (top section)
        int wellX = x + 4;
        int wellY = y + 4;
        int wellW = w - 8;
        int wellH = 34;
        float wellR = ShopUiDraw.rBtn();
        int wellBorder = groupLit
                ? ((0x88 << 24) | (groupHighlightColor & 0x00FFFFFF))
                : (hovered ? ShopUiDraw.accentWithAlpha(0x55) : 0x26D6E2F5);
        ShopUiDraw.drawRoundPanel(graphics, wellX, wellY, wellW, wellH, wellR, ShopUiDraw.showcaseWellBg(), wellBorder);
        ShopUiDraw.drawTopHighlight(graphics, wellX, wellY, wellW, wellR, 0x0CFFFFFF);

        // Soft radial spotlight glow behind item inside ShowcaseWell
        int wellCenterX = wellX + wellW / 2;
        int wellCenterY = wellY + wellH / 2;
        int glowRgb = groupId != null ? groupHighlightColor : (blocked ? 0xEF5350 : ShopUiDraw.accentRgb());
        int peakAlpha = hovered ? 0x26 : (affordable && !blocked ? 0x16 : 0x0D);
        ShopUiDraw.drawRadialGlow(graphics, wellCenterX, wellCenterY, 15.0F, glowRgb, peakAlpha);

        // Centered 20x20 scaled item showcase
        if (!icon.isEmpty()) {
            float itemScale = 1.25F;
            String countBadge = itemCount > 1 ? String.valueOf(itemCount) : "";
            PoseStack pose = graphics.pose();
            pose.pushPose();
            pose.scale(itemScale, itemScale, 1.0F);
            pose.translate((wellCenterX - 10.0F) / itemScale, (wellCenterY - 10.0F) / itemScale, -200.0F);
            DrawerHelper.drawItemStack(graphics, icon, 0, 0, -1, countBadge);
            pose.popPose();
        }

        // Top-left group badge dot inside well
        if (groupId != null) {
            int pipAlpha = groupLit ? 0xFF : 0xB8;
            ShopUiDraw.drawDot(graphics, wellX + 5, wellY + 5, 2.0F, (pipAlpha << 24) | (groupHighlightColor & 0x00FFFFFF));
        }

        // Top-right favorite star inside well
        if (favorite) {
            graphics.pose().pushPose();
            graphics.pose().translate(0.0F, 0.0F, 60.0F);
            graphics.blit(STAR_TEX, wellX + wellW - 10, wellY + 3, 0, 0, 7, 7, 7, 7);
            graphics.pose().popPose();
        }

        // Bottom-right compact quota badge inside well
        if (!limitHint.isEmpty()) {
            float badgeScale = 0.68F;
            int badgeTextW = Math.round(font.width(limitHint) * badgeScale);
            int badgeW = badgeTextW + 5;
            int badgeH = 8;
            int bx = wellX + wellW - badgeW - 2;
            int by = wellY + wellH - badgeH - 2;
            ShopUiDraw.drawRoundFill(graphics, bx, by, badgeW, badgeH, 2.5F, blocked ? 0x883A1216 : 0x880B101A);
            DrawerHelper.drawStringSized(graphics, limitHint, bx + badgeW / 2.0F, by + 1.5F,
                    blocked ? 0xFFFF8888 : 0xFFB8C6DB, false, badgeScale, true);
        }

        // 2. Centered single-line offer title
        int titleY = wellY + wellH + 3;
        FormattedCharSequence clippedTitle = ShopUiDraw.clipText(font, title, w - 8);
        int titleColor = blocked ? 0xFF8C96A8 : (hovered ? 0xFFFFFFFF : (affordable ? ShopUiDraw.COL_TEXT_MAIN : 0xFFB4BECE));
        graphics.drawCenteredString(font, clippedTitle, x + w / 2, titleY, titleColor);

        // 3. Dedicated bottom price pill capsule (SDM2 danger-red when unaffordable/blocked)
        int pillX = x + 4;
        int pillY = y + h - 17;
        int pillW = w - 8;
        int pillH = 13;
        float pillR = ShopUiDraw.rBtnSm();
        boolean danger = blocked || !affordable;
        int pillBg = danger ? ShopUiDraw.COL_DANGER_BG : ShopUiDraw.showcaseWellBg();
        int pillBorder = danger
                ? ShopUiDraw.COL_DANGER_BORDER
                : (hovered ? ShopUiDraw.accentWithAlpha(0x88) : 0x38D6E2F5);
        ShopUiDraw.drawRoundPanel(graphics, pillX, pillY, pillW, pillH, pillR, pillBg, pillBorder);

        int effectivePriceColor = danger ? 0xFFFF8888 : priceColor;
        if (!barterInputIcon.isEmpty()) {
            float miniScale = 0.5625F; // 9x9 icon
            float textScale = 0.82F;
            String shownPrice = ShopUiDraw.pickFittingText(font, priceText, compactPriceText, Math.max(12, pillW - 16), textScale);
            int textW = Math.round(font.width(shownPrice) * textScale);
            int totalW = 9 + 3 + textW;
            int startX = pillX + (pillW - totalW) / 2;

            PoseStack pose = graphics.pose();
            pose.pushPose();
            pose.scale(miniScale, miniScale, 1.0F);
            pose.translate(startX / miniScale, (pillY + 2.0F) / miniScale, -200.0F);
            DrawerHelper.drawItemStack(graphics, barterInputIcon, 0, 0, -1, "");
            pose.popPose();

            DrawerHelper.drawStringSized(graphics, shownPrice, startX + 12, pillY + 3.0F, effectivePriceColor, true, textScale, false);
        } else if (!priceText.isEmpty()) {
            int maxW = pillW - 8;
            float prefScale = 0.85F;
            String shownPrice = ShopUiDraw.pickFittingText(font, priceText, compactPriceText, maxW, prefScale);
            int rawW = font.width(shownPrice);
            float scale = rawW * prefScale > maxW ? Math.max(0.6F, (float) maxW / rawW) : prefScale;
            float ty = pillY + (pillH - 8.0F * scale) / 2.0F;
            DrawerHelper.drawStringSized(graphics, shownPrice, pillX + pillW / 2.0F, ty, effectivePriceColor, true, scale, true);
        }
    }

    @OnlyIn(Dist.CLIENT)
    private void drawCompactCardContent(GuiGraphics graphics, Font font, int x, int y, int w, int h, boolean groupLit) {
        int statusColor;
        if (groupLit) {
            statusColor = 0xFF000000 | (groupHighlightColor & 0x00FFFFFF);
        } else if (groupId != null && !blocked) {
            statusColor = (0xBB << 24) | (groupHighlightColor & 0x00FFFFFF);
        } else {
            statusColor = blocked ? 0xAAFF5555 : (affordable ? 0xAA55FF55 : 0x448892A4);
        }
        ShopUiDraw.drawPill(graphics, x + 6, y + h - 3, Math.max(6, w - 12), 2, statusColor);

        if (groupId != null) {
            int pipAlpha = groupLit ? 0xFF : 0xB0;
            int pipColor = (pipAlpha << 24) | (groupHighlightColor & 0x00FFFFFF);
            ShopUiDraw.drawDot(graphics, x + 4, y + 4, 1.8F, pipColor);
        }

        int ix = x + (w - 16) / 2;
        int iy = y + 3;
        if (!icon.isEmpty()) {
            String countBadge = itemCount > 1 ? String.valueOf(itemCount) : "";
            PoseStack pose = graphics.pose();
            pose.pushPose();
            pose.translate(ix, iy, -200.0F);
            DrawerHelper.drawItemStack(graphics, icon, 0, 0, -1, countBadge);
            pose.popPose();
        }

        int effectivePriceColor = blocked ? 0xFFFF7777 : (affordable ? priceColor : dimColor(priceColor));
        if (!barterInputIcon.isEmpty()) {
            float miniScale = 0.5F;
            float textScale = 0.78F;
            String shownPrice = ShopUiDraw.pickFittingText(font, priceText, compactPriceText, Math.max(10, w - 14), textScale);
            int textW = Math.round(font.width(shownPrice) * textScale);
            int totalW = 8 + 2 + textW;
            int startX = x + (w - totalW) / 2;
            int rowY = y + h - 11;

            PoseStack pose = graphics.pose();
            pose.pushPose();
            pose.scale(miniScale, miniScale, 1.0F);
            pose.translate(startX / miniScale, rowY / miniScale, -200.0F);
            DrawerHelper.drawItemStack(graphics, barterInputIcon, 0, 0, -1, "");
            pose.popPose();

            DrawerHelper.drawStringSized(graphics, shownPrice, startX + 10, rowY + 1, effectivePriceColor, true, textScale, false);
        } else if (!priceText.isEmpty()) {
            int maxW = w - 6;
            float prefScale = 0.8F;
            String shownPrice = ShopUiDraw.pickFittingText(font, priceText, compactPriceText, maxW, prefScale);
            int rawW = font.width(shownPrice);
            float scale = rawW * prefScale > maxW ? Math.max(0.55F, (float) maxW / rawW) : prefScale;
            DrawerHelper.drawStringSized(graphics, shownPrice, x + w / 2.0F, y + h - 10, effectivePriceColor, true, scale, true);
        }

        if (favorite) {
            graphics.pose().pushPose();
            graphics.pose().translate(0.0F, 0.0F, 60.0F);
            graphics.blit(STAR_TEX, x + w - 9, y + 2, 0, 0, 7, 7, 7, 7);
            graphics.pose().popPose();
        }
    }

    @OnlyIn(Dist.CLIENT)
    private void drawListContent(GuiGraphics graphics, Font font, int x, int y, int w, int h, boolean hovered, boolean groupLit) {
        int barColor;
        if (groupLit) {
            barColor = 0xFF000000 | (groupHighlightColor & 0x00FFFFFF);
        } else if (groupId != null && !blocked) {
            barColor = (0xBB << 24) | (groupHighlightColor & 0x00FFFFFF);
        } else {
            barColor = blocked ? 0xCCFF5555 : (favorite ? 0xFFFFD54F : (affordable ? 0xCC55FF55 : 0x448892A4));
        }
        ShopUiDraw.drawPill(graphics, x + 3, y + 3, 2, Math.max(6, h - 6), barColor);

        String qtyStr = String.valueOf(itemCount);
        int qtyW = font.width(qtyStr);
        int qtyColor = blocked ? 0xFFFF7777 : (affordable ? ShopUiDraw.accent() : 0xFFAAB2C0);
        graphics.drawString(font, qtyStr, x + Math.max(7, 21 - qtyW), y + (h - 8) / 2, qtyColor, true);

        if (!icon.isEmpty()) {
            float scale = 0.875F;
            PoseStack pose = graphics.pose();
            pose.pushPose();
            pose.scale(scale, scale, 1.0F);
            pose.translate((x + 24) / scale, (y + (h - 14) / 2.0F) / scale, -200.0F);
            DrawerHelper.drawItemStack(graphics, icon, 0, 0, -1, "");
            pose.popPose();
        }

        int rightCursor = x + w - 4;
        if (favorite) {
            rightCursor -= 8;
            graphics.blit(STAR_TEX, rightCursor, y + (h - 7) / 2, 0, 0, 7, 7, 7, 7);
            rightCursor -= 3;
        }
        if (!limitHint.isEmpty()) {
            int lw = font.width(limitHint);
            rightCursor -= lw;
            int limColor = blocked ? 0xFFFF6B6B : 0xFF8C96A8;
            graphics.drawString(font, limitHint, rightCursor, y + (h - 8) / 2, limColor, true);
            rightCursor -= 5;
        }
        int effectivePriceColor = blocked ? 0xFFFF7777 : (affordable ? priceColor : dimColor(priceColor));
        int maxListPriceW = Math.max(54, w / 3);
        if (!barterInputIcon.isEmpty()) {
            String shownPrice = ShopUiDraw.pickFittingText(font, priceText, compactPriceText, maxListPriceW, 1.0F);
            int pw = font.width(shownPrice);
            rightCursor -= pw;
            graphics.drawString(font, shownPrice, rightCursor, y + (h - 8) / 2, effectivePriceColor, true);
            rightCursor -= 11;
            float miniScale = 0.625F;
            PoseStack pose = graphics.pose();
            pose.pushPose();
            pose.scale(miniScale, miniScale, 1.0F);
            pose.translate(rightCursor / miniScale, (y + (h - 10) / 2.0F) / miniScale, -200.0F);
            DrawerHelper.drawItemStack(graphics, barterInputIcon, 0, 0, -1, "");
            pose.popPose();
            rightCursor -= 4;
        } else if (!priceText.isEmpty()) {
            String shownPrice = ShopUiDraw.pickFittingText(font, priceText, compactPriceText, maxListPriceW, 1.0F);
            int pw = font.width(shownPrice);
            rightCursor -= pw;
            graphics.drawString(font, shownPrice, rightCursor, y + (h - 8) / 2, effectivePriceColor, true);
            rightCursor -= 5;
        }

        int nameX = x + 41;
        int maxNameW = Math.max(16, rightCursor - nameX);
        FormattedCharSequence clipped = ShopUiDraw.clipText(font, title, maxNameW);
        int titleColor = blocked ? 0xFF9AA2B0 : ((hovered || groupLit) ? 0xFFFFFFFF : (affordable ? 0xFFF0F4FA : 0xFFB8C0CE));
        graphics.drawString(font, clipped, nameX, y + (h - 8) / 2, titleColor, true);
    }

    private static int dimColor(int argb) {
        int a = (argb >>> 24) & 0xFF;
        int r = (int) (((argb >>> 16) & 0xFF) * 0.68F);
        int g = (int) (((argb >>> 8) & 0xFF) * 0.68F);
        int b = (int) ((argb & 0xFF) * 0.68F);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!isHoveredInBounds(mouseX, mouseY)) {
            return false;
        }
        if (button == 0) {
            playButtonClickSound();
            if (Screen.hasControlDown()) {
                onToggleFavorite.run();
            } else {
                onExchange.accept(Screen.hasShiftDown());
            }
            return true;
        }
        return false;
    }
}
