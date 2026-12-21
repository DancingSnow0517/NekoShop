package cn.dancingsnow.nekoshop.ui;

import cn.dancingsnow.nekoshop.NekoShop;
import cn.dancingsnow.nekoshop.config.NekoShopConfig;
import cn.dancingsnow.nekoshop.data.ItemRequirement;
import cn.dancingsnow.nekoshop.data.OfferGroup;
import cn.dancingsnow.nekoshop.data.OfferRules;
import cn.dancingsnow.nekoshop.data.ShopDataManager;
import cn.dancingsnow.nekoshop.data.ShopOffer;
import cn.dancingsnow.nekoshop.data.ShopTextUtil;
import cn.dancingsnow.nekoshop.economy.AccountType;
import cn.dancingsnow.nekoshop.economy.ShopService;
import com.lowdragmc.lowdraglib.gui.util.DrawerHelper;
import com.lowdragmc.lowdraglib.gui.widget.TextFieldWidget;
import com.lowdragmc.lowdraglib.gui.widget.WidgetGroup;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.lwjgl.glfw.GLFW;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * SDM-style secondary trade confirmation & quantity-selector modal.
 * Features live price-scaling totals, multi-item input/output previews with vanilla tooltips,
 * Min / -10 / -1 / numeric input / +1 / +10 / Max controls, a smooth SDF quantity slider,
 * mouse-wheel stepping, and Enter/Esc keyboard shortcuts.
 */
public final class TradeModalWidget extends WidgetGroup {
    private static final int MODAL_W = 248;
    private static final int MODAL_H = 186;

    private static final ResourceLocation STAR_TEX = ResourceLocation.fromNamespaceAndPath(NekoShop.MOD_ID, "textures/gui/star_gold.png");

    // Local coordinates inside ModalPanel (248 x 186)
    private static final int ICON_X = 10, ICON_Y = 9, ICON_S = 24;
    private static final int FAV_X = 207, FAV_Y = 7, FAV_S = 14;
    private static final int CLOSE_X = 224, CLOSE_Y = 7, CLOSE_S = 14;

    private static final int REQ_X = 10, REQ_Y = 43, REQ_W = 106, REQ_H = 46;
    private static final int GIVE_X = 132, GIVE_Y = 43, GIVE_W = 106, GIVE_H = 46;

    private static final int KV_Y = 93, KV_H = 14;
    private static final int KV_LEFT_X = 10, KV_W = 112;
    private static final int KV_RIGHT_X = 126;

    private static final int BTN_ROW_Y = 112, BTN_ROW_H = 16;
    private static final int MIN_X = 10, MIN_W = 24;
    private static final int M10_X = 36, M10_W = 24;
    private static final int M1_X = 62, M1_W = 20;
    private static final int INP_X = 86, INP_W = 76;
    private static final int P1_X = 166, P1_W = 20;
    private static final int P10_X = 188, P10_W = 24;
    private static final int MAX_X = 214, MAX_W = 24;

    private static final int SLIDER_X = 10, SLIDER_Y = 133, SLIDER_W = 184, SLIDER_H = 14;
    private static final int TRACK_Y = 137, TRACK_H = 6;

    private static final int FOOTER_Y = 157, FOOTER_H = 20;
    private static final int ACC_X = 10, ACC_W = 100;
    private static final int CANCEL_X = 114, CANCEL_W = 46;
    private static final int CONFIRM_X = 164, CONFIRM_W = 74;

    public interface Host {
        Player getPlayer();

        @Nullable
        ShopService.OfferRuntimeState getOfferState(ResourceLocation offerId);

        boolean isFavorite(ResourceLocation offerId);

        AccountType getActiveAccount();

        boolean hasTeam();

        String getTeamName();

        long getActiveBalance();

        void executeOffer(ResourceLocation offerId, int quantity);

        void toggleFavorite(ResourceLocation offerId);

        void onTradeModalClosed();
    }

    private final Host host;
    private final int rootWidth;
    private final int rootHeight;
    private final ModalPanel panel;
    private final TextFieldWidget quantityField;

    @Nullable
    private ResourceLocation offerId;
    private int quantity = 1;
    private boolean syncingField = false;

    public TradeModalWidget(Host host, int rootWidth, int rootHeight) {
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

        this.quantityField = new TextFieldWidget(INP_X + 5, BTN_ROW_Y + 3, INP_W - 10, 10,
                () -> String.valueOf(quantity),
                this::onQuantityFieldEdited);
        this.quantityField.setClientSideWidget();
        this.quantityField.setBordered(false);
        this.quantityField.setTextColor(ShopUiDraw.COL_TEXT_MAIN);
        this.quantityField.setNumbersOnly(1L, 999999L);
        this.panel.addWidget(this.quantityField);
    }

    public boolean isOpen() {
        return offerId != null && isVisible();
    }

    public void applyTheme() {
        setBackground(ShopUiDraw.roundFill(ShopUiDraw.modalBackdrop(), ShopUiDraw.rShell()));
    }

    public boolean open(ResourceLocation targetOfferId) {
        ShopOffer offer = ShopDataManager.get().getOffer(targetOfferId);
        if (offer == null || !offer.enabled()) {
            return false;
        }
        this.offerId = targetOfferId;
        this.quantity = 1;
        this.panel.resetToCenter();
        this.panel.stopAllDragging();
        applyTheme();
        setVisible(true);
        setActive(true);
        syncFieldFromQuantity();
        updateFieldEditability(offer);
        return true;
    }

    public void close() {
        if (!isOpen() && offerId == null) {
            return;
        }
        this.offerId = null;
        this.panel.stopAllDragging();
        this.quantityField.setFocus(false);
        setVisible(false);
        setActive(false);
        host.onTradeModalClosed();
    }

    public void refreshFromHost() {
        if (!isOpen() || offerId == null) {
            return;
        }
        ShopOffer offer = ShopDataManager.get().getOffer(offerId);
        if (offer == null || !offer.enabled()) {
            close();
            return;
        }
        ShopService.OfferRuntimeState st = host.getOfferState(offer.id());
        int hardMax = getHardMaxQuantity(offer, st);
        if (quantity > hardMax) {
            setQuantity(hardMax, true);
        } else if (quantity < 1) {
            setQuantity(1, true);
        }
        updateFieldEditability(offer);
    }

    private void updateFieldEditability(ShopOffer offer) {
        boolean bulk = offer.rules().allowBulk();
        quantityField.setVisible(isOpen());
        quantityField.setActive(isOpen() && bulk);
        if (!bulk) {
            quantityField.setFocus(false);
        }
    }

    private void onQuantityFieldEdited(String raw) {
        if (syncingField || offerId == null) {
            return;
        }
        ShopOffer offer = ShopDataManager.get().getOffer(offerId);
        if (offer == null) {
            return;
        }
        ShopService.OfferRuntimeState st = host.getOfferState(offer.id());
        int hardMax = getHardMaxQuantity(offer, st);
        if (raw == null || raw.isBlank()) {
            quantity = 1;
            return;
        }
        try {
            long parsed = Long.parseLong(raw.trim());
            int clamped = (int) Math.max(1L, Math.min(hardMax, parsed));
            quantity = clamped;
            if (clamped != parsed) {
                syncFieldFromQuantity();
            }
        } catch (NumberFormatException ignored) {
            quantity = 1;
        }
    }

