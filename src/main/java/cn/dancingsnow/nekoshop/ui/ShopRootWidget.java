package cn.dancingsnow.nekoshop.ui;

import cn.dancingsnow.nekoshop.NekoShop;
import cn.dancingsnow.nekoshop.NekoShopConfig;
import cn.dancingsnow.nekoshop.NekoShopConfig.DisplayMode;
import cn.dancingsnow.nekoshop.NekoShopConfig.SortMode;
import cn.dancingsnow.nekoshop.compat.TeamBridge;
import cn.dancingsnow.nekoshop.data.ItemRequirement;
import cn.dancingsnow.nekoshop.data.OfferGroup;
import cn.dancingsnow.nekoshop.data.OfferRules;
import cn.dancingsnow.nekoshop.data.PhysicalCoinEntry;
import cn.dancingsnow.nekoshop.data.ShopCategory;
import cn.dancingsnow.nekoshop.data.ShopDataManager;
import cn.dancingsnow.nekoshop.data.ShopOffer;
import cn.dancingsnow.nekoshop.data.ShopTextUtil;
import cn.dancingsnow.nekoshop.economy.AccountType;
import cn.dancingsnow.nekoshop.economy.PlayerShopCapability;
import cn.dancingsnow.nekoshop.economy.PlayerShopData;
import cn.dancingsnow.nekoshop.economy.ShopService;
import cn.dancingsnow.nekoshop.registry.ModItems;
import com.lowdragmc.lowdraglib.gui.texture.ColorBorderTexture;
import com.lowdragmc.lowdraglib.gui.texture.ColorRectTexture;
import com.lowdragmc.lowdraglib.gui.texture.GuiTextureGroup;
import com.lowdragmc.lowdraglib.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib.gui.texture.ItemStackTexture;
import com.lowdragmc.lowdraglib.gui.texture.ResourceTexture;
import com.lowdragmc.lowdraglib.gui.texture.TextTexture;
import com.lowdragmc.lowdraglib.gui.widget.ButtonWidget;
import com.lowdragmc.lowdraglib.gui.widget.DraggableScrollableWidgetGroup;
import com.lowdragmc.lowdraglib.gui.widget.ImageWidget;
import com.lowdragmc.lowdraglib.gui.widget.LabelWidget;
import com.lowdragmc.lowdraglib.gui.widget.TextFieldWidget;
import com.lowdragmc.lowdraglib.gui.widget.WidgetGroup;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.lwjgl.glfw.GLFW;

import javax.annotation.Nullable;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

public class ShopRootWidget extends WidgetGroup {
    public static final int GUI_WIDTH = 360;
    public static final int GUI_HEIGHT = 220;

    // Server -> Client update IDs
    private static final int UPDATE_STATE = 100;
    private static final int UPDATE_TOAST = 101;

    // Client -> Server action IDs
    private static final int ACTION_SET_ACCOUNT = 200;
    private static final int ACTION_EXECUTE_OFFER = 201;
    private static final int ACTION_WITHDRAW_COIN = 202;
    private static final int ACTION_WITHDRAW_SMART = 203;
    private static final int ACTION_DEPOSIT_ALL = 204;
    private static final int ACTION_TRANSFER = 205;
    private static final int ACTION_TOGGLE_FAVORITE = 206;

    // Unified Airy Translucent-Black Glass Theme Palette
    private static final int COL_SHELL_BG = 0x6806080C;
    private static final int COL_SHELL_BORDER = 0x88525B6D;
    private static final int COL_PANEL_BG = 0x38080B10;
    private static final int COL_PANEL_BORDER = 0x44FFFFFF;
    private static final int COL_INPUT_BG = 0x5506080C;
    private static final int COL_BTN_BG = 0x58141822;
    private static final int COL_BTN_HOVER = 0x38FFFFFF;
    private static final int COL_BTN_BORDER = 0x66586276;
    private static final int COL_SCROLL_TRACK = 0x3306080C;
    private static final int COL_SCROLL_THUMB = 0x88788296;
    private static final int COL_MODAL_BACKDROP = 0x7A040508;
    private static final int COL_MODAL_BG = 0xDC0B0E16;
    private static final int COL_MODAL_BORDER = 0xBB6E788C;

    private static final int COL_TEXT_MAIN = 0xFFF2F6FC;
    private static final int COL_TEXT_DIM = 0xFFA6B0C2;
    private static final int COL_AQUA = 0xFF55FFFF;
    private static final int COL_GOLD = 0xFFFFD54F;
    private static final int COL_RED = 0xFFFF5555;

    // Icon textures
    private static final ResourceTexture ICON_PERSONAL = new ResourceTexture(NekoShop.MOD_ID + ":textures/gui/account_personal.png");
    private static final ResourceTexture ICON_TEAM = new ResourceTexture(NekoShop.MOD_ID + ":textures/gui/account_team.png");
    private static final ResourceTexture ICON_VIEW_LIST = new ResourceTexture(NekoShop.MOD_ID + ":textures/gui/view_list.png");
    private static final ResourceTexture ICON_VIEW_CARD = new ResourceTexture(NekoShop.MOD_ID + ":textures/gui/view_card.png");
    private static final ResourceTexture ICON_SORT_SMART = new ResourceTexture(NekoShop.MOD_ID + ":textures/gui/sort_smart.png");
    private static final ResourceTexture ICON_SORT_NAME = new ResourceTexture(NekoShop.MOD_ID + ":textures/gui/sort_name.png");

    private final Player player;

    // Synced state (server -> client)
    private AccountType activeAccount = AccountType.PERSONAL;
    private boolean teamFeatureEnabled = false;
    private boolean hasTeam = false;
    private String teamName = "";
    private boolean canTeamWithdraw = false;
    private long personalBalance = 0L;
    private long teamBalance = 0L;
    private final Set<ResourceLocation> favorites = new LinkedHashSet<>();
    private final Map<ResourceLocation, ShopService.OfferRuntimeState> offerStates = new LinkedHashMap<>();

    // Server change tracking
    private int serverSyncTick = 0;
    private int lastSyncedHash = 0;
    private boolean forceNextSync = true;

    // Client UI state
    @Nullable
    private ResourceLocation selectedCategoryId = null;
    @Nullable
    private ResourceLocation hoveredOfferId = null;
    @Nullable
    private ResourceLocation hoveredGroupId = null;
    private final List<ResourceLocation> currentDisplayedOfferIds = new ArrayList<>();
    private boolean pendingResort = false;
    @Nullable
    private ResourceLocation orderLockAnchorOfferId = null;
    private DisplayMode displayMode = DisplayMode.LIST;
    private SortMode sortMode = SortMode.SMART;
    private String searchQuery = "";
    private boolean withdrawModalOpen = false;
    private long smartWithdrawAmount = 100L;
    private long transferAmount = 10L;
    private int lastDatapackRevision = -1;
    private int lastRenderedCategoryHash = Integer.MIN_VALUE;
    private int lastRenderedOfferListHash = Integer.MIN_VALUE;
    private int lastRenderedModalHash = Integer.MIN_VALUE;

    // Floating toast notification
    private String toastText = "";
    private boolean toastSuccess = true;
    private long toastExpireMs = 0L;

    // Main UI widgets
    private DraggableScrollableWidgetGroup categoryListWidget;
    private DraggableScrollableWidgetGroup offerListWidget;
    private TextFieldWidget searchField;
    private ButtonWidget personalAccountBtn;
    private ButtonWidget teamAccountBtn;
    private ButtonWidget balanceClickBtn;
    private ButtonWidget sortModeBtn;
    private ButtonWidget viewModeBtn;

    // Withdraw / Balance sub-panel overlay
    private WidgetGroup withdrawModalBackdrop;
    private DraggableModalPanel withdrawModalPanel;
    private WidgetGroup withdrawModalContent;
    private TextFieldWidget smartWithdrawField;
    private TextFieldWidget transferField;

    public ShopRootWidget(Player player) {
        super(0, 0, GUI_WIDTH, GUI_HEIGHT);
        this.player = player;

        if (player != null && player.level().isClientSide) {
            loadClientPreferences();
        } else if (player instanceof ServerPlayer sp) {
            this.activeAccount = ShopService.resolvePreferredAccount(sp);
        }

        setBackground(new GuiTextureGroup(
                new ColorRectTexture(COL_SHELL_BG),
                new ColorBorderTexture(1, COL_SHELL_BORDER)
        ));

        buildMainLayout();
        buildWithdrawModal();
    }

    private void loadClientPreferences() {
        this.displayMode = NekoShopConfig.getClientDisplayMode();
        this.sortMode = NekoShopConfig.getClientSortMode();
        this.selectedCategoryId = NekoShopConfig.getClientSelectedCategory();
    }

