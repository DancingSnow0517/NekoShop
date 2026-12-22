package cn.dancingsnow.nekoshop.client;

import cn.dancingsnow.nekoshop.config.NekoShopConfig;
import cn.dancingsnow.nekoshop.registry.ModSounds;
import cn.dancingsnow.nekoshop.ui.ShopUIHolder;
import com.lowdragmc.lowdraglib.gui.modular.ModularUIGuiContainer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;

import javax.annotation.Nullable;

/**
 * Manages looping background music while the NekoShop UI is open:
 * smooth fade-in on open, smooth fade-out on close, and suppression of competing vanilla music.
 */
@OnlyIn(Dist.CLIENT)
public final class ShopBgmManager {
    @Nullable
    private static ShopBgmSoundInstance activeBgm = null;
    private static int restartCooldownTicks = 0;

    private ShopBgmManager() {
    }

    public static void registerForgeBus() {
        MinecraftForge.EVENT_BUS.addListener(ShopBgmManager::onClientTick);
        MinecraftForge.EVENT_BUS.addListener(ShopBgmManager::onPlaySound);
    }

    private static boolean isShopScreenOpen(@Nullable Minecraft mc) {
        if (mc == null || mc.level == null || mc.player == null) {
            return false;
        }
        return mc.screen instanceof ModularUIGuiContainer gui
                && gui.modularUI != null
                && gui.modularUI.holder instanceof ShopUIHolder;
    }

    private static float getEffectiveVolume() {
        if (!NekoShopConfig.isClientShopBgmEnabled()) {
            return 0.0F;
        }
        return Math.max(0.0F, Math.min(1.0F, NekoShopConfig.getClientShopBgmVolume()));
    }

    public static boolean isMinecraftMusicMuted() {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.options == null) {
            return false;
        }
        return mc.options.getSoundSourceVolume(SoundSource.MASTER) <= 0.0F
                || mc.options.getSoundSourceVolume(SoundSource.MUSIC) <= 0.0F;
    }

    private static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        if (restartCooldownTicks > 0) {
            restartCooldownTicks--;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc == null) {
            return;
        }
        SoundManager soundManager = mc.getSoundManager();
        if (soundManager == null) {
            return;
        }

        if (mc.level == null || mc.player == null) {
            stopActiveImmediately(soundManager);
            restartCooldownTicks = 0;
            return;
        }

        boolean shouldPlay = isShopScreenOpen(mc) && getEffectiveVolume() > 0.0F;
        if (shouldPlay) {
            mc.getMusicManager().stopPlaying();
            if (activeBgm != null && !activeBgm.isStopped() && soundManager.isActive(activeBgm)) {
                activeBgm.setFadingOut(false);
            } else if (restartCooldownTicks <= 0) {
                activeBgm = new ShopBgmSoundInstance();
                soundManager.play(activeBgm);
                restartCooldownTicks = 20;
            }
        } else {
            restartCooldownTicks = 0;
            if (activeBgm != null) {
                if (activeBgm.isStopped() || !soundManager.isActive(activeBgm)) {
                    activeBgm = null;
                } else {
                    activeBgm.setFadingOut(true);
                }
            }
        }
    }

    private static void onPlaySound(PlaySoundEvent event) {
        SoundInstance sound = event.getSound();
        if (sound == null || sound instanceof ShopBgmSoundInstance) {
            return;
        }
        if (sound.getSource() != SoundSource.MUSIC) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (isShopScreenOpen(mc) && getEffectiveVolume() > 0.0F) {
            event.setSound(null);
        }
    }

    private static void stopActiveImmediately(SoundManager soundManager) {
        if (activeBgm != null) {
            activeBgm.stopImmediately();
            soundManager.stop(activeBgm);
            activeBgm = null;
        }
    }

    private static final class ShopBgmSoundInstance extends AbstractTickableSoundInstance {
        private static final float FADE_IN_STEP = 1.0F / 16.0F;
        private static final float FADE_OUT_STEP = 1.0F / 12.0F;

        private float fade = 0.0F;
        private boolean fadingOut = false;

        ShopBgmSoundInstance() {
            super(ModSounds.SHOP_BGM.get(), SoundSource.MUSIC, SoundInstance.createUnseededRandom());
            this.looping = true;
            this.delay = 0;
            this.relative = true;
            this.attenuation = Attenuation.NONE;
            this.x = 0.0;
            this.y = 0.0;
            this.z = 0.0;
            this.volume = 0.001F;
            this.pitch = 1.0F;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        void setFadingOut(boolean fadingOut) {
            this.fadingOut = fadingOut;
        }

        void stopImmediately() {
            this.fade = 0.0F;
            this.volume = 0.0F;
            this.stop();
        }

        @Override
        public void tick() {
            Minecraft mc = Minecraft.getInstance();
            if (mc == null || mc.level == null || mc.player == null) {
                stopImmediately();
                return;
            }
            float targetVolume = getEffectiveVolume();
            if (targetVolume <= 0.0F) {
                this.fadingOut = true;
            }

            if (fadingOut) {
                fade = Math.max(0.0F, fade - FADE_OUT_STEP);
                this.volume = Math.max(0.0F, fade * targetVolume);
                if (fade <= 0.0F || targetVolume <= 0.0F) {
                    stopImmediately();
                }
            } else {
                fade = Math.min(1.0F, fade + FADE_IN_STEP);
                this.volume = Math.max(0.001F, fade * targetVolume);
            }
        }
    }
}
