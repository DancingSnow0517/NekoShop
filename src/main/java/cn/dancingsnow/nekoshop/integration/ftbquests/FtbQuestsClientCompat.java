package cn.dancingsnow.nekoshop.integration.ftbquests;

import cn.dancingsnow.nekoshop.NekoShop;
import cn.dancingsnow.nekoshop.data.OfferGroup;
import cn.dancingsnow.nekoshop.data.ShopCategory;
import cn.dancingsnow.nekoshop.data.ShopDataManager;
import cn.dancingsnow.nekoshop.data.ShopOffer;
import cn.dancingsnow.nekoshop.data.ShopTextUtil;
import cn.dancingsnow.nekoshop.registry.ModItems;
import dev.ftb.mods.ftblibrary.config.ConfigCallback;
import dev.ftb.mods.ftblibrary.config.ConfigValue;
import dev.ftb.mods.ftblibrary.config.StringConfig;
import dev.ftb.mods.ftblibrary.config.ui.EditStringConfigOverlay;
import dev.ftb.mods.ftblibrary.icon.Color4I;
import dev.ftb.mods.ftblibrary.icon.Icon;
import dev.ftb.mods.ftblibrary.icon.Icons;
import dev.ftb.mods.ftblibrary.icon.ItemIcon;
import dev.ftb.mods.ftblibrary.ui.GuiHelper;
import dev.ftb.mods.ftblibrary.ui.Panel;
import dev.ftb.mods.ftblibrary.ui.SimpleTextButton;
import dev.ftb.mods.ftblibrary.ui.Theme;
import dev.ftb.mods.ftblibrary.ui.Widget;
import dev.ftb.mods.ftblibrary.ui.input.Key;
import dev.ftb.mods.ftblibrary.ui.input.MouseButton;
import dev.ftb.mods.ftblibrary.ui.misc.AbstractButtonListScreen;
import dev.ftb.mods.ftblibrary.ui.misc.NordColors;
import dev.ftb.mods.ftblibrary.util.TooltipList;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@OnlyIn(Dist.CLIENT)
public final class FtbQuestsClientCompat {
    private FtbQuestsClientCompat() {
    }

    public static void registerGuiProviders() {
        if (FtbQuestsCompat.UNLOCK_OFFER_REWARD == null) {
            return;
        }
        FtbQuestsCompat.UNLOCK_OFFER_REWARD.setGuiProvider((panel, quest, callback) -> {
            FtbQuestsCompat.UnlockTargetConfig targetConfig = new FtbQuestsCompat.UnlockTargetConfig();
            new SelectUnlockTargetScreen(targetConfig, accepted -> {
                if (accepted && targetConfig.getValue() != null && !targetConfig.getValue().isBlank()) {
                    FtbQuestsCompat.UnlockOfferReward reward = new FtbQuestsCompat.UnlockOfferReward(0L, quest);
                    reward.setTarget(targetConfig.getValue());
                    callback.accept(reward);
                }
                panel.run();
            }).openGui();
        });
    }

    public static void openUnlockTargetScreen(ConfigValue<String> config, ConfigCallback callback) {
        new SelectUnlockTargetScreen(config, callback).openGui();
    }

    public static Icon createShopUnlockIcon(@javax.annotation.Nullable ItemStack offerItem) {
        Icon terminalIcon = Icon.getIcon(NekoShop.MOD_ID + ":textures/item/shop_terminal.png");
        if (offerItem != null && !offerItem.isEmpty()) {
            return new ShopUnlockIcon(ItemIcon.getItemIcon(offerItem), terminalIcon, true);
        }
        return new ShopUnlockIcon(terminalIcon, terminalIcon, false);
    }

    /**
     * Composite icon for NekoShop unlock quest rewards:
     * - Offer item icon in full size (or Shop Terminal for shared unlock keys)
     * - Clean mini NekoShop terminal badge at the bottom-right corner
     */
    public static final class ShopUnlockIcon extends Icon {
        private final Icon baseIcon;
        private final Icon terminalBadge;
        private final boolean showTerminalBadge;