    private void buildMainLayout() {
        // ===== LEFT TOP: CATEGORIES PANEL (x=6, y=6, w=84, h=164) =====
        WidgetGroup catFrame = new WidgetGroup(6, 6, 84, 164);
        catFrame.setClientSideWidget();
        catFrame.setBackground(new GuiTextureGroup(
                new ColorRectTexture(COL_PANEL_BG),
                new ColorBorderTexture(1, COL_PANEL_BORDER)
        ));
        addWidget(catFrame);

        categoryListWidget = new DraggableScrollableWidgetGroup(8, 8, 80, 160);
        categoryListWidget.setClientSideWidget();
        categoryListWidget.setYScrollBarWidth(3);
        categoryListWidget.setYBarStyle(new ColorRectTexture(COL_SCROLL_TRACK), new ColorRectTexture(COL_SCROLL_THUMB));
        addWidget(categoryListWidget);

        // ===== LEFT BOTTOM: BALANCE PANEL (x=6, y=174, w=84, h=40) =====
        WidgetGroup balFrame = new WidgetGroup(6, 174, 84, 40);
        balFrame.setClientSideWidget();
        balFrame.setBackground(new GuiTextureGroup(
                new ColorRectTexture(COL_PANEL_BG),
                new ColorBorderTexture(1, COL_PANEL_BORDER)
        ));
        addWidget(balFrame);

        // Side-by-side Personal & Team account icon buttons (top-left of balance box)
        personalAccountBtn = new ButtonWidget(8, 176, 14, 14, cd -> {
            if (cd.isRemote && !withdrawModalOpen && activeAccount != AccountType.PERSONAL) {
                NekoShopConfig.setClientPreferredAccount(AccountType.PERSONAL);
                sendSwitchAccount(AccountType.PERSONAL, false);
            }
        });
        personalAccountBtn.setClientSideWidget();
        personalAccountBtn.setHoverTexture(new ColorRectTexture(COL_BTN_HOVER));
        addWidget(personalAccountBtn);

        teamAccountBtn = new ButtonWidget(24, 176, 14, 14, cd -> {
            if (cd.isRemote && !withdrawModalOpen) {
                if (!teamFeatureEnabled) {
                    showLocalToast(Component.translatable("nekoshop.msg.team_disabled").getString(), false);
                    return;
                }
                if (!hasTeam) {
                    showLocalToast(Component.translatable("nekoshop.msg.no_team").getString(), false);
                    return;
                }
                if (activeAccount != AccountType.TEAM) {
                    NekoShopConfig.setClientPreferredAccount(AccountType.TEAM);
                    sendSwitchAccount(AccountType.TEAM, false);
                }
            }
        });
        teamAccountBtn.setClientSideWidget();
        teamAccountBtn.setHoverTexture(new ColorRectTexture(COL_BTN_HOVER));
        addWidget(teamAccountBtn);

        balanceClickBtn = new ButtonWidget(8, 191, 80, 21, IGuiTexture.EMPTY, cd -> {
            if (cd.isRemote && !withdrawModalOpen) {
                setWithdrawModalOpen(true);
            }
        });
        balanceClickBtn.setClientSideWidget();
        balanceClickBtn.setHoverTexture(new ColorRectTexture(0x22FFFFFF));
        addWidget(balanceClickBtn);

        // ===== RIGHT MAIN SHOP PANEL (x=94, y=6, w=260, h=208) =====
        WidgetGroup rightFrame = new WidgetGroup(94, 6, 260, 208);
        rightFrame.setClientSideWidget();
        rightFrame.setBackground(new GuiTextureGroup(
                new ColorRectTexture(COL_PANEL_BG),
                new ColorBorderTexture(1, COL_PANEL_BORDER)
        ));
        addWidget(rightFrame);

        WidgetGroup searchBoxBg = new WidgetGroup(99, 10, 176, 16);
        searchBoxBg.setClientSideWidget();
        searchBoxBg.setBackground(new GuiTextureGroup(
                new ColorRectTexture(COL_INPUT_BG),
                new ColorBorderTexture(1, COL_BTN_BORDER)
        ));
        addWidget(searchBoxBg);

        searchField = new TextFieldWidget(103, 14, 168, 10, () -> searchQuery, val -> {
            String next = val == null ? "" : val.trim();
            if (!next.equals(searchQuery)) {
                searchQuery = next;
                rebuildOfferList(false);
            }
        });
        searchField.setClientSideWidget();
        searchField.setBordered(false);
        searchField.setTextColor(COL_TEXT_MAIN);
        searchField.setMaxStringLength(36);
        addWidget(searchField);

        sortModeBtn = new ButtonWidget(313, 10, 16, 16, cd -> {
            if (cd.isRemote && !withdrawModalOpen) {
                sortMode = (sortMode == SortMode.SMART) ? SortMode.NAME : SortMode.SMART;
                NekoShopConfig.setClientSortMode(sortMode);
                updateHeaderButtons();
                rebuildOfferList(false);
            }
        });
        sortModeBtn.setClientSideWidget();
        sortModeBtn.setHoverTexture(new ColorRectTexture(COL_BTN_HOVER));
        addWidget(sortModeBtn);

        viewModeBtn = new ButtonWidget(333, 10, 16, 16, cd -> {
            if (cd.isRemote && !withdrawModalOpen) {
                displayMode = (displayMode == DisplayMode.LIST) ? DisplayMode.CARD : DisplayMode.LIST;
                NekoShopConfig.setClientDisplayMode(displayMode);
                updateHeaderButtons();
                rebuildOfferList(false);
            }
        });
        viewModeBtn.setClientSideWidget();
        viewModeBtn.setHoverTexture(new ColorRectTexture(COL_BTN_HOVER));
        addWidget(viewModeBtn);

        offerListWidget = new DraggableScrollableWidgetGroup(98, 31, 252, 179);
        offerListWidget.setClientSideWidget();
        offerListWidget.setYScrollBarWidth(3);
        offerListWidget.setYBarStyle(new ColorRectTexture(COL_SCROLL_TRACK), new ColorRectTexture(COL_SCROLL_THUMB));
        addWidget(offerListWidget);
    }

    private void buildWithdrawModal() {
        withdrawModalBackdrop = new WidgetGroup(0, 0, GUI_WIDTH, GUI_HEIGHT);
        withdrawModalBackdrop.setClientSideWidget();
        withdrawModalBackdrop.setBackground(new ColorRectTexture(COL_MODAL_BACKDROP));
        withdrawModalBackdrop.setVisible(false);
        withdrawModalBackdrop.setActive(false);
        addWidget(withdrawModalBackdrop);

        ButtonWidget outsideClick = new ButtonWidget(0, 0, GUI_WIDTH, GUI_HEIGHT, IGuiTexture.EMPTY, cd -> {
            if (cd.isRemote && withdrawModalOpen) {
                setWithdrawModalOpen(false);
            }
        });
        outsideClick.setClientSideWidget();
        withdrawModalBackdrop.addWidget(outsideClick);

        int modalW = 256;
        int modalH = 190;
        int mx = (GUI_WIDTH - modalW) / 2;
        int my = (GUI_HEIGHT - modalH) / 2;
        withdrawModalPanel = new DraggableModalPanel(mx, my, modalW, modalH);
        withdrawModalPanel.setClientSideWidget();
        withdrawModalPanel.setBackground(new GuiTextureGroup(
                new ColorRectTexture(COL_MODAL_BG),
                new ColorBorderTexture(1, COL_MODAL_BORDER)
        ));
        withdrawModalBackdrop.addWidget(withdrawModalPanel);

        withdrawModalContent = new WidgetGroup(0, 0, modalW, modalH);
        withdrawModalContent.setClientSideWidget();
        withdrawModalPanel.addWidget(withdrawModalContent);

        smartWithdrawField = new TextFieldWidget(57, 135, 110, 10,
                () -> String.valueOf(smartWithdrawAmount),
                val -> {
                    try {
                        smartWithdrawAmount = Math.max(1L, Long.parseLong(val.trim()));
                    } catch (NumberFormatException ignored) {
                        smartWithdrawAmount = 1L;
                    }
                });
        smartWithdrawField.setClientSideWidget();
        smartWithdrawField.setBordered(false);
        smartWithdrawField.setTextColor(COL_TEXT_MAIN);
        smartWithdrawField.setNumbersOnly(1L, 1_000_000_000L);
        withdrawModalPanel.addWidget(smartWithdrawField);

        transferField = new TextFieldWidget(11, 172, 70, 10,
                () -> String.valueOf(transferAmount),
                val -> {
                    try {
                        transferAmount = Math.max(1L, Long.parseLong(val.trim()));
                    } catch (NumberFormatException ignored) {
                        transferAmount = 1L;
                    }
                });
        transferField.setClientSideWidget();
        transferField.setBordered(false);
        transferField.setTextColor(COL_TEXT_MAIN);
        transferField.setNumbersOnly(1L, 1_000_000_000L);
        withdrawModalPanel.addWidget(transferField);
    }

    // ==================== LDLIB1 SYNC LIFECYCLE ====================

    @Override
    public void writeInitialData(FriendlyByteBuf buffer) {
        super.writeInitialData(buffer);
        refreshServerSnapshot();
        writeStateToBuffer(buffer);
        lastSyncedHash = computeServerStateHash();
        forceNextSync = false;
    }

    @Override
    public void readInitialData(FriendlyByteBuf buffer) {
        super.readInitialData(buffer);
        readStateFromBuffer(buffer);
        if (teamFeatureEnabled && hasTeam
                && NekoShopConfig.getClientPreferredAccount() == AccountType.TEAM
                && activeAccount != AccountType.TEAM) {
            sendSwitchAccount(AccountType.TEAM, true);
        }
        refreshAllClientViews(true);
    }

