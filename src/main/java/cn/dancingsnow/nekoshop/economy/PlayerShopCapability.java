package cn.dancingsnow.nekoshop.economy;

import cn.dancingsnow.nekoshop.NekoShop;
import cn.dancingsnow.nekoshop.config.NekoShopConfig;
import cn.dancingsnow.nekoshop.data.ShopDataManager;
import cn.dancingsnow.nekoshop.data.ShopOffer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;
import net.minecraftforge.common.capabilities.ICapabilitySerializable;
import net.minecraftforge.common.capabilities.RegisterCapabilitiesEvent;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.Set;

public final class PlayerShopCapability {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(NekoShop.MOD_ID, "player_shop_data");
    public static final Capability<PlayerShopData> CAPABILITY = CapabilityManager.get(new CapabilityToken<>() {
    });

    private PlayerShopCapability() {
    }

    public static void onRegisterCapabilities(RegisterCapabilitiesEvent event) {
        event.register(PlayerShopData.class);
    }

    public static void onAttachCapabilities(AttachCapabilitiesEvent<Entity> event) {
        if (event.getObject() instanceof Player) {
            Provider provider = new Provider();
            event.addCapability(ID, provider);
            event.addListener(provider::invalidate);
        }
    }

    public static void onPlayerClone(PlayerEvent.Clone event) {
        event.getOriginal().reviveCaps();
        try {
            event.getOriginal().getCapability(CAPABILITY).ifPresent(oldData ->
                    event.getEntity().getCapability(CAPABILITY).ifPresent(newData -> newData.copyFrom(oldData))
            );
        } finally {
            event.getOriginal().invalidateCaps();
        }
    }

    public static PlayerShopData get(Player player) {
        return player.getCapability(CAPABILITY).orElseGet(PlayerShopData::new);
    }

    public static void onPlayerLoggedIn(ServerPlayer player) {
        if (player == null || player.server == null) {
            return;
        }
        PlayerShopData playerData = get(player);
        playerData.ensureInitialBalance();

        GlobalShopData globalData = GlobalShopData.get(player.server);

        // Drain any pending team-disband currency refund accumulated while offline
        long pendingBalance = globalData.drainPendingBalance(player.getUUID());
        if (pendingBalance > 0L) {
            long added = playerData.addBalance(pendingBalance);
            if (added > 0L) {
                player.displayClientMessage(
                        Component.translatable("nekoshop.msg.team_disband_refund",
                                        NekoShopConfig.formatCurrency(added))
                                .withStyle(ChatFormatting.GOLD),
                        false
                );
            }
        }

        // Drain any pending team quest unlocks accumulated while offline
        Set<ResourceLocation> pendingUnlocks = globalData.drainPendingUnlocks(player.getUUID());
        for (ResourceLocation unlockKey : pendingUnlocks) {
            if (playerData.unlock(unlockKey)) {
                ShopOffer offer = ShopDataManager.get().getOffer(unlockKey);
                Component label = offer != null ? offer.getResolvedTitleComponent() : Component.literal(unlockKey.toString());
                player.displayClientMessage(
                        Component.translatable("nekoshop.msg.quest_unlocked_offer", label)
                                .withStyle(ChatFormatting.AQUA),
                        false
                );
            }
        }
    }

    public static final class Provider implements ICapabilitySerializable<CompoundTag> {
        private final PlayerShopData data = new PlayerShopData();
        private LazyOptional<PlayerShopData> optional = LazyOptional.of(() -> data);

        public void invalidate() {
            optional.invalidate();
        }

        @Nonnull
        @Override
        public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> cap, @Nullable Direction side) {
            if (cap == CAPABILITY) {
                if (!optional.isPresent()) {
                    optional = LazyOptional.of(() -> data);
                }
                return optional.cast();
            }
            return LazyOptional.empty();
        }

        @Override
        public CompoundTag serializeNBT() {
            return data.serializeNBT();
        }

        @Override
        public void deserializeNBT(CompoundTag nbt) {
            data.deserializeNBT(nbt);
        }
    }
}