    private void setQuantity(int next, boolean updateTextField) {
        ShopOffer offer = offerId != null ? ShopDataManager.get().getOffer(offerId) : null;
        int hardMax = offer != null ? getHardMaxQuantity(offer, host.getOfferState(offer.id())) : 1;
        int clamped = Math.max(1, Math.min(hardMax, next));
        this.quantity = clamped;
        if (updateTextField) {
            syncFieldFromQuantity();
        }
    }

    private void syncFieldFromQuantity() {
        syncingField = true;
        try {
            quantityField.setCurrentString(String.valueOf(quantity));
        } finally {
            syncingField = false;
        }
    }

    private int getHardMaxQuantity(ShopOffer offer, @Nullable ShopService.OfferRuntimeState st) {
        if (!offer.rules().allowBulk()) {
            return 1;
        }
        int max = Math.max(1, offer.rules().maxPerTransaction());
        if (st != null && st.hasLimit()) {
            max = Math.min(max, Math.max(1, st.remainingUses()));
        }
        return Math.max(1, max);
    }

    private int getScalingUsedCount(@Nullable ShopService.OfferRuntimeState st) {
        if (st == null) {
            return 0;
        }
        if (st.hasOfferLimit()) {
            return st.usedCount();
        }
        return st.hasGroupLimit() ? st.groupUsedCount() : st.usedCount();
    }

    private int getMaxAffordableQuantity(ShopOffer offer, @Nullable ShopService.OfferRuntimeState st) {
        int hardMax = getHardMaxQuantity(offer, st);
        if (st != null && (!st.unlocked() || !st.accountAllowed() || st.isSoldOut() || st.effectiveCooldownRemainingSec() > 0L)) {
            return 0;
        }
        int max = hardMax;
        for (ItemRequirement req : offer.itemInputs()) {
            int have = ShopService.countMatchingItems(host.getPlayer().getInventory(), req);
            max = Math.min(max, have / Math.max(1, req.count()));
        }
        if (offer.currencyInput() > 0L) {
            int used = getScalingUsedCount(st);
            long bal = host.getActiveBalance();
            int payable = 0;
            long running = 0L;
            for (int i = 0; i < max; i++) {
                long step = offer.rules().priceScaling().computeSingleCost(offer.currencyInput(), used + i);
                if (running > Long.MAX_VALUE - step || running + step > bal) {
                    break;
                }
                running += step;
                payable++;
            }
            max = Math.min(max, payable);
        }
        return Math.max(0, max);
    }

    private long computeTotalCurrencyCost(ShopOffer offer, @Nullable ShopService.OfferRuntimeState st, int qty) {
        if (offer.currencyInput() <= 0L) {
            return 0L;
        }
        try {
            return offer.rules().priceScaling().computeTotalCost(offer.currencyInput(), getScalingUsedCount(st), qty);
        } catch (ArithmeticException ex) {
            return Long.MAX_VALUE;
        }
    }

    private long computeTotalCurrencyOutput(ShopOffer offer, int qty) {
        if (offer.currencyOutput() <= 0L) {
            return 0L;
        }
        try {
            return Math.multiplyExact(offer.currencyOutput(), (long) qty);
        } catch (ArithmeticException ex) {
            return NekoShopConfig.getMaxBalance();
        }
    }