        public ShopUnlockIcon(Icon baseIcon, Icon terminalBadge, boolean showTerminalBadge) {
            this.baseIcon = baseIcon;
            this.terminalBadge = terminalBadge;
            this.showTerminalBadge = showTerminalBadge;
        }

        @Override
        public void draw(GuiGraphics graphics, int x, int y, int w, int h) {
            renderComposite(graphics, x, y, w, h, false);
        }

        @Override
        public void drawStatic(GuiGraphics graphics, int x, int y, int w, int h) {
            renderComposite(graphics, x, y, w, h, true);
        }

        private void renderComposite(GuiGraphics graphics, int x, int y, int w, int h, boolean isStatic) {
            if (isStatic) {
                baseIcon.drawStatic(graphics, x, y, w, h);
            } else {
                baseIcon.draw(graphics, x, y, w, h);
            }

            if (showTerminalBadge) {
                PoseStack pose = graphics.pose();
                pose.pushPose();
                pose.translate(0.0F, 0.0F, 180.0F);
                GuiHelper.setupDrawing();
                int termSize = Math.max(8, Math.round(w * 0.52F));
                int tx = x + w - termSize + 1;
                int ty = y + h - termSize + 1;
                terminalBadge.draw(graphics, tx, ty, termSize, termSize);
                pose.popPose();
            }
        }
    }

    public static final class SelectUnlockTargetScreen extends AbstractButtonListScreen {
        private enum FilterTab {
            ALL,
            OFFERS,
            UNLOCK_KEYS;

            FilterTab next() {
                return switch (this) {
                    case ALL -> OFFERS;
                    case OFFERS -> UNLOCK_KEYS;
                    case UNLOCK_KEYS -> ALL;
                };
            }

            String translationKey() {
                return switch (this) {
                    case ALL -> "ftbquests.reward.nekoshop.unlock_offer.tab_all";
                    case OFFERS -> "ftbquests.reward.nekoshop.unlock_offer.tab_offers";
                    case UNLOCK_KEYS -> "ftbquests.reward.nekoshop.unlock_offer.tab_keys";
                };
            }
        }

        private final ConfigValue<String> config;
        private final ConfigCallback callback;
        private FilterTab currentTab = FilterTab.ALL;

        public SelectUnlockTargetScreen(ConfigValue<String> config, ConfigCallback callback) {
            this.config = config;
            this.callback = callback;
            setTitle(Component.translatable("ftbquests.reward.nekoshop.unlock_offer.select_title"));
            setHasSearchBox(true);
            showBottomPanel(false);
            showCloseButton(true);
            setBorder(1, 1, 1);
        }

        @Override
        public boolean onInit() {
            setWidth(Math.min(320, Math.max(250, getScreen().getGuiScaledWidth() * 2 / 3)));
            setHeight(Math.max(170, getScreen().getGuiScaledHeight() * 3 / 4));
            boolean ok = super.onInit();
            focus();
            return ok;
        }

        @Override
        public void drawBackground(GuiGraphics graphics, Theme theme, int x, int y, int w, int h) {
            super.drawBackground(graphics, theme, x, y, w, h);
            GuiHelper.drawHollowRect(graphics,
                    mainPanel.getX() - 1, mainPanel.getY() - 1,
                    mainPanel.width + 2, mainPanel.height + 2,
                    Color4I.DARK_GRAY.withAlpha(40), false);
        }

        @Override
        public String getFilterText(Widget widget) {
            if (widget instanceof TargetEntryButton btn) {
                return btn.searchText;
            }
            if (widget instanceof FilterTabButton) {
                return "";
            }
            if (widget instanceof ManualInputButton) {
                return "manual custom input 手动 自定义 输入";
            }
            return super.getFilterText(widget);
        }

