package cn.dancingsnow.nekoshop.integration.xei;

import cn.dancingsnow.nekoshop.config.NekoShopConfig;
import cn.dancingsnow.nekoshop.data.ItemRequirement;
import cn.dancingsnow.nekoshop.data.OfferGroup;
import cn.dancingsnow.nekoshop.data.OfferRules;
import cn.dancingsnow.nekoshop.data.ShopCategory;
import cn.dancingsnow.nekoshop.data.ShopDataManager;
import cn.dancingsnow.nekoshop.data.ShopOffer;
import cn.dancingsnow.nekoshop.data.ShopTextUtil;
import cn.dancingsnow.nekoshop.registry.ModItems;
import cn.dancingsnow.nekoshop.ui.ShopUiDraw;
import com.lowdragmc.lowdraglib.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib.gui.widget.SlotWidget;
import com.lowdragmc.lowdraglib.gui.widget.WidgetGroup;
import com.lowdragmc.lowdraglib.jei.IngredientIO;
import com.lowdragmc.lowdraglib.side.item.IItemTransfer;
import com.lowdragmc.lowdraglib.utils.CycleItemStackHandler;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Shared LDLib {@link WidgetGroup} for recipe viewers (JEI / EMI / REI) via {@code ModularWrapper},
 * dynamically styled with NekoShop's active rounded glass theme palette.
 */
@OnlyIn(Dist.CLIENT)
public final class ShopOfferXeiWidget extends WidgetGroup {
    public static final int WIDTH = 166;
    public static final int HEIGHT = 68;
    public static final int MAX_SLOTS_PER_SIDE = 3;

    private static final int COL_GREEN = 0xFF66FF88;
    private static final int COL_AQUA = 0xFF55FFFF;
    private static final int COL_PURPLE = 0xFFE0A8FF;

    private final ShopOffer offer;
    private final ItemStack coinDisplayStack;
    private final List<RoundedXeiSlotWidget> slotWidgets = new ArrayList<>();

    public ShopOfferXeiWidget(ShopOffer offer) {
        super(0, 0, WIDTH, HEIGHT);
        this.offer = offer;
        this.coinDisplayStack = new ItemStack(ModItems.GOLD_COIN.get());
        setClientSideWidget();
        buildSlots();
    }