    @Nullable
    private Component getBlockingReason(ShopOffer offer, @Nullable ShopService.OfferRuntimeState st, int qty) {
        if (st != null) {
            if (!st.unlocked()) {
                return !ShopTextUtil.isEmpty(offer.rules().lockHint())
                        ? offer.rules().lockHint()
                        : Component.translatable(st.lockReasonKey());
            }
            if (!st.accountAllowed()) {
                return offer.rules().accountPolicy() == OfferRules.AccountPolicy.TEAM_ONLY
                        ? Component.translatable("nekoshop.msg.team_account_required")
                        : Component.translatable("nekoshop.msg.personal_account_required");
            }
            if (st.effectiveCooldownRemainingSec() > 0L) {
                return Component.translatable("nekoshop.tooltip.cooldown_active",
                        ShopUiDraw.formatDuration(st.effectiveCooldownRemainingSec()));
            }
            if (st.isSoldOut()) {
                return Component.translatable("nekoshop.ui.sold_out_short");
            }
            if (st.hasLimit() && qty > st.remainingUses()) {
                return Component.translatable("nekoshop.msg.limit_reached", st.remainingUses());
            }
        }
        long totalCost = computeTotalCurrencyCost(offer, st, qty);
        if (totalCost == Long.MAX_VALUE) {
            return Component.translatable("nekoshop.msg.amount_overflow");
        }
        if (totalCost > 0L && host.getActiveBalance() < totalCost) {
            return Component.translatable("nekoshop.msg.insufficient_balance",
                    NekoShopConfig.formatCurrency(totalCost));
        }
        for (ItemRequirement req : offer.itemInputs()) {
            long needed = (long) req.count() * qty;
            int have = ShopService.countMatchingItems(host.getPlayer().getInventory(), req);
            if (have < needed) {
                return Component.translatable("nekoshop.msg.insufficient_items", req.getDisplayName());
            }
        }
        return null;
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
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            ShopOffer offer = offerId != null ? ShopDataManager.get().getOffer(offerId) : null;
            if (offer != null) {
                ShopService.OfferRuntimeState st = host.getOfferState(offer.id());
                if (getBlockingReason(offer, st, quantity) == null) {
                    playButtonClickSound();
                    host.executeOffer(offer.id(), quantity);
                }
            }
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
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

    @Override
    @OnlyIn(Dist.CLIENT)
    public boolean mouseWheelMove(double mouseX, double mouseY, double wheelDelta) {
        if (!isOpen()) {
            return false;
        }
        if (panel.isMouseOverElement(mouseX, mouseY) && offerId != null) {
            ShopOffer offer = ShopDataManager.get().getOffer(offerId);
            if (offer != null && offer.rules().allowBulk()) {
                int step = Screen.hasShiftDown() ? 10 : 1;
                int delta = wheelDelta > 0 ? step : -step;
                setQuantity(quantity + delta, true);
                return true;
            }
        }
        return true;
    }

    private static ItemStack getCyclingRequirementStack(ItemRequirement req) {
        ItemStack[] items = req.ingredient().getItems();
        if (items.length == 0) {
            return req.getDisplayStack();
        }
        int idx = (int) ((System.currentTimeMillis() / 1000L) % items.length);
        return items[idx].copyWithCount(1);
    }

    private static String formatCompactCount(long count) {
        return NekoShopConfig.formatCompactNumber(count);
    }

    private record ItemChipHit(int x, int y, int w, int h, ItemStack stack, List<Component> tooltip) {
        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private final class ModalPanel extends WidgetGroup {
        private boolean draggingPanel = false;
        private boolean draggingSlider = false;
        private double dragAccumX = 0.0;
        private double dragAccumY = 0.0;
        private final List<ItemChipHit> hoverChips = new ArrayList<>();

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
            draggingPanel = false;
            draggingSlider = false;
            dragAccumX = 0.0;
            dragAccumY = 0.0;
        }

        private boolean inRect(double mx, double my, int lx, int ly, int lw, int lh) {
            int x = getPositionX() + lx;
            int y = getPositionY() + ly;
            return mx >= x && mx < x + lw && my >= y && my < y + lh;
        }

        private void updateQuantityFromSlider(double mouseX, ShopOffer offer, @Nullable ShopService.OfferRuntimeState st) {
            int hardMax = getHardMaxQuantity(offer, st);
            if (hardMax <= 1) {
                setQuantity(1, true);
                return;
            }
            int trackLeft = getPositionX() + SLIDER_X + 4;
            int trackSpan = Math.max(1, SLIDER_W - 8);
            double ratio = Math.max(0.0, Math.min(1.0, (mouseX - trackLeft) / trackSpan));
            int next = 1 + (int) Math.round(ratio * (hardMax - 1));
            setQuantity(next, true);
        }

        @Override
        @OnlyIn(Dist.CLIENT)
        public void drawInBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
            hoverChips.clear();
            ShopOffer offer = offerId != null ? ShopDataManager.get().getOffer(offerId) : null;
            if (offer == null) {
                return;
            }
            ShopService.OfferRuntimeState st = host.getOfferState(offer.id());
            Font font = Minecraft.getInstance().font;

            int px = getPositionX();
            int py = getPositionY();
            int pw = getSizeWidth();
            int ph = getSizeHeight();

            // Subtle layered drop shadow + translucent frosted glass modal card
            float rModal = ShopUiDraw.rModal();
            ShopUiDraw.drawRoundFill(graphics, px - 4, py - 1, pw + 8, ph + 8, rModal > 0 ? rModal + 3.0F : 0.0F, 0x22000000);
            ShopUiDraw.drawRoundFill(graphics, px - 2, py, pw + 4, ph + 4, rModal > 0 ? rModal + 1.5F : 0.0F, 0x2C000000);
            ShopUiDraw.drawRoundPanel(graphics, px, py, pw, ph, rModal, ShopUiDraw.modalBg(), ShopUiDraw.modalBorder());
            ShopUiDraw.drawTopHighlight(graphics, px, py, pw, rModal, 0x1AFFFFFF);

            // ===== 1. HEADER =====
            boolean fav = host.isFavorite(offer.id());
            ItemStack primaryStack = offer.getPrimaryIconStack();
            boolean iconHover = inRect(mouseX, mouseY, ICON_X, ICON_Y, ICON_S, ICON_S);
            ShopUiDraw.drawRoundPanel(graphics, px + ICON_X, py + ICON_Y, ICON_S, ICON_S, ShopUiDraw.rCard(),
                    iconHover ? ShopUiDraw.cardHoverBg() : ShopUiDraw.cardReadyBg(),
                    iconHover ? ShopUiDraw.accentWithAlpha(0xAA) : ShopUiDraw.panelBorder());
            if (!primaryStack.isEmpty()) {
                PoseStack pose = graphics.pose();
                pose.pushPose();
                pose.translate(px + ICON_X + 4, py + ICON_Y + 4, -200.0F);
                DrawerHelper.drawItemStack(graphics, primaryStack.copyWithCount(1), 0, 0, -1, "");
                pose.popPose();
            }

            // Trade type pill badge
            Component typeBadge = getOfferTypeLabel(offer.type());
            int typeColor = getOfferTypeColor(offer.type());
            int badgeW = font.width(typeBadge) + 10;
            int badgeX = px + FAV_X - 4 - badgeW;
            int badgeY = py + 8;
            ShopUiDraw.drawRoundPanel(graphics, badgeX, badgeY, badgeW, 13, ShopUiDraw.scaleRadius(6.5F),
                    (0x32 << 24) | (typeColor & 0x00FFFFFF),
                    (0x88 << 24) | (typeColor & 0x00FFFFFF));
            graphics.drawCenteredString(font, typeBadge, badgeX + badgeW / 2, badgeY + 2, typeColor);

            // Favorite star button
            boolean favHover = inRect(mouseX, mouseY, FAV_X, FAV_Y, FAV_S, FAV_S);
            ShopUiDraw.drawRoundPanel(graphics, px + FAV_X, py + FAV_Y, FAV_S, FAV_S, ShopUiDraw.rBtnSm(),
                    fav ? 0x682D2512 : (favHover ? ShopUiDraw.cardHoverBg() : ShopUiDraw.btnBg()),
                    fav ? 0xCCFFD54F : (favHover ? 0x88FFD54F : ShopUiDraw.btnBorder()));
            if (fav) {
                graphics.blit(STAR_TEX, px + FAV_X + 4, py + FAV_Y + 4, 0, 0, 7, 7, 7, 7);
            } else {
                graphics.drawCenteredString(font, "☆", px + FAV_X + 7, py + FAV_Y + 3,
                        favHover ? ShopUiDraw.COL_GOLD : ShopUiDraw.COL_TEXT_DIM);
            }

            // Close button
            boolean closeHover = inRect(mouseX, mouseY, CLOSE_X, CLOSE_Y, CLOSE_S, CLOSE_S);
            ShopUiDraw.drawRoundPanel(graphics, px + CLOSE_X, py + CLOSE_Y, CLOSE_S, CLOSE_S, ShopUiDraw.rBtnSm(),
                    closeHover ? 0x8A421D26 : 0x622A161D,
                    closeHover ? 0xEEFF8080 : 0xAAFF6B6B);
            ShopUiDraw.drawCloseIcon(graphics, px + CLOSE_X, py + CLOSE_Y, CLOSE_S, CLOSE_S,
                    closeHover ? 0xFFFFD0D0 : 0xFFFFA8A8);

            // Title & subtitle
            int titleX = px + 39;
            int titleMaxW = Math.max(24, badgeX - titleX - 4);
            graphics.drawString(font, ShopUiDraw.clipText(font, offer.getResolvedTitleComponent(), titleMaxW),
                    titleX, py + 10, ShopUiDraw.COL_TEXT_MAIN, true);

            Component subtitle = buildSubtitle(offer);
            if (!ShopTextUtil.isEmpty(subtitle)) {
                graphics.drawString(font, ShopUiDraw.clipText(font, subtitle, 198),
                        titleX, py + 25, ShopUiDraw.COL_TEXT_DIM, false);
            }

            graphics.fill(px + 10, py + 38, px + pw - 10, py + 39, draggingPanel ? ShopUiDraw.accentWithAlpha(0x88) : ShopUiDraw.COL_DIVIDER);

            // ===== 2. LIVE EXCHANGE PREVIEW (REQUIRES -> GIVES) =====
            Component blockingReason = getBlockingReason(offer, st, quantity);
            boolean canExecute = blockingReason == null;
            long totalCost = computeTotalCurrencyCost(offer, st, quantity);
            long totalGain = computeTotalCurrencyOutput(offer, quantity);
            boolean scaled = offer.rules().priceScaling().mode() != OfferRules.ScalingMode.NONE
                    && (getScalingUsedCount(st) > 0 || quantity > 1);

            drawRequiresCard(graphics, font, offer, st, px, py, totalCost, scaled, mouseX, mouseY);

            // Center arrow
            graphics.drawCenteredString(font, "→", px + 124, py + 62,
                    canExecute ? ShopUiDraw.accent() : 0xFF707B90);

            drawGivesCard(graphics, font, offer, px, py, totalGain, mouseX, mouseY);

            // Paired SDM1-Modern key-value info pills (y=93..107)
            drawPairedInfoPills(graphics, font, offer, st, blockingReason, px, py);

            // ===== 3. QUANTITY CONTROLS =====
            boolean bulk = offer.rules().allowBulk();
            int hardMax = getHardMaxQuantity(offer, st);
            int maxAfford = getMaxAffordableQuantity(offer, st);

            drawQtyButton(graphics, font, px + MIN_X, py + BTN_ROW_Y, MIN_W, BTN_ROW_H, "Min",
                    bulk && quantity > 1, inRect(mouseX, mouseY, MIN_X, BTN_ROW_Y, MIN_W, BTN_ROW_H), false);
            drawQtyButton(graphics, font, px + M10_X, py + BTN_ROW_Y, M10_W, BTN_ROW_H, "-10",
                    bulk && quantity > 1, inRect(mouseX, mouseY, M10_X, BTN_ROW_Y, M10_W, BTN_ROW_H), false);
            drawQtyButton(graphics, font, px + M1_X, py + BTN_ROW_Y, M1_W, BTN_ROW_H, "-1",
                    bulk && quantity > 1, inRect(mouseX, mouseY, M1_X, BTN_ROW_Y, M1_W, BTN_ROW_H), false);

            // Quantity input background
            ShopUiDraw.drawRoundPanel(graphics, px + INP_X, py + BTN_ROW_Y, INP_W, BTN_ROW_H, ShopUiDraw.rBtn(),
                    bulk ? ShopUiDraw.inputBg() : ShopUiDraw.cardDimBg(),
                    quantityField.isFocus() ? ShopUiDraw.inputFocus() : ShopUiDraw.inputBorder());

            drawQtyButton(graphics, font, px + P1_X, py + BTN_ROW_Y, P1_W, BTN_ROW_H, "+1",
                    bulk && quantity < hardMax, inRect(mouseX, mouseY, P1_X, BTN_ROW_Y, P1_W, BTN_ROW_H), false);
            drawQtyButton(graphics, font, px + P10_X, py + BTN_ROW_Y, P10_W, BTN_ROW_H, "+10",
                    bulk && quantity < hardMax, inRect(mouseX, mouseY, P10_X, BTN_ROW_Y, P10_W, BTN_ROW_H), false);
            drawQtyButton(graphics, font, px + MAX_X, py + BTN_ROW_Y, MAX_W, BTN_ROW_H, "Max",
                    bulk && maxAfford > 0 && quantity != maxAfford,
                    inRect(mouseX, mouseY, MAX_X, BTN_ROW_Y, MAX_W, BTN_ROW_H), true);

            // Smooth SDF slider row
            drawQuantitySlider(graphics, font, px, py, bulk, hardMax, mouseX, mouseY);

            // ===== 4. FOOTER ACTION BAR =====
            graphics.fill(px + 10, py + 152, px + pw - 10, py + 153, ShopUiDraw.COL_DIVIDER);

            // Left footer: live total cost / payout key-value pill
            Component totalLbl;
            String totalVal;
            int totalValCol;
            int totalBorder;
            if (offer.currencyInput() > 0L) {
                boolean enoughMoney = totalCost != Long.MAX_VALUE && host.getActiveBalance() >= totalCost;
                totalLbl = Component.translatable("nekoshop.ui.trade_kv_total_cost");
                int maxTotalW = Math.max(24, ACC_W - 14 - Math.min(font.width(totalLbl), ACC_W / 2));
                totalVal = totalCost == Long.MAX_VALUE ? "∞" : ShopUiDraw.formatCurrencyToFit(font, totalCost, maxTotalW, 1.0F);
                totalValCol = enoughMoney ? ShopUiDraw.COL_GOLD : 0xFFFF7A7A;
                totalBorder = enoughMoney ? 0x58FFD54F : ShopUiDraw.COL_DANGER_BORDER;
            } else if (offer.currencyOutput() > 0L) {
                totalLbl = Component.translatable("nekoshop.ui.trade_kv_total_gain");
                int maxTotalW = Math.max(24, ACC_W - 14 - Math.min(font.width(totalLbl), ACC_W / 2));
                totalVal = ShopUiDraw.formatCurrencyToFit(font, totalGain, "+", "", maxTotalW, 1.0F);
                totalValCol = 0xFF7CFC9A;
                totalBorder = 0x5855FF88;
            } else {
                totalLbl = Component.translatable("nekoshop.ui.trade_kv_qty");
                totalVal = "×" + quantity;
                totalValCol = ShopUiDraw.accent();
                totalBorder = ShopUiDraw.accentWithAlpha(0x58);
            }
            ShopUiDraw.drawKeyValuePill(graphics, font, px + ACC_X, py + FOOTER_Y, ACC_W, FOOTER_H,
                    totalLbl, totalVal, totalValCol, totalBorder);

            // Cancel button
            boolean cancelHover = inRect(mouseX, mouseY, CANCEL_X, FOOTER_Y, CANCEL_W, FOOTER_H);
            ShopUiDraw.drawRoundPanel(graphics, px + CANCEL_X, py + FOOTER_Y, CANCEL_W, FOOTER_H, ShopUiDraw.rBtn(),
                    cancelHover ? ShopUiDraw.cardHoverBg() : ShopUiDraw.btnBg(),
                    cancelHover ? 0x998DA0BD : ShopUiDraw.btnBorder());
            ShopUiDraw.drawTopHighlight(graphics, px + CANCEL_X, py + FOOTER_Y, CANCEL_W, ShopUiDraw.rBtn(), ShopUiDraw.COL_TOP_HIGHLIGHT);
            graphics.drawCenteredString(font, Component.translatable("nekoshop.ui.trade_cancel"),
                    px + CANCEL_X + CANCEL_W / 2, py + FOOTER_Y + 6, ShopUiDraw.COL_TEXT_MAIN);

            // SDM2 Solid high-contrast CTA confirm button
            boolean confirmHover = canExecute && inRect(mouseX, mouseY, CONFIRM_X, FOOTER_Y, CONFIRM_W, FOOTER_H);
            if (!canExecute) {
                ShopUiDraw.drawRoundPanel(graphics, px + CONFIRM_X, py + FOOTER_Y, CONFIRM_W, FOOTER_H, ShopUiDraw.rBtn(),
                        ShopUiDraw.cardDimBg(), 0x44647084);
                graphics.drawCenteredString(font, getConfirmButtonLabel(offer.type()),
                        px + CONFIRM_X + CONFIRM_W / 2, py + FOOTER_Y + 6, 0xFF707B90);
            } else {
                int baseRgb = getOfferTypeColor(offer.type()) & 0x00FFFFFF;
                int fillRgb = confirmHover ? ShopUiDraw.brightenRgb(baseRgb, 1.12F) : baseRgb;
                int solidFill = 0xFF000000 | fillRgb;
                int borderCol = 0xFF000000 | ShopUiDraw.brightenRgb(baseRgb, 1.25F);
                int inkCol = ShopUiDraw.contrastTextOn(fillRgb);
                ShopUiDraw.drawRoundPanel(graphics, px + CONFIRM_X, py + FOOTER_Y, CONFIRM_W, FOOTER_H, ShopUiDraw.rBtn(),
                        solidFill, borderCol);
                ShopUiDraw.drawTopHighlight(graphics, px + CONFIRM_X, py + FOOTER_Y, CONFIRM_W, ShopUiDraw.rBtn(), ShopUiDraw.COL_CTA_HIGHLIGHT);
                Component confirmLbl = getConfirmButtonLabel(offer.type());
                int textW = font.width(confirmLbl);
                // Crisp non-shadowed dark ink on bright solid CTA (identical to SDM2 TEXT_ON_GOLD)
                graphics.drawString(font, confirmLbl, px + CONFIRM_X + (CONFIRM_W - textW) / 2, py + FOOTER_Y + 6,
                        inkCol, inkCol == 0xFFFFFFFF);
            }

            // Draw child widgets (quantityField) on top of the rounded input box
            super.drawInBackground(graphics, mouseX, mouseY, partialTicks);
        }

        @OnlyIn(Dist.CLIENT)
        private void drawRequiresCard(GuiGraphics graphics, Font font, ShopOffer offer,
                                      @Nullable ShopService.OfferRuntimeState st,
                                      int px, int py, long totalCost, boolean scaled,
                                      int mouseX, int mouseY) {
            boolean enoughMoney = totalCost <= 0L || (totalCost != Long.MAX_VALUE && host.getActiveBalance() >= totalCost);
            boolean enoughItems = true;
            for (ItemRequirement req : offer.itemInputs()) {
                if (ShopService.countMatchingItems(host.getPlayer().getInventory(), req) < (long) req.count() * quantity) {
                    enoughItems = false;
                    break;
                }
            }
            boolean allOk = enoughMoney && enoughItems;

            int x = px + REQ_X;
            int y = py + REQ_Y;
            ShopUiDraw.drawRoundPanel(graphics, x, y, REQ_W, REQ_H, ShopUiDraw.rCard(),
                    ShopUiDraw.panelBg(), allOk ? 0x4455FF88 : ShopUiDraw.COL_DANGER_BORDER);
            ShopUiDraw.drawTopHighlight(graphics, x, y, REQ_W, ShopUiDraw.rCard(), 0x10FFFFFF);

            Component header = Component.translatable("nekoshop.ui.trade_requires", quantity);
            graphics.drawString(font, header, x + 5, y + 4, allOk ? 0xFF7CFC9A : 0xFFFF7A7A, true);

            boolean hasCurrency = offer.currencyInput() > 0L;
            boolean hasItems = !offer.itemInputs().isEmpty();
            int contentY = hasCurrency ? (y + 16) : (y + 15);

            if (hasCurrency) {
                String priceStr = totalCost == Long.MAX_VALUE
                        ? "∞"
                        : ShopUiDraw.formatCurrencyToFit(font, totalCost, "", scaled ? " ↑" : "", REQ_W - 10, 1.0F);
                int col = enoughMoney ? ShopUiDraw.COL_GOLD : 0xFFFF7070;
                int rowY = hasItems ? contentY : (y + 24);
                graphics.drawString(font, font.plainSubstrByWidth(priceStr, REQ_W - 10), x + 5, rowY, col, true);
                contentY += 12;
            }

            if (hasItems) {
                drawInputItemChips(graphics, font, offer.itemInputs(), x + 5, contentY, REQ_W - 10, y + REQ_H - 2, mouseX, mouseY);
            }
        }

        @OnlyIn(Dist.CLIENT)
        private void drawInputItemChips(GuiGraphics graphics, Font font, List<ItemRequirement> inputs,
                                        int startX, int startY, int maxW, int maxBottomY, int mouseX, int mouseY) {
            int cx = startX;
            int cy = startY;
            int chipH = 14;
            int gapY = 1;
            int count = inputs.size();
            for (int i = 0; i < count; i++) {
                ItemRequirement req = inputs.get(i);
                long needed = (long) req.count() * quantity;
                int have = ShopService.countMatchingItems(host.getPlayer().getInventory(), req);
                boolean enough = have >= needed;
                String countTxt = "x" + formatCompactCount(needed);
                int chipW = Math.min(maxW, 16 + font.width(countTxt) + 4);
                boolean isLastRow = (cy + chipH + gapY + chipH > maxBottomY);

                if (cx + chipW > startX + maxW && cx > startX) {
                    if (isLastRow) {
                        drawInputOverflowChip(graphics, font, inputs, i, cx, cy, startX + maxW - cx, chipH, mouseX, mouseY);
                        break;
                    }
                    cx = startX;
                    cy += chipH + gapY;
                    if (cy + chipH > maxBottomY) {
                        break;
                    }
                    isLastRow = (cy + chipH + gapY + chipH > maxBottomY);
                }

                if (isLastRow && i < count - 1) {
                    String ovTxt = "+" + (count - i);
                    int ovW = font.width(ovTxt) + 8;
                    if (cx + chipW + 3 + ovW > startX + maxW) {
                        drawInputOverflowChip(graphics, font, inputs, i, cx, cy, Math.min(ovW, startX + maxW - cx), chipH, mouseX, mouseY);
                        break;
                    }
                }

                ItemStack stack = getCyclingRequirementStack(req);
                boolean hov = mouseX >= cx && mouseX < cx + chipW && mouseY >= cy && mouseY < cy + chipH;
                ShopUiDraw.drawRoundPanel(graphics, cx, cy, chipW, chipH, ShopUiDraw.scaleRadius(3.5F),
                        hov ? ShopUiDraw.cardHoverBg() : ShopUiDraw.cardReadyBg(),
                        enough ? 0x4855FF88 : 0x78FF5555);

                PoseStack pose = graphics.pose();
                pose.pushPose();
                float s = 0.625F; // 10x10 icon
                pose.scale(s, s, 1.0F);
                pose.translate((cx + 2) / s, (cy + 2) / s, -200.0F);
                DrawerHelper.drawItemStack(graphics, stack, 0, 0, -1, "");
                pose.popPose();

                graphics.drawString(font, countTxt, cx + 14, cy + 3, enough ? 0xFFDFFCE8 : 0xFFFF8888, true);

                List<Component> tip = new ArrayList<>();
                tip.add(req.getDisplayName().copy().withStyle(enough ? ChatFormatting.AQUA : ChatFormatting.RED));
                tip.add(Component.translatable("nekoshop.ui.trade_item_need_have", needed, have)
                        .withStyle(enough ? ChatFormatting.GREEN : ChatFormatting.RED));
                hoverChips.add(new ItemChipHit(cx, cy, chipW, chipH, stack, tip));

                cx += chipW + 3;
            }
        }

        @OnlyIn(Dist.CLIENT)
        private void drawInputOverflowChip(GuiGraphics graphics, Font font, List<ItemRequirement> inputs,
                                           int fromIndex, int x, int y, int availW, int chipH,
                                           int mouseX, int mouseY) {
            int remaining = inputs.size() - fromIndex;
            if (remaining <= 0 || availW < 14) {
                return;
            }
            String txt = "+" + remaining;
            int w = Math.min(availW, font.width(txt) + 8);
            boolean allEnough = true;
            List<Component> tip = new ArrayList<>();
            for (int j = fromIndex; j < inputs.size(); j++) {
                ItemRequirement req = inputs.get(j);
                long needed = (long) req.count() * quantity;
                int have = ShopService.countMatchingItems(host.getPlayer().getInventory(), req);
                boolean ok = have >= needed;
                if (!ok) {
                    allEnough = false;
                }
                tip.add(req.getDisplayName().copy()
                        .append(Component.literal(" ×" + NekoShopConfig.formatNumber(needed)
                                + " (" + NekoShopConfig.formatNumber(have) + ")"))
                        .withStyle(ok ? ChatFormatting.GREEN : ChatFormatting.RED));
            }
            boolean hov = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + chipH;
            ShopUiDraw.drawRoundPanel(graphics, x, y, w, chipH, ShopUiDraw.scaleRadius(3.5F),
                    hov ? ShopUiDraw.cardHoverBg() : ShopUiDraw.cardReadyBg(),
                    allEnough ? 0x4855FF88 : 0x78FF5555);
            graphics.drawCenteredString(font, txt, x + w / 2, y + 3, allEnough ? 0xFFDFFCE8 : 0xFFFF8888);
            hoverChips.add(new ItemChipHit(x, y, w, chipH, ItemStack.EMPTY, tip));
        }

        @OnlyIn(Dist.CLIENT)
        private void drawGivesCard(GuiGraphics graphics, Font font, ShopOffer offer,
                                   int px, int py, long totalGain, int mouseX, int mouseY) {
            int x = px + GIVE_X;
            int y = py + GIVE_Y;
            ShopUiDraw.drawRoundPanel(graphics, x, y, GIVE_W, GIVE_H, ShopUiDraw.rCard(),
                    ShopUiDraw.panelBg(), ShopUiDraw.accentWithAlpha(0x44));
            ShopUiDraw.drawTopHighlight(graphics, x, y, GIVE_W, ShopUiDraw.rCard(), 0x10FFFFFF);

            Component header = Component.translatable("nekoshop.ui.trade_gives", quantity);
            graphics.drawString(font, header, x + 5, y + 4, ShopUiDraw.COL_GOLD, true);

            boolean hasCurrency = offer.currencyOutput() > 0L;
            boolean hasItems = !offer.itemOutputs().isEmpty();
            int contentY = hasCurrency ? (y + 16) : (y + 15);

            if (hasCurrency) {
                String gainStr = ShopUiDraw.formatCurrencyToFit(font, totalGain, "+", "", GIVE_W - 10, 1.0F);
                int rowY = hasItems ? contentY : (y + 24);
                graphics.drawString(font, font.plainSubstrByWidth(gainStr, GIVE_W - 10), x + 5, rowY, 0xFF7CFC9A, true);
                contentY += 12;
            }

            if (hasItems) {
                drawOutputItemChips(graphics, font, offer.itemOutputs(), x + 5, contentY, GIVE_W - 10, y + GIVE_H - 2, mouseX, mouseY);
            }
        }

        @OnlyIn(Dist.CLIENT)
        private void drawOutputItemChips(GuiGraphics graphics, Font font, List<ShopOffer.ItemReward> outputs,
                                         int startX, int startY, int maxW, int maxBottomY, int mouseX, int mouseY) {
            int cx = startX;
            int cy = startY;
            int chipH = 14;
            int gapY = 1;
            int count = outputs.size();
            for (int i = 0; i < count; i++) {
                ShopOffer.ItemReward rew = outputs.get(i);
                long totalCount = (long) rew.count() * quantity;
                String countTxt = "x" + formatCompactCount(totalCount);
                int chipW = Math.min(maxW, 16 + font.width(countTxt) + 4);
                boolean isLastRow = (cy + chipH + gapY + chipH > maxBottomY);

                if (cx + chipW > startX + maxW && cx > startX) {
                    if (isLastRow) {
                        drawOutputOverflowChip(graphics, font, outputs, i, cx, cy, startX + maxW - cx, chipH, mouseX, mouseY);
                        break;
                    }
                    cx = startX;
                    cy += chipH + gapY;
                    if (cy + chipH > maxBottomY) {
                        break;
                    }
                    isLastRow = (cy + chipH + gapY + chipH > maxBottomY);
                }

                if (isLastRow && i < count - 1) {
                    String ovTxt = "+" + (count - i);
                    int ovW = font.width(ovTxt) + 8;
                    if (cx + chipW + 3 + ovW > startX + maxW) {
                        drawOutputOverflowChip(graphics, font, outputs, i, cx, cy, Math.min(ovW, startX + maxW - cx), chipH, mouseX, mouseY);
                        break;
                    }
                }

                ItemStack stack = rew.getDisplayStack();
                boolean hov = mouseX >= cx && mouseX < cx + chipW && mouseY >= cy && mouseY < cy + chipH;
                ShopUiDraw.drawRoundPanel(graphics, cx, cy, chipW, chipH, ShopUiDraw.scaleRadius(3.5F),
                        hov ? ShopUiDraw.cardHoverBg() : ShopUiDraw.cardReadyBg(),
                        hov ? ShopUiDraw.accentWithAlpha(0xAA) : 0x44607898);

                PoseStack pose = graphics.pose();
                pose.pushPose();
                float s = 0.625F;
                pose.scale(s, s, 1.0F);
                pose.translate((cx + 2) / s, (cy + 2) / s, -200.0F);
                DrawerHelper.drawItemStack(graphics, stack.copyWithCount(1), 0, 0, -1, "");
                pose.popPose();

                graphics.drawString(font, countTxt, cx + 14, cy + 3, ShopUiDraw.COL_TEXT_MAIN, true);

                List<Component> tip = new ArrayList<>(DrawerHelper.getItemToolTip(stack));
                tip.add(Component.empty());
                tip.add(Component.translatable("nekoshop.ui.trade_item_receive_total", totalCount)
                        .withStyle(ChatFormatting.GOLD));
                hoverChips.add(new ItemChipHit(cx, cy, chipW, chipH, stack, tip));

                cx += chipW + 3;
            }
        }

        @OnlyIn(Dist.CLIENT)
        private void drawOutputOverflowChip(GuiGraphics graphics, Font font, List<ShopOffer.ItemReward> outputs,
                                            int fromIndex, int x, int y, int availW, int chipH,
                                            int mouseX, int mouseY) {
            int remaining = outputs.size() - fromIndex;
            if (remaining <= 0 || availW < 14) {
                return;
            }
            String txt = "+" + remaining;
            int w = Math.min(availW, font.width(txt) + 8);
            List<Component> tip = new ArrayList<>();
            for (int j = fromIndex; j < outputs.size(); j++) {
                ShopOffer.ItemReward rew = outputs.get(j);
                long totalCount = (long) rew.count() * quantity;
                tip.add(rew.getDisplayStack().getHoverName().copy()
                        .append(Component.literal(" ×" + NekoShopConfig.formatNumber(totalCount)))
                        .withStyle(ChatFormatting.GOLD));
            }
            boolean hov = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + chipH;
            ShopUiDraw.drawRoundPanel(graphics, x, y, w, chipH, ShopUiDraw.scaleRadius(3.5F),
                    hov ? ShopUiDraw.cardHoverBg() : ShopUiDraw.cardReadyBg(),
                    hov ? ShopUiDraw.accentWithAlpha(0xAA) : 0x44607898);
            graphics.drawCenteredString(font, txt, x + w / 2, y + 3, ShopUiDraw.COL_TEXT_MAIN);
            hoverChips.add(new ItemChipHit(x, y, w, chipH, ItemStack.EMPTY, tip));
        }

        @OnlyIn(Dist.CLIENT)
        private void drawPairedInfoPills(GuiGraphics graphics, Font font, ShopOffer offer,
                                         @Nullable ShopService.OfferRuntimeState st,
                                         @Nullable Component blockingReason,
                                         int px, int py) {
            boolean isTeam = host.getActiveAccount() == AccountType.TEAM && host.hasTeam();
            Component balLabel = Component.translatable(isTeam
                    ? "nekoshop.ui.trade_kv_team_bal"
                    : "nekoshop.ui.trade_kv_balance");
            int maxBalW = Math.max(24, KV_W - 14 - Math.min(font.width(balLabel), KV_W / 2));
            String balVal = ShopUiDraw.formatCurrencyToFit(font, host.getActiveBalance(), maxBalW, 1.0F);
            int balCol = isTeam ? ShopUiDraw.accent() : ShopUiDraw.COL_GOLD;
            ShopUiDraw.drawKeyValuePill(graphics, font, px + KV_LEFT_X, py + KV_Y, KV_W, KV_H,
                    balLabel, balVal, balCol, isTeam ? ShopUiDraw.accentWithAlpha(0x48) : 0x48FFD54F);

            // Right pill: blocking reason, quota/reset status, or max affordable
            if (blockingReason != null) {
                ShopUiDraw.drawRoundPanel(graphics, px + KV_RIGHT_X, py + KV_Y, KV_W, KV_H, ShopUiDraw.rBtnSm(),
                        ShopUiDraw.COL_DANGER_BG, ShopUiDraw.COL_DANGER_BORDER);
                graphics.drawString(font, ShopUiDraw.clipText(font, blockingReason, KV_W - 10),
                        px + KV_RIGHT_X + 5, py + KV_Y + 3, 0xFFFF8888, false);
            } else if (st != null && st.hasLimit()) {
                int maxLim = st.hasGroupLimit() && st.groupRemainingUses() <= st.offerRemainingUses()
                        ? st.groupMaxUses() : st.maxUses();
                String limVal = st.remainingUses() + "/" + maxLim;
                ShopUiDraw.drawKeyValuePill(graphics, font, px + KV_RIGHT_X, py + KV_Y, KV_W, KV_H,
                        Component.translatable("nekoshop.ui.trade_kv_limit"), limVal,
                        ShopUiDraw.accent(), ShopUiDraw.accentWithAlpha(0x44));
            } else {
                int maxAff = getMaxAffordableQuantity(offer, st);
                String val = offer.rules().allowBulk() ? ("×" + maxAff) : "×1";
                ShopUiDraw.drawKeyValuePill(graphics, font, px + KV_RIGHT_X, py + KV_Y, KV_W, KV_H,
                        Component.translatable("nekoshop.ui.trade_kv_can_buy"), val,
                        maxAff > 0 ? 0xFF7CFC9A : ShopUiDraw.COL_TEXT_DIM, 0x38D6E2F5);
            }
        }

        @OnlyIn(Dist.CLIENT)
        private void drawQtyButton(GuiGraphics graphics, Font font, int x, int y, int w, int h,
                                   String label, boolean enabled, boolean hovered, boolean accentGold) {
            int bg;
            int border;
            int textCol;
            if (!enabled) {
                bg = ShopUiDraw.cardDimBg();
                border = 0x30505D74;
                textCol = 0xFF667085;
            } else if (accentGold) {
                bg = ShopUiDraw.scaleOpacity(hovered ? 0x78382D16 : 0x54292112);
                border = hovered ? 0xEEFFD54F : 0xAAFFD54F;
                textCol = ShopUiDraw.COL_GOLD;
            } else {
                bg = hovered ? ShopUiDraw.cardHoverBg() : ShopUiDraw.btnBg();
                border = hovered ? ShopUiDraw.accentWithAlpha(0xBB) : ShopUiDraw.btnBorder();
                textCol = hovered ? 0xFFFFFFFF : ShopUiDraw.COL_TEXT_MAIN;
            }
            ShopUiDraw.drawRoundPanel(graphics, x, y, w, h, ShopUiDraw.rBtnSm(), bg, border);
            graphics.drawCenteredString(font, label, x + w / 2, y + (h - 8) / 2, textCol);
        }

        @OnlyIn(Dist.CLIENT)
        private void drawQuantitySlider(GuiGraphics graphics, Font font, int px, int py,
                                        boolean bulk, int hardMax, int mouseX, int mouseY) {
            int trackX = px + SLIDER_X;
            int trackY = py + TRACK_Y;
            int trackW = SLIDER_W;

            float ratio = (!bulk || hardMax <= 1) ? 0.0F : (float) (quantity - 1) / (float) (hardMax - 1);
            boolean sliderHover = bulk && hardMax > 1 && (draggingSlider || inRect(mouseX, mouseY, SLIDER_X, SLIDER_Y, SLIDER_W, SLIDER_H));

            // Rounded pill track
            ShopUiDraw.drawRoundPanel(graphics, trackX, trackY, trackW, TRACK_H, ShopUiDraw.scaleRadius(TRACK_H / 2.0F),
                    ShopUiDraw.inputBg(), sliderHover ? ShopUiDraw.accentWithAlpha(0x66) : 0x38687892);

            // Filled active progress bar
            int thumbCenterX = trackX + 4 + Math.round(ratio * (trackW - 8));
            int filledW = Math.max(TRACK_H, thumbCenterX - trackX + 2);
            if (bulk && hardMax > 1) {
                ShopUiDraw.drawPill(graphics, trackX, trackY, Math.min(trackW, filledW), TRACK_H,
                        ShopUiDraw.accentWithAlpha(draggingSlider ? 0xDD : 0xB4));
            }

            // Glowing circular knob
            int thumbCenterY = trackY + TRACK_H / 2;
            float knobR = sliderHover ? 5.0F : 4.2F;
            if (bulk && hardMax > 1) {
                if (sliderHover) {
                    ShopUiDraw.drawDot(graphics, thumbCenterX, thumbCenterY, knobR + 1.8F, ShopUiDraw.accentWithAlpha(0x40));
                }
                ShopUiDraw.drawDot(graphics, thumbCenterX, thumbCenterY, knobR, 0xFFF2F8FF);
                ShopUiDraw.drawDot(graphics, thumbCenterX, thumbCenterY, knobR - 1.5F, ShopUiDraw.accent());
            } else {
                ShopUiDraw.drawDot(graphics, trackX + 4, thumbCenterY, 3.5F, 0xFF5A6478);
            }

            // Right-side "qty / max" counter
            String counter = quantity + " / " + hardMax;
            int cw = font.width(counter);
            graphics.drawString(font, counter, px + MODAL_W - 10 - cw, py + SLIDER_Y + 3,
                    bulk ? ShopUiDraw.COL_TEXT_MAIN : ShopUiDraw.COL_TEXT_DIM, true);
        }

        @Override
        @OnlyIn(Dist.CLIENT)
        public void drawInForeground(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
            super.drawInForeground(graphics, mouseX, mouseY, partialTicks);
            if (!isOpen() || gui == null || gui.getModularUIGui() == null || offerId == null) {
                return;
            }
            ShopOffer offer = ShopDataManager.get().getOffer(offerId);
            if (offer == null) {
                return;
            }
            ShopService.OfferRuntimeState st = host.getOfferState(offer.id());

            // 1. Header main item icon -> full vanilla item tooltip
            if (inRect(mouseX, mouseY, ICON_X, ICON_Y, ICON_S, ICON_S)) {
                ItemStack stack = offer.getPrimaryIconStack();
                if (!stack.isEmpty()) {
                    gui.getModularUIGui().setHoverTooltip(DrawerHelper.getItemToolTip(stack), stack, null, null);
                    return;
                }
            }
            // 2. Any input/output item chip tooltip
            for (ItemChipHit chip : hoverChips) {
                if (chip.contains(mouseX, mouseY)) {
                    gui.getModularUIGui().setHoverTooltip(chip.tooltip(), chip.stack(), null, null);
                    return;
                }
            }
            // 3. Favorite button tooltip
            if (inRect(mouseX, mouseY, FAV_X, FAV_Y, FAV_S, FAV_S)) {
                gui.getModularUIGui().setHoverTooltip(
                        List.of(Component.translatable("nekoshop.tooltip.ctrl_click_favorite").withStyle(ChatFormatting.GOLD)),
                        ItemStack.EMPTY, null, null);
                return;
            }
            // 4. Max button tooltip
            if (offer.rules().allowBulk() && inRect(mouseX, mouseY, MAX_X, BTN_ROW_Y, MAX_W, BTN_ROW_H)) {
                int maxAff = getMaxAffordableQuantity(offer, st);
                gui.getModularUIGui().setHoverTooltip(
                        List.of(Component.translatable("nekoshop.ui.trade_max_tip", Math.max(0, maxAff))
                                .withStyle(ChatFormatting.GOLD)),
                        ItemStack.EMPTY, null, null);
                return;
            }
            // 5. Confirm button tooltip (shows exact reason when disabled, or Enter hint when ready)
            if (inRect(mouseX, mouseY, CONFIRM_X, FOOTER_Y, CONFIRM_W, FOOTER_H)) {
                Component reason = getBlockingReason(offer, st, quantity);
                if (reason != null) {
                    gui.getModularUIGui().setHoverTooltip(
                            List.of(reason.copy().withStyle(ChatFormatting.RED)),
                            ItemStack.EMPTY, null, null);
                } else {
                    gui.getModularUIGui().setHoverTooltip(
                            List.of(Component.translatable("nekoshop.ui.trade_confirm_hint", quantity)
                                    .withStyle(ChatFormatting.GRAY)),
                            ItemStack.EMPTY, null, null);
                }
            }
        }

        @Override
        @OnlyIn(Dist.CLIENT)
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            stopAllDragging();
            if (!isOpen() || offerId == null) {
                return false;
            }
            ShopOffer offer = ShopDataManager.get().getOffer(offerId);
            if (offer == null) {
                close();
                return true;
            }
            ShopService.OfferRuntimeState st = host.getOfferState(offer.id());

            // Let TextFieldWidget capture clicks inside the entire rounded input box
            if (inRect(mouseX, mouseY, INP_X, BTN_ROW_Y, INP_W, BTN_ROW_H)) {
                if (offer.rules().allowBulk() && !quantityField.mouseClicked(mouseX, mouseY, button)) {
                    quantityField.setFocus(true);
                }
                return true;
            }
            quantityField.setFocus(false);

            if (button == 0) {
                if (inRect(mouseX, mouseY, CLOSE_X, CLOSE_Y, CLOSE_S, CLOSE_S)
                        || inRect(mouseX, mouseY, CANCEL_X, FOOTER_Y, CANCEL_W, FOOTER_H)) {
                    playButtonClickSound();
                    close();
                    return true;
                }
                if (inRect(mouseX, mouseY, FAV_X, FAV_Y, FAV_S, FAV_S)) {
                    playButtonClickSound();
                    host.toggleFavorite(offer.id());
                    return true;
                }
                if (offer.rules().allowBulk()) {
                    int hardMax = getHardMaxQuantity(offer, st);
                    if (inRect(mouseX, mouseY, MIN_X, BTN_ROW_Y, MIN_W, BTN_ROW_H)) {
                        if (quantity > 1) {
                            playButtonClickSound();
                            setQuantity(1, true);
                        }
                        return true;
                    }
                    if (inRect(mouseX, mouseY, M10_X, BTN_ROW_Y, M10_W, BTN_ROW_H)) {
                        if (quantity > 1) {
                            playButtonClickSound();
                            setQuantity(quantity - 10, true);
                        }
                        return true;
                    }
                    if (inRect(mouseX, mouseY, M1_X, BTN_ROW_Y, M1_W, BTN_ROW_H)) {
                        if (quantity > 1) {
                            playButtonClickSound();
                            setQuantity(quantity - 1, true);
                        }
                        return true;
                    }
                    if (inRect(mouseX, mouseY, P1_X, BTN_ROW_Y, P1_W, BTN_ROW_H)) {
                        if (quantity < hardMax) {
                            playButtonClickSound();
                            setQuantity(quantity + 1, true);
                        }
                        return true;
                    }
                    if (inRect(mouseX, mouseY, P10_X, BTN_ROW_Y, P10_W, BTN_ROW_H)) {
                        if (quantity < hardMax) {
                            playButtonClickSound();
                            setQuantity(quantity + 10, true);
                        }
                        return true;
                    }
                    if (inRect(mouseX, mouseY, MAX_X, BTN_ROW_Y, MAX_W, BTN_ROW_H)) {
                        int maxAff = getMaxAffordableQuantity(offer, st);
                        if (maxAff > 0 && quantity != maxAff) {
                            playButtonClickSound();
                            setQuantity(maxAff, true);
                        }
                        return true;
                    }
                    if (hardMax > 1 && inRect(mouseX, mouseY, SLIDER_X, SLIDER_Y, SLIDER_W, SLIDER_H)) {
                        draggingSlider = true;
                        updateQuantityFromSlider(mouseX, offer, st);
                        return true;
                    }
                }
                if (inRect(mouseX, mouseY, CONFIRM_X, FOOTER_Y, CONFIRM_W, FOOTER_H)) {
                    if (getBlockingReason(offer, st, quantity) == null) {
                        playButtonClickSound();
                        host.executeOffer(offer.id(), quantity);
                    }
                    return true;
                }
                // Start dragging the floating modal panel
                draggingPanel = true;
                dragAccumX = 0.0;
                dragAccumY = 0.0;
                return true;
            }
            return true;
        }