        @Override
        public void addButtons(Panel panel) {
            panel.add(new FilterTabButton(panel));

            ShopDataManager dm = ShopDataManager.get();
            List<ShopOffer> allOffers = new ArrayList<>(dm.getActiveOffers());
            Collator collator = Collator.getInstance(Locale.getDefault());
            allOffers.sort(Comparator
                    .comparing((ShopOffer o) -> !o.rules().requireUnlock())
                    .thenComparing(ShopOffer::getResolvedTitle, collator::compare)
                    .thenComparing(o -> o.id().toString()));

            // Collect unlock keys:
            // - In ALL tab: explicit custom unlock_key entries (to avoid duplicating plain offer IDs)
            // - In UNLOCK_KEYS tab: ALL unlock keys (explicit unlock_key + require_unlock offers' resolved keys)
            if (currentTab == FilterTab.ALL || currentTab == FilterTab.UNLOCK_KEYS) {
                Map<ResourceLocation, List<ShopOffer>> unlockKeys = new LinkedHashMap<>();
                for (ShopOffer offer : allOffers) {
                    ResourceLocation explicitKey = offer.rules().unlockKey();
                    if (explicitKey != null) {
                        unlockKeys.computeIfAbsent(explicitKey, k -> new ArrayList<>()).add(offer);
                    } else if (currentTab == FilterTab.UNLOCK_KEYS && offer.rules().requireUnlock()) {
                        unlockKeys.computeIfAbsent(offer.id(), k -> new ArrayList<>()).add(offer);
                    }
                }

                for (Map.Entry<ResourceLocation, List<ShopOffer>> entry : unlockKeys.entrySet()) {
                    ResourceLocation key = entry.getKey();
                    List<ShopOffer> linked = entry.getValue();
                    Icon icon = !linked.isEmpty()
                            ? ItemIcon.getItemIcon(linked.get(0).getPrimaryIconStack())
                            : ItemIcon.getItemIcon(ModItems.SHOP_TERMINAL.get());

                    MutableComponent title = Component.translatable("ftbquests.reward.nekoshop.unlock_offer.badge_key")
                            .withStyle(ChatFormatting.GOLD)
                            .append(Component.literal(" " + key).withStyle(ChatFormatting.YELLOW))
                            .append(Component.literal(" (" + linked.size() + ")").withStyle(ChatFormatting.GRAY));

                    List<Component> tooltip = new ArrayList<>();
                    tooltip.add(Component.translatable("ftbquests.reward.nekoshop.unlock_offer.key_tooltip_header", key.toString())
                            .withStyle(ChatFormatting.GOLD));
                    for (ShopOffer linkedOffer : linked) {
                        tooltip.add(Component.literal(" • ")
                                .append(linkedOffer.getResolvedTitleComponent())
                                .append(Component.literal(" (" + linkedOffer.id() + ")").withStyle(ChatFormatting.DARK_GRAY))
                                .withStyle(ChatFormatting.GRAY));
                    }

                    StringBuilder search = new StringBuilder();
                    search.append(key.toString().toLowerCase(Locale.ROOT))
                            .append(" unlock_key key 解锁键 ");
                    for (ShopOffer linkedOffer : linked) {
                        search.append(linkedOffer.getResolvedTitle().toLowerCase(Locale.ROOT)).append(' ')
                                .append(linkedOffer.id().toString().toLowerCase(Locale.ROOT)).append(' ');
                    }

                    panel.add(new TargetEntryButton(panel, key.toString(), title, icon, tooltip, search.toString()));
                }
            }

            // Add existing active offers (require_unlock=true sorted first)
            if (currentTab == FilterTab.ALL || currentTab == FilterTab.OFFERS) {
                for (ShopOffer offer : allOffers) {
                    boolean reqUnlock = offer.rules().requireUnlock();
                    Icon icon = ItemIcon.getItemIcon(offer.getPrimaryIconStack());

                    MutableComponent title = offer.getResolvedTitleComponent().copy()
                            .withStyle(reqUnlock ? ChatFormatting.AQUA : ChatFormatting.WHITE);
                    if (reqUnlock) {
                        title.append(Component.literal(" "))
                                .append(Component.translatable("ftbquests.reward.nekoshop.unlock_offer.badge_unlock")
                                        .withStyle(ChatFormatting.GREEN));
                    }
                    title.append(Component.literal(" (" + offer.id() + ")").withStyle(ChatFormatting.DARK_GRAY));

                    ShopCategory cat = dm.getCategory(offer.categoryId());
                    OfferGroup grp = offer.groupId() != null ? dm.getGroup(offer.groupId()) : null;
                    ResourceLocation resolvedKey = offer.rules().resolveUnlockKey(offer.id());

                    List<Component> tooltip = new ArrayList<>();
                    tooltip.add(offer.getResolvedTitleComponent().copy().withStyle(ChatFormatting.AQUA));
                    tooltip.add(Component.translatable("ftbquests.reward.nekoshop.unlock_offer.entry_id", offer.id().toString())
                            .withStyle(ChatFormatting.GRAY));
                    if (cat != null) {
                        tooltip.add(Component.translatable("ftbquests.reward.nekoshop.unlock_offer.entry_category",
                                cat.getDisplayNameComponent()).withStyle(ChatFormatting.GRAY));
                    }
                    if (grp != null) {
                        tooltip.add(Component.translatable("nekoshop.tooltip.group_name",
                                grp.getDisplayNameComponent()).withStyle(ChatFormatting.DARK_AQUA));
                    }
                    if (reqUnlock) {
                        tooltip.add(Component.translatable("ftbquests.reward.nekoshop.unlock_offer.entry_unlock_key",
                                resolvedKey.toString()).withStyle(ChatFormatting.GOLD));
                        if (!ShopTextUtil.isEmpty(offer.rules().lockHint())) {
                            tooltip.add(offer.rules().lockHint().copy().withStyle(ChatFormatting.YELLOW));
                        }
                    } else {
                        tooltip.add(Component.translatable("ftbquests.reward.nekoshop.unlock_offer.entry_not_locked")
                                .withStyle(ChatFormatting.DARK_GRAY));
                    }

                    StringBuilder search = new StringBuilder();
                    search.append(offer.getResolvedTitle().toLowerCase(Locale.ROOT)).append(' ')
                            .append(offer.id().toString().toLowerCase(Locale.ROOT)).append(' ')
                            .append(resolvedKey.toString().toLowerCase(Locale.ROOT)).append(' ');
                    if (cat != null) {
                        search.append(cat.getLocalizedName().toLowerCase(Locale.ROOT)).append(' ')
                                .append(cat.id().toString().toLowerCase(Locale.ROOT)).append(' ');
                    }
                    if (grp != null) {
                        search.append(grp.getLocalizedName().toLowerCase(Locale.ROOT)).append(' ')
                                .append(grp.id().toString().toLowerCase(Locale.ROOT)).append(' ');
                    }
                    if (reqUnlock) {
                        search.append("require_unlock locked 需解锁 解锁 ");
                    }

                    panel.add(new TargetEntryButton(panel, offer.id().toString(), title, icon, tooltip, search.toString()));
                }
            }

            // Manual custom input fallback at bottom
            panel.add(new ManualInputButton(panel));
        }

