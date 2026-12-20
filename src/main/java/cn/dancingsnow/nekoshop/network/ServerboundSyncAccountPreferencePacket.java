package cn.dancingsnow.nekoshop.network;

import cn.dancingsnow.nekoshop.economy.AccountType;
import cn.dancingsnow.nekoshop.economy.PlayerShopCapability;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record ServerboundSyncAccountPreferencePacket(AccountType accountType) {
    public static void encode(ServerboundSyncAccountPreferencePacket pkt, FriendlyByteBuf buf) {
        buf.writeEnum(pkt.accountType == null ? AccountType.PERSONAL : pkt.accountType);
    }

    public static ServerboundSyncAccountPreferencePacket decode(FriendlyByteBuf buf) {
        return new ServerboundSyncAccountPreferencePacket(buf.readEnum(AccountType.class));
    }

    public static void handle(ServerboundSyncAccountPreferencePacket pkt, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer sender = ctx.getSender();
            if (sender != null) {
                PlayerShopCapability.get(sender).setPreferredAccount(pkt.accountType);
            }
        });
        ctx.setPacketHandled(true);
    }
}
