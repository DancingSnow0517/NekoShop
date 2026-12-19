package cn.dancingsnow.nekoshop.network;

import cn.dancingsnow.nekoshop.NekoShopConfig;
import cn.dancingsnow.nekoshop.ui.ShopUIFactory;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record OpenShopC2SPacket() {
    public static void encode(OpenShopC2SPacket pkt, FriendlyByteBuf buf) {
    }

    public static OpenShopC2SPacket decode(FriendlyByteBuf buf) {
        return new OpenShopC2SPacket();
    }

    public static void handle(OpenShopC2SPacket pkt, Supplier<NetworkEvent.Context> ctxSupplier) {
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