        @Override
        public boolean onClosedByKey(Key key) {
            if (super.onClosedByKey(key)) {
                callback.save(false);
                return true;
            }
            return false;
        }

        @Override
        protected void doCancel() {
            callback.save(false);
        }

        @Override
        protected void doAccept() {
            callback.save(true);
        }

        private class FilterTabButton extends SimpleTextButton {
            FilterTabButton(Panel panel) {
                super(panel,
                        Component.translatable("ftbquests.reward.nekoshop.unlock_offer.tab_label",
                                        Component.translatable(currentTab.translationKey()).withStyle(ChatFormatting.AQUA))
                                .withStyle(ChatFormatting.WHITE),
                        Icons.SETTINGS);
                setHeight(18);
            }

            @Override
            public void addMouseOverText(TooltipList list) {
                list.add(Component.translatable("ftbquests.reward.nekoshop.unlock_offer.tab_hint")
                        .withStyle(ChatFormatting.GRAY));
            }

            @Override
            public void drawBackground(GuiGraphics graphics, Theme theme, int x, int y, int w, int h) {
                NordColors.POLAR_NIGHT_3.withAlpha(180).draw(graphics, x, y, w, h);
                if (isMouseOver) {
                    Color4I.WHITE.withAlpha(35).draw(graphics, x, y, w, h);
                }
                NordColors.FROST_2.withAlpha(110).draw(graphics, x, y + h - 1, w, 1);
            }

