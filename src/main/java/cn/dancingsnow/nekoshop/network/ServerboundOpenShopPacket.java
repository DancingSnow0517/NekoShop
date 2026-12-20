package cn.dancingsnow.nekoshop.network;

import cn.dancingsnow.nekoshop.config.NekoShopConfig;
import cn.dancingsnow.nekoshop.ui.ShopUIFactory;
import net.minecraft.ChatFormatting;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record ServerboundOpenShopPacket(OpenSource source) {
    public enum OpenSource {
        FTB_SIDEBAR,
        KEYBIND,
        INVENTORY_BUTTON
    }

    public ServerboundOpenShopPacket() {
        this(OpenSource.FTB_SIDEBAR);
    }

    public static void encode(ServerboundOpenShopPacket pkt, FriendlyByteBuf buf) {
        buf.writeEnum(pkt.source == null ? OpenSource.FTB_SIDEBAR : pkt.source);
    }

    public static ServerboundOpenShopPacket decode(FriendlyByteBuf buf) {
        OpenSource source = buf.readableBytes() > 0 ? buf.readEnum(OpenSource.class) : OpenSource.FTB_SIDEBAR;
        return new ServerboundOpenShopPacket(source);
    }

    public static void handle(ServerboundOpenShopPacket pkt, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player == null) {
                return;
            }
            boolean allowed = switch (pkt.source) {
                case FTB_SIDEBAR -> NekoShopConfig.ALLOW_FTB_SIDEBAR_OPEN.get();
                case KEYBIND -> NekoShopConfig.ALLOW_KEYBIND_OPEN.get();
                case INVENTORY_BUTTON -> NekoShopConfig.ALLOW_INVENTORY_BUTTON_OPEN.get();
            };
            if (allowed) {
                ShopUIFactory.openFor(player);
            } else {
                player.displayClientMessage(
                        Component.translatable("nekoshop.msg.open_shortcut_disabled").withStyle(ChatFormatting.RED),
                        true
                );
            }
        });
        ctx.setPacketHandled(true);
    }
}
