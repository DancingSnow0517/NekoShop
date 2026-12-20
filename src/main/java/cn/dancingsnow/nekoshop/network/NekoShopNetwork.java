package cn.dancingsnow.nekoshop.network;

import cn.dancingsnow.nekoshop.NekoShop;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;

public final class NekoShopNetwork {
    private static final String PROTOCOL_VERSION = "1";

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            ResourceLocation.fromNamespaceAndPath(NekoShop.MOD_ID, "main"),
            () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals,
            PROTOCOL_VERSION::equals
    );

    private static int nextId = 0;

    public static void register() {
        CHANNEL.registerMessage(
                nextId++,
                ClientboundSyncShopDataPacket.class,
                ClientboundSyncShopDataPacket::encode,
                ClientboundSyncShopDataPacket::decode,
                ClientboundSyncShopDataPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT)
        );
        CHANNEL.registerMessage(
                nextId++,
                ServerboundOpenShopPacket.class,
                ServerboundOpenShopPacket::encode,
                ServerboundOpenShopPacket::decode,
                ServerboundOpenShopPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER)
        );
        CHANNEL.registerMessage(
                nextId++,
                ServerboundSyncAccountPreferencePacket.class,
                ServerboundSyncAccountPreferencePacket::encode,
                ServerboundSyncAccountPreferencePacket::decode,
                ServerboundSyncAccountPreferencePacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER)
        );
    }

    public static void sendToPlayer(ServerPlayer player, Object packet) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
    }

    public static void sendToServer(Object packet) {
        CHANNEL.sendToServer(packet);
    }

    private NekoShopNetwork() {
    }
}
