package cn.dancingsnow.nekoshop.ui;

import cn.dancingsnow.nekoshop.client.ShopBgmManager;
import cn.dancingsnow.nekoshop.config.NekoShopConfig;
import com.lowdragmc.lowdraglib.gui.widget.WidgetGroup;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/**
 * In-game live audio settings modal for NekoShop background music and trade sound effects.
 * Updates immediately and persists preferences to {@code nekoshop-client.toml}.
 */
public final class AudioModalWidget extends WidgetGroup {
    private static final int MODAL_W = 256;
    private static final int MODAL_H = 166;

    private static final int CLOSE_X = 234, CLOSE_Y = 6, CLOSE_S = 14;

    private static final int TRACK_CARD_X = 10, TRACK_CARD_Y = 29, TRACK_CARD_W = 236, TRACK_CARD_H = 20;

    private static final int BGM_TOGGLE_X = 198, BGM_TOGGLE_Y = 55, TOGGLE_W = 48, TOGGLE_H = 14;
    private static final int BGM_SLIDER_X = 56, BGM_SLIDER_Y = 74, SLIDER_W = 152, SLIDER_H = 12;

    private static final int SFX_TOGGLE_X = 198, SFX_TOGGLE_Y = 95;
    private static final int SFX_SLIDER_X = 56, SFX_SLIDER_Y = 114;

    private static final int FOOTER_Y = 141, FOOTER_H = 16;
    private static final int MUTE_BTN_X = 10, MUTE_BTN_W = 156;
    private static final int RESET_BTN_X = 172, RESET_BTN_W = 74;

    public interface Host {
        void onAudioSettingsChanged();

        void onAudioModalClosed();
    }

    private final Host host;
    private final int rootWidth;
    private final int rootHeight;
    private final ModalPanel panel;