    private void buildSlots() {
        List<ItemRequirement> inputs = offer.itemInputs();
        List<ShopOffer.ItemReward> outputs = offer.itemOutputs();
        boolean hasCurIn = offer.currencyInput() > 0L;
        boolean hasCurOut = offer.currencyOutput() > 0L;
        boolean hasGroup = offer.groupId() != null;

        // Input slots on left side (leave extra breathing room when left group bar is shown)
        if (!inputs.isEmpty()) {
            int visible = Math.min(inputs.size(), MAX_SLOTS_PER_SIDE);
            int totalW = visible * 18 + (visible - 1) * 2;
            int areaLeft = hasGroup ? 10 : 6;
            int areaW = hasGroup ? 60 : 64;
            int startX = areaLeft + (areaW - totalW) / 2;
            int slotY = hasCurIn ? 20 : 26;

            List<List<ItemStack>> slotStacks = new ArrayList<>(visible);
            for (int i = 0; i < visible; i++) {
                slotStacks.add(buildRequirementStacks(inputs.get(i)));
            }
            CycleItemStackHandler handler = new CycleItemStackHandler(slotStacks);

            for (int i = 0; i < visible; i++) {
                ItemRequirement req = inputs.get(i);
                int sx = startX + i * 20;
                RoundedXeiSlotWidget slot = new RoundedXeiSlotWidget(handler, i, sx, slotY, IngredientIO.INPUT);
                List<Component> extraTips = new ArrayList<>();
                if (!ShopTextUtil.isEmpty(req.label())) {
                    extraTips.add(Component.translatable("nekoshop.jei.tag_input", req.label())
                            .withStyle(ChatFormatting.AQUA));
                }
                if (req.count() > 64) {
                    extraTips.add(Component.translatable("nekoshop.jei.exact_count", req.count())
                            .withStyle(ChatFormatting.YELLOW));
                }
                if (!extraTips.isEmpty()) {
                    slot.setHoverTooltips(extraTips);
                }
                slotWidgets.add(slot);
                addWidget(slot);
            }
        }

        // Output slots on right side (x in [96..160])
        if (!outputs.isEmpty()) {
            int visible = Math.min(outputs.size(), MAX_SLOTS_PER_SIDE);
            int totalW = visible * 18 + (visible - 1) * 2;
            int startX = 96 + (64 - totalW) / 2;
            int slotY = hasCurOut ? 20 : 26;

            List<List<ItemStack>> slotStacks = new ArrayList<>(visible);
            for (int i = 0; i < visible; i++) {
                ItemStack display = outputs.get(i).getDisplayStack();
                slotStacks.add(display.isEmpty() ? List.of() : List.of(display));
            }
            CycleItemStackHandler handler = new CycleItemStackHandler(slotStacks);

            for (int i = 0; i < visible; i++) {
                ShopOffer.ItemReward rew = outputs.get(i);
                int sx = startX + i * 20;
                RoundedXeiSlotWidget slot = new RoundedXeiSlotWidget(handler, i, sx, slotY, IngredientIO.OUTPUT);
                if (rew.count() > 64) {
                    slot.setHoverTooltips(List.of(
                            Component.translatable("nekoshop.jei.exact_count", rew.count())
                                    .withStyle(ChatFormatting.YELLOW)
                    ));
                }
                slotWidgets.add(slot);
                addWidget(slot);
            }
        }
    }

    private static List<ItemStack> buildRequirementStacks(ItemRequirement req) {
        ItemStack[] raw = req.ingredient().getItems();
        if (raw.length == 0) {
            return List.of();
        }
        int displayCount = Math.max(1, Math.min(req.count(), 64));
        List<ItemStack> result = new ArrayList<>(raw.length);
        for (ItemStack s : raw) {
            if (!s.isEmpty()) {
                ItemStack copy = s.copy();
                copy.setCount(displayCount);
                result.add(copy);
            }
        }
        return result;
    }

    private static int withMinAlpha(int argb, int minAlpha) {
        int a = Math.max(minAlpha & 0xFF, (argb >>> 24) & 0xFF);
        return (a << 24) | (argb & 0x00FFFFFF);
    }