            @Override
            public void onClicked(MouseButton button) {
                playClickSound();
                currentTab = currentTab.next();
                mainPanel.refreshWidgets();
            }
        }

        private class TargetEntryButton extends SimpleTextButton {
            private final String targetValue;
            private final List<Component> tooltip;
            private final String searchText;

            TargetEntryButton(Panel panel,
                              String targetValue,
                              Component title,
                              Icon icon,
                              List<Component> tooltip,
                              String searchText) {
                super(panel, title, icon);
                this.targetValue = targetValue;
                this.tooltip = tooltip;
                this.searchText = searchText;
                setHeight(18);
            }

            @Override
            public void addMouseOverText(TooltipList list) {
                for (Component line : tooltip) {
                    list.add(line);
                }
            }

            @Override
            public void drawBackground(GuiGraphics graphics, Theme theme, int x, int y, int w, int h) {
                boolean selected = targetValue.equals(config.getValue());
                if (selected) {
                    NordColors.FROST_2.withAlpha(65).draw(graphics, x, y, w, h);
                }
                if (isMouseOver) {
                    Color4I.WHITE.withAlpha(35).draw(graphics, x, y, w, h);
                }
                Color4I.GRAY.withAlpha(40).draw(graphics, x, y + h - 1, w, 1);
            }

            @Override
            public void onClicked(MouseButton button) {
                playClickSound();
                config.setCurrentValue(targetValue);
                callback.save(true);
            }
        }

        private class ManualInputButton extends SimpleTextButton {
            ManualInputButton(Panel panel) {
                super(panel,
                        Component.translatable("ftbquests.reward.nekoshop.unlock_offer.manual_input")
                                .withStyle(ChatFormatting.GRAY),
                        Icons.ADD);
                setHeight(18);
            }

            @Override
            public void addMouseOverText(TooltipList list) {
                list.add(Component.translatable("ftbquests.reward.nekoshop.unlock_offer.manual_input_desc")
                        .withStyle(ChatFormatting.GRAY));
            }

            @Override
            public void drawBackground(GuiGraphics graphics, Theme theme, int x, int y, int w, int h) {
                if (isMouseOver) {
                    Color4I.WHITE.withAlpha(35).draw(graphics, x, y, w, h);
                }
                Color4I.GRAY.withAlpha(40).draw(graphics, x, y + h - 1, w, 1);
            }

            @Override
            public void onClicked(MouseButton button) {
                playClickSound();
                StringConfig strCfg = new StringConfig();
                strCfg.setValue(config.getValue() == null ? "" : config.getValue());
                EditStringConfigOverlay<String> overlay = new EditStringConfigOverlay<>(
                        SelectUnlockTargetScreen.this,
                        strCfg,
                        accepted -> {
                            if (accepted) {
                                String val = strCfg.getValue() == null ? "" : strCfg.getValue().trim();
                                config.setCurrentValue(val);
                                callback.save(true);
                            }
                        },
                        Component.translatable("ftbquests.reward.nekoshop.unlock_offer.target")
                ).atMousePosition();
                SelectUnlockTargetScreen.this.pushModalPanel(overlay);
            }
        }
    }
}