    @Override
    public void detectAndSendChanges() {
        super.detectAndSendChanges();
        if (isRemote() || !(player instanceof ServerPlayer)) {
            return;
        }
        serverSyncTick++;
        if (!forceNextSync && serverSyncTick % 10 != 0) {
            return;
        }
        refreshServerSnapshot();
        int hash = computeServerStateHash();
        if (forceNextSync || hash != lastSyncedHash) {
            lastSyncedHash = hash;
            forceNextSync = false;
            writeUpdateInfo(UPDATE_STATE, this::writeStateToBuffer);
        }
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void readUpdateInfo(int id, FriendlyByteBuf buffer) {
        if (id == UPDATE_STATE) {
            readStateFromBuffer(buffer);
            refreshAllClientViews(false);
        } else if (id == UPDATE_TOAST) {
            boolean ok = buffer.readBoolean();
            Component msg = buffer.readComponent();
            showLocalToast(msg.getString(), ok);
        } else {
            super.readUpdateInfo(id, buffer);
        }
    }

    @Override
    public void handleClientAction(int id, FriendlyByteBuf buffer) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            super.handleClientAction(id, buffer);
            return;
        }
        switch (id) {
            case ACTION_SET_ACCOUNT -> {
                AccountType requested = buffer.readEnum(AccountType.class);
                boolean silent = buffer.readBoolean();
                PlayerShopCapability.get(serverPlayer).setPreferredAccount(requested);
                Optional<TeamBridge.TeamInfo> team = TeamBridge.getTeamInfo(serverPlayer);
                if (requested == AccountType.TEAM && team.isPresent()) {
                    activeAccount = AccountType.TEAM;
                    if (!silent) {
                        sendToast(true, Component.translatable("nekoshop.msg.switched_team", team.get().teamName()));
                    }
                } else {
                    activeAccount = AccountType.PERSONAL;
                    if (!silent) {
                        sendToast(true, Component.translatable("nekoshop.msg.switched_personal"));
                    }
                }
                forceNextSync = true;
            }
            case ACTION_EXECUTE_OFFER -> {
                ResourceLocation offerId = buffer.readResourceLocation();
                int qty = buffer.readVarInt();
                ShopService.ActionResult res = ShopService.executeOffer(serverPlayer, offerId, activeAccount, qty);
                sendToast(res.success(), res.message());
                forceNextSync = true;
            }
            case ACTION_WITHDRAW_COIN -> {
                int coinIdx = buffer.readVarInt();
                int count = buffer.readVarInt();
                ShopService.ActionResult res = ShopService.withdrawCoin(serverPlayer, activeAccount, coinIdx, count);
                sendToast(res.success(), res.message());
                forceNextSync = true;
            }
            case ACTION_WITHDRAW_SMART -> {
                long amount = buffer.readVarLong();
                ShopService.ActionResult res = ShopService.withdrawSmartAmount(serverPlayer, activeAccount, amount);
                sendToast(res.success(), res.message());
                forceNextSync = true;
            }
            case ACTION_DEPOSIT_ALL -> {
                ShopService.ActionResult res = ShopService.depositAllFromInventory(serverPlayer, activeAccount);
                sendToast(res.success(), res.message());
                forceNextSync = true;
            }
            case ACTION_TRANSFER -> {
                boolean personalToTeam = buffer.readBoolean();
                long amount = buffer.readVarLong();
                ShopService.ActionResult res = ShopService.transferBetweenAccounts(serverPlayer, personalToTeam, amount);
                sendToast(res.success(), res.message());
                forceNextSync = true;
            }
            case ACTION_TOGGLE_FAVORITE -> {
                ResourceLocation offerId = buffer.readResourceLocation();
                boolean added = PlayerShopCapability.get(serverPlayer).toggleFavorite(offerId);
                sendToast(true, Component.translatable(added
                        ? "nekoshop.msg.favorite_added"
                        : "nekoshop.msg.favorite_removed"));
                forceNextSync = true;
            }
            default -> super.handleClientAction(id, buffer);
        }
    }

    private void sendToast(boolean success, Component message) {
        writeUpdateInfo(UPDATE_TOAST, buf -> {
            buf.writeBoolean(success);
            buf.writeComponent(message);
        });
    }

    private void refreshServerSnapshot() {
        if (!(player instanceof ServerPlayer serverPlayer) || serverPlayer.server == null) {
            return;
        }
        PlayerShopData playerData = PlayerShopCapability.get(serverPlayer);
        playerData.ensureInitialBalance();

        teamFeatureEnabled = TeamBridge.isTeamFeatureEnabled();
        Optional<TeamBridge.TeamInfo> optTeam = TeamBridge.getTeamInfo(serverPlayer);
        if (optTeam.isPresent()) {
            TeamBridge.TeamInfo ti = optTeam.get();
            hasTeam = true;
            teamName = ti.teamName();
            canTeamWithdraw = ti.canWithdraw();
        } else {
            hasTeam = false;
            teamName = "";
            canTeamWithdraw = false;
            activeAccount = AccountType.PERSONAL;
        }

        personalBalance = playerData.getBalance();
        teamBalance = optTeam.map(ti -> TeamBridge.getTeamBalance(ti.teamId())).orElse(0L);

        favorites.clear();
        favorites.addAll(playerData.getFavorites());

        offerStates.clear();
        TeamBridge.TeamInfo teamInfo = optTeam.orElse(null);
        for (ShopOffer offer : ShopDataManager.get().getActiveOffers()) {
            offerStates.put(offer.id(), ShopService.evaluateOfferState(serverPlayer, offer, activeAccount, teamInfo));
        }
    }

    private int computeServerStateHash() {
        int h = Objects.hash(activeAccount, teamFeatureEnabled, hasTeam, teamName, canTeamWithdraw,
                personalBalance, teamBalance, favorites, ShopDataManager.get().getRevision());
        for (Map.Entry<ResourceLocation, ShopService.OfferRuntimeState> e : offerStates.entrySet()) {
            ShopService.OfferRuntimeState s = e.getValue();
            h = 31 * h + Objects.hash(e.getKey(), s.unlocked(), s.lockReasonKey(),
                    s.usedCount(), s.maxUses(), s.secondsUntilReset(), s.cooldownRemainingSec(), s.effectiveTeamScope(),
                    s.hasGroupLimit(), s.groupUsedCount(), s.groupMaxUses(),
                    s.groupSecondsUntilReset(), s.groupCooldownRemainingSec(), s.groupEffectiveTeamScope(),
                    s.accountAllowed(), s.nextCurrencyCost());
        }
        return h;
    }

    private void writeStateToBuffer(FriendlyByteBuf buf) {
        buf.writeEnum(activeAccount);
        buf.writeBoolean(teamFeatureEnabled);
        buf.writeBoolean(hasTeam);
        buf.writeUtf(teamName);
        buf.writeBoolean(canTeamWithdraw);
        buf.writeVarLong(personalBalance);
        buf.writeVarLong(teamBalance);

        buf.writeVarInt(favorites.size());
        for (ResourceLocation fav : favorites) {
            buf.writeResourceLocation(fav);
        }

        buf.writeVarInt(offerStates.size());
        for (Map.Entry<ResourceLocation, ShopService.OfferRuntimeState> e : offerStates.entrySet()) {
            buf.writeResourceLocation(e.getKey());
            ShopService.OfferRuntimeState s = e.getValue();
            buf.writeBoolean(s.unlocked());
            buf.writeUtf(s.lockReasonKey());
            buf.writeVarInt(s.usedCount());
            buf.writeVarInt(s.maxUses());
            buf.writeVarLong(s.secondsUntilReset());
            buf.writeVarLong(s.cooldownRemainingSec());
            buf.writeBoolean(s.effectiveTeamScope());
            buf.writeBoolean(s.hasGroupLimit());
            buf.writeVarInt(s.groupUsedCount());
            buf.writeVarInt(s.groupMaxUses());
            buf.writeVarLong(s.groupSecondsUntilReset());
            buf.writeVarLong(s.groupCooldownRemainingSec());
            buf.writeBoolean(s.groupEffectiveTeamScope());
            buf.writeBoolean(s.accountAllowed());
            buf.writeVarLong(s.nextCurrencyCost());
        }
    }

    private void readStateFromBuffer(FriendlyByteBuf buf) {
        activeAccount = buf.readEnum(AccountType.class);
        teamFeatureEnabled = buf.readBoolean();
        hasTeam = buf.readBoolean();
        teamName = buf.readUtf();
        canTeamWithdraw = buf.readBoolean();
        personalBalance = buf.readVarLong();
        teamBalance = buf.readVarLong();

        favorites.clear();
        int favSize = buf.readVarInt();
        for (int i = 0; i < favSize; i++) {
            favorites.add(buf.readResourceLocation());
        }

        offerStates.clear();
        int oSize = buf.readVarInt();
        for (int i = 0; i < oSize; i++) {
            ResourceLocation id = buf.readResourceLocation();
            boolean unlocked = buf.readBoolean();
            String lockKey = buf.readUtf();
            int used = buf.readVarInt();
            int max = buf.readVarInt();
            long resetSec = buf.readVarLong();
            long cdSec = buf.readVarLong();
            boolean effTeam = buf.readBoolean();
            boolean hasGroupLimit = buf.readBoolean();
            int groupUsed = buf.readVarInt();
            int groupMax = buf.readVarInt();
            long groupResetSec = buf.readVarLong();
            long groupCdSec = buf.readVarLong();
            boolean groupEffTeam = buf.readBoolean();
            boolean accOk = buf.readBoolean();
            long nextCost = buf.readVarLong();
            offerStates.put(id, new ShopService.OfferRuntimeState(
                    unlocked, lockKey, used, max, resetSec, cdSec, effTeam,
                    hasGroupLimit, groupUsed, groupMax, groupResetSec, groupCdSec, groupEffTeam,
                    accOk, nextCost
            ));
        }
    }

    // ==================== CLIENT ACTIONS ====================

    private void sendSwitchAccount(AccountType target, boolean silent) {
        writeClientAction(ACTION_SET_ACCOUNT, buf -> {
            buf.writeEnum(target);
            buf.writeBoolean(silent);
        });
    }

    private void sendExecuteOffer(ResourceLocation offerId, int qty) {
        writeClientAction(ACTION_EXECUTE_OFFER, buf -> {
            buf.writeResourceLocation(offerId);
            buf.writeVarInt(qty);
        });
    }

    private void sendWithdrawCoin(int coinIndex, int count) {
        writeClientAction(ACTION_WITHDRAW_COIN, buf -> {
            buf.writeVarInt(coinIndex);
            buf.writeVarInt(count);
        });
    }

    private void sendWithdrawSmart(long amount) {
        writeClientAction(ACTION_WITHDRAW_SMART, buf -> buf.writeVarLong(amount));
    }

    private void sendDepositAll() {
        writeClientAction(ACTION_DEPOSIT_ALL, buf -> {
        });
    }

    private void sendTransfer(boolean personalToTeam, long amount) {
        writeClientAction(ACTION_TRANSFER, buf -> {
            buf.writeBoolean(personalToTeam);
            buf.writeVarLong(amount);
        });
    }

    private void sendToggleFavorite(ResourceLocation offerId) {
        if (favorites.contains(offerId)) {
            favorites.remove(offerId);
        } else {
            favorites.add(offerId);
        }
        rebuildOfferList(true);
        writeClientAction(ACTION_TOGGLE_FAVORITE, buf -> buf.writeResourceLocation(offerId));
    }

    // ==================== CLIENT RENDERING & INPUT ====================

    @Override
    @OnlyIn(Dist.CLIENT)
    public void updateScreen() {
        super.updateScreen();
        int rev = ShopDataManager.get().getRevision();
        if (rev != lastDatapackRevision) {
            lastDatapackRevision = rev;
            refreshAllClientViews(true);
        }
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (withdrawModalOpen && keyCode == GLFW.GLFW_KEY_ESCAPE) {
            setWithdrawModalOpen(false);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @OnlyIn(Dist.CLIENT)
    private void updateHoverState(int mouseX, int mouseY) {
        hoveredOfferId = null;
        hoveredGroupId = null;
        if (!withdrawModalOpen && offerListWidget.isActive() && offerListWidget.isMouseOverElement(mouseX, mouseY)) {
            for (var child : offerListWidget.widgets) {
                if (child instanceof OfferEntryWidget entry
                        && entry.isVisible()
                        && entry.isActive()
                        && entry.isMouseOverElement(mouseX, mouseY)) {
                    hoveredOfferId = entry.getOfferId();
                    hoveredGroupId = entry.getGroupId();
                    break;
                }
            }
        }
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void drawInBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        // Compute hovered offer & group BEFORE rendering children so group glow has zero frame lag
        updateHoverState(mouseX, mouseY);

        // If a re-sort was deferred while the player was hovering/clicking an item, execute it once cursor leaves
        if (pendingResort && (hoveredOfferId == null || !hoveredOfferId.equals(orderLockAnchorOfferId))) {
            pendingResort = false;
            orderLockAnchorOfferId = null;
            rebuildOfferList(true, false);
            updateHoverState(mouseX, mouseY);
        }

        super.drawInBackground(graphics, mouseX, mouseY, partialTicks);

        Font font = Minecraft.getInstance().font;
        int gx = getPositionX();
        int gy = getPositionY();

        // Top hairline divider inside right panel
        graphics.fill(gx + 98, gy + 28, gx + 350, gy + 29, 0x33FFFFFF);

        // Search box placeholder when empty
        if (searchQuery.isEmpty() && !searchField.isFocus()) {
            String ph = Component.translatable("nekoshop.ui.search_placeholder").getString();
            graphics.drawString(font, ph, gx + 103, gy + 14, 0xFF7D8699, false);
        }

        // Left-bottom Balance Box number rendering (no redundant text beside account icons)
        boolean isTeam = activeAccount == AccountType.TEAM && hasTeam;
        String balStr = NekoShopConfig.formatCurrency(getActiveBalance());
        int balColor = isTeam ? COL_AQUA : COL_GOLD;
        int availW = 76;
        int textW = font.width(balStr);
        PoseStack pose = graphics.pose();
        pose.pushPose();
        if (textW > availW) {
            float scale = Math.max(0.65F, (float) availW / textW);
            pose.translate(gx + 48, gy + 198, 0.0F);
            pose.scale(scale, scale, 1.0F);
            graphics.drawCenteredString(font, balStr, 0, 0, balColor);
        } else {
            graphics.drawCenteredString(font, balStr, gx + 48, gy + 197, balColor);
        }
        pose.popPose();
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void drawInForeground(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        if (withdrawModalOpen) {
            withdrawModalBackdrop.drawInForeground(graphics, mouseX, mouseY, partialTicks);
            return;
        }
        super.drawInForeground(graphics, mouseX, mouseY, partialTicks);
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void drawOverlay(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        super.drawOverlay(graphics, mouseX, mouseY, partialTicks);

        if (!toastText.isEmpty() && System.currentTimeMillis() < toastExpireMs) {
            Font font = Minecraft.getInstance().font;
            String clipped = font.plainSubstrByWidth(toastText, 236);
            int tw = font.width(clipped) + 14;
            int tx = getPositionX() + (GUI_WIDTH - tw) / 2;
            int ty = getPositionY() + GUI_HEIGHT - 19;
            int border = toastSuccess ? 0xCC55FF55 : 0xCCFF5555;
            int col = toastSuccess ? 0xFF7CFC9A : 0xFFFF8080;

            PoseStack pose = graphics.pose();
            pose.pushPose();
            pose.translate(0.0F, 0.0F, 350.0F);
            graphics.fill(tx - 1, ty - 1, tx + tw + 1, ty + 14, border);
            graphics.fill(tx, ty, tx + tw, ty + 13, 0xCC0A0C12);
            graphics.drawCenteredString(font, clipped, tx + tw / 2, ty + 3, col);
            pose.popPose();
        }
    }

    @OnlyIn(Dist.CLIENT)
    private void showLocalToast(String text, boolean success) {
        this.toastText = text;
        this.toastSuccess = success;
        this.toastExpireMs = System.currentTimeMillis() + 3500L;
    }

    @OnlyIn(Dist.CLIENT)
    private void setWithdrawModalOpen(boolean open) {
        this.withdrawModalOpen = open;
        withdrawModalBackdrop.setVisible(open);
        withdrawModalBackdrop.setActive(open);

        searchField.setActive(!open);
        categoryListWidget.setActive(!open);
        offerListWidget.setActive(!open);
        personalAccountBtn.setActive(!open);
        teamAccountBtn.setActive(!open);
        balanceClickBtn.setActive(!open);
        sortModeBtn.setActive(!open);
        viewModeBtn.setActive(!open);

        if (withdrawModalPanel != null) {
            withdrawModalPanel.stopDragging();
        }
        if (open) {
            rebuildWithdrawModal();
        }
    }

    @OnlyIn(Dist.CLIENT)
    private void refreshAllClientViews(boolean forceRebuild) {
        if (selectedCategoryId != null && ShopDataManager.get().getCategory(selectedCategoryId) == null) {
            selectedCategoryId = null;
        }
        updateHeaderButtons();

        int catHash = computeCategoryListVisualHash();
        if (forceRebuild || catHash != lastRenderedCategoryHash) {
            rebuildCategoryList(true);
        }

        int offerHash = computeOfferListVisualHash();
        if (forceRebuild || offerHash != lastRenderedOfferListHash) {
            rebuildOfferList(true, !forceRebuild);
        }

        if (withdrawModalOpen) {
            int modalHash = computeModalVisualHash();
            if (forceRebuild || modalHash != lastRenderedModalHash) {
                rebuildWithdrawModal();
            }
        }
    }

    @OnlyIn(Dist.CLIENT)
    private int computeModalVisualHash() {
        return Objects.hash(activeAccount, teamFeatureEnabled, hasTeam, teamName, canTeamWithdraw,
                personalBalance, teamBalance, ShopDataManager.get().getRevision());
    }

    @OnlyIn(Dist.CLIENT)
    private int computeCategoryListVisualHash() {
        return Objects.hash(selectedCategoryId, ShopDataManager.get().getRevision());
    }

    @OnlyIn(Dist.CLIENT)
    private int computeOfferListVisualHash() {
        int h = Objects.hash(
                selectedCategoryId,
                displayMode,
                sortMode,
                searchQuery,
                activeAccount,
                hasTeam,
                personalBalance,
                teamBalance,
                favorites,
                ShopDataManager.get().getRevision(),
                player.getInventory().getTimesChanged()
        );
        for (Map.Entry<ResourceLocation, ShopService.OfferRuntimeState> e : offerStates.entrySet()) {
            ShopService.OfferRuntimeState s = e.getValue();
            h = 31 * h + Objects.hash(
                    e.getKey(),
                    s.unlocked(),
                    s.lockReasonKey(),
                    s.usedCount(),
                    s.maxUses(),
                    s.cooldownRemainingSec() > 0L,
                    s.hasGroupLimit(),
                    s.groupUsedCount(),
                    s.groupMaxUses(),
                    s.groupCooldownRemainingSec() > 0L,
                    s.accountAllowed(),
                    s.nextCurrencyCost()
            );
        }
        return h;
    }

    @OnlyIn(Dist.CLIENT)
    private static void restoreScrollY(DraggableScrollableWidgetGroup group, int savedScrollY) {
        group.computeMax();
        if (savedScrollY > 0) {
            int maxScroll = Math.max(0, group.getWidgetBottomHeight() - group.getSizeHeight());
            group.setScrollYOffset(Math.min(savedScrollY, maxScroll));
        }
    }

    @OnlyIn(Dist.CLIENT)
    private void updateHeaderButtons() {
        boolean isTeam = activeAccount == AccountType.TEAM && hasTeam;

        personalAccountBtn.setButtonTexture(new GuiTextureGroup(
                new ColorRectTexture(!isTeam ? 0x78223046 : 0x3010131A),
                new ColorBorderTexture(1, !isTeam ? 0xCCFFD54F : 0x44525B6D),
                ICON_PERSONAL
        ));
        personalAccountBtn.setHoverTooltips(buildPersonalAccountTooltip());

        int teamBg = isTeam ? 0x7814383D : (hasTeam ? 0x3810161C : 0x220A0C10);
        int teamBorder = isTeam ? 0xCC55FFFF : (hasTeam ? 0x55526470 : 0x33404854);
        teamAccountBtn.setButtonTexture(new GuiTextureGroup(
                new ColorRectTexture(teamBg),
                new ColorBorderTexture(1, teamBorder),
                ICON_TEAM
        ));
        teamAccountBtn.setHoverTooltips(buildTeamAccountTooltip());

        balanceClickBtn.setHoverTooltips(buildBalanceBoxTooltip());

        sortModeBtn.setButtonTexture(new GuiTextureGroup(
                new ColorRectTexture(COL_BTN_BG),
                new ColorBorderTexture(1, COL_BTN_BORDER),
                sortMode == SortMode.SMART ? ICON_SORT_SMART : ICON_SORT_NAME
        ));
        sortModeBtn.setHoverTooltips(buildSortButtonTooltip());

        viewModeBtn.setButtonTexture(new GuiTextureGroup(
                new ColorRectTexture(COL_BTN_BG),
                new ColorBorderTexture(1, COL_BTN_BORDER),
                displayMode == DisplayMode.LIST ? ICON_VIEW_LIST : ICON_VIEW_CARD
        ));
        viewModeBtn.setHoverTooltips(buildViewButtonTooltip());
    }

    @OnlyIn(Dist.CLIENT)
    private void rebuildCategoryList(boolean preserveScroll) {
        int savedScrollY = preserveScroll ? categoryListWidget.getScrollYOffset() : 0;
        categoryListWidget.setScrollYOffset(0);
        categoryListWidget.clearAllWidgets();
        int rowW = 75;
        int rowH = 16;
        int y = 1;

        boolean allSelected = selectedCategoryId == null;
        categoryListWidget.addWidget(new CategoryEntryWidget(
                1, y, rowW, rowH,
                new ItemStack(ModItems.SHOP_TERMINAL.get()),
                Component.translatable("nekoshop.ui.category_all"),
                allSelected,
                () -> {
                    selectedCategoryId = null;
                    NekoShopConfig.setClientSelectedCategory(null);
                    rebuildCategoryList(true);
                    rebuildOfferList(false);
                },
                CategoryEntryWidget.buildTooltip(
                        Component.translatable("nekoshop.ui.category_all"),
                        Component.translatable("nekoshop.ui.category_all_desc")
                )
        ));
        y += rowH + 1;

        for (ShopCategory cat : ShopDataManager.get().getActiveCategories()) {
            boolean sel = cat.id().equals(selectedCategoryId);
            categoryListWidget.addWidget(new CategoryEntryWidget(
                    1, y, rowW, rowH,
                    cat.getIconStack(),
                    cat.getDisplayNameComponent(),
                    sel,
                    () -> {
                        selectedCategoryId = cat.id();
                        NekoShopConfig.setClientSelectedCategory(cat.id());
                        rebuildCategoryList(true);
                        rebuildOfferList(false);
                    },
                    CategoryEntryWidget.buildTooltip(cat.getDisplayNameComponent(), cat.getDescriptionComponent())
            ));
            y += rowH + 1;
        }
        restoreScrollY(categoryListWidget, savedScrollY);
        lastRenderedCategoryHash = computeCategoryListVisualHash();
    }

    @OnlyIn(Dist.CLIENT)
    private void rebuildOfferList(boolean preserveScroll) {
        rebuildOfferList(preserveScroll, false);
    }

    @OnlyIn(Dist.CLIENT)
    private void rebuildOfferList(boolean preserveScroll, boolean allowDeferResort) {
        int savedScrollY = preserveScroll ? offerListWidget.getScrollYOffset() : 0;
        offerListWidget.setScrollYOffset(0);
        offerListWidget.clearAllWidgets();

        List<ShopOffer> freshSorted = getFilteredAndSortedOffers();
        List<ShopOffer> offers;
        if (allowDeferResort
                && hoveredOfferId != null
                && !currentDisplayedOfferIds.isEmpty()
                && !sameOfferIdOrder(freshSorted, currentDisplayedOfferIds)) {
            Map<ResourceLocation, ShopOffer> freshById = new LinkedHashMap<>();
            for (ShopOffer o : freshSorted) {
                freshById.put(o.id(), o);
            }
            List<ShopOffer> frozen = new ArrayList<>(currentDisplayedOfferIds.size());
            for (ResourceLocation id : currentDisplayedOfferIds) {
                ShopOffer o = freshById.remove(id);
                if (o != null) {
                    frozen.add(o);
                } else if (id.equals(hoveredOfferId)) {
                    ShopOffer existing = ShopDataManager.get().getOffer(id);
                    if (existing != null && existing.enabled()) {
                        frozen.add(existing);
                    }
                }
            }
            frozen.addAll(freshById.values());
            offers = frozen;
            pendingResort = true;
            orderLockAnchorOfferId = hoveredOfferId;
        } else {
            offers = freshSorted;
            pendingResort = false;
            orderLockAnchorOfferId = null;
        }

        currentDisplayedOfferIds.clear();
        for (ShopOffer offer : offers) {
            currentDisplayedOfferIds.add(offer.id());
        }

        if (offers.isEmpty()) {
            LabelWidget empty = new LabelWidget(10, 14, Component.translatable("nekoshop.ui.no_offers"));
            empty.setClientSideWidget();
            empty.setTextColor(COL_TEXT_DIM);
            offerListWidget.addWidget(empty);
            offerListWidget.computeMax();
            lastRenderedOfferListHash = computeOfferListVisualHash();
            return;
        }

        boolean card = (displayMode == DisplayMode.CARD);
        if (card) {
            int cols = 6;
            int cardW = 39;
            int cardH = 32;
            int gap = 2;
            for (int i = 0; i < offers.size(); i++) {
                ShopOffer offer = offers.get(i);
                int col = i % cols;
                int row = i / cols;
                int x = 1 + col * (cardW + gap);
                int y = 1 + row * (cardH + gap);
                offerListWidget.addWidget(createOfferWidget(offer, x, y, cardW, cardH, true));
            }
        } else {
            int rowW = 245;
            int rowH = 19;
            int y = 1;
            for (ShopOffer offer : offers) {
                offerListWidget.addWidget(createOfferWidget(offer, 1, y, rowW, rowH, false));
                y += rowH + 1;
            }
        }
        restoreScrollY(offerListWidget, savedScrollY);
        lastRenderedOfferListHash = computeOfferListVisualHash();
    }

    private static boolean sameOfferIdOrder(List<ShopOffer> offers, List<ResourceLocation> ids) {
        if (offers.size() != ids.size()) {
            return false;
        }
        for (int i = 0; i < offers.size(); i++) {
            if (!offers.get(i).id().equals(ids.get(i))) {
                return false;
            }
        }
        return true;
    }

    @OnlyIn(Dist.CLIENT)
    private OfferEntryWidget createOfferWidget(ShopOffer offer, int x, int y, int w, int h, boolean cardMode) {
        ShopService.OfferRuntimeState st = offerStates.get(offer.id());
        boolean fav = favorites.contains(offer.id());
        boolean blocked = isOfferHardBlocked(st);
        boolean affordable = !blocked && canAffordSingle(offer, st);
        int itemCount = getPrimaryItemCount(offer);
        String limitHint = buildLimitHint(st);

        String priceText = "";
        int priceColor = COL_GOLD;
        ItemStack barterIcon = ItemStack.EMPTY;

        if (offer.currencyInput() > 0L) {
            long cost = (st != null && st.nextCurrencyCost() > 0L) ? st.nextCurrencyCost() : offer.currencyInput();
            boolean hasItemCost = !offer.itemInputs().isEmpty();
            priceText = hasItemCost
                    ? cost + "+ " + NekoShopConfig.getCurrencySymbol()
                    : NekoShopConfig.formatCurrency(cost);
            priceColor = hasItemCost ? 0xFFE0A8FF : COL_GOLD;
        } else if (offer.currencyOutput() > 0L) {
            priceText = "+" + NekoShopConfig.formatCurrency(offer.currencyOutput());
            priceColor = 0xFF55FF55;
        } else if (!offer.itemInputs().isEmpty()) {
            ItemRequirement req = offer.itemInputs().get(0);
            barterIcon = req.getDisplayStack();
            priceText = String.valueOf(req.count());
            priceColor = COL_AQUA;
        }

        OfferGroup group = offer.groupId() != null ? ShopDataManager.get().getGroup(offer.groupId()) : null;
        ResourceLocation effectiveGroupId = group != null ? group.id() : null;
        int groupColor = group != null ? group.highlightColor() : COL_AQUA;

        return new OfferEntryWidget(
                offer.id(),
                x, y, w, h, cardMode,
                offer.getPrimaryIconStack(),
                itemCount,
                offer.getResolvedTitleComponent(),
                priceText,
                priceColor,
                barterIcon,
                limitHint,
                fav,
                affordable,
                blocked,
                effectiveGroupId,
                groupColor,
                () -> effectiveGroupId != null && effectiveGroupId.equals(hoveredGroupId),
                () -> buildCooldownOverlayText(offerStates.get(offer.id()), cardMode),
                () -> sendToggleFavorite(offer.id()),
                bulk -> {
                    ShopService.OfferRuntimeState latest = offerStates.get(offer.id());
                    int qty = 1;
                    if (bulk && offer.rules().allowBulk()) {
                        qty = Math.min(16, computeMaxAffordable(offer, latest));
                    }
                    sendExecuteOffer(offer.id(), Math.max(1, qty));
                },
                () -> buildOfferTooltip(offer, offerStates.get(offer.id()), favorites.contains(offer.id()))
        );
    }

    @OnlyIn(Dist.CLIENT)
    private void rebuildWithdrawModal() {
        lastRenderedModalHash = computeModalVisualHash();
        withdrawModalContent.clearAllWidgets();
        boolean showTransfer = hasTeam;
        boolean isTeam = activeAccount == AccountType.TEAM && hasTeam;
        boolean withdrawBlocked = isTeam && !canTeamWithdraw;

        transferField.setVisible(withdrawModalOpen && showTransfer);
        transferField.setActive(withdrawModalOpen && showTransfer);
        smartWithdrawField.setVisible(withdrawModalOpen);
        smartWithdrawField.setActive(withdrawModalOpen);

        // ===== 1. DRAGGABLE TITLE BAR (y=0..20) =====
        LabelWidget titleLbl = new LabelWidget(8, 7, Component.translatable("nekoshop.ui.modal_title"));
        titleLbl.setClientSideWidget();
        titleLbl.setTextColor(COL_AQUA);
        withdrawModalContent.addWidget(titleLbl);

        ButtonWidget closeBtn = new ButtonWidget(236, 4, 14, 14,
                makeFlatBtnTex("x", 0x7826161A, 0xAAFF6B6B, 0xFFFF9090),
                cd -> {
                    if (cd.isRemote) {
                        setWithdrawModalOpen(false);
                    }
                });
        closeBtn.setClientSideWidget();
        withdrawModalContent.addWidget(closeBtn);

        // ===== 2. CLICKABLE ACCOUNT SELECTOR CARDS (y=25..55) =====
        // Left: Personal Account Card (x=8, w=117, h=30)
        boolean personalActive = !isTeam;
        WidgetGroup personalCard = new WidgetGroup(8, 25, 117, 30);
        personalCard.setClientSideWidget();
        personalCard.setBackground(new GuiTextureGroup(
                new ColorRectTexture(personalActive ? 0x80241D0F : 0x4810141C),
                new ColorBorderTexture(1, personalActive ? 0xCCFFD54F : COL_PANEL_BORDER)
        ));
        if (personalActive) {
            ImageWidget accent = new ImageWidget(1, 1, 2, 28, new ColorRectTexture(COL_GOLD));
            accent.setClientSideWidget();
            personalCard.addWidget(accent);
        }
        ImageWidget pIcon = new ImageWidget(6, 4, 10, 10, ICON_PERSONAL);
        pIcon.setClientSideWidget();
        personalCard.addWidget(pIcon);

        LabelWidget pTitle = new LabelWidget(19, 5, Component.translatable("nekoshop.ui.modal_personal_card"));
        pTitle.setClientSideWidget();
        pTitle.setTextColor(personalActive ? COL_GOLD : COL_TEXT_DIM);
        personalCard.addWidget(pTitle);

        LabelWidget pBal = new LabelWidget(6, 17, NekoShopConfig.formatCurrency(personalBalance));
        pBal.setClientSideWidget();
        pBal.setTextColor(personalActive ? COL_TEXT_MAIN : COL_TEXT_DIM);
        personalCard.addWidget(pBal);

        ButtonWidget pClick = new ButtonWidget(0, 0, 117, 30, IGuiTexture.EMPTY, cd -> {
            if (cd.isRemote && activeAccount != AccountType.PERSONAL) {
                NekoShopConfig.setClientPreferredAccount(AccountType.PERSONAL);
                sendSwitchAccount(AccountType.PERSONAL, false);
            }
        });
        pClick.setClientSideWidget();
        pClick.setHoverTexture(new ColorRectTexture(0x1EFFFFFF));
        pClick.setHoverTooltips(List.of(
                Component.translatable("nekoshop.ui.modal_personal_card").withStyle(ChatFormatting.GOLD),
                Component.translatable(personalActive
                                ? "nekoshop.ui.modal_account_selected"
                                : "nekoshop.ui.modal_account_click_select")
                        .withStyle(personalActive ? ChatFormatting.GREEN : ChatFormatting.GRAY)
        ));
        personalCard.addWidget(pClick);
        withdrawModalContent.addWidget(personalCard);

        // Right: Team Account Card (x=131, w=117, h=30)
        boolean teamActive = isTeam;
        WidgetGroup teamCard = new WidgetGroup(131, 25, 117, 30);
        teamCard.setClientSideWidget();
        teamCard.setBackground(new GuiTextureGroup(
                new ColorRectTexture(teamActive ? 0x8010252E : (hasTeam ? 0x4810141C : 0x30090B10)),
                new ColorBorderTexture(1, teamActive ? 0xCC55FFFF : (hasTeam ? COL_PANEL_BORDER : 0x26FFFFFF))
        ));
        if (teamActive) {
            ImageWidget accent = new ImageWidget(1, 1, 2, 28, new ColorRectTexture(COL_AQUA));
            accent.setClientSideWidget();
            teamCard.addWidget(accent);
        }
        ImageWidget tIcon = new ImageWidget(6, 4, 10, 10, ICON_TEAM);
        tIcon.setClientSideWidget();
        teamCard.addWidget(tIcon);

        String teamTitleStr = hasTeam && !teamName.isBlank()
                ? truncate(teamName, 12)
                : Component.translatable("nekoshop.ui.modal_team_card").getString();
        LabelWidget tTitle = new LabelWidget(19, 5, teamTitleStr);
        tTitle.setClientSideWidget();
        tTitle.setTextColor(teamActive ? COL_AQUA : COL_TEXT_DIM);
        teamCard.addWidget(tTitle);

        String tBalStr = hasTeam
                ? NekoShopConfig.formatCurrency(teamBalance)
                : Component.translatable(teamFeatureEnabled ? "nekoshop.ui.modal_no_team" : "nekoshop.ui.modal_team_off").getString();
        LabelWidget tBal = new LabelWidget(6, 17, tBalStr);
        tBal.setClientSideWidget();
        tBal.setTextColor(teamActive ? COL_AQUA : (hasTeam ? COL_TEXT_DIM : 0xFF757D8C));
        teamCard.addWidget(tBal);

        ButtonWidget tClick = new ButtonWidget(0, 0, 117, 30, IGuiTexture.EMPTY, cd -> {
            if (cd.isRemote) {
                if (!teamFeatureEnabled) {
                    showLocalToast(Component.translatable("nekoshop.msg.team_disabled").getString(), false);
                    return;
                }
                if (!hasTeam) {
                    showLocalToast(Component.translatable("nekoshop.msg.no_team").getString(), false);
                    return;
                }
                if (activeAccount != AccountType.TEAM) {
                    NekoShopConfig.setClientPreferredAccount(AccountType.TEAM);
                    sendSwitchAccount(AccountType.TEAM, false);
                }
            }
        });
        tClick.setClientSideWidget();
        if (hasTeam) {
            tClick.setHoverTexture(new ColorRectTexture(0x1E55FFFF));
        }
        List<Component> teamTips = new ArrayList<>();
        teamTips.add(hasTeam
                ? Component.translatable("nekoshop.ui.account_team", teamName).withStyle(ChatFormatting.AQUA)
                : Component.translatable("nekoshop.ui.modal_team_card").withStyle(ChatFormatting.GRAY));
        if (!teamFeatureEnabled) {
            teamTips.add(Component.translatable("nekoshop.msg.team_disabled").withStyle(ChatFormatting.RED));
        } else if (!hasTeam) {
            teamTips.add(Component.translatable("nekoshop.ui.join_ftb_team_hint").withStyle(ChatFormatting.GRAY));
        } else {
            teamTips.add(Component.translatable(teamActive
                            ? "nekoshop.ui.modal_account_selected"
                            : "nekoshop.ui.modal_account_click_select")
                    .withStyle(teamActive ? ChatFormatting.GREEN : ChatFormatting.GRAY));
        }
        tClick.setHoverTooltips(teamTips);
        teamCard.addWidget(tClick);
        withdrawModalContent.addWidget(teamCard);

        // ===== 3. SECTION 1: PHYSICAL COIN EXCHANGE (y=60..146) =====
        Component secTitle = Component.translatable("nekoshop.ui.coin_section_title")
                .append(Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY))
                .append(Component.translatable(isTeam ? "nekoshop.ui.team_short" : "nekoshop.ui.personal_short")
                        .withStyle(isTeam ? ChatFormatting.AQUA : ChatFormatting.GOLD));
        LabelWidget coinSecLbl = new LabelWidget(8, 63, secTitle);
        coinSecLbl.setClientSideWidget();
        coinSecLbl.setTextColor(COL_TEXT_MAIN);
        withdrawModalContent.addWidget(coinSecLbl);

        ButtonWidget depAllBtn = new ButtonWidget(184, 60, 64, 14,
                makeFlatBtnTex(Component.translatable("nekoshop.ui.deposit_all").getString(),
                        0x78142B22, 0xAA55FF55, 0xFF90FFAE),
                cd -> {
                    if (cd.isRemote) {
                        sendDepositAll();
                    }
                });
        depAllBtn.setClientSideWidget();
        depAllBtn.setHoverTooltips(List.of(
                Component.translatable("nekoshop.ui.deposit_all").withStyle(ChatFormatting.GREEN),
                Component.translatable(isTeam
                                ? "nekoshop.ui.deposit_all_tip_team"
                                : "nekoshop.ui.deposit_all_tip_personal")
                        .withStyle(ChatFormatting.GRAY)
        ));
        withdrawModalContent.addWidget(depAllBtn);

        List<PhysicalCoinEntry> coins = ShopDataManager.get().getPhysicalCoins();
        DraggableScrollableWidgetGroup coinGrid = new DraggableScrollableWidgetGroup(8, 77, 240, 52);
        coinGrid.setClientSideWidget();
        coinGrid.setBackground(new GuiTextureGroup(
                new ColorRectTexture(0x6607090E),
                new ColorBorderTexture(1, COL_PANEL_BORDER)
        ));
        coinGrid.setYScrollBarWidth(3);
        coinGrid.setYBarStyle(new ColorRectTexture(COL_SCROLL_TRACK), new ColorRectTexture(COL_SCROLL_THUMB));
        withdrawModalContent.addWidget(coinGrid);

        if (coins.isEmpty()) {
            LabelWidget none = new LabelWidget(8, 20, Component.translatable("nekoshop.ui.no_physical_coins"));
            none.setClientSideWidget();
            none.setTextColor(COL_TEXT_DIM);
            coinGrid.addWidget(none);
        } else {
            int cols = 4;
            int cw = 55;
            int ch = 22;
            for (int i = 0; i < coins.size(); i++) {
                final int coinIdx = i;
                PhysicalCoinEntry coin = coins.get(i);
                ItemStack stack = coin.createStack(1);
                int col = i % cols;
                int row = i / cols;
                int cx = 3 + col * (cw + 3);
                int cy = 3 + row * (ch + 3);

                boolean disabled = withdrawBlocked || !coin.allowWithdraw();
                WidgetGroup card = new WidgetGroup(cx, cy, cw, ch);
                card.setClientSideWidget();
                card.setBackground(new GuiTextureGroup(
                        new ColorRectTexture(disabled ? 0x44101218 : 0x6C151B26),
                        new ColorBorderTexture(1, disabled ? 0x55FF5555 : COL_BTN_BORDER)
                ));

                ImageWidget icon = new ImageWidget(3, 3, 16, 16, new ItemStackTexture(stack));
                icon.setClientSideWidget();
                card.addWidget(icon);

                LabelWidget valLbl = new LabelWidget(21, 7, String.valueOf(coin.value()));
                valLbl.setClientSideWidget();
                valLbl.setTextColor(disabled ? COL_TEXT_DIM : COL_GOLD);
                card.addWidget(valLbl);

                ButtonWidget click = new ButtonWidget(0, 0, cw, ch, IGuiTexture.EMPTY, cd -> {
                    if (cd.isRemote) {
                        int count = cd.button == 1 ? 64 : (cd.isShiftClick ? 10 : 1);
                        sendWithdrawCoin(coinIdx, count);
                    }
                });
                click.setClientSideWidget();
                click.setHoverTexture(new ColorRectTexture(0x2855FFFF));
                List<Component> tips = new ArrayList<>();
                tips.add(stack.getHoverName().copy().withStyle(ChatFormatting.AQUA));
                tips.add(Component.translatable("nekoshop.ui.coin_unit_value", NekoShopConfig.formatCurrency(coin.value()))
                        .withStyle(ChatFormatting.GOLD));
                if (!coin.allowWithdraw()) {
                    tips.add(Component.translatable("nekoshop.msg.withdraw_disabled").withStyle(ChatFormatting.RED));
                } else if (withdrawBlocked) {
                    tips.add(Component.translatable("nekoshop.msg.team_withdraw_denied").withStyle(ChatFormatting.RED));
                } else {
                    tips.add(Component.translatable("nekoshop.ui.coin_click_hint").withStyle(ChatFormatting.GRAY));
                }
                click.setHoverTooltips(tips);
                card.addWidget(click);
                coinGrid.addWidget(card);
            }
        }

        // Smart Withdraw Row (y=132..146)
        LabelWidget amtLbl = new LabelWidget(8, 135, Component.translatable("nekoshop.ui.withdraw_amount_label"));
        amtLbl.setClientSideWidget();
        amtLbl.setTextColor(COL_TEXT_DIM);
        withdrawModalContent.addWidget(amtLbl);

        WidgetGroup smartFieldBg = new WidgetGroup(54, 132, 116, 14);
        smartFieldBg.setClientSideWidget();
        smartFieldBg.setBackground(new GuiTextureGroup(
                new ColorRectTexture(COL_INPUT_BG),
                new ColorBorderTexture(1, COL_BTN_BORDER)
        ));
        withdrawModalContent.addWidget(smartFieldBg);

        ButtonWidget smartBtn = new ButtonWidget(174, 132, 74, 14,
                makeFlatBtnTex(Component.translatable("nekoshop.ui.smart_withdraw").getString(),
                        withdrawBlocked ? 0x5516181F : 0x782C2414,
                        withdrawBlocked ? COL_PANEL_BORDER : 0xAAFFD54F,
                        withdrawBlocked ? COL_TEXT_DIM : COL_GOLD),
                cd -> {
                    if (cd.isRemote) {
                        sendWithdrawSmart(smartWithdrawAmount);
                    }
                });
        smartBtn.setClientSideWidget();
        smartBtn.setHoverTooltips(List.of(
                Component.translatable("nekoshop.ui.smart_withdraw").withStyle(ChatFormatting.GOLD),
                Component.translatable(withdrawBlocked
                                ? "nekoshop.msg.team_withdraw_denied"
                                : "nekoshop.ui.smart_withdraw_tip")
                        .withStyle(withdrawBlocked ? ChatFormatting.RED : ChatFormatting.GRAY)
        ));
        withdrawModalContent.addWidget(smartBtn);

        // ===== 4. SECTION 2: ACCOUNT TRANSFER (y=152..184) =====
        ImageWidget secDivider = new ImageWidget(8, 152, 240, 1, new ColorRectTexture(0x28FFFFFF));
        secDivider.setClientSideWidget();
        withdrawModalContent.addWidget(secDivider);

        LabelWidget trSecLbl = new LabelWidget(8, 156, Component.translatable("nekoshop.ui.transfer_section_title"));
        trSecLbl.setClientSideWidget();
        trSecLbl.setTextColor(COL_TEXT_MAIN);
        withdrawModalContent.addWidget(trSecLbl);

        if (showTransfer) {
            if (!canTeamWithdraw) {
                LabelWidget restrictLbl = new LabelWidget(118, 156, Component.translatable("nekoshop.ui.team_withdraw_restricted_short"));
                restrictLbl.setClientSideWidget();
                restrictLbl.setTextColor(COL_RED);
                withdrawModalContent.addWidget(restrictLbl);
            }

            WidgetGroup trFieldBg = new WidgetGroup(8, 169, 76, 14);
            trFieldBg.setClientSideWidget();
            trFieldBg.setBackground(new GuiTextureGroup(
                    new ColorRectTexture(COL_INPUT_BG),
                    new ColorBorderTexture(1, COL_BTN_BORDER)
            ));
            withdrawModalContent.addWidget(trFieldBg);

            ButtonWidget toTeamBtn = new ButtonWidget(88, 169, 78, 14,
                    makeFlatBtnTex(Component.translatable("nekoshop.ui.to_team").getString(),
                            0x78142A32, 0xAA55FFFF, COL_TEXT_MAIN),
                    cd -> {
                        if (cd.isRemote) {
                            sendTransfer(true, transferAmount);
                        }
                    });
            toTeamBtn.setClientSideWidget();
            toTeamBtn.setHoverTooltips(List.of(
                    Component.translatable("nekoshop.ui.to_team_tip").withStyle(ChatFormatting.AQUA)
            ));
            withdrawModalContent.addWidget(toTeamBtn);

            ButtonWidget toPersonalBtn = new ButtonWidget(170, 169, 78, 14,
                    makeFlatBtnTex(Component.translatable("nekoshop.ui.to_personal").getString(),
                            canTeamWithdraw ? 0x781B253A : 0x5516181F,
                            canTeamWithdraw ? 0xAA6EA8FF : COL_PANEL_BORDER,
                            canTeamWithdraw ? COL_TEXT_MAIN : COL_TEXT_DIM),
                    cd -> {
                        if (cd.isRemote) {
                            sendTransfer(false, transferAmount);
                        }
                    });
            toPersonalBtn.setClientSideWidget();
            toPersonalBtn.setHoverTooltips(List.of(
                    Component.translatable(canTeamWithdraw
                                    ? "nekoshop.ui.to_personal_tip"
                                    : "nekoshop.msg.team_withdraw_denied")
                            .withStyle(canTeamWithdraw ? ChatFormatting.GOLD : ChatFormatting.RED)
            ));
            withdrawModalContent.addWidget(toPersonalBtn);
        } else {
            LabelWidget hint = new LabelWidget(8, 171, Component.translatable(
                    teamFeatureEnabled ? "nekoshop.ui.join_ftb_team_hint" : "nekoshop.msg.team_disabled"
            ));
            hint.setClientSideWidget();
            hint.setTextColor(COL_TEXT_DIM);
            withdrawModalContent.addWidget(hint);
        }
    }

    // ==================== NATIVE VANILLA TOOLTIP BUILDERS ====================

    @OnlyIn(Dist.CLIENT)
    private List<Component> buildOfferTooltip(ShopOffer offer,
                                              @Nullable ShopService.OfferRuntimeState st,
                                              boolean fav) {
        List<Component> lines = new ArrayList<>();
        int primaryCount = getPrimaryItemCount(offer);

        // 1. Header: "<count> <title>" (defaults to Aqua, preserving custom style / § codes)
        String headerPrefix = primaryCount > 1 ? primaryCount + " " : "";
        String favMark = fav ? " ★" : "";
        var header = Component.empty().withStyle(ChatFormatting.AQUA);
        if (!headerPrefix.isEmpty()) {
            header.append(headerPrefix);
        }
        header.append(offer.getResolvedTitleComponent());
        if (!favMark.isEmpty()) {
            header.append(Component.literal(favMark).withStyle(ChatFormatting.GOLD));
        }
        lines.add(header);

        if (!ShopTextUtil.isEmpty(offer.description())) {
            lines.add(Component.empty().withStyle(ChatFormatting.GRAY).append(offer.getDescriptionComponent()));
        }

        // 2. Requires section
        boolean allInputsOk = canAffordSingle(offer, st);
        lines.add(Component.empty());
        lines.add(Component.translatable("nekoshop.tooltip.requires")
                .withStyle(allInputsOk ? ChatFormatting.GREEN : ChatFormatting.RED));

        int usedCount = getScalingUsedCount(st);
        if (offer.currencyInput() > 0L) {
            long cost = offer.rules().priceScaling().computeSingleCost(offer.currencyInput(), usedCount);
            boolean enough = getActiveBalance() >= cost;
            String sym = NekoShopConfig.getCurrencySymbol();
            Component line = Component.literal(" " + cost + " " + (sym.isBlank()
                    ? Component.translatable("nekoshop.tooltip.currency_name").getString()
                    : sym));
            if (offer.rules().priceScaling().mode() != OfferRules.ScalingMode.NONE && usedCount > 0) {
                line = line.copy().append(Component.translatable("nekoshop.tooltip.scaled_tag"));
            }
            lines.add(line.copy().withStyle(enough ? ChatFormatting.GREEN : ChatFormatting.RED));
        }

        for (ItemRequirement req : offer.itemInputs()) {
            int have = ShopService.countMatchingItems(player.getInventory(), req);
            boolean enough = have >= req.count();
            Component itemName = req.getDisplayName();
            Component line = Component.literal(" " + req.count() + " ").append(itemName);
            if (!enough) {
                line = line.copy().append(" (" + have + "/" + req.count() + ")");
            }
            lines.add(line.copy().withStyle(enough ? ChatFormatting.GREEN : ChatFormatting.RED));
        }

        // 3. Gives section (shown for currency outputs or multiple outputs)
        if (offer.currencyOutput() > 0L || offer.itemOutputs().size() > 1) {
            lines.add(Component.empty());
            lines.add(Component.translatable("nekoshop.tooltip.gives").withStyle(ChatFormatting.GOLD));
            for (ShopOffer.ItemReward rew : offer.itemOutputs()) {
                lines.add(Component.literal(" " + rew.count() + " ")
                        .append(rew.getDisplayStack().getHoverName())
                        .withStyle(ChatFormatting.WHITE));
            }
            if (offer.currencyOutput() > 0L) {
                lines.add(Component.literal(" +" + NekoShopConfig.formatCurrency(offer.currencyOutput()))
                        .withStyle(ChatFormatting.GOLD));
            }
        }

        // 4. Rules / Group Quota / Offer Quota / Reset / Lock section
        boolean addedRuleGap = false;
        OfferGroup group = offer.groupId() != null ? ShopDataManager.get().getGroup(offer.groupId()) : null;
        if (st != null) {
            if (!st.unlocked()) {
                lines.add(Component.empty());
                addedRuleGap = true;
                lines.add(Component.translatable(st.lockReasonKey()).withStyle(ChatFormatting.RED));
                if (!ShopTextUtil.isEmpty(offer.rules().lockHint())) {
                    lines.add(Component.empty().withStyle(ChatFormatting.YELLOW).append(offer.rules().lockHint()));
                }
            }
            if (!st.accountAllowed()) {
                if (!addedRuleGap) {
                    lines.add(Component.empty());
                    addedRuleGap = true;
                }
                Component msg = offer.rules().accountPolicy() == OfferRules.AccountPolicy.TEAM_ONLY
                        ? Component.translatable("nekoshop.msg.team_account_required")
                        : Component.translatable("nekoshop.msg.personal_account_required");
                lines.add(msg.copy().withStyle(ChatFormatting.RED));
            }
            if (group != null) {
                if (st.hasGroupLimit()) {
                    if (!addedRuleGap) {
                        lines.add(Component.empty());
                        addedRuleGap = true;
                    }
                    int others = Math.max(0, ShopDataManager.get().countOffersInGroup(group.id()) - 1);
                    if (others > 0) {
                        lines.add(Component.translatable("nekoshop.tooltip.group_shared_with", others)
                                .withStyle(ChatFormatting.AQUA));
                        lines.add(Component.empty());
                    }
                    if (group.limitScope() == OfferRules.LimitScope.TEAM) {
                        lines.add(Component.translatable(st.groupEffectiveTeamScope()
                                        ? "nekoshop.tooltip.shared_team"
                                        : "nekoshop.tooltip.shared_team_fallback")
                                .withStyle(ChatFormatting.AQUA));
                    } else if (group.limitScope() == OfferRules.LimitScope.GLOBAL) {
                        lines.add(Component.translatable("nekoshop.tooltip.shared_global")
                                .withStyle(ChatFormatting.AQUA));
                    }
                    lines.add(Component.translatable("nekoshop.tooltip.remaining_uses",
                                    st.groupRemainingUses(), st.groupMaxUses())
                            .withStyle(st.groupRemainingUses() <= 0 ? ChatFormatting.RED : ChatFormatting.DARK_AQUA));
                    lines.add(buildResetDescription(
                            group.resetPolicy(), group.resetIntervalSeconds(), group.alignFixedResetWindow(),
                            group.mcDayInterval(), st.groupUsedCount(), st.groupSecondsUntilReset()
                    ).copy().withStyle(ChatFormatting.DARK_AQUA));
                }
                if (st.groupCooldownRemainingSec() > 0L) {
                    if (!addedRuleGap) {
                        lines.add(Component.empty());
                        addedRuleGap = true;
                    }
                    lines.add(Component.translatable("nekoshop.tooltip.cooldown_active",
                                    formatDuration(st.groupCooldownRemainingSec()))
                            .withStyle(ChatFormatting.RED));
                } else if (group.cooldownSeconds() > 0L) {
                    if (!addedRuleGap) {
                        lines.add(Component.empty());
                        addedRuleGap = true;
                    }
                    lines.add(Component.translatable("nekoshop.tooltip.cooldown_rule",
                                    formatDuration(group.cooldownSeconds()))
                            .withStyle(ChatFormatting.DARK_AQUA));
                }
            }
            if (st.hasOfferLimit()) {
                if (!addedRuleGap || st.hasGroupLimit()) {
                    lines.add(Component.empty());
                    addedRuleGap = true;
                }
                if (offer.rules().limitScope() == OfferRules.LimitScope.TEAM) {
                    lines.add(Component.translatable(st.effectiveTeamScope()
                                    ? "nekoshop.tooltip.shared_team"
                                    : "nekoshop.tooltip.shared_team_fallback")
                            .withStyle(ChatFormatting.AQUA));
                } else if (offer.rules().limitScope() == OfferRules.LimitScope.GLOBAL) {
                    lines.add(Component.translatable("nekoshop.tooltip.shared_global")
                            .withStyle(ChatFormatting.AQUA));
                }
                lines.add(Component.translatable("nekoshop.tooltip.remaining_uses",
                                st.offerRemainingUses(), st.maxUses())
                        .withStyle(st.offerRemainingUses() <= 0 ? ChatFormatting.RED : ChatFormatting.DARK_AQUA));
                lines.add(buildResetDescription(
                        offer.rules().resetPolicy(), offer.rules().resetIntervalSeconds(),
                        offer.rules().alignFixedResetWindow(), offer.rules().mcDayInterval(),
                        st.usedCount(), st.secondsUntilReset()
                ).copy().withStyle(ChatFormatting.DARK_AQUA));
            }
            if (st.cooldownRemainingSec() > 0L) {
                if (!addedRuleGap) {
                    lines.add(Component.empty());
                    addedRuleGap = true;
                }
                lines.add(Component.translatable("nekoshop.tooltip.cooldown_active", formatDuration(st.cooldownRemainingSec()))
                        .withStyle(ChatFormatting.RED));
            } else if (offer.rules().cooldownSeconds() > 0L) {
                if (!addedRuleGap) {
                    lines.add(Component.empty());
                    addedRuleGap = true;
                }
                lines.add(Component.translatable("nekoshop.tooltip.cooldown_rule", formatDuration(offer.rules().cooldownSeconds()))
                        .withStyle(ChatFormatting.DARK_AQUA));
            }
        }

        // 5. Action hints
        lines.add(Component.empty());
        lines.add(Component.translatable("nekoshop.tooltip.click_buy").withStyle(ChatFormatting.GRAY));
        if (offer.rules().allowBulk()) {
            lines.add(Component.translatable("nekoshop.tooltip.shift_click_bulk").withStyle(ChatFormatting.GRAY));
        }
        lines.add(Component.translatable("nekoshop.tooltip.ctrl_click_favorite").withStyle(ChatFormatting.GRAY));
        return lines;
    }

    private Component buildResetDescription(OfferRules.ResetPolicy resetPolicy,
                                            long resetIntervalSeconds,
                                            boolean alignFixedResetWindow,
                                            int mcDayInterval,
                                            int usedCount,
                                            long secondsUntilReset) {
        if (resetPolicy == OfferRules.ResetPolicy.NEVER) {
            return Component.translatable("nekoshop.tooltip.reset_never");
        }
        if (!alignFixedResetWindow && usedCount == 0) {
            if (resetPolicy == OfferRules.ResetPolicy.MC_DAY) {
                return Component.translatable("nekoshop.tooltip.reset_after_trade_mc_day", mcDayInterval);
            }
            return Component.translatable("nekoshop.tooltip.reset_after_trade", formatDuration(secondsUntilReset));
        }
        return Component.translatable("nekoshop.tooltip.reset_in", formatDuration(secondsUntilReset));
    }

    @OnlyIn(Dist.CLIENT)
    private List<Component> buildPersonalAccountTooltip() {
        List<Component> lines = new ArrayList<>();
        boolean active = activeAccount == AccountType.PERSONAL || !hasTeam;
        lines.add(Component.translatable("nekoshop.ui.account_personal").withStyle(active ? ChatFormatting.GOLD : ChatFormatting.WHITE));
        lines.add(Component.translatable("nekoshop.ui.personal_bal", NekoShopConfig.formatCurrency(personalBalance))
                .withStyle(ChatFormatting.YELLOW));
        if (!active) {
            lines.add(Component.translatable("nekoshop.ui.click_switch_mode").withStyle(ChatFormatting.GRAY));
        }
        return lines;
    }

    @OnlyIn(Dist.CLIENT)
    private List<Component> buildTeamAccountTooltip() {
        List<Component> lines = new ArrayList<>();
        boolean active = activeAccount == AccountType.TEAM && hasTeam;
        if (!teamFeatureEnabled) {
            lines.add(Component.translatable("nekoshop.ui.team_short").withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("nekoshop.msg.team_disabled").withStyle(ChatFormatting.RED));
            return lines;
        }
        if (!hasTeam) {
            lines.add(Component.translatable("nekoshop.ui.team_short").withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("nekoshop.ui.join_ftb_team_hint").withStyle(ChatFormatting.GRAY));
            return lines;
        }
        lines.add(Component.translatable("nekoshop.ui.account_team", teamName)
                .withStyle(active ? ChatFormatting.AQUA : ChatFormatting.WHITE));
        lines.add(Component.translatable("nekoshop.ui.team_bal", NekoShopConfig.formatCurrency(teamBalance))
                .withStyle(ChatFormatting.AQUA));
        if (!active) {
            lines.add(Component.translatable("nekoshop.ui.click_switch_mode").withStyle(ChatFormatting.GRAY));
        }
        return lines;
    }

    @OnlyIn(Dist.CLIENT)
    private List<Component> buildBalanceBoxTooltip() {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("nekoshop.ui.all_balances_title").withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable("nekoshop.ui.personal_bal", NekoShopConfig.formatCurrency(personalBalance))
                .withStyle(ChatFormatting.GOLD));
        if (hasTeam) {
            lines.add(Component.translatable("nekoshop.ui.team_bal", NekoShopConfig.formatCurrency(teamBalance))
                    .withStyle(ChatFormatting.AQUA));
        }
        lines.add(Component.empty());
        lines.add(Component.translatable("nekoshop.ui.click_open_withdraw").withStyle(ChatFormatting.GRAY));
        return lines;
    }

    @OnlyIn(Dist.CLIENT)
    private List<Component> buildSortButtonTooltip() {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable(sortMode == SortMode.SMART ? "nekoshop.sort.smart_title" : "nekoshop.sort.name_title")
                .withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable(sortMode == SortMode.SMART ? "nekoshop.sort.smart_desc" : "nekoshop.sort.name_desc")
                .withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("nekoshop.ui.click_switch_mode").withStyle(ChatFormatting.DARK_GRAY));
        return lines;
    }

    @OnlyIn(Dist.CLIENT)
    private List<Component> buildViewButtonTooltip() {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable(displayMode == DisplayMode.LIST ? "nekoshop.view.list_title" : "nekoshop.view.card_title")
                .withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable("nekoshop.ui.click_switch_mode").withStyle(ChatFormatting.GRAY));
        return lines;
    }

    // ==================== FILTERING & SORTING HELPERS ====================

    private static String stripFormattingSafe(@Nullable String raw) {
        if (raw == null) {
            return "";
        }
        String stripped = ChatFormatting.stripFormatting(raw);
        return stripped != null ? stripped : raw;
    }

    private record OfferBucket(@Nullable OfferGroup group, List<ShopOffer> offers) {
        String sortLabel() {
            return stripFormattingSafe(group != null ? group.getLocalizedName() : offers.get(0).getResolvedTitle());
        }

        int sortOrder() {
            return group != null ? group.sortOrder() : offers.get(0).sortOrder();
        }

        String sortId() {
            return group != null ? group.id().toString() : offers.get(0).id().toString();
        }
    }

    private List<ShopOffer> getFilteredAndSortedOffers() {
        ShopDataManager dm = ShopDataManager.get();
        List<ShopOffer> source = selectedCategoryId != null
                ? dm.getOffersForCategory(selectedCategoryId)
                : dm.getActiveOffers();

        String q = searchQuery.toLowerCase(Locale.ROOT);
        List<ShopOffer> filtered = new ArrayList<>();
        for (ShopOffer offer : source) {
            ShopService.OfferRuntimeState st = offerStates.get(offer.id());
            if (st != null) {
                if (!st.unlocked() && offer.rules().hideWhenLocked()) {
                    continue;
                }
                if (st.isSoldOut() && offer.rules().hideWhenSoldOut()) {
                    continue;
                }
            }
            if (!q.isEmpty()) {
                OfferGroup grp = offer.groupId() != null ? dm.getGroup(offer.groupId()) : null;
                boolean match = stripFormattingSafe(offer.getResolvedTitle()).toLowerCase(Locale.ROOT).contains(q)
                        || stripFormattingSafe(offer.getLocalizedDescription()).toLowerCase(Locale.ROOT).contains(q)
                        || offer.id().toString().toLowerCase(Locale.ROOT).contains(q)
                        || (grp != null && (stripFormattingSafe(grp.getLocalizedName()).toLowerCase(Locale.ROOT).contains(q)
                        || grp.id().toString().toLowerCase(Locale.ROOT).contains(q)));
                if (!match) {
                    continue;
                }
            }
            filtered.add(offer);
        }

        Collator collator = Collator.getInstance(Locale.getDefault());
        Comparator<ShopOffer> byName = (a, b) -> collator.compare(
                stripFormattingSafe(a.getResolvedTitle()),
                stripFormattingSafe(b.getResolvedTitle())
        );
        Comparator<ShopOffer> innerComp = sortMode == SortMode.NAME
                ? byName.thenComparing(o -> o.id().toString())
                : Comparator.comparingInt(this::computeSmartTier)
                        .thenComparingInt(ShopOffer::sortOrder)
                        .thenComparing(byName);

        // Partition into group buckets & ungrouped singletons so same-group offers ALWAYS stay adjacent
        Map<ResourceLocation, List<ShopOffer>> groupBuckets = new LinkedHashMap<>();
        List<OfferBucket> units = new ArrayList<>();
        for (ShopOffer offer : filtered) {
            OfferGroup grp = offer.groupId() != null ? dm.getGroup(offer.groupId()) : null;
            if (grp != null) {
                groupBuckets.computeIfAbsent(grp.id(), k -> {
                    List<ShopOffer> list = new ArrayList<>();
                    units.add(new OfferBucket(grp, list));
                    return list;
                }).add(offer);
            } else {
                List<ShopOffer> single = new ArrayList<>(1);
                single.add(offer);
                units.add(new OfferBucket(null, single));
            }
        }

        for (OfferBucket bucket : units) {
            if (bucket.offers().size() > 1) {
                bucket.offers().sort(innerComp);
            }
        }

        Comparator<OfferBucket> bucketByName = (a, b) -> collator.compare(a.sortLabel(), b.sortLabel());
        if (sortMode == SortMode.NAME) {
            units.sort(bucketByName.thenComparing(OfferBucket::sortId));
        } else {
            units.sort(Comparator
                    .comparingInt(this::computeBucketSmartTier)
                    .thenComparingInt(OfferBucket::sortOrder)
                    .thenComparing(bucketByName)
                    .thenComparing(OfferBucket::sortId));
        }

        List<ShopOffer> result = new ArrayList<>(filtered.size());
        for (OfferBucket bucket : units) {
            result.addAll(bucket.offers());
        }
        return result;
    }

    private int computeBucketSmartTier(OfferBucket bucket) {
        int best = 5;
        for (ShopOffer offer : bucket.offers()) {
            int tier = computeSmartTier(offer);
            if (tier < best) {
                best = tier;
            }
        }
        return best;
    }

    private int computeSmartTier(ShopOffer offer) {
        ShopService.OfferRuntimeState st = offerStates.get(offer.id());
        boolean fav = favorites.contains(offer.id());
        boolean blocked = isOfferHardBlocked(st);
        boolean affordable = !blocked && canAffordSingle(offer, st);

        if (fav && affordable) return 0;
        if (fav && !blocked) return 1;
        if (fav) return 2;
        if (affordable) return 3;
        if (!blocked) return 4;
        return 5;
    }

    private boolean isOfferHardBlocked(@Nullable ShopService.OfferRuntimeState st) {
        if (st == null) {
            return false;
        }
        return !st.unlocked() || !st.accountAllowed() || st.isSoldOut() || st.effectiveCooldownRemainingSec() > 0L;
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

    private boolean canAffordSingle(ShopOffer offer, @Nullable ShopService.OfferRuntimeState st) {
        int used = getScalingUsedCount(st);
        if (offer.currencyInput() > 0L) {
            long cost = offer.rules().priceScaling().computeSingleCost(offer.currencyInput(), used);
            if (getActiveBalance() < cost) {
                return false;
            }
        }
        for (ItemRequirement req : offer.itemInputs()) {
            if (ShopService.countMatchingItems(player.getInventory(), req) < req.count()) {
                return false;
            }
        }
        return true;
    }

    private int computeMaxAffordable(ShopOffer offer, @Nullable ShopService.OfferRuntimeState st) {
        int max = offer.rules().allowBulk() ? offer.rules().maxPerTransaction() : 1;
        if (st != null && st.hasLimit()) {
            max = Math.min(max, st.remainingUses());
        }
        for (ItemRequirement req : offer.itemInputs()) {
            int have = ShopService.countMatchingItems(player.getInventory(), req);
            max = Math.min(max, have / Math.max(1, req.count()));
        }
        if (offer.currencyInput() > 0L) {
            int used = getScalingUsedCount(st);
            long bal = getActiveBalance();
            int canPayCount = 0;
            long running = 0L;
            for (int i = 0; i < max; i++) {
                long step = offer.rules().priceScaling().computeSingleCost(offer.currencyInput(), used + i);
                if (running + step > bal) {
                    break;
                }
                running += step;
                canPayCount++;
            }
            max = Math.min(max, canPayCount);
        }
        return Math.max(1, max);
    }

    private int getPrimaryItemCount(ShopOffer offer) {
        if (!offer.itemOutputs().isEmpty()) {
            return offer.itemOutputs().get(0).count();
        }
        if (!offer.itemInputs().isEmpty()) {
            return offer.itemInputs().get(0).count();
        }
        return 1;
    }

    private String buildCooldownOverlayText(@Nullable ShopService.OfferRuntimeState st, boolean cardMode) {
        if (st == null || !st.unlocked()) {
            return "";
        }
        long cd = st.effectiveCooldownRemainingSec();
        if (cd > 0L) {
            String dur = formatDuration(cd);
            return cardMode ? dur : Component.translatable("nekoshop.ui.reset_overlay", dur).getString();
        }
        if (st.isSoldOut()) {
            long resetSec = -1L;
            if (st.hasGroupLimit() && st.groupRemainingUses() <= 0 && st.groupSecondsUntilReset() >= 0L) {
                resetSec = Math.max(resetSec, st.groupSecondsUntilReset());
            }
            if (st.hasOfferLimit() && st.offerRemainingUses() <= 0 && st.secondsUntilReset() >= 0L) {
                resetSec = Math.max(resetSec, st.secondsUntilReset());
            }
            if (resetSec >= 0L) {
                String dur = formatDuration(resetSec);
                return cardMode ? dur : Component.translatable("nekoshop.ui.reset_overlay", dur).getString();
            }
        }
        return "";
    }

    private String buildLimitHint(@Nullable ShopService.OfferRuntimeState st) {
        if (st == null) {
            return "";
        }
        if (!st.unlocked()) {
            return Component.translatable("nekoshop.ui.locked_short").getString();
        }
        if (st.isSoldOut()) {
            return Component.translatable("nekoshop.ui.sold_out_short").getString();
        }
        if (st.hasOfferLimit() && st.hasGroupLimit()) {
            if (st.groupRemainingUses() <= st.offerRemainingUses()) {
                return st.groupRemainingUses() + "/" + st.groupMaxUses();
            }
            return st.offerRemainingUses() + "/" + st.maxUses();
        }
        if (st.hasGroupLimit()) {
            return st.groupRemainingUses() + "/" + st.groupMaxUses();
        }
        if (st.hasOfferLimit()) {
            return st.offerRemainingUses() + "/" + st.maxUses();
        }
        return "";
    }

    private long getActiveBalance() {
        return (activeAccount == AccountType.TEAM && hasTeam) ? teamBalance : personalBalance;
    }

    private static IGuiTexture makeFlatBtnTex(String label, int bgColor, int borderColor, int textColor) {
        return new GuiTextureGroup(
                new ColorRectTexture(bgColor),
                new ColorBorderTexture(1, borderColor),
                new TextTexture(label, textColor).setDropShadow(true)
        );
    }

    private static String truncate(String s, int maxChars) {
        if (s == null) return "";
        return s.length() <= maxChars ? s : s.substring(0, Math.max(1, maxChars - 2)) + "..";
    }

    private static String formatDuration(long totalSeconds) {
        if (totalSeconds < 60) {
            return totalSeconds + "s";
        }
        long hours = totalSeconds / 3600;
        long mins = (totalSeconds % 3600) / 60;
        long secs = totalSeconds % 60;
        if (hours >= 24) {
            long days = hours / 24;
            long remH = hours % 24;
            return remH == 0 ? days + "d" : days + "d " + remH + "h";
        }
        if (hours > 0) {
            return mins == 0 && secs == 0
                    ? hours + "h"
                    : String.format(Locale.ROOT, "%dh %02dm", hours, mins);
        }
        return secs == 0
                ? mins + "m"
                : String.format(Locale.ROOT, "%dm %02ds", mins, secs);
    }

    /**
     * Draggable floating modal container using LDLib's {@link #addSelfPosition(int, int)} (same pattern as LDLib's FloatViewWidget).
     * Dragging on the title bar or any non-interactive panel area moves the whole panel and all child widgets smoothly.
     */
    private static final class DraggableModalPanel extends WidgetGroup {
        private boolean dragging = false;
        private double dragAccumX = 0.0;
        private double dragAccumY = 0.0;

        DraggableModalPanel(int x, int y, int width, int height) {
            super(x, y, width, height);
        }

        void stopDragging() {
            this.dragging = false;
            this.dragAccumX = 0.0;
            this.dragAccumY = 0.0;
        }

        @Override
        @OnlyIn(Dist.CLIENT)
        public void drawInBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
            super.drawInBackground(graphics, mouseX, mouseY, partialTicks);
            int x = getPositionX();
            int y = getPositionY();
            int w = getSizeWidth();
            // Subtle title-bar separator below the draggable header
            graphics.fill(x + 1, y + 20, x + w - 1, y + 21, dragging ? 0x6655FFFF : 0x2AFFFFFF);
        }

        @Override
        @OnlyIn(Dist.CLIENT)
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            this.dragging = false;
            if (!isVisible() || !isActive()) {
                return false;
            }
            if (super.mouseClicked(mouseX, mouseY, button)) {
                return true;
            }
            if (isMouseOverElement(mouseX, mouseY)) {
                if (button == 0) {
                    this.dragging = true;
                    this.dragAccumX = 0.0;
                    this.dragAccumY = 0.0;
                }
                return true;
            }
            return false;
        }

        @Override
        @OnlyIn(Dist.CLIENT)
        public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
            if (this.dragging && button == 0) {
                this.dragAccumX += dragX;
                this.dragAccumY += dragY;
                int dx = (int) this.dragAccumX;
                int dy = (int) this.dragAccumY;
                if (dx != 0 || dy != 0) {
                    this.dragAccumX -= dx;
                    this.dragAccumY -= dy;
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
            if (this.dragging) {
                this.dragging = false;
                return true;
            }
            return super.mouseReleased(mouseX, mouseY, button);
        }
    }
}