    @Override
    public void drawInBackground(@Nonnull GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        Font font = Minecraft.getInstance().font;
        OfferGroup group = offer.groupId() != null ? ShopDataManager.get().getGroup(offer.groupId()) : null;
        ShopCategory category = ShopDataManager.get().getCategory(offer.categoryId());

        int gx = getPositionX();
        int gy = getPositionY();
        float rOuter = ShopUiDraw.rPanel();

        // Outer rounded glass card matching NekoShop's active theme palette
        int cardBg = withMinAlpha(ShopUiDraw.shellBg(), 0xE8);
        int cardBorder = group != null
                ? (0xDD000000 | (group.highlightColor() & 0x00FFFFFF))
                : withMinAlpha(ShopUiDraw.shellBorder(), 0xCC);
        ShopUiDraw.drawRoundPanel(graphics, gx, gy, WIDTH, HEIGHT, rOuter, cardBg, cardBorder);
        ShopUiDraw.drawTopHighlight(graphics, gx, gy, WIDTH, rOuter, ShopUiDraw.COL_TOP_HIGHLIGHT);

        // Subtle inset middle well for clean visual hierarchy (clears left group bar with breathing room)
        int leftPad = group != null ? 10 : 6;
        int wellX = group != null ? 9 : 5;
        int wellW = WIDTH - wellX - 5;
        int wellBg = withMinAlpha(ShopUiDraw.panelBg(), 0xB8);
        ShopUiDraw.drawRoundFill(graphics, gx + wellX, gy + 18, wellW, 34, ShopUiDraw.rBtnSm(), wellBg);

        // Inset horizontal dividers (kept cleanly inside rounded corners and clear of group bar)
        graphics.fill(gx + leftPad, gy + 17, gx + WIDTH - 6, gy + 18, ShopUiDraw.COL_DIVIDER);
        graphics.fill(gx + leftPad, gy + 52, gx + WIDTH - 6, gy + 53, ShopUiDraw.COL_DIVIDER);

        // Rounded left group accent indicator pill (mirrors OfferEntryWidget style)
        if (group != null) {
            int stripeCol = 0xFF000000 | (group.highlightColor() & 0x00FFFFFF);
            ShopUiDraw.drawPill(graphics, gx + 4, gy + 6, 2, HEIGHT - 12, stripeCol);
        }

        // Trade type rounded pill badge
        String typeKey = switch (offer.type()) {
            case BUY -> "nekoshop.jei.type_buy";
            case SELL -> "nekoshop.jei.type_sell";
            case BARTER -> "nekoshop.jei.type_barter";
            case MIXED -> "nekoshop.jei.type_mixed";
        };
        int typeBg = switch (offer.type()) {
            case BUY -> 0xB0302612;
            case SELL -> 0xB0123020;
            case BARTER -> 0xB0122A33;
            case MIXED -> 0xB02A1836;
        };
        int typeFg = switch (offer.type()) {
            case BUY -> ShopUiDraw.COL_GOLD;
            case SELL -> COL_GREEN;
            case BARTER -> COL_AQUA;
            case MIXED -> COL_PURPLE;
        };
        int typeBorder = (0x78 << 24) | (typeFg & 0x00FFFFFF);
        String typeLabel = Component.translatable(typeKey).getString();
        int badgeW = font.width(typeLabel) + 6;
        int badgeX = gx + leftPad;
        ShopUiDraw.drawRoundPanel(graphics, badgeX, gy + 3, badgeW, 12, ShopUiDraw.rBtnSm(), typeBg, typeBorder);
        graphics.drawString(font, typeLabel, badgeX + 3, gy + 5, typeFg, false);

        // Right-aligned category name
        int titleRightLimit = gx + WIDTH - 6;
        if (category != null) {
            String catRaw = ChatFormatting.stripFormatting(category.getLocalizedName());
            if (catRaw == null) {
                catRaw = category.id().getPath();
            }
            String catClip = font.width(catRaw) > 46 ? font.plainSubstrByWidth(catRaw, 40) + ".." : catRaw;
            int cw = font.width(catClip);
            graphics.drawString(font, catClip, gx + WIDTH - 6 - cw, gy + 5, ShopUiDraw.COL_TEXT_DIM, false);
            titleRightLimit = gx + WIDTH - 10 - cw;
        }

        // Offer title (preserves Component color & § codes)
        int titleX = badgeX + badgeW + 4;
        int maxTitleW = Math.max(20, titleRightLimit - titleX);
        Component titleComp = offer.getResolvedTitleComponent();
        graphics.drawString(font, ShopUiDraw.clipText(font, titleComp, maxTitleW), titleX, gy + 5, ShopUiDraw.COL_TEXT_MAIN, true);

        // Currency pills
        boolean hasCurIn = offer.currencyInput() > 0L;
        boolean hasCurOut = offer.currencyOutput() > 0L;
        if (hasCurIn) {
            int curY = gy + (offer.itemInputs().isEmpty() ? 28 : 40);
            int curH = offer.itemInputs().isEmpty() ? 14 : 11;
            int curX = gx + (group != null ? 12 : 8);
            int curW = group != null ? 58 : 60;
            drawCurrencyPill(graphics, font, curX, curY, curW, curH,
                    NekoShopConfig.formatCurrency(offer.currencyInput()),
                    0xB82A2210, 0xCCFFD54F, ShopUiDraw.COL_GOLD);
        }
        if (hasCurOut) {
            int curY = gy + (offer.itemOutputs().isEmpty() ? 28 : 40);
            int curH = offer.itemOutputs().isEmpty() ? 14 : 11;
            drawCurrencyPill(graphics, font, gx + 98, curY, 58, curH,
                    "+" + NekoShopConfig.formatCurrency(offer.currencyOutput()),
                    0xB8122B1E, 0xCC55FF77, COL_GREEN);
        }

        // Center directional arrow tinted with active theme accent
        int arrowColor = offer.rules().requireUnlock() ? COL_PURPLE : ShopUiDraw.accentWithAlpha(0xDD);
        drawArrow(graphics, gx + 75, gy + 31, arrowColor);

        // Footer summary
        String summary = buildFooterSummary(offer, group);
        int footX = gx + leftPad;
        int maxFootW = gx + WIDTH - footX - 6;
        String clippedFoot = font.width(summary) > maxFootW
                ? font.plainSubstrByWidth(summary, Math.max(10, maxFootW - font.width(".."))) + ".."
                : summary;
        int footColor = offer.rules().requireUnlock() ? 0xFFFFB07C : ShopUiDraw.COL_TEXT_DIM;
        graphics.drawString(font, clippedFoot, footX, gy + 56, footColor, false);

        // Render child LDLib SlotWidgets (rounded wells + item stacks)
        super.drawInBackground(graphics, mouseX, mouseY, partialTicks);
    }

