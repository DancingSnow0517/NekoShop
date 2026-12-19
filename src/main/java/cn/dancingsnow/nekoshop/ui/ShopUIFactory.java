package cn.dancingsnow.nekoshop.ui;

import cn.dancingsnow.nekoshop.NekoShop;
import cn.dancingsnow.nekoshop.economy.ShopSavedData;
import com.lowdragmc.lowdraglib.gui.factory.UIFactory;
import com.lowdragmc.lowdraglib.gui.modular.ModularUI;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

public final class ShopUIFactory extends UIFactory<ShopUIHolder> {
    public static final ShopUIFactory INSTANCE = new ShopUIFactory();

    private ShopUIFactory() {
        super(ResourceLocation.fromNamespaceAndPath(NekoShop.MOD_ID, "shop"));
    }

    public static void register() {
        UIFactory.register(INSTANCE);
    }

    public static void openFor(ServerPlayer player) {
        if (player.server != null) {
            ShopSavedData.get(player.server).ensureInitialBalance(player.getUUID());
        }
        INSTANCE.openUI(new ShopUIHolder(false), player);
    }

    @Override
    protected ModularUI createUITemplate(ShopUIHolder holder, Player entityPlayer) {
        return holder.createUI(entityPlayer);
    }

    @Override
    protected ShopUIHolder readHolderFromSyncData(FriendlyByteBuf syncData) {
        syncData.readBoolean();
        return new ShopUIHolder(true);
    }

    @Override
    protected void writeHolderToSyncData(FriendlyByteBuf syncData, ShopUIHolder holder) {
        syncData.writeBoolean(true);
    }
}
