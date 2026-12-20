package cn.dancingsnow.nekoshop.integration.ftblibrary;

import cn.dancingsnow.nekoshop.NekoShop;
import cn.dancingsnow.nekoshop.network.NekoShopNetwork;
import cn.dancingsnow.nekoshop.network.ServerboundOpenShopPacket;
import com.mojang.logging.LogUtils;
import dev.architectury.event.EventResult;
import dev.ftb.mods.ftblibrary.ui.CustomClickEvent;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;

public final class FtbLibraryClientCompat {
    private static final Logger LOGGER = LogUtils.getLogger();
    public static final ResourceLocation OPEN_SHOP_EVENT_ID = ResourceLocation.fromNamespaceAndPath(NekoShop.MOD_ID, "open_shop");

    public static void init() {
        CustomClickEvent.EVENT.register(event -> {
            if (OPEN_SHOP_EVENT_ID.equals(event.id())) {
                NekoShopNetwork.sendToServer(new ServerboundOpenShopPacket(ServerboundOpenShopPacket.OpenSource.FTB_SIDEBAR));
                return EventResult.interruptFalse();
            }
            return EventResult.pass();
        });
        LOGGER.info("NekoShop registered FTB Library sidebar button click handler ({})", OPEN_SHOP_EVENT_ID);
    }

    private FtbLibraryClientCompat() {
    }
}