    @Override
    public void drawInForeground(@Nonnull GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        super.drawInForeground(graphics, mouseX, mouseY, partialTicks);
        if (gui == null || gui.getModularUIGui() == null) {
            return;
        }
        // Let the recipe viewer handle native item tooltips when hovering any item slot
        for (RoundedXeiSlotWidget slot : slotWidgets) {
            if (slot.isMouseOverElement(mouseX, mouseY)) {
                return;
            }
        }
        double localX = mouseX - getPositionX();
        double localY = mouseY - getPositionY();
        List<Component> tips = buildOfferHoverTooltips(localX, localY);
        if (!tips.isEmpty()) {
            gui.getModularUIGui().setHoverTooltip(tips, ItemStack.EMPTY, null, null);
        }
    }

    private void drawCurrencyPill(GuiGraphics graphics, Font font, int x, int y, int w, int h,
                                  String text, int bg, int border, int textColor) {
        float r = ShopUiDraw.rBtnSm();
        ShopUiDraw.drawRoundPanel(graphics, x, y, w, h, r, bg, border);
        ShopUiDraw.drawTopHighlight(graphics, x, y, w, r, 0x16FFFFFF);

        // Mini 8x8 gold coin icon on left
        PoseStack pose = graphics.pose();
        pose.pushPose();
        float scale = 0.5F;
        pose.scale(scale, scale, 1.0F);
        int iconY = y + (h - 8) / 2;
        pose.translate((x + 3) / scale, iconY / scale, 0.0F);
        graphics.renderFakeItem(coinDisplayStack, 0, 0);
        pose.popPose();

        int textX = x + 13;
        int availW = w - 16;
        int rawW = font.width(text);
        if (rawW > availW) {
            float ts = Math.max(0.55F, (float) availW / rawW);
            pose.pushPose();
            pose.translate(textX, y + (h - 8.0F * ts) / 2.0F, 0.0F);
            pose.scale(ts, ts, 1.0F);
            graphics.drawString(font, text, 0, 0, textColor, true);
            pose.popPose();
        } else {
            graphics.drawString(font, text, textX, y + (h - 8) / 2 + 1, textColor, true);
        }
    }

