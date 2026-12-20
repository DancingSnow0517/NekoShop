package cn.dancingsnow.nekoshop.network;

import cn.dancingsnow.nekoshop.NekoShopConfig;
import cn.dancingsnow.nekoshop.ui.ShopUIFactory;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record ServerboundOpenShopPacket() {
    public static void encode(ServerboundOpenShopPacket pkt, FriendlyByteBuf buf) {
    }

    public static ServerboundOpenShopPacket decode(FriendlyByteBuf buf) {
        return new ServerboundOpenShopPacket();
    }

    public static void handle(ServerboundOpenShopPacket pkt, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player != null && NekoShopConfig.ALLOW_FTB_SIDEBAR_OPEN.get()) {
                ShopUIFactory.openFor(player);
            }
        });
        ctx.setPacketHandled(true);
    }
}
