package cn.dancingsnow.nekoshop.network;

import cn.dancingsnow.nekoshop.config.NekoShopConfig;
import cn.dancingsnow.nekoshop.data.OfferGroup;
import cn.dancingsnow.nekoshop.data.PhysicalCoinEntry;
import cn.dancingsnow.nekoshop.data.ShopCategory;
import cn.dancingsnow.nekoshop.data.ShopDataManager;
import cn.dancingsnow.nekoshop.data.ShopOffer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public record ClientboundSyncShopDataPacket(
        List<PhysicalCoinEntry> datapackCoins,
        List<ShopCategory> categories,
        List<OfferGroup> groups,
        List<ShopOffer> offers
) {
    public static ClientboundSyncShopDataPacket fromCurrentServerData() {
        ShopDataManager dm = ShopDataManager.get();
        return new ClientboundSyncShopDataPacket(
                dm.getDatapackCoins(),
                dm.getActiveCategories(),
                dm.getGroups(),
                dm.getActiveOffers()
        );
    }

    public static void encode(ClientboundSyncShopDataPacket pkt, FriendlyByteBuf buf) {
        buf.writeVarInt(pkt.datapackCoins.size());
        for (PhysicalCoinEntry c : pkt.datapackCoins) {
            c.toNetwork(buf);
        }
        buf.writeVarInt(pkt.categories.size());
        for (ShopCategory c : pkt.categories) {
            c.toNetwork(buf);
        }
        buf.writeVarInt(pkt.groups.size());
        for (OfferGroup g : pkt.groups) {
            g.toNetwork(buf);
        }
        buf.writeVarInt(pkt.offers.size());
        for (ShopOffer o : pkt.offers) {
            o.toNetwork(buf);
        }
    }

    public static ClientboundSyncShopDataPacket decode(FriendlyByteBuf buf) {
        int coinSize = buf.readVarInt();
        List<PhysicalCoinEntry> coins = new ArrayList<>(coinSize);
        for (int i = 0; i < coinSize; i++) {
            coins.add(PhysicalCoinEntry.fromNetwork(buf));
        }

        int catSize = buf.readVarInt();
        List<ShopCategory> categories = new ArrayList<>(catSize);
        for (int i = 0; i < catSize; i++) {
            categories.add(ShopCategory.fromNetwork(buf));
        }

        int groupSize = buf.readVarInt();
        List<OfferGroup> groups = new ArrayList<>(groupSize);
        for (int i = 0; i < groupSize; i++) {
            groups.add(OfferGroup.fromNetwork(buf));
        }

        int offerSize = buf.readVarInt();
        List<ShopOffer> offers = new ArrayList<>(offerSize);
        for (int i = 0; i < offerSize; i++) {
            offers.add(ShopOffer.fromNetwork(buf));
        }

        return new ClientboundSyncShopDataPacket(coins, categories, groups, offers);
    }

    public static void handle(ClientboundSyncShopDataPacket pkt, Supplier<NetworkEvent.Context> ctxSupplier) {
        NetworkEvent.Context ctx = ctxSupplier.get();
        ctx.enqueueWork(() -> {
            ShopDataManager.get().applyClientSync(pkt.datapackCoins, pkt.categories, pkt.groups, pkt.offers);
            NekoShopNetwork.sendToServer(new ServerboundSyncAccountPreferencePacket(NekoShopConfig.getClientPreferredAccount()));
        });
        ctx.setPacketHandled(true);
    }
}
