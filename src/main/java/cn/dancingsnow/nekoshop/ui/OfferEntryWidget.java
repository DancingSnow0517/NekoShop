package cn.dancingsnow.nekoshop.ui;

import cn.dancingsnow.nekoshop.NekoShop;
import com.lowdragmc.lowdraglib.gui.util.DrawerHelper;
import com.lowdragmc.lowdraglib.gui.widget.Widget;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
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

    private static final int BG_READY = 0x4810141C;
    private static final int BG_DIM = 0x280A0C10;
    private static final int BG_HOVER = 0x781E2736;

    private static final int BORDER_READY = 0x38FFFFFF;
    private static final int BORDER_FAV = 0x99FFD54F;
    private static final int BORDER_HOVER = 0xCC55FFFF;
    private static final int BORDER_BLOCKED = 0x55FF5555;

    private final ResourceLocation offerId;
    private final boolean cardMode;
    private final ItemStack icon;
    private final int itemCount;
    private final Component title;
    private final String priceText;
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
                            boolean cardMode,
                            ItemStack icon,
                            int itemCount,
                            Component title,
                            String priceText,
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
        this.cardMode = cardMode;
        this.icon = icon.copyWithCount(1);
        this.itemCount = Math.max(1, itemCount);
        this.title = title == null ? Component.empty() : title;
        this.priceText = priceText;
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

    @Override
    @OnlyIn(Dist.CLIENT)
    public void drawInBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        int x = getPositionX();
        int y = getPositionY();
        int w = getSizeWidth();
        int h = getSizeHeight();
        boolean hovered = isEffectivelyActive() && isMouseOverElement(mouseX, mouseY);
        boolean groupLit = groupId != null && Boolean.TRUE.equals(isGroupHighlighted.get());

        int bg = hovered ? BG_HOVER : (affordable && !blocked ? BG_READY : BG_DIM);
        int border;
        if (groupLit) {
            int alpha = hovered ? 0xEE : 0xCC;
            border = (alpha << 24) | (groupHighlightColor & 0x00FFFFFF);
        } else {
            border = hovered ? BORDER_HOVER : (blocked ? BORDER_BLOCKED : (favorite ? BORDER_FAV : BORDER_READY));
        }

        graphics.fill(x, y, x + w, y + h, border);
        graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, bg);

        // Synchronized group hover glow overlay + inner halo
        if (groupLit) {
            int rgb = groupHighlightColor & 0x00FFFFFF;
            int glowFill = ((hovered ? 0x36 : 0x26) << 24) | rgb;
            int innerHalo = ((hovered ? 0x55 : 0x38) << 24) | rgb;
            graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, glowFill);
            graphics.fill(x + 1, y + 1, x + w - 1, y + 2, innerHalo);
            graphics.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, innerHalo);
            graphics.fill(x + 1, y + 2, x + 2, y + h - 2, innerHalo);
            graphics.fill(x + w - 2, y + 2, x + w - 1, y + h - 2, innerHalo);
        }

        Font font = Minecraft.getInstance().font;
        if (cardMode) {
            drawCardContent(graphics, font, x, y, w, h, groupLit);
        } else {
            drawListContent(graphics, font, x, y, w, h, hovered, groupLit);
        }

        // Dark translucent overlay + centered countdown for offers in cooldown or awaiting quota reset
        String overlayText = cooldownOverlaySupplier.get();
        if (overlayText != null && !overlayText.isEmpty()) {
            PoseStack pose = graphics.pose();
            pose.pushPose();
            pose.translate(0.0F, 0.0F, 120.0F);
            graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xB406080D);
            if (groupLit) {
                int halo = 0x38000000 | (groupHighlightColor & 0x00FFFFFF);
                graphics.fill(x + 1, y + 1, x + w - 1, y + 2, halo);
                graphics.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, halo);
                graphics.fill(x + 1, y + 2, x + 2, y + h - 2, halo);
                graphics.fill(x + w - 2, y + 2, x + w - 1, y + h - 2, halo);
            }
            if (cardMode) {
                int maxW = w - 4;
                int rawW = font.width(overlayText);
                float scale = rawW > maxW ? Math.max(0.5F, (float) maxW / rawW) : 0.78F;
                float textY = y + (h - 8.0F * scale) / 2.0F;
                DrawerHelper.drawStringSized(graphics, overlayText, x + w / 2.0F, textY, 0xFFF2F6FC, true, scale, true);
            } else {
                graphics.drawCenteredString(font, overlayText, x + w / 2, y + (h - 8) / 2, 0xFFF2F6FC);
            }
            pose.popPose();
        }
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void drawInForeground(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        super.drawInForeground(graphics, mouseX, mouseY, partialTicks);
        if (isEffectivelyActive() && isMouseOverElement(mouseX, mouseY)
                && gui != null && gui.getModularUIGui() != null) {
            List<Component> tips = tooltipSupplier.get();
            if (tips != null && !tips.isEmpty()) {
                gui.getModularUIGui().setHoverTooltip(tips, ItemStack.EMPTY, null, null);
            }
        }
    }

    @OnlyIn(Dist.CLIENT)
    private void drawCardContent(GuiGraphics graphics, Font font, int x, int y, int w, int h, boolean groupLit) {
        int statusColor;
        if (groupLit) {
            statusColor = 0xFF000000 | (groupHighlightColor & 0x00FFFFFF);
        } else if (groupId != null && !blocked) {
            statusColor = (0xBB << 24) | (groupHighlightColor & 0x00FFFFFF);
        } else {
            statusColor = blocked ? 0xAAFF5555 : (affordable ? 0xAA55FF55 : 0x448892A4);
        }
        graphics.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, statusColor);

        // Subtle group badge pip at top-left
        if (groupId != null) {
            int pipAlpha = groupLit ? 0xFF : 0x99;
            int pipColor = (pipAlpha << 24) | (groupHighlightColor & 0x00FFFFFF);
            graphics.fill(x + 2, y + 2, x + 5, y + 5, pipColor);
        }

        // Main item icon centered at top; corner badge shows item stack count only when > 1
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

        // Bottom row: unified trade price / gain / barter cost
        int effectivePriceColor = blocked ? 0xFFFF7777 : (affordable ? priceColor : dimColor(priceColor));
        if (!barterInputIcon.isEmpty()) {
            // Barter: tiny 8x8 input item icon + count centered at bottom
            float miniScale = 0.5F;
            float textScale = 0.78F;
            int textW = Math.round(font.width(priceText) * textScale);
            int totalW = 8 + 2 + textW;
            int startX = x + (w - totalW) / 2;
            int rowY = y + h - 11;

            PoseStack pose = graphics.pose();
            pose.pushPose();
            pose.scale(miniScale, miniScale, 1.0F);
            pose.translate(startX / miniScale, rowY / miniScale, -200.0F);
            DrawerHelper.drawItemStack(graphics, barterInputIcon, 0, 0, -1, "");
            pose.popPose();

            DrawerHelper.drawStringSized(graphics, priceText, startX + 10, rowY + 1, effectivePriceColor, true, textScale, false);
        } else if (!priceText.isEmpty()) {
            int maxW = w - 4;
            int rawW = font.width(priceText);
            float scale = rawW > maxW ? Math.max(0.55F, (float) maxW / rawW) : 0.8F;
            DrawerHelper.drawStringSized(graphics, priceText, x + w / 2.0F, y + h - 10, effectivePriceColor, true, scale, true);
        }

        // Favorite star top-right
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
        graphics.fill(x + 1, y + 1, x + 3, y + h - 1, barColor);

        // Left column: item stack quantity
        String qtyStr = String.valueOf(itemCount);
        int qtyW = font.width(qtyStr);
        int qtyColor = blocked ? 0xFFFF7777 : (affordable ? 0xFF55FFFF : 0xFFAAB2C0);
        graphics.drawString(font, qtyStr, x + Math.max(5, 20 - qtyW), y + (h - 8) / 2, qtyColor, true);

        // 14x14 scaled item icon (altTxt="" so quantity is NOT duplicated on top of icon)
        if (!icon.isEmpty()) {
            float scale = 0.875F;
            PoseStack pose = graphics.pose();
            pose.pushPose();
            pose.scale(scale, scale, 1.0F);
            pose.translate((x + 23) / scale, (y + (h - 14) / 2.0F) / scale, -200.0F);
            DrawerHelper.drawItemStack(graphics, icon, 0, 0, -1, "");
            pose.popPose();
        }

        // Right side: favorite star + limit badge + price/gain tag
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
        if (!barterInputIcon.isEmpty()) {
            int pw = font.width(priceText);
            rightCursor -= pw;
            graphics.drawString(font, priceText, rightCursor, y + (h - 8) / 2, effectivePriceColor, true);
            rightCursor -= 11;
            float miniScale = 0.625F; // 10x10 icon
            PoseStack pose = graphics.pose();
            pose.pushPose();
            pose.scale(miniScale, miniScale, 1.0F);
            pose.translate(rightCursor / miniScale, (y + (h - 10) / 2.0F) / miniScale, -200.0F);
            DrawerHelper.drawItemStack(graphics, barterInputIcon, 0, 0, -1, "");
            pose.popPose();
            rightCursor -= 4;
        } else if (!priceText.isEmpty()) {
            int pw = font.width(priceText);
            rightCursor -= pw;
            graphics.drawString(font, priceText, rightCursor, y + (h - 8) / 2, effectivePriceColor, true);
            rightCursor -= 5;
        }

        // Localized offer title
        int nameX = x + 40;
        int maxNameW = Math.max(16, rightCursor - nameX);
        FormattedCharSequence clipped = font.width(title) > maxNameW
                ? Language.getInstance().getVisualOrder(FormattedText.composite(
                        font.substrByWidth(title, Math.max(4, maxNameW - font.width(".."))),
                        FormattedText.of("..")))
                : title.getVisualOrderText();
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
        if (!isEffectivelyActive() || !isMouseOverElement(mouseX, mouseY)) {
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
