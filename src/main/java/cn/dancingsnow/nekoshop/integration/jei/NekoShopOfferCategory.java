package cn.dancingsnow.nekoshop.integration.jei;

import cn.dancingsnow.nekoshop.NekoShop;
import cn.dancingsnow.nekoshop.config.NekoShopConfig;
import cn.dancingsnow.nekoshop.data.ItemRequirement;
import cn.dancingsnow.nekoshop.data.OfferGroup;
import cn.dancingsnow.nekoshop.data.OfferRules;
import cn.dancingsnow.nekoshop.data.ShopCategory;
import cn.dancingsnow.nekoshop.data.ShopDataManager;
import cn.dancingsnow.nekoshop.data.ShopOffer;
import cn.dancingsnow.nekoshop.data.ShopTextUtil;
import cn.dancingsnow.nekoshop.registry.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class NekoShopOfferCategory implements IRecipeCategory<ShopOffer> {
    public static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath(NekoShop.MOD_ID, "shop_offers");
    public static final RecipeType<ShopOffer> RECIPE_TYPE = RecipeType.create(NekoShop.MOD_ID, "shop_offers", ShopOffer.class);

    public static final int WIDTH = 166;
    public static final int HEIGHT = 68;

    private static final int MAX_SLOTS_PER_SIDE = 3;

    // Matching NekoShop's dark translucent glass theme
    private static final int COL_BG = 0xE610141C;
    private static final int COL_BORDER = 0xFF475266;
    private static final int COL_HEADER_BG = 0xFF171D28;
    private static final int COL_FOOTER_BG = 0xFF0C1017;
    private static final int COL_DIVIDER = 0x33FFFFFF;
    private static final int COL_SLOT_BG = 0xFF0A0D13;
    private static final int COL_SLOT_BORDER = 0xFF4D586D;
    private static final int COL_TEXT_MAIN = 0xFFF2F6FC;
    private static final int COL_TEXT_DIM = 0xFFA6B0C2;
    private static final int COL_GOLD = 0xFFFFD54F;
    private static final int COL_GREEN = 0xFF66FF88;
    private static final int COL_AQUA = 0xFF55FFFF;
    private static final int COL_PURPLE = 0xFFE0A8FF;

    private final IDrawable background;
    private final IDrawable icon;
    private final ItemStack coinDisplayStack;

    public NekoShopOfferCategory(IGuiHelper guiHelper) {
        this.background = guiHelper.createBlankDrawable(WIDTH, HEIGHT);
        this.icon = guiHelper.createDrawableIngredient(VanillaTypes.ITEM_STACK, new ItemStack(ModItems.SHOP_TERMINAL.get()));
        this.coinDisplayStack = new ItemStack(ModItems.GOLD_COIN.get());
    }

    @Override
    public RecipeType<ShopOffer> getRecipeType() {
        return RECIPE_TYPE;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("nekoshop.jei.category_title");
    }

    @Override
    @SuppressWarnings("removal")
    public IDrawable getBackground() {
        return background;
    }

    @Override
    public int getWidth() {
        return WIDTH;
    }

    @Override
    public int getHeight() {
        return HEIGHT;
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public @Nullable ResourceLocation getRegistryName(ShopOffer recipe) {
        return recipe.id();
    }

    @Override
    @SuppressWarnings("removal")
    public void setRecipe(IRecipeLayoutBuilder builder, ShopOffer offer, IFocusGroup focuses) {
        List<ItemRequirement> inputs = offer.itemInputs();
        List<ShopOffer.ItemReward> outputs = offer.itemOutputs();

        boolean hasCurIn = offer.currencyInput() > 0L;
        boolean hasCurOut = offer.currencyOutput() > 0L;

        // Place item inputs on the left side (x in [6..70])
        if (!inputs.isEmpty()) {
            int visible = Math.min(inputs.size(), MAX_SLOTS_PER_SIDE);
            int totalW = visible * 18 + (visible - 1) * 2;
            int startX = 6 + (64 - totalW) / 2;
            int slotY = hasCurIn ? 20 : 25;

            for (int i = 0; i < visible; i++) {
                ItemRequirement req = inputs.get(i);
                int sx = startX + i * 20;
                IRecipeSlotBuilder slot = builder.addSlot(RecipeIngredientRole.INPUT, sx + 1, slotY + 1);
                List<ItemStack> stacks = buildRequirementStacks(req);
                if (!stacks.isEmpty()) {
                    slot.addItemStacks(stacks);
                } else {
                    slot.addIngredients(req.ingredient());
                }
                if (req.count() > 64 || !ShopTextUtil.isEmpty(req.label())) {
                    slot.addTooltipCallback((view, tooltip) -> {
                        if (!ShopTextUtil.isEmpty(req.label())) {
                            tooltip.add(Component.translatable("nekoshop.jei.tag_input", req.label())
                                    .withStyle(ChatFormatting.AQUA));
                        }
                        if (req.count() > 64) {
                            tooltip.add(Component.translatable("nekoshop.jei.exact_count", req.count())
                                    .withStyle(ChatFormatting.YELLOW));
                        }
                    });
                }
            }
            // Extra hidden inputs beyond 3 still remain searchable with U!
            for (int i = visible; i < inputs.size(); i++) {
                ItemRequirement req = inputs.get(i);
                builder.addInvisibleIngredients(RecipeIngredientRole.INPUT).addIngredients(req.ingredient());
            }
        }

        // Place item outputs on the right side (x in [96..160])
        if (!outputs.isEmpty()) {
            int visible = Math.min(outputs.size(), MAX_SLOTS_PER_SIDE);
            int totalW = visible * 18 + (visible - 1) * 2;
            int startX = 96 + (64 - totalW) / 2;
            int slotY = hasCurOut ? 20 : 25;

            for (int i = 0; i < visible; i++) {
                ShopOffer.ItemReward rew = outputs.get(i);
                int sx = startX + i * 20;
                IRecipeSlotBuilder slot = builder.addSlot(RecipeIngredientRole.OUTPUT, sx + 1, slotY + 1);
                slot.addItemStack(rew.getDisplayStack());
                if (rew.count() > 64) {
                    slot.addTooltipCallback((view, tooltip) ->
                            tooltip.add(Component.translatable("nekoshop.jei.exact_count", rew.count())
                                    .withStyle(ChatFormatting.YELLOW)));
                }
            }
            // Extra hidden outputs beyond 3 still remain searchable with R!
            for (int i = visible; i < outputs.size(); i++) {
                builder.addInvisibleIngredients(RecipeIngredientRole.OUTPUT).addItemStack(outputs.get(i).getDisplayStack());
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

    @Override
    public void draw(ShopOffer offer, IRecipeSlotsView recipeSlotsView, GuiGraphics graphics, double mouseX, double mouseY) {
        Font font = Minecraft.getInstance().font;
        OfferGroup group = offer.groupId() != null ? ShopDataManager.get().getGroup(offer.groupId()) : null;
        ShopCategory category = ShopDataManager.get().getCategory(offer.categoryId());

        // Outer frame & glass background
        int borderCol = group != null ? (0xCC000000 | (group.highlightColor() & 0x00FFFFFF)) : COL_BORDER;
        graphics.fill(0, 0, WIDTH, HEIGHT, borderCol);
        graphics.fill(1, 1, WIDTH - 1, HEIGHT - 1, COL_BG);

        // Header bar (y=1..16)
        graphics.fill(1, 1, WIDTH - 1, 16, COL_HEADER_BG);
        graphics.fill(1, 16, WIDTH - 1, 17, COL_DIVIDER);

        // Left group accent stripe if offer belongs to a shared-quota group
        if (group != null) {
            int stripeCol = 0xFF000000 | (group.highlightColor() & 0x00FFFFFF);
            graphics.fill(1, 1, 3, HEIGHT - 1, stripeCol);
        }

        // Trade type pill
        String typeKey = switch (offer.type()) {
            case BUY -> "nekoshop.jei.type_buy";
            case SELL -> "nekoshop.jei.type_sell";
            case BARTER -> "nekoshop.jei.type_barter";
            case MIXED -> "nekoshop.jei.type_mixed";
        };
        int typeBg = switch (offer.type()) {
            case BUY -> 0x99302612;
            case SELL -> 0x99123020;
            case BARTER -> 0x99122A33;
            case MIXED -> 0x992A1836;
        };
        int typeFg = switch (offer.type()) {
            case BUY -> COL_GOLD;
            case SELL -> COL_GREEN;
            case BARTER -> COL_AQUA;
            case MIXED -> COL_PURPLE;
        };
        String typeLabel = Component.translatable(typeKey).getString();
        int badgeW = font.width(typeLabel) + 6;
        int badgeX = group != null ? 5 : 4;
        graphics.fill(badgeX, 3, badgeX + badgeW, 14, typeBg);
        graphics.drawString(font, typeLabel, badgeX + 3, 5, typeFg, false);

        // Right-aligned category name
        int titleRightLimit = WIDTH - 4;
        if (category != null) {
            String catRaw = ChatFormatting.stripFormatting(category.getLocalizedName());
            if (catRaw == null) catRaw = category.id().getPath();
            String catClip = font.width(catRaw) > 46 ? font.plainSubstrByWidth(catRaw, 40) + ".." : catRaw;
            int cw = font.width(catClip);
            graphics.drawString(font, catClip, WIDTH - 4 - cw, 5, COL_TEXT_DIM, false);
            titleRightLimit = WIDTH - 8 - cw;
        }

        // Offer title (preserves Component color & § codes)
        int titleX = badgeX + badgeW + 4;
        int maxTitleW = Math.max(20, titleRightLimit - titleX);
        Component titleComp = offer.getResolvedTitleComponent();
        FormattedCharSequence clippedTitle = font.width(titleComp) > maxTitleW
                ? Language.getInstance().getVisualOrder(FormattedText.composite(
                        font.substrByWidth(titleComp, Math.max(4, maxTitleW - font.width(".."))),
                        FormattedText.of("..")))
                : titleComp.getVisualOrderText();
        graphics.drawString(font, clippedTitle, titleX, 5, COL_TEXT_MAIN, true);

        // Middle area: slot boxes + currency badges
        boolean hasCurIn = offer.currencyInput() > 0L;
        boolean hasCurOut = offer.currencyOutput() > 0L;

        // Input slots backdrop
        if (!offer.itemInputs().isEmpty()) {
            int visible = Math.min(offer.itemInputs().size(), MAX_SLOTS_PER_SIDE);
            int totalW = visible * 18 + (visible - 1) * 2;
            int startX = 6 + (64 - totalW) / 2;
            int slotY = hasCurIn ? 20 : 25;
            for (int i = 0; i < visible; i++) {
                drawSlotBox(graphics, startX + i * 20, slotY);
            }
        }
        if (hasCurIn) {
            int curY = offer.itemInputs().isEmpty() ? 27 : 40;
            int curH = offer.itemInputs().isEmpty() ? 14 : 11;
            drawCurrencyPill(graphics, font, 8, curY, 60, curH,
                    NekoShopConfig.formatCurrency(offer.currencyInput()),
                    0x882A2210, 0xAAFFD54F, COL_GOLD);
        }

        // Center arrow
        drawArrow(graphics, 74, 30, offer.rules().requireUnlock() ? 0xFFE0A8FF : 0xFF9EB0C9);

        // Output slots backdrop
        if (!offer.itemOutputs().isEmpty()) {
            int visible = Math.min(offer.itemOutputs().size(), MAX_SLOTS_PER_SIDE);
            int totalW = visible * 18 + (visible - 1) * 2;
            int startX = 96 + (64 - totalW) / 2;
            int slotY = hasCurOut ? 20 : 25;
            for (int i = 0; i < visible; i++) {
                drawSlotBox(graphics, startX + i * 20, slotY);
            }
        }
        if (hasCurOut) {
            int curY = offer.itemOutputs().isEmpty() ? 27 : 40;
            int curH = offer.itemOutputs().isEmpty() ? 14 : 11;
            drawCurrencyPill(graphics, font, 98, curY, 60, curH,
                    "+" + NekoShopConfig.formatCurrency(offer.currencyOutput()),
                    0x88122B1E, 0xAA55FF77, COL_GREEN);
        }

        // Footer bar (y=53..67)
        graphics.fill(1, 53, WIDTH - 1, 54, COL_DIVIDER);
        graphics.fill(1, 54, WIDTH - 1, HEIGHT - 1, COL_FOOTER_BG);

        String summary = buildFooterSummary(offer, group);
        int footX = group != null ? 5 : 4;
        int maxFootW = WIDTH - footX - 4;
        String clippedFoot = font.width(summary) > maxFootW
                ? font.plainSubstrByWidth(summary, Math.max(10, maxFootW - font.width(".."))) + ".."
                : summary;
        int footColor = offer.rules().requireUnlock() ? 0xFFFFB07C : COL_TEXT_DIM;
        graphics.drawString(font, clippedFoot, footX, 57, footColor, false);
    }

    private void drawSlotBox(GuiGraphics graphics, int x, int y) {
        graphics.fill(x, y, x + 18, y + 18, COL_SLOT_BORDER);
        graphics.fill(x + 1, y + 1, x + 17, y + 17, COL_SLOT_BG);
    }

    private void drawCurrencyPill(GuiGraphics graphics, Font font, int x, int y, int w, int h,
                                  String text, int bg, int border, int textColor) {
        graphics.fill(x, y, x + w, y + h, border);
        graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, bg);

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
        int availW = w - 15;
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
        // Shaft
        graphics.fill(x, y + 3, x + 13, y + 5, color);
        // Arrowhead
        graphics.fill(x + 11, y + 1, x + 13, y + 7, color);
        graphics.fill(x + 13, y + 2, x + 15, y + 6, color);
        graphics.fill(x + 15, y + 3, x + 17, y + 5, color);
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

    @Override
    @SuppressWarnings("removal")
    public List<Component> getTooltipStrings(ShopOffer offer, IRecipeSlotsView recipeSlotsView, double mouseX, double mouseY) {
        // Show rich offer details when hovering header, footer, arrow, or currency pills (outside item slots)
        boolean inHeader = mouseY >= 1 && mouseY <= 16;
        boolean inFooter = mouseY >= 53 && mouseY <= HEIGHT - 1;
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
}
