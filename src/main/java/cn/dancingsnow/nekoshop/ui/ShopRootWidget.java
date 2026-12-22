package cn.dancingsnow.nekoshop.ui;

import cn.dancingsnow.nekoshop.NekoShop;
import cn.dancingsnow.nekoshop.config.NekoShopConfig;
import cn.dancingsnow.nekoshop.config.NekoShopConfig.DisplayMode;
import cn.dancingsnow.nekoshop.config.NekoShopConfig.SortMode;
import cn.dancingsnow.nekoshop.integration.ModIntegrations;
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
import com.lowdragmc.lowdraglib.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib.gui.texture.ItemStackTexture;
import com.lowdragmc.lowdraglib.gui.texture.ResourceTexture;
import com.lowdragmc.lowdraglib.gui.widget.ButtonWidget;
import com.lowdragmc.lowdraglib.gui.widget.DraggableScrollableWidgetGroup;
import com.lowdragmc.lowdraglib.gui.widget.ImageWidget;
import com.lowdragmc.lowdraglib.gui.widget.LabelWidget;
import com.lowdragmc.lowdraglib.gui.widget.TextFieldWidget;
import com.lowdragmc.lowdraglib.gui.widget.Widget;
import com.lowdragmc.lowdraglib.gui.widget.WidgetGroup;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;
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

    // Responsive dimension presets snapped to exact 6 / 7 / 8 card columns (each card 39px + 2px gap)
    private static final int WIDTH_LARGE = 442;
    private static final int HEIGHT_LARGE = 264;
    private static final int WIDTH_MEDIUM = 401;
    private static final int HEIGHT_MEDIUM = 244;

    private final int guiWidth;
    private final int guiHeight;
    private final int rightPanelW;
    private final int offerListW;
    private final int offerListH;
    private final int searchBoxW;
    private final int balFrameY;

    public static int[] resolvePreferredDimensions(boolean isClient) {
        if (!isClient) {
            return new int[]{GUI_WIDTH, GUI_HEIGHT};
        }
        return resolveClientDimensions();
    }

    @OnlyIn(Dist.CLIENT)
    private static int[] resolveClientDimensions() {
        NekoShopConfig.WindowSizeMode mode = NekoShopConfig.getClientWindowSizeMode();
        if (mode == NekoShopConfig.WindowSizeMode.COMPACT) {
            return new int[]{GUI_WIDTH, GUI_HEIGHT};
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.getWindow() == null) {
            return new int[]{GUI_WIDTH, GUI_HEIGHT};
        }
        int screenW = mc.getWindow().getGuiScaledWidth();
        int screenH = mc.getWindow().getGuiScaledHeight();
        if (mode == NekoShopConfig.WindowSizeMode.LARGE) {
            if (screenW >= WIDTH_LARGE + 12 && screenH >= HEIGHT_LARGE + 6) {
                return new int[]{WIDTH_LARGE, HEIGHT_LARGE};
            }
            if (screenW >= WIDTH_MEDIUM + 12 && screenH >= HEIGHT_MEDIUM + 6) {
                return new int[]{WIDTH_MEDIUM, HEIGHT_MEDIUM};
            }
            return new int[]{GUI_WIDTH, GUI_HEIGHT};
        }
        // AUTO: balanced sizing that leaves comfortable margin for sidebars (e.g. JEI)
        if (screenW >= 680 && screenH >= 360) {
            return new int[]{WIDTH_LARGE, HEIGHT_LARGE};
        }
        if (screenW >= 440 && screenH >= 280) {
            return new int[]{WIDTH_MEDIUM, HEIGHT_MEDIUM};
        }
        return new int[]{GUI_WIDTH, GUI_HEIGHT};
    }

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
    private WidgetGroup catFrame;
    private WidgetGroup balFrame;
    private WidgetGroup rightFrame;
    private WidgetGroup searchBoxBg;
    private DraggableScrollableWidgetGroup categoryListWidget;
    private DraggableScrollableWidgetGroup offerListWidget;
    private TextFieldWidget searchField;
    private ButtonWidget searchClearBtn;
    private ButtonWidget personalAccountBtn;
    private ButtonWidget teamAccountBtn;
    private ButtonWidget balanceClickBtn;
    private ButtonWidget audioBtn;
    private ButtonWidget themeBtn;
    private ButtonWidget sortModeBtn;
    private ButtonWidget viewModeBtn;

    // Withdraw / Balance sub-panel overlay
    private WidgetGroup withdrawModalBackdrop;
    private DraggableModalPanel withdrawModalPanel;
    private WidgetGroup withdrawModalContent;
    private TextFieldWidget smartWithdrawField;
    private TextFieldWidget transferField;

    // SDM-style secondary trade & quantity selector modal
    private TradeModalWidget tradeModal;
    // Live in-game theme & appearance switcher modal
    private ThemeModalWidget themeModal;
    // Live in-game audio settings modal
    private AudioModalWidget audioModal;

    public ShopRootWidget(Player player) {
        this(player, GUI_WIDTH, GUI_HEIGHT);
    }

    public ShopRootWidget(Player player, int width, int height) {
        super(0, 0, width, height);
        this.player = player;
        this.guiWidth = width;
        this.guiHeight = height;
        this.rightPanelW = width - 100;
        this.offerListW = rightPanelW - 8;
        this.offerListH = height - 41;
        this.searchBoxW = rightPanelW - 91;
        this.balFrameY = height - 46;

        if (player != null && player.level().isClientSide) {
            loadClientPreferences();
        } else if (player instanceof ServerPlayer sp) {
            this.activeAccount = ShopService.resolvePreferredAccount(sp);
        }

        setBackground(ShopUiDraw.roundPanel(
                ShopUiDraw.shellBg(), ShopUiDraw.shellBorder(), ShopUiDraw.rShell()
        ));

        buildMainLayout();
        buildWithdrawModal();
        buildTradeModal();
        buildThemeModal();
        buildAudioModal();
    }

    private void loadClientPreferences() {
        this.displayMode = NekoShopConfig.getClientDisplayMode();
        this.sortMode = NekoShopConfig.getClientSortMode();
        this.selectedCategoryId = NekoShopConfig.getClientSelectedCategory();
    }

    private void buildMainLayout() {
        int catFrameH = balFrameY - 10;
        // ===== LEFT TOP: CATEGORIES PANEL =====
        catFrame = new WidgetGroup(6, 6, 84, catFrameH);
        catFrame.setClientSideWidget();
        catFrame.setBackground(ShopUiDraw.roundPanel(
                ShopUiDraw.panelBg(), ShopUiDraw.panelBorder(), ShopUiDraw.rPanel()
        ));
        addWidget(catFrame);

        categoryListWidget = new ClippedScrollWidgetGroup(8, 9, 80, catFrameH - 6);
        categoryListWidget.setClientSideWidget();
        categoryListWidget.setYScrollBarWidth(4);
        categoryListWidget.setYBarStyle(
                ShopUiDraw.roundFill(ShopUiDraw.scrollTrack(), ShopUiDraw.rScroll()),
                ShopUiDraw.roundFill(ShopUiDraw.scrollThumb(), ShopUiDraw.rScroll())
        );
        addWidget(categoryListWidget);

        // ===== LEFT BOTTOM: BALANCE PANEL =====
        balFrame = new WidgetGroup(6, balFrameY, 84, 40);
        balFrame.setClientSideWidget();
        balFrame.setBackground(ShopUiDraw.roundPanel(
                ShopUiDraw.panelBg(), ShopUiDraw.panelBorder(), ShopUiDraw.rPanel()
        ));
        addWidget(balFrame);

        // Side-by-side Personal & Team account icon buttons (top-left of balance box)
        personalAccountBtn = new ButtonWidget(8, balFrameY + 2, 14, 14, cd -> {
            if (cd.isRemote && !isAnyModalOpen() && activeAccount != AccountType.PERSONAL) {
                NekoShopConfig.setClientPreferredAccount(AccountType.PERSONAL);
                sendSwitchAccount(AccountType.PERSONAL, false);
            }
        });
        personalAccountBtn.setClientSideWidget();
        personalAccountBtn.setHoverTexture(ShopUiDraw.roundHover(ShopUiDraw.COL_BTN_HOVER, ShopUiDraw.rBtnSm()));
        addWidget(personalAccountBtn);

        teamAccountBtn = new ButtonWidget(24, balFrameY + 2, 14, 14, cd -> {
            if (cd.isRemote && !isAnyModalOpen()) {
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
        teamAccountBtn.setHoverTexture(ShopUiDraw.roundHover(ShopUiDraw.COL_BTN_HOVER, ShopUiDraw.rBtnSm()));
        addWidget(teamAccountBtn);

        balanceClickBtn = new ButtonWidget(8, balFrameY + 17, 80, 21, IGuiTexture.EMPTY, cd -> {
            if (cd.isRemote && !isAnyModalOpen()) {
                setWithdrawModalOpen(true);
            }
        });
        balanceClickBtn.setClientSideWidget();
        balanceClickBtn.setHoverTexture(ShopUiDraw.roundHover(0x20FFFFFF, ShopUiDraw.rBtn()));
        addWidget(balanceClickBtn);

        // ===== RIGHT MAIN SHOP PANEL =====
        rightFrame = new WidgetGroup(94, 6, rightPanelW, guiHeight - 12);
        rightFrame.setClientSideWidget();
        rightFrame.setBackground(ShopUiDraw.roundPanel(
                ShopUiDraw.panelBg(), ShopUiDraw.panelBorder(), ShopUiDraw.rPanel()
        ));
        addWidget(rightFrame);

        searchBoxBg = new WidgetGroup(99, 10, searchBoxW, 16);
        searchBoxBg.setClientSideWidget();
        searchBoxBg.setBackground(ShopUiDraw.roundPanel(
                ShopUiDraw.inputBg(), ShopUiDraw.inputBorder(), ShopUiDraw.rInput()
        ));
        addWidget(searchBoxBg);

        searchField = new TextFieldWidget(104, 14, searchBoxW - 22, 10, () -> searchQuery, val -> {
            String next = val == null ? "" : val.trim();
            if (!next.equals(searchQuery)) {
                searchQuery = next;
                updateSearchClearButton();
                rebuildOfferList(false);
            }
        });
        searchField.setClientSideWidget();
        searchField.setBordered(false);
        searchField.setTextColor(ShopUiDraw.COL_TEXT_MAIN);
        searchField.setMaxStringLength(48);
        addWidget(searchField);

        searchClearBtn = new ButtonWidget(99 + searchBoxW - 15, 11, 14, 14,
                ShopUiDraw.closeIcon(ShopUiDraw.COL_TEXT_DIM),
                cd -> {
                    if (cd.isRemote && !isAnyModalOpen() && !searchQuery.isEmpty()) {
                        searchQuery = "";
                        searchField.setCurrentString("");
                        updateSearchClearButton();
                        rebuildOfferList(false);
                    }
                });
        searchClearBtn.setClientSideWidget();
        searchClearBtn.setHoverTexture(ShopUiDraw.roundHover(0x28FFFFFF, ShopUiDraw.rBtnSm()));
        searchClearBtn.setHoverTooltips(List.of(Component.translatable("nekoshop.ui.search_clear").withStyle(ChatFormatting.GRAY)));
        searchClearBtn.setVisible(false);
        searchClearBtn.setActive(false);
        addWidget(searchClearBtn);

        int viewBtnX = 94 + rightPanelW - 21;
        int sortBtnX = viewBtnX - 20;
        int themeBtnX = sortBtnX - 20;
        int audioBtnX = themeBtnX - 20;

        audioBtn = new ButtonWidget(audioBtnX, 10, 16, 16, cd -> {
            if (cd.isRemote && !isAnyModalOpen()) {
                if (cd.button == 1) {
                    boolean active = NekoShopConfig.isClientShopBgmEnabled()
                            && NekoShopConfig.getClientShopBgmVolume() > 0.0F;
                    if (active) {
                        NekoShopConfig.setClientShopBgmEnabled(false);
                        showLocalToast(Component.translatable("nekoshop.ui.audio_bgm_muted_toast").getString(), true);
                    } else {
                        NekoShopConfig.setClientShopBgmEnabled(true);
                        if (NekoShopConfig.getClientShopBgmVolume() <= 0.0F) {
                            NekoShopConfig.setClientShopBgmVolume(0.85, true);
                        }
                        showLocalToast(Component.translatable("nekoshop.ui.audio_bgm_unmuted_toast").getString(), true);
                    }
                    updateHeaderButtons();
                } else {
                    openAudioModal();
                }
            }
        });
        audioBtn.setClientSideWidget();
        audioBtn.setHoverTexture(ShopUiDraw.roundHover(ShopUiDraw.COL_BTN_HOVER, ShopUiDraw.rBtn()));
        addWidget(audioBtn);

        themeBtn = new ButtonWidget(themeBtnX, 10, 16, 16, cd -> {
            if (cd.isRemote && !isAnyModalOpen()) {
                if (cd.button == 1) {
                    // Right-click quick-cycles theme presets without opening modal
                    NekoShopConfig.UiThemePreset[] presets = NekoShopConfig.UiThemePreset.values();
                    NekoShopConfig.UiThemePreset cur = NekoShopConfig.getClientThemePreset();
                    NekoShopConfig.UiThemePreset next = presets[(cur.ordinal() + 1) % presets.length];
                    NekoShopConfig.setClientThemePreset(next);
                    applyThemeToWidgets();
                    showLocalToast(Component.translatable("nekoshop.ui.theme_switched",
                            ThemeModalWidget.getPresetLabel(next)).getString(), true);
                } else {
                    openThemeModal();
                }
            }
        });
        themeBtn.setClientSideWidget();
        themeBtn.setHoverTexture(ShopUiDraw.roundHover(ShopUiDraw.COL_BTN_HOVER, ShopUiDraw.rBtn()));
        addWidget(themeBtn);

        sortModeBtn = new ButtonWidget(sortBtnX, 10, 16, 16, cd -> {
            if (cd.isRemote && !isAnyModalOpen()) {
                sortMode = (sortMode == SortMode.SMART) ? SortMode.NAME : SortMode.SMART;
                NekoShopConfig.setClientSortMode(sortMode);
                updateHeaderButtons();
                rebuildOfferList(false);
            }
        });
        sortModeBtn.setClientSideWidget();
        sortModeBtn.setHoverTexture(ShopUiDraw.roundHover(ShopUiDraw.COL_BTN_HOVER, ShopUiDraw.rBtn()));
        addWidget(sortModeBtn);

        viewModeBtn = new ButtonWidget(viewBtnX, 10, 16, 16, cd -> {
            if (cd.isRemote && !isAnyModalOpen()) {
                displayMode = switch (displayMode) {
                    case LIST -> DisplayMode.CARD;
                    case CARD -> DisplayMode.SHOWCASE;
                    case SHOWCASE -> DisplayMode.LIST;
                };
                NekoShopConfig.setClientDisplayMode(displayMode);
                updateHeaderButtons();
                rebuildOfferList(false);
            }
        });
        viewModeBtn.setClientSideWidget();
        viewModeBtn.setHoverTexture(ShopUiDraw.roundHover(ShopUiDraw.COL_BTN_HOVER, ShopUiDraw.rBtn()));
        addWidget(viewModeBtn);

        offerListWidget = new ClippedScrollWidgetGroup(98, 31, offerListW, offerListH);
        offerListWidget.setClientSideWidget();
        offerListWidget.setYScrollBarWidth(4);
        offerListWidget.setYBarStyle(
                ShopUiDraw.roundFill(ShopUiDraw.scrollTrack(), ShopUiDraw.rScroll()),
                ShopUiDraw.roundFill(ShopUiDraw.scrollThumb(), ShopUiDraw.rScroll())
        );
        addWidget(offerListWidget);

        // Main-layer decorative text & focus ring drawn BEFORE modals so modals cleanly layer on top
        Widget mainLayerDecor = new Widget(0, 0, guiWidth, guiHeight) {
            @Override
            @OnlyIn(Dist.CLIENT)
            public void drawInBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
                Font font = Minecraft.getInstance().font;
                int gx = getPositionX();
                int gy = getPositionY();

                // Top hairline divider inside right panel & subtle 1px glass top highlights (SDM2 sheen)
                ShopUiDraw.drawTopHighlight(graphics, gx, gy, guiWidth, ShopUiDraw.rShell(), ShopUiDraw.COL_TOP_HIGHLIGHT);
                ShopUiDraw.drawTopHighlight(graphics, gx + 6, gy + 6, 84, ShopUiDraw.rPanel(), 0x12FFFFFF);
                ShopUiDraw.drawTopHighlight(graphics, gx + 6, gy + balFrameY, 84, ShopUiDraw.rPanel(), 0x12FFFFFF);
                ShopUiDraw.drawTopHighlight(graphics, gx + 94, gy + 6, rightPanelW, ShopUiDraw.rPanel(), 0x12FFFFFF);
                graphics.fill(gx + 101, gy + 28, gx + 94 + rightPanelW - 7, gy + 29, ShopUiDraw.COL_DIVIDER);

                // Sound speaker icon inside audioBtn
                if (audioBtn != null) {
                    int ax = audioBtn.getPositionX();
                    int ay = audioBtn.getPositionY();
                    boolean bgmOn = NekoShopConfig.isClientShopBgmEnabled()
                            && NekoShopConfig.getClientShopBgmVolume() > 0.0F;
                    float bgmVol = NekoShopConfig.getClientShopBgmVolume();
                    int bodyCol = bgmOn ? ShopUiDraw.COL_TEXT_MAIN : ShopUiDraw.COL_TEXT_DIM;

                    // Speaker body (10x8 crisp glyph centered in 16x16 button)
                    graphics.fill(ax + 3, ay + 6, ax + 5, ay + 10, bodyCol);
                    graphics.fill(ax + 5, ay + 5, ax + 6, ay + 11, bodyCol);
                    graphics.fill(ax + 6, ay + 4, ax + 8, ay + 12, bodyCol);

                    if (bgmOn) {
                        int waveCol = ShopUiDraw.accent();
                        // Inner sound wave
                        graphics.fill(ax + 9, ay + 5, ax + 10, ay + 6, waveCol);
                        graphics.fill(ax + 10, ay + 6, ax + 11, ay + 10, waveCol);
                        graphics.fill(ax + 9, ay + 10, ax + 10, ay + 11, waveCol);
                        // Outer sound wave when volume >= 50%
                        if (bgmVol >= 0.50F) {
                            graphics.fill(ax + 11, ay + 4, ax + 12, ay + 5, waveCol);
                            graphics.fill(ax + 12, ay + 5, ax + 13, ay + 11, waveCol);
                            graphics.fill(ax + 11, ay + 11, ax + 12, ay + 12, waveCol);
                        }
                    } else {
                        // Muted cross mark
                        int muteCol = 0xFFFF7A7A;
                        graphics.fill(ax + 9, ay + 6, ax + 10, ay + 7, muteCol);
                        graphics.fill(ax + 12, ay + 6, ax + 13, ay + 7, muteCol);
                        graphics.fill(ax + 10, ay + 7, ax + 12, ay + 9, muteCol);
                        graphics.fill(ax + 9, ay + 9, ax + 10, ay + 10, muteCol);
                        graphics.fill(ax + 12, ay + 9, ax + 13, ay + 10, muteCol);
                    }
                }

                // Theme palette glowing accent icon inside themeBtn
                if (themeBtn != null) {
                    int tcx = themeBtn.getPositionX() + 8;
                    int tcy = themeBtn.getPositionY() + 8;
                    ShopUiDraw.drawDot(graphics, tcx, tcy, 4.6F, ShopUiDraw.accentWithAlpha(0x3C));
                    ShopUiDraw.drawDot(graphics, tcx, tcy, 3.4F, ShopUiDraw.accent());
                    ShopUiDraw.drawDot(graphics, tcx - 1, tcy - 1, 1.2F, 0xCCFFFFFF);
                }

                // Custom Showcase view glyph inside viewModeBtn when in SHOWCASE mode
                if (viewModeBtn != null && displayMode == DisplayMode.SHOWCASE) {
                    int vx = viewModeBtn.getPositionX();
                    int vy = viewModeBtn.getPositionY();
                    ShopUiDraw.drawRoundPanel(graphics, vx + 3, vy + 3, 10, 10, 2.0F,
                            ShopUiDraw.accentWithAlpha(0x28), ShopUiDraw.accent());
                    ShopUiDraw.drawRoundFill(graphics, vx + 5, vy + 5, 6, 4, 1.0F, ShopUiDraw.accent());
                    graphics.fill(vx + 5, vy + 10, vx + 11, vy + 11, 0xCCFFFFFF);
                }

                // Search box focus ring & placeholder
                if (!isAnyModalOpen() && searchField.isFocus()) {
                    ShopUiDraw.drawRoundBorder(graphics, gx + 99, gy + 10, searchBoxW, 16, ShopUiDraw.rInput(), 1.0F, ShopUiDraw.inputFocus());
                }
                if (searchQuery.isEmpty() && !searchField.isFocus()) {
                    String ph = Component.translatable("nekoshop.ui.search_placeholder").getString();
                    graphics.drawString(font, font.plainSubstrByWidth(ph, searchBoxW - 14), gx + 104, gy + 14, 0xFF7D8699, false);
                }

                // Left-bottom Balance Box number rendering
                boolean isTeam = activeAccount == AccountType.TEAM && hasTeam;
                int availW = 76;
                String balStr = ShopUiDraw.formatCurrencyToFit(font, getActiveBalance(), availW, 1.0F);
                int balColor = isTeam ? ShopUiDraw.accent() : ShopUiDraw.COL_GOLD;
                int textW = font.width(balStr);
                PoseStack pose = graphics.pose();
                pose.pushPose();
                if (textW > availW) {
                    float scale = Math.max(0.65F, (float) availW / textW);
                    pose.translate(gx + 48, gy + balFrameY + 24, 0.0F);
                    pose.scale(scale, scale, 1.0F);
                    graphics.drawCenteredString(font, balStr, 0, 0, balColor);
                } else {
                    graphics.drawCenteredString(font, balStr, gx + 48, gy + balFrameY + 23, balColor);
                }
                pose.popPose();
            }
        };
        mainLayerDecor.setClientSideWidget();
        mainLayerDecor.setActive(false);
        addWidget(mainLayerDecor);
    }

    private void updateSearchClearButton() {
        boolean show = !searchQuery.isEmpty() && !isAnyModalOpen();
        if (searchClearBtn != null) {
            searchClearBtn.setVisible(show);
            searchClearBtn.setActive(show);
        }
    }

    private void buildWithdrawModal() {
        withdrawModalBackdrop = new WidgetGroup(0, 0, guiWidth, guiHeight);
        withdrawModalBackdrop.setClientSideWidget();
        withdrawModalBackdrop.setBackground(ShopUiDraw.roundFill(ShopUiDraw.modalBackdrop(), ShopUiDraw.rShell()));
        withdrawModalBackdrop.setVisible(false);
        withdrawModalBackdrop.setActive(false);
        addWidget(withdrawModalBackdrop);

        ButtonWidget outsideClick = new ButtonWidget(0, 0, guiWidth, guiHeight, IGuiTexture.EMPTY, cd -> {
            if (cd.isRemote && withdrawModalOpen) {
                setWithdrawModalOpen(false);
            }
        });
        outsideClick.setClientSideWidget();
        withdrawModalBackdrop.addWidget(outsideClick);

        int modalW = 256;
        int modalH = 190;
        int mx = (guiWidth - modalW) / 2;
        int my = (guiHeight - modalH) / 2;
        withdrawModalPanel = new DraggableModalPanel(mx, my, modalW, modalH);
        withdrawModalPanel.setClientSideWidget();
        withdrawModalPanel.setBackground(ShopUiDraw.roundPanel(
                ShopUiDraw.modalBg(), ShopUiDraw.modalBorder(), ShopUiDraw.rModal()
        ));
        withdrawModalBackdrop.addWidget(withdrawModalPanel);

        withdrawModalContent = new WidgetGroup(0, 0, modalW, modalH);
        withdrawModalContent.setClientSideWidget();
        withdrawModalPanel.addWidget(withdrawModalContent);

        smartWithdrawField = new TextFieldWidget(58, 135, 108, 10,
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
        smartWithdrawField.setTextColor(ShopUiDraw.COL_TEXT_MAIN);
        smartWithdrawField.setNumbersOnly(1L, Long.MAX_VALUE);
        withdrawModalPanel.addWidget(smartWithdrawField);

        transferField = new TextFieldWidget(12, 172, 68, 10,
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
        transferField.setTextColor(ShopUiDraw.COL_TEXT_MAIN);
        transferField.setNumbersOnly(1L, Long.MAX_VALUE);
        withdrawModalPanel.addWidget(transferField);
    }

    private void buildTradeModal() {
        tradeModal = new TradeModalWidget(new TradeModalWidget.Host() {
            @Override
            public Player getPlayer() {
                return player;
            }

            @Nullable
            @Override
            public ShopService.OfferRuntimeState getOfferState(ResourceLocation offerId) {
                return offerStates.get(offerId);
            }

            @Override
            public boolean isFavorite(ResourceLocation offerId) {
                return favorites.contains(offerId);
            }

            @Override
            public AccountType getActiveAccount() {
                return activeAccount;
            }

            @Override
            public boolean hasTeam() {
                return hasTeam;
            }

            @Override
            public String getTeamName() {
                return teamName;
            }

            @Override
            public long getActiveBalance() {
                return ShopRootWidget.this.getActiveBalance();
            }

            @Override
            public void executeOffer(ResourceLocation offerId, int quantity) {
                sendExecuteOffer(offerId, quantity);
            }

            @Override
            public void toggleFavorite(ResourceLocation offerId) {
                sendToggleFavorite(offerId);
            }

            @Override
            public void onTradeModalClosed() {
                if (!withdrawModalOpen
                        && (themeModal == null || !themeModal.isOpen())
                        && (audioModal == null || !audioModal.isOpen())) {
                    setMainControlsActive(true);
                }
            }
        }, guiWidth, guiHeight);
        addWidget(tradeModal);
    }

    private void buildThemeModal() {
        themeModal = new ThemeModalWidget(new ThemeModalWidget.Host() {
            @Override
            public void onThemeChanged() {
                applyThemeToWidgets();
            }

            @Override
            public void onWindowSizeChanged(NekoShopConfig.WindowSizeMode mode) {
                showLocalToast(Component.translatable("nekoshop.ui.theme_window_size_saved").getString(), true);
            }

            @Override
            public void onThemeModalClosed() {
                if (!withdrawModalOpen
                        && (tradeModal == null || !tradeModal.isOpen())
                        && (audioModal == null || !audioModal.isOpen())) {
                    setMainControlsActive(true);
                }
            }
        }, guiWidth, guiHeight);
        addWidget(themeModal);
    }

    private void buildAudioModal() {
        audioModal = new AudioModalWidget(new AudioModalWidget.Host() {
            @Override
            public void onAudioSettingsChanged() {
                updateHeaderButtons();
            }

            @Override
            public void onAudioModalClosed() {
                if (!withdrawModalOpen
                        && (tradeModal == null || !tradeModal.isOpen())
                        && (themeModal == null || !themeModal.isOpen())) {
                    setMainControlsActive(true);
                }
            }
        }, guiWidth, guiHeight);
        addWidget(audioModal);
    }

    @OnlyIn(Dist.CLIENT)
    private void applyThemeToWidgets() {
        setBackground(ShopUiDraw.roundPanel(
                ShopUiDraw.shellBg(), ShopUiDraw.shellBorder(), ShopUiDraw.rShell()
        ));
        if (catFrame != null) {
            catFrame.setBackground(ShopUiDraw.roundPanel(
                    ShopUiDraw.panelBg(), ShopUiDraw.panelBorder(), ShopUiDraw.rPanel()
            ));
        }
        if (balFrame != null) {
            balFrame.setBackground(ShopUiDraw.roundPanel(
                    ShopUiDraw.panelBg(), ShopUiDraw.panelBorder(), ShopUiDraw.rPanel()
            ));
        }
        if (rightFrame != null) {
            rightFrame.setBackground(ShopUiDraw.roundPanel(
                    ShopUiDraw.panelBg(), ShopUiDraw.panelBorder(), ShopUiDraw.rPanel()
            ));
        }
        if (searchBoxBg != null) {
            searchBoxBg.setBackground(ShopUiDraw.roundPanel(
                    ShopUiDraw.inputBg(), ShopUiDraw.inputBorder(), ShopUiDraw.rInput()
            ));
        }
        if (categoryListWidget != null) {
            categoryListWidget.setYBarStyle(
                    ShopUiDraw.roundFill(ShopUiDraw.scrollTrack(), ShopUiDraw.rScroll()),
                    ShopUiDraw.roundFill(ShopUiDraw.scrollThumb(), ShopUiDraw.rScroll())
            );
        }
        if (offerListWidget != null) {
            offerListWidget.setYBarStyle(
                    ShopUiDraw.roundFill(ShopUiDraw.scrollTrack(), ShopUiDraw.rScroll()),
                    ShopUiDraw.roundFill(ShopUiDraw.scrollThumb(), ShopUiDraw.rScroll())
            );
        }
        if (personalAccountBtn != null) {
            personalAccountBtn.setHoverTexture(ShopUiDraw.roundHover(ShopUiDraw.COL_BTN_HOVER, ShopUiDraw.rBtnSm()));
        }
        if (teamAccountBtn != null) {
            teamAccountBtn.setHoverTexture(ShopUiDraw.roundHover(ShopUiDraw.COL_BTN_HOVER, ShopUiDraw.rBtnSm()));
        }
        if (balanceClickBtn != null) {
            balanceClickBtn.setHoverTexture(ShopUiDraw.roundHover(0x20FFFFFF, ShopUiDraw.rBtn()));
        }
        if (audioBtn != null) {
            audioBtn.setHoverTexture(ShopUiDraw.roundHover(ShopUiDraw.COL_BTN_HOVER, ShopUiDraw.rBtn()));
        }
        if (themeBtn != null) {
            themeBtn.setHoverTexture(ShopUiDraw.roundHover(ShopUiDraw.COL_BTN_HOVER, ShopUiDraw.rBtn()));
        }
        if (sortModeBtn != null) {
            sortModeBtn.setHoverTexture(ShopUiDraw.roundHover(ShopUiDraw.COL_BTN_HOVER, ShopUiDraw.rBtn()));
        }
        if (viewModeBtn != null) {
            viewModeBtn.setHoverTexture(ShopUiDraw.roundHover(ShopUiDraw.COL_BTN_HOVER, ShopUiDraw.rBtn()));
        }
        if (withdrawModalBackdrop != null) {
            withdrawModalBackdrop.setBackground(ShopUiDraw.roundFill(ShopUiDraw.modalBackdrop(), ShopUiDraw.rShell()));
        }
        if (withdrawModalPanel != null) {
            withdrawModalPanel.setBackground(ShopUiDraw.roundPanel(
                    ShopUiDraw.modalBg(), ShopUiDraw.modalBorder(), ShopUiDraw.rModal()
            ));
        }
        if (tradeModal != null) {
            tradeModal.applyTheme();
        }
        if (themeModal != null) {
            themeModal.applyTheme();
        }
        if (audioModal != null) {
            audioModal.applyTheme();
        }
        updateHeaderButtons();
        if (withdrawModalOpen) {
            rebuildWithdrawModal();
        }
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
            playResultSound(ok);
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
                Optional<ModIntegrations.TeamInfo> team = ModIntegrations.getTeamInfo(serverPlayer);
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

        teamFeatureEnabled = ModIntegrations.isTeamFeatureEnabled();
        Optional<ModIntegrations.TeamInfo> optTeam = ModIntegrations.getTeamInfo(serverPlayer);
        if (optTeam.isPresent()) {
            ModIntegrations.TeamInfo ti = optTeam.get();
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
        teamBalance = optTeam.map(ti -> ModIntegrations.getTeamBalance(ti.teamId())).orElse(0L);

        favorites.clear();
        favorites.addAll(playerData.getFavorites());

        offerStates.clear();
        ModIntegrations.TeamInfo teamInfo = optTeam.orElse(null);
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
        if (audioModal != null && audioModal.isOpen()) {
            return audioModal.keyPressed(keyCode, scanCode, modifiers);
        }
        if (themeModal != null && themeModal.isOpen()) {
            return themeModal.keyPressed(keyCode, scanCode, modifiers);
        }
        if (tradeModal != null && tradeModal.isOpen()) {
            return tradeModal.keyPressed(keyCode, scanCode, modifiers);
        }
        if (withdrawModalOpen && keyCode == GLFW.GLFW_KEY_ESCAPE) {
            setWithdrawModalOpen(false);
            return true;
        }
        if (!isAnyModalOpen() && keyCode == GLFW.GLFW_KEY_F && Screen.hasControlDown()) {
            searchField.setFocus(true);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public boolean mouseWheelMove(double mouseX, double mouseY, double wheelDelta) {
        if (wheelDelta != 0.0
                && !isAnyModalOpen()
                && audioBtn != null
                && audioBtn.isVisible()
                && audioBtn.isActive()
                && audioBtn.isMouseOverElement(mouseX, mouseY)) {
            adjustBgmVolumeByWheel(wheelDelta);
            return true;
        }
        return super.mouseWheelMove(mouseX, mouseY, wheelDelta);
    }

    @OnlyIn(Dist.CLIENT)
    private void adjustBgmVolumeByWheel(double wheelDelta) {
        int step = Screen.hasShiftDown() ? 1 : 5;
        boolean wasEnabled = NekoShopConfig.isClientShopBgmEnabled();
        int currentPct = wasEnabled ? Math.round(NekoShopConfig.getClientShopBgmVolume() * 100.0F) : 0;
        int nextPct = Math.max(0, Math.min(100, currentPct + (wheelDelta > 0.0 ? step : -step)));
        if (nextPct > 0 && !wasEnabled) {
            NekoShopConfig.setClientShopBgmEnabled(true);
        }
        NekoShopConfig.setClientShopBgmVolume(nextPct / 100.0, true);
        updateHeaderButtons();
    }

    private boolean isAnyModalOpen() {
        return withdrawModalOpen
                || (tradeModal != null && tradeModal.isOpen())
                || (themeModal != null && themeModal.isOpen())
                || (audioModal != null && audioModal.isOpen());
    }

    @OnlyIn(Dist.CLIENT)
    private void updateHoverState(int mouseX, int mouseY) {
        hoveredOfferId = null;
        hoveredGroupId = null;
        if (!isAnyModalOpen() && offerListWidget.isActive() && offerListWidget.isMouseOverElement(mouseX, mouseY)) {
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

        if (withdrawModalOpen && withdrawModalPanel != null) {
            int mx = withdrawModalPanel.getPositionX();
            int my = withdrawModalPanel.getPositionY();
            if (smartWithdrawField.isFocus()) {
                ShopUiDraw.drawRoundBorder(graphics, mx + 54, my + 132, 116, 14, ShopUiDraw.rBtn(), 1.0F, ShopUiDraw.inputFocus());
            }
            if (transferField.isVisible() && transferField.isFocus()) {
                ShopUiDraw.drawRoundBorder(graphics, mx + 8, my + 169, 76, 14, ShopUiDraw.rBtn(), 1.0F, ShopUiDraw.inputFocus());
            }
        }
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void drawInForeground(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        if (audioModal != null && audioModal.isOpen()) {
            audioModal.drawInForeground(graphics, mouseX, mouseY, partialTicks);
            return;
        }
        if (themeModal != null && themeModal.isOpen()) {
            themeModal.drawInForeground(graphics, mouseX, mouseY, partialTicks);
            return;
        }
        if (tradeModal != null && tradeModal.isOpen()) {
            tradeModal.drawInForeground(graphics, mouseX, mouseY, partialTicks);
            return;
        }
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
            String clipped = font.plainSubstrByWidth(toastText, Math.max(220, guiWidth - 110));
            int tw = font.width(clipped) + 18;
            int th = 14;
            int tx = getPositionX() + (guiWidth - tw) / 2;
            int ty = getPositionY() + guiHeight - 20;
            int border = toastSuccess ? 0xCC55FF55 : 0xCCFF5555;
            int col = toastSuccess ? 0xFF7CFC9A : 0xFFFF8080;

            RenderSystem.disableDepthTest();
            try {
                ShopUiDraw.drawRoundPanel(graphics, tx, ty, tw, th, ShopUiDraw.rToast(), ShopUiDraw.modalBg(), border);
                PoseStack pose = graphics.pose();
                pose.pushPose();
                pose.translate(0.0F, 0.0F, 350.0F);
                graphics.drawCenteredString(font, clipped, tx + tw / 2, ty + 3, col);
                pose.popPose();
            } finally {
                RenderSystem.enableDepthTest();
            }
        }
    }

    @OnlyIn(Dist.CLIENT)
    private void showLocalToast(String text, boolean success) {
        this.toastText = text;
        this.toastSuccess = success;
        this.toastExpireMs = System.currentTimeMillis() + 3500L;
    }

    @OnlyIn(Dist.CLIENT)
    private void playResultSound(boolean success) {
        if (!NekoShopConfig.isClientShopSfxEnabled()) {
            return;
        }
        float scale = NekoShopConfig.getClientShopSfxVolume();
        if (scale <= 0.0F) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.getSoundManager() != null) {
            if (success) {
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.25F, 0.35F * scale));
            } else {
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.VILLAGER_NO, 1.0F, 0.45F * scale));
            }
        }
    }

    @OnlyIn(Dist.CLIENT)
    private void setMainControlsActive(boolean active) {
        searchField.setActive(active);
        categoryListWidget.setActive(active);
        offerListWidget.setActive(active);
        personalAccountBtn.setActive(active);
        teamAccountBtn.setActive(active);
        balanceClickBtn.setActive(active);
        if (audioBtn != null) {
            audioBtn.setActive(active);
        }
        if (themeBtn != null) {
            themeBtn.setActive(active);
        }
        sortModeBtn.setActive(active);
        viewModeBtn.setActive(active);
        updateSearchClearButton();
    }

    @OnlyIn(Dist.CLIENT)
    private void openAudioModal() {
        if (withdrawModalOpen) {
            setWithdrawModalOpen(false);
        }
        if (tradeModal != null && tradeModal.isOpen()) {
            tradeModal.close();
        }
        if (themeModal != null && themeModal.isOpen()) {
            themeModal.close();
        }
        setMainControlsActive(false);
        audioModal.open();
    }

    @OnlyIn(Dist.CLIENT)
    private void openThemeModal() {
        if (withdrawModalOpen) {
            setWithdrawModalOpen(false);
        }
        if (tradeModal != null && tradeModal.isOpen()) {
            tradeModal.close();
        }
        if (audioModal != null && audioModal.isOpen()) {
            audioModal.close();
        }
        setMainControlsActive(false);
        themeModal.open();
    }

    @OnlyIn(Dist.CLIENT)
    private void openTradeModal(ResourceLocation targetOfferId) {
        if (withdrawModalOpen) {
            setWithdrawModalOpen(false);
        }
        if (themeModal != null && themeModal.isOpen()) {
            themeModal.close();
        }
        if (audioModal != null && audioModal.isOpen()) {
            audioModal.close();
        }
        if (tradeModal.open(targetOfferId)) {
            setMainControlsActive(false);
        }
    }

    @OnlyIn(Dist.CLIENT)
    private void setWithdrawModalOpen(boolean open) {
        if (open && tradeModal != null && tradeModal.isOpen()) {
            tradeModal.close();
        }
        if (open && themeModal != null && themeModal.isOpen()) {
            themeModal.close();
        }
        if (open && audioModal != null && audioModal.isOpen()) {
            audioModal.close();
        }
        this.withdrawModalOpen = open;
        withdrawModalBackdrop.setVisible(open);
        withdrawModalBackdrop.setActive(open);

        setMainControlsActive(!open);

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
        if (tradeModal != null && tradeModal.isOpen()) {
            tradeModal.refreshFromHost();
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

        personalAccountBtn.setButtonTexture(ShopUiDraw.roundIconButton(
                !isTeam ? ShopUiDraw.scaleOpacity(0x8824334A) : ShopUiDraw.cardDimBg(),
                !isTeam ? 0xCCFFD54F : 0x48525F74,
                ShopUiDraw.rBtnSm(),
                ICON_PERSONAL
        ));
        personalAccountBtn.setHoverTooltips(buildPersonalAccountTooltip());

        int teamBg = isTeam ? ShopUiDraw.catSelectedBg() : (hasTeam ? ShopUiDraw.cardReadyBg() : ShopUiDraw.cardDimBg());
        int teamBorder = isTeam ? ShopUiDraw.accentWithAlpha(0xCC) : (hasTeam ? 0x58546878 : 0x36404A58);
        teamAccountBtn.setButtonTexture(ShopUiDraw.roundIconButton(
                teamBg,
                teamBorder,
                ShopUiDraw.rBtnSm(),
                ICON_TEAM
        ));
        teamAccountBtn.setHoverTooltips(buildTeamAccountTooltip());

        balanceClickBtn.setHoverTooltips(buildBalanceBoxTooltip());

        if (audioBtn != null) {
            audioBtn.setButtonTexture(ShopUiDraw.roundPanel(
                    ShopUiDraw.btnBg(),
                    ShopUiDraw.btnBorder(),
                    ShopUiDraw.rBtn()
            ));
            boolean bgmOn = NekoShopConfig.isClientShopBgmEnabled()
                    && NekoShopConfig.getClientShopBgmVolume() > 0.0F;
            Component audioState = bgmOn
                    ? Component.literal(Math.round(NekoShopConfig.getClientShopBgmVolume() * 100.0F) + "%")
                    : Component.translatable("nekoshop.ui.audio_status_muted");
            audioBtn.setHoverTooltips(List.of(
                    Component.translatable("nekoshop.ui.audio_btn_title", audioState)
                            .withStyle(ChatFormatting.AQUA),
                    Component.translatable("nekoshop.ui.audio_btn_tip").withStyle(ChatFormatting.GRAY)
            ));
        }

        if (themeBtn != null) {
            themeBtn.setButtonTexture(ShopUiDraw.roundPanel(
                    ShopUiDraw.btnBg(),
                    ShopUiDraw.btnBorder(),
                    ShopUiDraw.rBtn()
            ));
            themeBtn.setHoverTooltips(List.of(
                    Component.translatable("nekoshop.ui.theme_btn_title",
                            ThemeModalWidget.getPresetLabel(NekoShopConfig.getClientThemePreset()))
                            .withStyle(ChatFormatting.AQUA),
                    Component.translatable("nekoshop.ui.theme_btn_tip").withStyle(ChatFormatting.GRAY)
            ));
        }

        sortModeBtn.setButtonTexture(ShopUiDraw.roundIconButton(
                ShopUiDraw.btnBg(),
                ShopUiDraw.btnBorder(),
                ShopUiDraw.rBtn(),
                sortMode == SortMode.SMART ? ICON_SORT_SMART : ICON_SORT_NAME
        ));
        sortModeBtn.setHoverTooltips(buildSortButtonTooltip());

        viewModeBtn.setButtonTexture(displayMode == DisplayMode.SHOWCASE
                ? ShopUiDraw.roundPanel(ShopUiDraw.btnBg(), ShopUiDraw.btnBorder(), ShopUiDraw.rBtn())
                : ShopUiDraw.roundIconButton(
                        ShopUiDraw.btnBg(),
                        ShopUiDraw.btnBorder(),
                        ShopUiDraw.rBtn(),
                        displayMode == DisplayMode.LIST ? ICON_VIEW_LIST : ICON_VIEW_CARD
                ));
        viewModeBtn.setHoverTooltips(buildViewButtonTooltip());
    }

    @OnlyIn(Dist.CLIENT)
    private void rebuildCategoryList(boolean preserveScroll) {
        int savedScrollY = preserveScroll ? categoryListWidget.getScrollYOffset() : 0;
        categoryListWidget.setScrollYOffset(0);
        categoryListWidget.clearAllWidgets();
        int rowW = 74;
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
            empty.setTextColor(ShopUiDraw.COL_TEXT_DIM);
            offerListWidget.addWidget(empty);
            offerListWidget.computeMax();
            lastRenderedOfferListHash = computeOfferListVisualHash();
            return;
        }

        switch (displayMode) {
            case SHOWCASE -> {
                int gap = 4;
                int availW = offerListW - 6;
                int cols = Math.max(3, (availW + gap) / (66 + gap));
                int cardW = (availW - gap * (cols - 1)) / cols;
                int cardH = 72;
                for (int i = 0; i < offers.size(); i++) {
                    ShopOffer offer = offers.get(i);
                    int col = i % cols;
                    int row = i / cols;
                    int x = 1 + col * (cardW + gap);
                    int y = 2 + row * (cardH + gap);
                    offerListWidget.addWidget(createOfferWidget(offer, x, y, cardW, cardH, DisplayMode.SHOWCASE));
                }
            }
            case CARD -> {
                int cardW = 39;
                int cardH = 32;
                int gap = 2;
                int cols = Math.max(6, (offerListW - 6) / (cardW + gap));
                for (int i = 0; i < offers.size(); i++) {
                    ShopOffer offer = offers.get(i);
                    int col = i % cols;
                    int row = i / cols;
                    int x = 1 + col * (cardW + gap);
                    int y = 1 + row * (cardH + gap);
                    offerListWidget.addWidget(createOfferWidget(offer, x, y, cardW, cardH, DisplayMode.CARD));
                }
            }
            case LIST -> {
                int rowW = offerListW - 8;
                int rowH = 19;
                int y = 1;
                for (ShopOffer offer : offers) {
                    offerListWidget.addWidget(createOfferWidget(offer, 1, y, rowW, rowH, DisplayMode.LIST));
                    y += rowH + 2;
                }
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
    private OfferEntryWidget createOfferWidget(ShopOffer offer, int x, int y, int w, int h, DisplayMode mode) {
        ShopService.OfferRuntimeState st = offerStates.get(offer.id());
        boolean fav = favorites.contains(offer.id());
        boolean blocked = isOfferHardBlocked(st);
        boolean affordable = !blocked && canAffordSingle(offer, st);
        int itemCount = getPrimaryItemCount(offer);
        String limitHint = buildLimitHint(st);

        String priceText = "";
        String compactPriceText = "";
        int priceColor = ShopUiDraw.COL_GOLD;
        ItemStack barterIcon = ItemStack.EMPTY;

        if (offer.currencyInput() > 0L) {
            long cost = (st != null && st.nextCurrencyCost() > 0L) ? st.nextCurrencyCost() : offer.currencyInput();
            boolean hasItemCost = !offer.itemInputs().isEmpty();
            String sym = NekoShopConfig.getCurrencySymbol();
            String symPart = (sym == null || sym.isBlank()) ? "" : " " + sym;
            priceText = hasItemCost
                    ? NekoShopConfig.formatNumber(cost) + "+" + symPart
                    : NekoShopConfig.formatCurrency(cost);
            compactPriceText = hasItemCost
                    ? NekoShopConfig.formatCompactNumber(cost) + "+" + symPart
                    : NekoShopConfig.formatCompactCurrency(cost);
            priceColor = hasItemCost ? 0xFFE0A8FF : ShopUiDraw.COL_GOLD;
        } else if (offer.currencyOutput() > 0L) {
            priceText = "+" + NekoShopConfig.formatCurrency(offer.currencyOutput());
            compactPriceText = "+" + NekoShopConfig.formatCompactCurrency(offer.currencyOutput());
            priceColor = 0xFF55FF55;
        } else if (!offer.itemInputs().isEmpty()) {
            ItemRequirement req = offer.itemInputs().get(0);
            barterIcon = req.getDisplayStack();
            priceText = NekoShopConfig.formatNumber(req.count());
            compactPriceText = NekoShopConfig.formatCompactNumber(req.count());
            priceColor = ShopUiDraw.accent();
        }

        OfferGroup group = offer.groupId() != null ? ShopDataManager.get().getGroup(offer.groupId()) : null;
        ResourceLocation effectiveGroupId = group != null ? group.id() : null;
        int groupColor = group != null ? group.highlightColor() : ShopUiDraw.accent();

        return new OfferEntryWidget(
                offer.id(),
                x, y, w, h, mode,
                offer.getPrimaryIconStack(),
                itemCount,
                offer.getResolvedTitleComponent(),
                priceText,
                compactPriceText,
                priceColor,
                barterIcon,
                limitHint,
                fav,
                affordable,
                blocked,
                effectiveGroupId,
                groupColor,
                () -> effectiveGroupId != null && effectiveGroupId.equals(hoveredGroupId),
                () -> buildCooldownOverlayText(offerStates.get(offer.id()), mode),
                () -> sendToggleFavorite(offer.id()),
                quickTrade -> {
                    if (quickTrade) {
                        sendExecuteOffer(offer.id(), 1);
                    } else {
                        openTradeModal(offer.id());
                    }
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
        LabelWidget titleLbl = new LabelWidget(10, 7, Component.translatable("nekoshop.ui.modal_title"));
        titleLbl.setClientSideWidget();
        titleLbl.setTextColor(ShopUiDraw.accent());
        withdrawModalContent.addWidget(titleLbl);

        ButtonWidget closeBtn = new ButtonWidget(236, 4, 14, 14,
                ShopUiDraw.roundCloseButton(ShopUiDraw.scaleOpacity(0x882A161D), 0xBBFF6B6B, 0xFFFF9A9A, ShopUiDraw.rBtnSm()),
                cd -> {
                    if (cd.isRemote) {
                        setWithdrawModalOpen(false);
                    }
                });
        closeBtn.setClientSideWidget();
        closeBtn.setHoverTexture(ShopUiDraw.roundHover(0x30FF8080, ShopUiDraw.rBtnSm()));
        withdrawModalContent.addWidget(closeBtn);

        // ===== 2. CLICKABLE ACCOUNT SELECTOR CARDS (y=25..55) =====
        // Left: Personal Account Card (x=8, w=117, h=30)
        boolean personalActive = !isTeam;
        WidgetGroup personalCard = new WidgetGroup(8, 25, 117, 30);
        personalCard.setClientSideWidget();
        personalCard.setBackground(ShopUiDraw.roundPanel(
                personalActive ? ShopUiDraw.scaleOpacity(0x6C261F10) : ShopUiDraw.cardReadyBg(),
                personalActive ? 0xCCFFD54F : ShopUiDraw.panelBorder(),
                ShopUiDraw.rCard()
        ));
        if (personalActive) {
            ImageWidget accent = new ImageWidget(3, 4, 2, 22, ShopUiDraw.roundFill(ShopUiDraw.COL_GOLD, ShopUiDraw.scaleRadius(1.0F)));
            accent.setClientSideWidget();
            personalCard.addWidget(accent);
        }
        ImageWidget pIcon = new ImageWidget(7, 4, 10, 10, ICON_PERSONAL);
        pIcon.setClientSideWidget();
        personalCard.addWidget(pIcon);

        LabelWidget pTitle = new LabelWidget(20, 5, Component.translatable("nekoshop.ui.modal_personal_card"));
        pTitle.setClientSideWidget();
        pTitle.setTextColor(personalActive ? ShopUiDraw.COL_GOLD : ShopUiDraw.COL_TEXT_DIM);
        personalCard.addWidget(pTitle);

        Font modalFont = Minecraft.getInstance().font;
        LabelWidget pBal = new LabelWidget(7, 17, ShopUiDraw.formatCurrencyToFit(modalFont, personalBalance, 104, 1.0F));
        pBal.setClientSideWidget();
        pBal.setTextColor(personalActive ? ShopUiDraw.COL_TEXT_MAIN : ShopUiDraw.COL_TEXT_DIM);
        personalCard.addWidget(pBal);

        ButtonWidget pClick = new ButtonWidget(0, 0, 117, 30, IGuiTexture.EMPTY, cd -> {
            if (cd.isRemote && activeAccount != AccountType.PERSONAL) {
                NekoShopConfig.setClientPreferredAccount(AccountType.PERSONAL);
                sendSwitchAccount(AccountType.PERSONAL, false);
            }
        });
        pClick.setClientSideWidget();
        pClick.setHoverTexture(ShopUiDraw.roundHover(0x1EFFFFFF, ShopUiDraw.rCard()));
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
        teamCard.setBackground(ShopUiDraw.roundPanel(
                teamActive ? ShopUiDraw.catSelectedBg() : (hasTeam ? ShopUiDraw.cardReadyBg() : ShopUiDraw.cardDimBg()),
                teamActive ? ShopUiDraw.accentWithAlpha(0xCC) : (hasTeam ? ShopUiDraw.panelBorder() : 0x26D6E2F5),
                ShopUiDraw.rCard()
        ));
        if (teamActive) {
            ImageWidget accent = new ImageWidget(3, 4, 2, 22, ShopUiDraw.roundFill(ShopUiDraw.accent(), ShopUiDraw.scaleRadius(1.0F)));
            accent.setClientSideWidget();
            teamCard.addWidget(accent);
        }
        ImageWidget tIcon = new ImageWidget(7, 4, 10, 10, ICON_TEAM);
        tIcon.setClientSideWidget();
        teamCard.addWidget(tIcon);

        String teamTitleStr = hasTeam && !teamName.isBlank()
                ? truncate(teamName, 12)
                : Component.translatable("nekoshop.ui.modal_team_card").getString();
        LabelWidget tTitle = new LabelWidget(20, 5, teamTitleStr);
        tTitle.setClientSideWidget();
        tTitle.setTextColor(teamActive ? ShopUiDraw.accent() : ShopUiDraw.COL_TEXT_DIM);
        teamCard.addWidget(tTitle);

        String tBalStr = hasTeam
                ? ShopUiDraw.formatCurrencyToFit(modalFont, teamBalance, 104, 1.0F)
                : Component.translatable(teamFeatureEnabled ? "nekoshop.ui.modal_no_team" : "nekoshop.ui.modal_team_off").getString();
        LabelWidget tBal = new LabelWidget(7, 17, tBalStr);
        tBal.setClientSideWidget();
        tBal.setTextColor(teamActive ? ShopUiDraw.accent() : (hasTeam ? ShopUiDraw.COL_TEXT_DIM : 0xFF757D8C));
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
            tClick.setHoverTexture(ShopUiDraw.roundHover(ShopUiDraw.accentWithAlpha(0x1E), ShopUiDraw.rCard()));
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
        coinSecLbl.setTextColor(ShopUiDraw.COL_TEXT_MAIN);
        withdrawModalContent.addWidget(coinSecLbl);

        ButtonWidget depAllBtn = new ButtonWidget(184, 60, 64, 14,
                ShopUiDraw.roundFlatButton(Component.translatable("nekoshop.ui.deposit_all").getString(),
                        ShopUiDraw.scaleOpacity(0x78142E24), 0xB855FF55, 0xFF96FFB4, ShopUiDraw.rBtn()),
                cd -> {
                    if (cd.isRemote) {
                        sendDepositAll();
                    }
                });
        depAllBtn.setClientSideWidget();
        depAllBtn.setHoverTexture(ShopUiDraw.roundHover(0x2255FF55, ShopUiDraw.rBtn()));
        depAllBtn.setHoverTooltips(List.of(
                Component.translatable("nekoshop.ui.deposit_all").withStyle(ChatFormatting.GREEN),
                Component.translatable(isTeam
                                ? "nekoshop.ui.deposit_all_tip_team"
                                : "nekoshop.ui.deposit_all_tip_personal")
                        .withStyle(ChatFormatting.GRAY)
        ));
        withdrawModalContent.addWidget(depAllBtn);

        List<PhysicalCoinEntry> coins = ShopDataManager.get().getPhysicalCoins();
        WidgetGroup coinGridFrame = new WidgetGroup(8, 77, 240, 52);
        coinGridFrame.setClientSideWidget();
        coinGridFrame.setBackground(ShopUiDraw.roundPanel(ShopUiDraw.panelBg(), ShopUiDraw.panelBorder(), ShopUiDraw.rCard()));
        withdrawModalContent.addWidget(coinGridFrame);

        DraggableScrollableWidgetGroup coinGrid = new ClippedScrollWidgetGroup(10, 80, 236, 46);
        coinGrid.setClientSideWidget();
        coinGrid.setYScrollBarWidth(4);
        coinGrid.setYBarStyle(
                ShopUiDraw.roundFill(ShopUiDraw.scrollTrack(), ShopUiDraw.rScroll()),
                ShopUiDraw.roundFill(ShopUiDraw.scrollThumb(), ShopUiDraw.rScroll())
        );
        withdrawModalContent.addWidget(coinGrid);

        if (coins.isEmpty()) {
            LabelWidget none = new LabelWidget(6, 17, Component.translatable("nekoshop.ui.no_physical_coins"));
            none.setClientSideWidget();
            none.setTextColor(ShopUiDraw.COL_TEXT_DIM);
            coinGrid.addWidget(none);
        } else {
            int cols = 4;
            int cw = 55;
            int ch = 21;
            for (int i = 0; i < coins.size(); i++) {
                final int coinIdx = i;
                PhysicalCoinEntry coin = coins.get(i);
                ItemStack stack = coin.createStack(1);
                int col = i % cols;
                int row = i / cols;
                int cx = 1 + col * (cw + 2);
                int cy = 1 + row * (ch + 2);

                boolean disabled = withdrawBlocked || !coin.allowWithdraw();
                WidgetGroup card = new WidgetGroup(cx, cy, cw, ch);
                card.setClientSideWidget();
                card.setBackground(ShopUiDraw.roundPanel(
                        disabled ? ShopUiDraw.cardDimBg() : ShopUiDraw.btnBg(),
                        disabled ? 0x58FF5555 : ShopUiDraw.btnBorder(),
                        ShopUiDraw.rBtn()
                ));

                ImageWidget icon = new ImageWidget(3, 2, 16, 16, new ItemStackTexture(stack));
                icon.setClientSideWidget();
                card.addWidget(icon);

                LabelWidget valLbl = new LabelWidget(21, 6, ShopUiDraw.formatNumberToFit(modalFont, coin.value(), 31, 1.0F));
                valLbl.setClientSideWidget();
                valLbl.setTextColor(disabled ? ShopUiDraw.COL_TEXT_DIM : ShopUiDraw.COL_GOLD);
                card.addWidget(valLbl);

                ButtonWidget click = new ButtonWidget(0, 0, cw, ch, IGuiTexture.EMPTY, cd -> {
                    if (cd.isRemote) {
                        int count = cd.button == 1 ? 64 : (cd.isShiftClick ? 10 : 1);
                        sendWithdrawCoin(coinIdx, count);
                    }
                });
                click.setClientSideWidget();
                click.setHoverTexture(ShopUiDraw.roundHover(ShopUiDraw.accentWithAlpha(0x28), ShopUiDraw.rBtn()));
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
        amtLbl.setTextColor(ShopUiDraw.COL_TEXT_DIM);
        withdrawModalContent.addWidget(amtLbl);

        WidgetGroup smartFieldBg = new WidgetGroup(54, 132, 116, 14);
        smartFieldBg.setClientSideWidget();
        smartFieldBg.setBackground(ShopUiDraw.roundPanel(
                ShopUiDraw.inputBg(), ShopUiDraw.inputBorder(), ShopUiDraw.rBtn()
        ));
        withdrawModalContent.addWidget(smartFieldBg);

        ButtonWidget smartBtn = new ButtonWidget(174, 132, 74, 14,
                ShopUiDraw.roundFlatButton(Component.translatable("nekoshop.ui.smart_withdraw").getString(),
                        withdrawBlocked ? ShopUiDraw.cardDimBg() : ShopUiDraw.scaleOpacity(0x78302614),
                        withdrawBlocked ? ShopUiDraw.panelBorder() : 0xB8FFD54F,
                        withdrawBlocked ? ShopUiDraw.COL_TEXT_DIM : ShopUiDraw.COL_GOLD,
                        ShopUiDraw.rBtn()),
                cd -> {
                    if (cd.isRemote) {
                        sendWithdrawSmart(smartWithdrawAmount);
                    }
                });
        smartBtn.setClientSideWidget();
        if (!withdrawBlocked) {
            smartBtn.setHoverTexture(ShopUiDraw.roundHover(0x22FFD54F, ShopUiDraw.rBtn()));
        }
        smartBtn.setHoverTooltips(List.of(
                Component.translatable("nekoshop.ui.smart_withdraw").withStyle(ChatFormatting.GOLD),
                Component.translatable(withdrawBlocked
                                ? "nekoshop.msg.team_withdraw_denied"
                                : "nekoshop.ui.smart_withdraw_tip")
                        .withStyle(withdrawBlocked ? ChatFormatting.RED : ChatFormatting.GRAY)
        ));
        withdrawModalContent.addWidget(smartBtn);

        // ===== 4. SECTION 2: ACCOUNT TRANSFER (y=152..184) =====
        ImageWidget secDivider = new ImageWidget(8, 152, 240, 1, ShopUiDraw.roundFill(ShopUiDraw.COL_DIVIDER, 0.5F));
        secDivider.setClientSideWidget();
        withdrawModalContent.addWidget(secDivider);

        LabelWidget trSecLbl = new LabelWidget(8, 156, Component.translatable("nekoshop.ui.transfer_section_title"));
        trSecLbl.setClientSideWidget();
        trSecLbl.setTextColor(ShopUiDraw.COL_TEXT_MAIN);
        withdrawModalContent.addWidget(trSecLbl);

        if (showTransfer) {
            if (!canTeamWithdraw) {
                LabelWidget restrictLbl = new LabelWidget(118, 156, Component.translatable("nekoshop.ui.team_withdraw_restricted_short"));
                restrictLbl.setClientSideWidget();
                restrictLbl.setTextColor(ShopUiDraw.COL_RED);
                withdrawModalContent.addWidget(restrictLbl);
            }

            WidgetGroup trFieldBg = new WidgetGroup(8, 169, 76, 14);
            trFieldBg.setClientSideWidget();
            trFieldBg.setBackground(ShopUiDraw.roundPanel(
                    ShopUiDraw.inputBg(), ShopUiDraw.inputBorder(), ShopUiDraw.rBtn()
            ));
            withdrawModalContent.addWidget(trFieldBg);

            ButtonWidget toTeamBtn = new ButtonWidget(88, 169, 78, 14,
                    ShopUiDraw.roundFlatButton(Component.translatable("nekoshop.ui.to_team").getString(),
                            ShopUiDraw.catSelectedBg(), ShopUiDraw.accentWithAlpha(0xB8), ShopUiDraw.COL_TEXT_MAIN, ShopUiDraw.rBtn()),
                    cd -> {
                        if (cd.isRemote) {
                            sendTransfer(true, transferAmount);
                        }
                    });
            toTeamBtn.setClientSideWidget();
            toTeamBtn.setHoverTexture(ShopUiDraw.roundHover(ShopUiDraw.accentWithAlpha(0x22), ShopUiDraw.rBtn()));
            toTeamBtn.setHoverTooltips(List.of(
                    Component.translatable("nekoshop.ui.to_team_tip").withStyle(ChatFormatting.AQUA)
            ));
            withdrawModalContent.addWidget(toTeamBtn);

            ButtonWidget toPersonalBtn = new ButtonWidget(170, 169, 78, 14,
                    ShopUiDraw.roundFlatButton(Component.translatable("nekoshop.ui.to_personal").getString(),
                            canTeamWithdraw ? ShopUiDraw.scaleOpacity(0x781C2740) : ShopUiDraw.cardDimBg(),
                            canTeamWithdraw ? 0xB86EA8FF : ShopUiDraw.panelBorder(),
                            canTeamWithdraw ? ShopUiDraw.COL_TEXT_MAIN : ShopUiDraw.COL_TEXT_DIM,
                            ShopUiDraw.rBtn()),
                    cd -> {
                        if (cd.isRemote) {
                            sendTransfer(false, transferAmount);
                        }
                    });
            toPersonalBtn.setClientSideWidget();
            if (canTeamWithdraw) {
                toPersonalBtn.setHoverTexture(ShopUiDraw.roundHover(0x226EA8FF, ShopUiDraw.rBtn()));
            }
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
            hint.setTextColor(ShopUiDraw.COL_TEXT_DIM);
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
            Component line = Component.literal(" " + NekoShopConfig.formatNumber(cost) + " " + (sym.isBlank()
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
            Component line = Component.literal(" " + NekoShopConfig.formatNumber(req.count()) + " ").append(itemName);
            if (!enough) {
                line = line.copy().append(" (" + NekoShopConfig.formatNumber(have) + "/" + NekoShopConfig.formatNumber(req.count()) + ")");
            }
            lines.add(line.copy().withStyle(enough ? ChatFormatting.GREEN : ChatFormatting.RED));
        }

        // 3. Gives section (shown for currency outputs or multiple outputs)
        if (offer.currencyOutput() > 0L || offer.itemOutputs().size() > 1) {
            lines.add(Component.empty());
            lines.add(Component.translatable("nekoshop.tooltip.gives").withStyle(ChatFormatting.GOLD));
            for (ShopOffer.ItemReward rew : offer.itemOutputs()) {
                lines.add(Component.literal(" " + NekoShopConfig.formatNumber(rew.count()) + " ")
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
        lines.add(Component.translatable("nekoshop.tooltip.click_open_trade").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("nekoshop.tooltip.shift_click_quick").withStyle(ChatFormatting.GRAY));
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
        String key = switch (displayMode) {
            case LIST -> "nekoshop.view.list_title";
            case CARD -> "nekoshop.view.card_title";
            case SHOWCASE -> "nekoshop.view.showcase_title";
        };
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable(key).withStyle(ChatFormatting.AQUA));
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
                if (!matchesSearchQuery(offer, grp, q)) {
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

    private static boolean matchesSearchQuery(ShopOffer offer, @Nullable OfferGroup grp, String rawQuery) {
        String[] tokens = rawQuery.trim().split("\\s+");
        for (String token : tokens) {
            if (token.isEmpty()) {
                continue;
            }
            if (token.startsWith("@")) {
                String modTerm = token.substring(1);
                if (!modTerm.isEmpty() && !matchesModTerm(offer, modTerm)) {
                    return false;
                }
            } else if (token.startsWith("#")) {
                String tagTerm = token.substring(1);
                if (!tagTerm.isEmpty() && !matchesTagTerm(offer, tagTerm)) {
                    return false;
                }
            } else if (!matchesTextTerm(offer, grp, token)) {
                return false;
            }
        }
        return true;
    }

    private static boolean matchesModTerm(ShopOffer offer, String modTerm) {
        if (matchesNamespaceOrModName(offer.id().getNamespace(), modTerm)) {
            return true;
        }
        for (ShopOffer.ItemReward rew : offer.itemOutputs()) {
            if (matchesNamespaceOrModName(rew.itemId().getNamespace(), modTerm)) {
                return true;
            }
        }
        for (ItemRequirement req : offer.itemInputs()) {
            for (ItemStack s : req.ingredient().getItems()) {
                ResourceLocation key = ForgeRegistries.ITEMS.getKey(s.getItem());
                if (key != null && matchesNamespaceOrModName(key.getNamespace(), modTerm)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean matchesNamespaceOrModName(String namespace, String term) {
        if (namespace.toLowerCase(Locale.ROOT).contains(term)) {
            return true;
        }
        return ModList.get().getModContainerById(namespace)
                .map(c -> c.getModInfo().getDisplayName().toLowerCase(Locale.ROOT).contains(term))
                .orElse(false);
    }

    private static boolean matchesTagTerm(ShopOffer offer, String tagTerm) {
        for (ShopOffer.ItemReward rew : offer.itemOutputs()) {
            ItemStack stack = rew.getDisplayStack();
            if (stack.getTags().anyMatch(t -> t.location().toString().toLowerCase(Locale.ROOT).contains(tagTerm))) {
                return true;
            }
        }
        for (ItemRequirement req : offer.itemInputs()) {
            String reqName = stripFormattingSafe(req.getDisplayName().getString()).toLowerCase(Locale.ROOT);
            if (reqName.startsWith("#") && reqName.substring(1).contains(tagTerm)) {
                return true;
            }
            for (ItemStack s : req.ingredient().getItems()) {
                if (s.getTags().anyMatch(t -> t.location().toString().toLowerCase(Locale.ROOT).contains(tagTerm))) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean matchesTextTerm(ShopOffer offer, @Nullable OfferGroup grp, String term) {
        if (stripFormattingSafe(offer.getResolvedTitle()).toLowerCase(Locale.ROOT).contains(term)
                || stripFormattingSafe(offer.getLocalizedDescription()).toLowerCase(Locale.ROOT).contains(term)
                || offer.id().toString().toLowerCase(Locale.ROOT).contains(term)) {
            return true;
        }
        if (grp != null && (stripFormattingSafe(grp.getLocalizedName()).toLowerCase(Locale.ROOT).contains(term)
                || grp.id().toString().toLowerCase(Locale.ROOT).contains(term))) {
            return true;
        }
        for (ShopOffer.ItemReward rew : offer.itemOutputs()) {
            if (rew.itemId().toString().toLowerCase(Locale.ROOT).contains(term)
                    || stripFormattingSafe(rew.getDisplayStack().getHoverName().getString()).toLowerCase(Locale.ROOT).contains(term)) {
                return true;
            }
        }
        for (ItemRequirement req : offer.itemInputs()) {
            if (stripFormattingSafe(req.getDisplayName().getString()).toLowerCase(Locale.ROOT).contains(term)) {
                return true;
            }
        }
        return false;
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

    private String buildCooldownOverlayText(@Nullable ShopService.OfferRuntimeState st, DisplayMode mode) {
        if (st == null || !st.unlocked()) {
            return "";
        }
        boolean compact = mode == DisplayMode.CARD;
        long cd = st.effectiveCooldownRemainingSec();
        if (cd > 0L) {
            String dur = formatDuration(cd);
            return compact ? dur : Component.translatable("nekoshop.ui.reset_overlay", dur).getString();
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
                return compact ? dur : Component.translatable("nekoshop.ui.reset_overlay", dur).getString();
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

    private static String truncate(String s, int maxChars) {
        if (s == null) return "";
        return s.length() <= maxChars ? s : s.substring(0, Math.max(1, maxChars - 2)) + "..";
    }

    private static String formatDuration(long totalSeconds) {
        return ShopUiDraw.formatDuration(totalSeconds);
    }

    /**
     * Scrollable container that rejects pointer events and tooltips outside its visible viewport,
     * preventing scrolled-off children from intercepting clicks on adjacent header/footer buttons.
     */
    private static final class ClippedScrollWidgetGroup extends DraggableScrollableWidgetGroup {
        ClippedScrollWidgetGroup(int x, int y, int width, int height) {
            super(x, y, width, height);
        }

        @Override
        @OnlyIn(Dist.CLIENT)
        public void drawInBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
            if (isMouseOverElement(mouseX, mouseY)) {
                super.drawInBackground(graphics, mouseX, mouseY, partialTicks);
            } else {
                super.drawInBackground(graphics, Integer.MIN_VALUE, Integer.MIN_VALUE, partialTicks);
            }
        }

        @Override
        @OnlyIn(Dist.CLIENT)
        public void drawInForeground(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
            if (!isMouseOverElement(mouseX, mouseY)) {
                return;
            }
            super.drawInForeground(graphics, mouseX, mouseY, partialTicks);
        }

        @Override
        @OnlyIn(Dist.CLIENT)
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (!isMouseOverElement(mouseX, mouseY)) {
                return false;
            }
            return super.mouseClicked(mouseX, mouseY, button);
        }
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
            int x = getPositionX();
            int y = getPositionY();
            int w = getSizeWidth();
            int h = getSizeHeight();
            // Subtle layered rounded drop shadow beneath the floating modal
            float rModal = ShopUiDraw.rModal();
            ShopUiDraw.drawRoundFill(graphics, x - 4, y - 1, w + 8, h + 8, rModal > 0 ? rModal + 3.0F : 0.0F, 0x22000000);
            ShopUiDraw.drawRoundFill(graphics, x - 2, y, w + 4, h + 4, rModal > 0 ? rModal + 1.5F : 0.0F, 0x2C000000);
            super.drawInBackground(graphics, mouseX, mouseY, partialTicks);
            ShopUiDraw.drawTopHighlight(graphics, x, y, w, rModal, 0x1AFFFFFF);
            // Subtle title-bar separator inset cleanly inside the rounded panel
            graphics.fill(x + 8, y + 20, x + w - 8, y + 21, dragging ? ShopUiDraw.accentWithAlpha(0x88) : ShopUiDraw.COL_DIVIDER);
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