    private static void drawArrow(GuiGraphics graphics, int x, int y, int color) {
        // Shaft (rounded pill for smooth consistency)
        ShopUiDraw.drawPill(graphics, x, y + 3, 13, 2, color);
        // Arrowhead
        graphics.fill(x + 11, y + 1, x + 13, y + 7, color);
        graphics.fill(x + 13, y + 2, x + 15, y + 6, color);
        graphics.fill(x + 15, y + 3, x + 17, y + 5, color);
    }

    private List<Component> buildOfferHoverTooltips(double mouseX, double mouseY) {
        if (mouseX < 0 || mouseX >= WIDTH || mouseY < 0 || mouseY >= HEIGHT) {
            return List.of();
        }
        boolean inHeader = mouseY >= 1 && mouseY <= 17;
        boolean inFooter = mouseY >= 52 && mouseY <= HEIGHT - 1;
        boolean inArrow = mouseX >= 70 && mouseX <= 95 && mouseY >= 18 && mouseY <= 52;
        boolean inInputCurrency = offer.currencyInput() > 0L && mouseX >= 6 && mouseX <= 70
                && mouseY >= (offer.itemInputs().isEmpty() ? 25 : 39) && mouseY <= 52;
        boolean inOutputCurrency = offer.currencyOutput() > 0L && mouseX >= 96 && mouseX <= 160
                && mouseY >= (offer.itemOutputs().isEmpty() ? 25 : 39) && mouseY <= 52;

        if (!inHeader && !inFooter && !inArrow && !inInputCurrency && !inOutputCurrency) {
            return List.of();
        }

        List<Component> tips = new ArrayList<>();
        tips.add(Component.empty().withStyle(ChatFormatting.AQUA).append(offer.getResolvedTitleComponent()));

        if (!ShopTextUtil.isEmpty(offer.description())) {
            tips.add(Component.empty().withStyle(ChatFormatting.GRAY).append(offer.getDescriptionComponent()));
        }

        ShopCategory cat = ShopDataManager.get().getCategory(offer.categoryId());
        if (cat != null) {
            tips.add(Component.translatable("nekoshop.jei.tooltip_category", cat.getDisplayNameComponent())
                    .withStyle(ChatFormatting.DARK_GRAY));
        }

        OfferGroup group = offer.groupId() != null ? ShopDataManager.get().getGroup(offer.groupId()) : null;
        OfferRules rules = offer.rules();

        if (offer.currencyInput() > 0L) {
            Component costLine = Component.translatable("nekoshop.jei.tooltip_cost",
                    NekoShopConfig.formatCurrency(offer.currencyInput())).withStyle(ChatFormatting.GOLD);
            if (rules.priceScaling().mode() != OfferRules.ScalingMode.NONE) {
                costLine = costLine.copy().append(Component.translatable("nekoshop.tooltip.scaled_tag").withStyle(ChatFormatting.LIGHT_PURPLE));
            }
            tips.add(costLine);
        }
        if (offer.currencyOutput() > 0L) {
            tips.add(Component.translatable("nekoshop.jei.tooltip_gain",
                    NekoShopConfig.formatCurrency(offer.currencyOutput())).withStyle(ChatFormatting.GREEN));
        }

        if (group != null) {
            tips.add(Component.empty());
            tips.add(Component.translatable("nekoshop.tooltip.group_name", group.getDisplayNameComponent())
                    .withStyle(ChatFormatting.AQUA));
            if (!ShopTextUtil.isEmpty(group.description())) {
                tips.add(Component.empty().withStyle(ChatFormatting.GRAY).append(group.getDescriptionComponent()));
            }
            if (group.hasUsageLimit()) {
                int others = Math.max(0, ShopDataManager.get().countOffersInGroup(group.id()) - 1);
                if (others > 0) {
                    tips.add(Component.translatable("nekoshop.tooltip.group_shared_with", others)
                            .withStyle(ChatFormatting.DARK_AQUA));
                }
                tips.add(Component.translatable("nekoshop.jei.tooltip_limit_detail",
                        group.maxUses(), formatScope(group.limitScope()),
                        formatShortReset(group.resetPolicy(), group.resetIntervalSeconds(), group.mcDayInterval()))
                        .withStyle(ChatFormatting.DARK_AQUA));
            }
        }

        if (rules.hasUsageLimit()) {
            tips.add(Component.translatable("nekoshop.jei.tooltip_limit_detail",
                    rules.maxUses(), formatScope(rules.limitScope()),
                    formatShortReset(rules.resetPolicy(), rules.resetIntervalSeconds(), rules.mcDayInterval()))
                    .withStyle(ChatFormatting.DARK_AQUA));
        }

        if (rules.cooldownSeconds() > 0L) {
            tips.add(Component.translatable("nekoshop.tooltip.cooldown_rule", formatShortDuration(rules.cooldownSeconds()))
                    .withStyle(ChatFormatting.DARK_AQUA));
        }

        if (rules.accountPolicy() == OfferRules.AccountPolicy.TEAM_ONLY) {
            tips.add(Component.translatable("nekoshop.msg.team_account_required").withStyle(ChatFormatting.AQUA));
        } else if (rules.accountPolicy() == OfferRules.AccountPolicy.PERSONAL_ONLY) {
            tips.add(Component.translatable("nekoshop.msg.personal_account_required").withStyle(ChatFormatting.GOLD));
        }

        if (rules.requireUnlock()) {
            tips.add(Component.translatable("nekoshop.lock.require_unlock").withStyle(ChatFormatting.RED));
            if (!ShopTextUtil.isEmpty(rules.lockHint())) {
                tips.add(Component.empty().withStyle(ChatFormatting.YELLOW).append(rules.lockHint()));
            }
        }
        if (rules.requiredAdvancement() != null) {
            tips.add(Component.translatable("nekoshop.jei.tooltip_advancement", rules.requiredAdvancement().toString())
                    .withStyle(ChatFormatting.RED));
        }
        if (rules.requiredFtbQuest() != null) {
            tips.add(Component.translatable("nekoshop.lock.ftb_quest").withStyle(ChatFormatting.RED));
        }
        if (!rules.allowedDimensions().isEmpty()) {
            String dims = String.join(", ", rules.allowedDimensions().stream().map(ResourceLocation::toString).toList());
            tips.add(Component.translatable("nekoshop.jei.tooltip_dimensions", dims).withStyle(ChatFormatting.GRAY));
        }

        return tips;
    }