    public AudioModalWidget(Host host, int rootWidth, int rootHeight) {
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
        host.onAudioModalClosed();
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

    @Override
    @OnlyIn(Dist.CLIENT)
    public boolean mouseWheelMove(double mouseX, double mouseY, double wheelDelta) {
        if (!isOpen()) {
            return false;
        }
        if (wheelDelta != 0.0 && panel.isMouseOverElement(mouseX, mouseY)) {
            panel.handleWheelAdjust(mouseX, mouseY, wheelDelta);
        }
        return true;
    }

    private final class ModalPanel extends WidgetGroup {
        private boolean draggingPanel = false;
        private boolean draggingBgmVol = false;
        private boolean draggingSfxVol = false;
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
            boolean wasSfx = draggingSfxVol;
            if (draggingBgmVol || draggingSfxVol) {
                NekoShopConfig.saveClientConfig();
            }
            draggingPanel = false;
            draggingBgmVol = false;
            draggingSfxVol = false;
            dragAccumX = 0.0;
            dragAccumY = 0.0;
            if (wasSfx && NekoShopConfig.isClientShopSfxEnabled() && NekoShopConfig.getClientShopSfxVolume() > 0.0F) {
                playSfxPreview();
            }
        }

        @OnlyIn(Dist.CLIENT)
        private void playSfxPreview() {
            Minecraft mc = Minecraft.getInstance();
            if (mc != null && mc.getSoundManager() != null) {
                float vol = 0.35F * NekoShopConfig.getClientShopSfxVolume();
                if (vol > 0.001F) {
                    mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.25F, vol));
                }
            }
        }

        private boolean inRect(double mx, double my, int lx, int ly, int lw, int lh) {
            int x = getPositionX() + lx;
            int y = getPositionY() + ly;
            return mx >= x && mx < x + lw && my >= y && my < y + lh;
        }

        private void updateBgmVolumeFromMouse(double mouseX) {
            double left = getPositionX() + BGM_SLIDER_X + 4;
            double span = Math.max(1.0, SLIDER_W - 8);
            double ratio = Math.max(0.0, Math.min(1.0, (mouseX - left) / span));
            if (ratio > 0.0 && !NekoShopConfig.isClientShopBgmEnabled()) {
                NekoShopConfig.setClientShopBgmEnabled(true);
            }
            NekoShopConfig.setClientShopBgmVolume(ratio, false);
            host.onAudioSettingsChanged();
        }

        private void updateSfxVolumeFromMouse(double mouseX) {
            double left = getPositionX() + SFX_SLIDER_X + 4;
            double span = Math.max(1.0, SLIDER_W - 8);
            double ratio = Math.max(0.0, Math.min(1.0, (mouseX - left) / span));
            if (ratio > 0.0 && !NekoShopConfig.isClientShopSfxEnabled()) {
                NekoShopConfig.setClientShopSfxEnabled(true);
            }
            NekoShopConfig.setClientShopSfxVolume(ratio, false);
            host.onAudioSettingsChanged();
        }

        void handleWheelAdjust(double mouseX, double mouseY, double wheelDelta) {
            int step = Screen.hasShiftDown() ? 1 : 5;
            int delta = wheelDelta > 0.0 ? step : -step;
            if (inRect(mouseX, mouseY, 8, TRACK_CARD_Y, MODAL_W - 16, 60)) {
                boolean wasEnabled = NekoShopConfig.isClientShopBgmEnabled();
                int curPct = wasEnabled ? Math.round(NekoShopConfig.getClientShopBgmVolume() * 100.0F) : 0;
                int nextPct = Math.max(0, Math.min(100, curPct + delta));
                if (nextPct > 0 && !wasEnabled) {
                    NekoShopConfig.setClientShopBgmEnabled(true);
                }
                NekoShopConfig.setClientShopBgmVolume(nextPct / 100.0, true);
                host.onAudioSettingsChanged();
            } else if (inRect(mouseX, mouseY, 8, SFX_TOGGLE_Y - 2, MODAL_W - 16, 36)) {
                boolean wasEnabled = NekoShopConfig.isClientShopSfxEnabled();
                int curPct = wasEnabled ? Math.round(NekoShopConfig.getClientShopSfxVolume() * 100.0F) : 0;
                int nextPct = Math.max(0, Math.min(100, curPct + delta));
                if (nextPct > 0 && !wasEnabled) {
                    NekoShopConfig.setClientShopSfxEnabled(true);
                }
                NekoShopConfig.setClientShopSfxVolume(nextPct / 100.0, true);
                host.onAudioSettingsChanged();
                if (nextPct > 0) {
                    playSfxPreview();
                }
            }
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
            graphics.drawString(font, Component.translatable("nekoshop.ui.audio_modal_title"),
                    px + 10, py + 9, ShopUiDraw.accent(), true);

            boolean closeHover = inRect(mouseX, mouseY, CLOSE_X, CLOSE_Y, CLOSE_S, CLOSE_S);
            ShopUiDraw.drawRoundPanel(graphics, px + CLOSE_X, py + CLOSE_Y, CLOSE_S, CLOSE_S, ShopUiDraw.rBtnSm(),
                    closeHover ? 0x8A421D26 : 0x622A161D,
                    closeHover ? 0xEEFF8080 : 0xAAFF6B6B);
            ShopUiDraw.drawCloseIcon(graphics, px + CLOSE_X, py + CLOSE_Y, CLOSE_S, CLOSE_S,
                    closeHover ? 0xFFFFD0D0 : 0xFFFFA8A8);

            graphics.fill(px + 10, py + 23, px + pw - 10, py + 24,
                    draggingPanel ? ShopUiDraw.accentWithAlpha(0x88) : ShopUiDraw.COL_DIVIDER);

            // Track Info Banner
            boolean bgmEnabled = NekoShopConfig.isClientShopBgmEnabled();
            float bgmVol = NekoShopConfig.getClientShopBgmVolume();
            boolean bgmActive = bgmEnabled && bgmVol > 0.0F;
            boolean mcMuted = ShopBgmManager.isMinecraftMusicMuted();

            int cardBorder = bgmActive
                    ? (mcMuted ? 0xAAFFD54F : ShopUiDraw.accentWithAlpha(0x70))
                    : ShopUiDraw.panelBorder();
            ShopUiDraw.drawRoundPanel(graphics, px + TRACK_CARD_X, py + TRACK_CARD_Y, TRACK_CARD_W, TRACK_CARD_H,
                    ShopUiDraw.rBtn(), ShopUiDraw.panelBg(), cardBorder);
            ShopUiDraw.drawTopHighlight(graphics, px + TRACK_CARD_X, py + TRACK_CARD_Y, TRACK_CARD_W,
                    ShopUiDraw.rBtn(), 0x10FFFFFF);

            int dotColor = !bgmActive ? 0xFF6A7488 : (mcMuted ? ShopUiDraw.COL_GOLD : ShopUiDraw.accent());
            if (bgmActive && !mcMuted) {
                ShopUiDraw.drawDot(graphics, px + TRACK_CARD_X + 10, py + TRACK_CARD_Y + 10, 4.2F, ShopUiDraw.accentWithAlpha(0x3C));
            }
            ShopUiDraw.drawDot(graphics, px + TRACK_CARD_X + 10, py + TRACK_CARD_Y + 10, 2.5F, dotColor);

            Component statusComp;
            int statusCol;
            if (!bgmActive) {
                statusComp = Component.translatable("nekoshop.ui.audio_status_muted");
                statusCol = ShopUiDraw.COL_TEXT_DIM;
            } else if (mcMuted) {
                statusComp = Component.translatable("nekoshop.ui.audio_status_mc_muted");
                statusCol = ShopUiDraw.COL_GOLD;
            } else {
                statusComp = Component.translatable("nekoshop.ui.audio_status_playing");
                statusCol = ShopUiDraw.accent();
            }
            int statusW = font.width(statusComp);
            int maxTrackW = Math.max(40, TRACK_CARD_W - 28 - statusW);
            Component trackComp = Component.translatable("nekoshop.ui.audio_track_label");
            graphics.drawString(font, ShopUiDraw.clipText(font, trackComp, maxTrackW),
                    px + TRACK_CARD_X + 18, py + TRACK_CARD_Y + 6,
                    bgmActive ? ShopUiDraw.COL_TEXT_MAIN : ShopUiDraw.COL_TEXT_DIM, false);
            graphics.drawString(font, statusComp,
                    px + TRACK_CARD_X + TRACK_CARD_W - 7 - statusW, py + TRACK_CARD_Y + 6, statusCol, true);

            // Section 1: Shop Background Music
            graphics.drawString(font, Component.translatable("nekoshop.ui.audio_section_bgm"),
                    px + 10, py + 58, ShopUiDraw.COL_TEXT_MAIN, false);
            drawTogglePill(graphics, font, px + BGM_TOGGLE_X, py + BGM_TOGGLE_Y, TOGGLE_W, TOGGLE_H,
                    bgmEnabled, inRect(mouseX, mouseY, BGM_TOGGLE_X, BGM_TOGGLE_Y, TOGGLE_W, TOGGLE_H));

            drawSliderRow(graphics, font, px, py + BGM_SLIDER_Y,
                    Component.translatable("nekoshop.ui.audio_volume"),
                    bgmVol,
                    Math.round(bgmVol * 100.0F) + "%",
                    bgmEnabled,
                    draggingBgmVol || inRect(mouseX, mouseY, BGM_SLIDER_X, BGM_SLIDER_Y, SLIDER_W, SLIDER_H),
                    draggingBgmVol);

            // Section 2: UI / Trade Sound Effects
            boolean sfxEnabled = NekoShopConfig.isClientShopSfxEnabled();
            float sfxVol = NekoShopConfig.getClientShopSfxVolume();
            graphics.drawString(font, Component.translatable("nekoshop.ui.audio_section_sfx"),
                    px + 10, py + 98, ShopUiDraw.COL_TEXT_MAIN, false);
            drawTogglePill(graphics, font, px + SFX_TOGGLE_X, py + SFX_TOGGLE_Y, TOGGLE_W, TOGGLE_H,
                    sfxEnabled, inRect(mouseX, mouseY, SFX_TOGGLE_X, SFX_TOGGLE_Y, TOGGLE_W, TOGGLE_H));

            drawSliderRow(graphics, font, px, py + SFX_SLIDER_Y,
                    Component.translatable("nekoshop.ui.audio_volume"),
                    sfxVol,
                    Math.round(sfxVol * 100.0F) + "%",
                    sfxEnabled,
                    draggingSfxVol || inRect(mouseX, mouseY, SFX_SLIDER_X, SFX_SLIDER_Y, SLIDER_W, SLIDER_H),
                    draggingSfxVol);

            // Footer: Mute/Unmute All + Reset
            graphics.fill(px + 10, py + 136, px + pw - 10, py + 137, ShopUiDraw.COL_DIVIDER);

            boolean anyAudioActive = (bgmEnabled && bgmVol > 0.0F) || (sfxEnabled && sfxVol > 0.0F);
            boolean muteHover = inRect(mouseX, mouseY, MUTE_BTN_X, FOOTER_Y, MUTE_BTN_W, FOOTER_H);
            ShopUiDraw.drawRoundPanel(graphics, px + MUTE_BTN_X, py + FOOTER_Y, MUTE_BTN_W, FOOTER_H, ShopUiDraw.rBtn(),
                    muteHover ? ShopUiDraw.cardHoverBg() : ShopUiDraw.btnBg(),
                    muteHover ? ShopUiDraw.accentWithAlpha(0xBB) : ShopUiDraw.btnBorder());
            Component muteLabel = Component.translatable(anyAudioActive
                    ? "nekoshop.ui.audio_mute_all"
                    : "nekoshop.ui.audio_unmute_all");
            graphics.drawCenteredString(font, ShopUiDraw.clipText(font, muteLabel, MUTE_BTN_W - 8),
                    px + MUTE_BTN_X + MUTE_BTN_W / 2, py + FOOTER_Y + 4,
                    anyAudioActive ? ShopUiDraw.COL_TEXT_MAIN : ShopUiDraw.accent());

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
        private void drawTogglePill(GuiGraphics graphics, Font font, int x, int y, int w, int h,
                                    boolean enabled, boolean hovered) {
            int bg = enabled
                    ? (hovered ? ShopUiDraw.accentWithAlpha(0x52) : ShopUiDraw.accentWithAlpha(0x36))
                    : (hovered ? ShopUiDraw.cardHoverBg() : ShopUiDraw.btnBg());
            int border = enabled
                    ? ShopUiDraw.accentWithAlpha(hovered ? 0xEE : 0xBB)
                    : (hovered ? 0xAA8898B0 : ShopUiDraw.btnBorder());
            ShopUiDraw.drawRoundPanel(graphics, x, y, w, h, ShopUiDraw.rBtnSm(), bg, border);
            ShopUiDraw.drawDot(graphics, x + 8, y + h / 2, 2.2F, enabled ? ShopUiDraw.accent() : 0xFF6B7486);
            Component lbl = Component.translatable(enabled ? "nekoshop.ui.audio_on" : "nekoshop.ui.audio_off");
            graphics.drawCenteredString(font, lbl, x + 12 + (w - 14) / 2, y + 3,
                    enabled ? ShopUiDraw.COL_TEXT_MAIN : ShopUiDraw.COL_TEXT_DIM);
        }

        @OnlyIn(Dist.CLIENT)
        private void drawSliderRow(GuiGraphics graphics, Font font, int px, int y,
                                   Component label, float ratio, String valueText,
                                   boolean enabled, boolean hovered, boolean dragging) {
            graphics.drawString(font, ShopUiDraw.clipText(font, label, 44), px + 10, y + 2, ShopUiDraw.COL_TEXT_DIM, false);

            int trackX = px + BGM_SLIDER_X;
            int trackY = y + 3;
            int trackH = 6;
            float clamped = Math.max(0.0F, Math.min(1.0F, ratio));

            ShopUiDraw.drawRoundPanel(graphics, trackX, trackY, SLIDER_W, trackH, ShopUiDraw.scaleRadius(3.0F),
                    ShopUiDraw.inputBg(), hovered ? ShopUiDraw.accentWithAlpha(0x88) : 0x40687892);

            int thumbX = trackX + 4 + Math.round(clamped * (SLIDER_W - 8));
            int filledW = Math.max(trackH, thumbX - trackX + 2);
            int fillCol = enabled
                    ? ShopUiDraw.accentWithAlpha(dragging ? 0xDD : 0xB0)
                    : 0x557A8699;
            if (clamped > 0.001F) {
                ShopUiDraw.drawPill(graphics, trackX, trackY, Math.min(SLIDER_W, filledW), trackH, fillCol);
            }

            int thumbY = trackY + trackH / 2;
            float knobR = hovered ? 4.6F : 3.9F;
            if (hovered && enabled) {
                ShopUiDraw.drawDot(graphics, thumbX, thumbY, knobR + 1.6F, ShopUiDraw.accentWithAlpha(0x3C));
            }
            ShopUiDraw.drawDot(graphics, thumbX, thumbY, knobR, enabled ? 0xFFF2F8FF : 0xFFB0BAC9);
            ShopUiDraw.drawDot(graphics, thumbX, thumbY, knobR - 1.4F, enabled ? ShopUiDraw.accent() : 0xFF6B7486);

            int vw = font.width(valueText);
            graphics.drawString(font, valueText, px + MODAL_W - 10 - vw, y + 2,
                    enabled ? ShopUiDraw.COL_TEXT_MAIN : ShopUiDraw.COL_TEXT_DIM, true);
        }

        @Override
        @OnlyIn(Dist.CLIENT)
        public void drawInForeground(GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
            super.drawInForeground(graphics, mouseX, mouseY, partialTicks);
            if (!isOpen() || gui == null || gui.getModularUIGui() == null) {
                return;
            }
            if (ShopBgmManager.isMinecraftMusicMuted()
                    && inRect(mouseX, mouseY, TRACK_CARD_X, TRACK_CARD_Y, TRACK_CARD_W, TRACK_CARD_H)) {
                gui.getModularUIGui().setHoverTooltip(
                        List.of(Component.translatable("nekoshop.ui.audio_mc_muted_tip").withStyle(ChatFormatting.YELLOW)),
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
            if (inRect(mouseX, mouseY, BGM_TOGGLE_X, BGM_TOGGLE_Y, TOGGLE_W, TOGGLE_H)) {
                playButtonClickSound();
                boolean next = !NekoShopConfig.isClientShopBgmEnabled();
                NekoShopConfig.setClientShopBgmEnabled(next);
                if (next && NekoShopConfig.getClientShopBgmVolume() <= 0.0F) {
                    NekoShopConfig.setClientShopBgmVolume(0.85, true);
                }
                host.onAudioSettingsChanged();
                return true;
            }
            if (inRect(mouseX, mouseY, BGM_SLIDER_X, BGM_SLIDER_Y, SLIDER_W, SLIDER_H)) {
                draggingBgmVol = true;
                updateBgmVolumeFromMouse(mouseX);
                return true;
            }
            if (inRect(mouseX, mouseY, SFX_TOGGLE_X, SFX_TOGGLE_Y, TOGGLE_W, TOGGLE_H)) {
                playButtonClickSound();
                boolean next = !NekoShopConfig.isClientShopSfxEnabled();
                NekoShopConfig.setClientShopSfxEnabled(next);
                if (next && NekoShopConfig.getClientShopSfxVolume() <= 0.0F) {
                    NekoShopConfig.setClientShopSfxVolume(1.0, true);
                }
                host.onAudioSettingsChanged();
                return true;
            }
            if (inRect(mouseX, mouseY, SFX_SLIDER_X, SFX_SLIDER_Y, SLIDER_W, SLIDER_H)) {
                draggingSfxVol = true;
                updateSfxVolumeFromMouse(mouseX);
                return true;
            }
            if (inRect(mouseX, mouseY, MUTE_BTN_X, FOOTER_Y, MUTE_BTN_W, FOOTER_H)) {
                playButtonClickSound();
                boolean anyActive = (NekoShopConfig.isClientShopBgmEnabled() && NekoShopConfig.getClientShopBgmVolume() > 0.0F)
                        || (NekoShopConfig.isClientShopSfxEnabled() && NekoShopConfig.getClientShopSfxVolume() > 0.0F);
                if (anyActive) {
                    NekoShopConfig.setClientShopBgmEnabled(false);
                    NekoShopConfig.setClientShopSfxEnabled(false);
                } else {
                    NekoShopConfig.setClientShopBgmEnabled(true);
                    NekoShopConfig.setClientShopSfxEnabled(true);
                    if (NekoShopConfig.getClientShopBgmVolume() <= 0.0F) {
                        NekoShopConfig.setClientShopBgmVolume(0.85, true);
                    }
                    if (NekoShopConfig.getClientShopSfxVolume() <= 0.0F) {
                        NekoShopConfig.setClientShopSfxVolume(1.0, true);
                    }
                }
                host.onAudioSettingsChanged();
                return true;
            }
            if (inRect(mouseX, mouseY, RESET_BTN_X, FOOTER_Y, RESET_BTN_W, FOOTER_H)) {
                playButtonClickSound();
                NekoShopConfig.resetClientAudioDefaults();
                host.onAudioSettingsChanged();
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
                if (draggingBgmVol) {
                    updateBgmVolumeFromMouse(mouseX);
                    return true;
                }
                if (draggingSfxVol) {
                    updateSfxVolumeFromMouse(mouseX);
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
            if (draggingBgmVol || draggingSfxVol || draggingPanel) {
                stopAllDragging();
                return true;
            }
            return super.mouseReleased(mouseX, mouseY, button);
        }
    }
}