        @Override
        @OnlyIn(Dist.CLIENT)
        public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
            if (draggingSlider && button == 0 && offerId != null) {
                ShopOffer offer = ShopDataManager.get().getOffer(offerId);
                if (offer != null) {
                    updateQuantityFromSlider(mouseX, offer, host.getOfferState(offer.id()));
                }
                return true;
            }
            if (draggingPanel && button == 0) {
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
            return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        }

        @Override
        @OnlyIn(Dist.CLIENT)
        public boolean mouseReleased(double mouseX, double mouseY, int button) {
            if (draggingSlider || draggingPanel) {
                stopAllDragging();
                return true;
            }
            return super.mouseReleased(mouseX, mouseY, button);
        }
    }

    private static Component buildSubtitle(ShopOffer offer) {
        if (!ShopTextUtil.isEmpty(offer.description())) {
            return offer.getDescriptionComponent();
        }
        if (offer.groupId() != null) {
            OfferGroup grp = ShopDataManager.get().getGroup(offer.groupId());
            if (grp != null) {
                return Component.translatable("nekoshop.tooltip.group_name", grp.getDisplayNameComponent());
            }
        }
        return Component.empty();
    }

    private static Component getOfferTypeLabel(ShopOffer.OfferType type) {
        return switch (type) {
            case BUY -> Component.translatable("nekoshop.ui.type_buy");
            case SELL -> Component.translatable("nekoshop.ui.type_sell");
            case BARTER -> Component.translatable("nekoshop.ui.type_barter");
            case MIXED -> Component.translatable("nekoshop.ui.type_mixed");
        };
    }

    private static int getOfferTypeColor(ShopOffer.OfferType type) {
        return switch (type) {
            case BUY -> ShopUiDraw.accent();
            case SELL -> 0xFF66F29A;
            case BARTER -> 0xFFD99BFF;
            case MIXED -> ShopUiDraw.COL_GOLD;
        };
    }

    private static Component getConfirmButtonLabel(ShopOffer.OfferType type) {
        return switch (type) {
            case BUY -> Component.translatable("nekoshop.ui.trade_confirm_buy");
            case SELL -> Component.translatable("nekoshop.ui.trade_confirm_sell");
            case BARTER, MIXED -> Component.translatable("nekoshop.ui.trade_confirm_exchange");
        };
    }
}