    private static String buildFooterSummary(ShopOffer offer, @Nullable OfferGroup group) {
        List<String> parts = new ArrayList<>();
        OfferRules rules = offer.rules();

        if (rules.requireUnlock() || rules.requiredFtbQuest() != null || rules.requiredAdvancement() != null) {
            parts.add(Component.translatable("nekoshop.jei.tag_unlock_required").getString());
        }
        if (group != null && group.hasUsageLimit()) {
            parts.add(Component.translatable("nekoshop.jei.tag_group_limit",
                    group.maxUses(), formatShortReset(group.resetPolicy(), group.resetIntervalSeconds(), group.mcDayInterval())).getString());
        } else if (rules.hasUsageLimit()) {
            parts.add(Component.translatable("nekoshop.jei.tag_offer_limit",
                    rules.maxUses(), formatShortReset(rules.resetPolicy(), rules.resetIntervalSeconds(), rules.mcDayInterval())).getString());
        }
        if (rules.cooldownSeconds() > 0L) {
            parts.add(Component.translatable("nekoshop.jei.tag_cooldown", formatShortDuration(rules.cooldownSeconds())).getString());
        } else if (group != null && group.cooldownSeconds() > 0L) {
            parts.add(Component.translatable("nekoshop.jei.tag_cooldown", formatShortDuration(group.cooldownSeconds())).getString());
        }
        if (rules.accountPolicy() == OfferRules.AccountPolicy.TEAM_ONLY) {
            parts.add(Component.translatable("nekoshop.jei.tag_team_only").getString());
        } else if (rules.accountPolicy() == OfferRules.AccountPolicy.PERSONAL_ONLY) {
            parts.add(Component.translatable("nekoshop.jei.tag_personal_only").getString());
        }
        if (rules.priceScaling().mode() != OfferRules.ScalingMode.NONE) {
            parts.add(Component.translatable("nekoshop.jei.tag_scaled").getString());
        }

        if (parts.isEmpty()) {
            return Component.translatable("nekoshop.jei.tag_unlimited").getString();
        }
        return String.join(" · ", parts);
    }

