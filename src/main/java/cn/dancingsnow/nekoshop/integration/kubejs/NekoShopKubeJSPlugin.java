package cn.dancingsnow.nekoshop.integration.kubejs;

import cn.dancingsnow.nekoshop.integration.ModIntegrations;
import cn.dancingsnow.nekoshop.integration.kubejs.builder.CoinItemBuilder;
import cn.dancingsnow.nekoshop.integration.kubejs.event.NekoShopEvents;
import cn.dancingsnow.nekoshop.integration.kubejs.event.NekoShopRegisterEventJS;
import cn.dancingsnow.nekoshop.integration.kubejs.wrapper.CategoryRef;
import cn.dancingsnow.nekoshop.integration.kubejs.wrapper.GroupRef;
import cn.dancingsnow.nekoshop.integration.kubejs.wrapper.OfferRef;
import cn.dancingsnow.nekoshop.integration.kubejs.wrapper.ShopText;
import cn.dancingsnow.nekoshop.data.ShopDataManager;
import com.mojang.logging.LogUtils;
import dev.latvian.mods.kubejs.KubeJSPlugin;
import dev.latvian.mods.kubejs.registry.RegistryInfo;
import dev.latvian.mods.kubejs.script.ScriptType;
import dev.latvian.mods.rhino.util.wrap.TypeWrappers;
import net.minecraftforge.server.ServerLifecycleHooks;
import org.slf4j.Logger;

public class NekoShopKubeJSPlugin extends KubeJSPlugin {
    private static final Logger LOGGER = LogUtils.getLogger();

    @Override
    public void init() {
        RegistryInfo.ITEM.addType("nekoshop:coin", CoinItemBuilder.class, CoinItemBuilder::new);
        ModIntegrations.registerKubeJsReloadHook((datapackCoins, categories, groups, offers) -> {
            if (!NekoShopEvents.REGISTER.hasListeners()) {
                return;
            }
            NekoShopRegisterEventJS event = new NekoShopRegisterEventJS(datapackCoins, categories, groups, offers);
            NekoShopEvents.REGISTER.post(ScriptType.SERVER, event);
            event.flushBuilders();
        });
        LOGGER.info("NekoShop KubeJS plugin initialized (coin item builder 'nekoshop:coin', NekoShopEvents.register)");
    }

    @Override
    public void registerEvents() {
        NekoShopEvents.GROUP.register();
    }

    @Override
    public void registerTypeWrappers(ScriptType type, TypeWrappers typeWrappers) {
        typeWrappers.registerSimple(ShopText.class, ShopText::wrap);
        typeWrappers.registerSimple(CategoryRef.class, CategoryRef::wrap);
        typeWrappers.registerSimple(GroupRef.class, GroupRef::wrap);
        typeWrappers.registerSimple(OfferRef.class, OfferRef::wrap);
    }

    @Override
    public void onServerReload() {
        ShopDataManager.get().reapplyWithScriptHooks(ServerLifecycleHooks.getCurrentServer());
    }
}