    private static Component formatScope(OfferRules.LimitScope scope) {
        return Component.translatable(switch (scope) {
            case TEAM -> "nekoshop.jei.scope_team";
            case GLOBAL -> "nekoshop.jei.scope_global";
            default -> "nekoshop.jei.scope_player";
        });
    }

    private static String formatShortReset(OfferRules.ResetPolicy policy, long intervalSeconds, int mcDayInterval) {
        return switch (policy) {
            case NEVER -> Component.translatable("nekoshop.jei.reset_never").getString();
            case DAILY -> Component.translatable("nekoshop.jei.reset_daily").getString();
            case WEEKLY -> Component.translatable("nekoshop.jei.reset_weekly").getString();
            case MONTHLY -> Component.translatable("nekoshop.jei.reset_monthly").getString();
            case MC_DAY -> Component.translatable("nekoshop.jei.reset_mc_day", mcDayInterval).getString();
            case INTERVAL -> formatShortDuration(Math.max(1L, intervalSeconds));
        };
    }

    private static String formatShortDuration(long totalSeconds) {
        if (totalSeconds < 60L) {
            return totalSeconds + "s";
        }
        long hours = totalSeconds / 3600L;
        long mins = (totalSeconds % 3600L) / 60L;
        if (hours >= 24L) {
            long days = hours / 24L;
            long remH = hours % 24L;
            return remH == 0 ? days + "d" : days + "d" + remH + "h";
        }
        if (hours > 0L) {
            return mins == 0 ? hours + "h" : String.format(Locale.ROOT, "%dh%dm", hours, mins);
        }
        return mins + "m";
    }

    /**
     * Rounded glass-styled LDLib {@link SlotWidget} that delegates XEI ingredient binding & tooltips
     * to LDLib's viewer wrappers while rendering a theme-consistent rounded well and hover glow.
     */
    private static final class RoundedXeiSlotWidget extends SlotWidget {
        RoundedXeiSlotWidget(IItemTransfer handler, int slotIndex, int x, int y, IngredientIO io) {
            super(handler, slotIndex, x, y, false, false);
            setClientSideWidget();
            setIngredientIO(io);
            setBackgroundTexture(IGuiTexture.EMPTY);
            setDrawHoverOverlay(false);
            setDrawHoverTips(false);
        }

        @Override
        public void drawInBackground(@Nonnull GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
            int sx = getPositionX();
            int sy = getPositionY();
            boolean hovered = isMouseOverElement(mouseX, mouseY);
            int bg = hovered
                    ? withMinAlpha(ShopUiDraw.cardHoverBg(), 0xCC)
                    : withMinAlpha(ShopUiDraw.showcaseWellBg(), 0xDD);
            int border = hovered
                    ? ShopUiDraw.accentWithAlpha(0xCC)
                    : withMinAlpha(ShopUiDraw.btnBorder(), 0x99);
            ShopUiDraw.drawRoundPanel(graphics, sx, sy, 18, 18, ShopUiDraw.rBtnSm(), bg, border);
            if (hovered) {
                ShopUiDraw.drawRoundFill(graphics, sx + 1, sy + 1, 16, 16,
                        Math.max(0.0F, ShopUiDraw.rBtnSm() - 1.0F), ShopUiDraw.accentWithAlpha(0x28));
            }

            super.drawInBackground(graphics, mouseX, mouseY, partialTicks);
        }
    }
}
