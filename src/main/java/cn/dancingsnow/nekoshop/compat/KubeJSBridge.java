package cn.dancingsnow.nekoshop.compat;

import cn.dancingsnow.nekoshop.data.OfferGroup;
import cn.dancingsnow.nekoshop.data.PhysicalCoinEntry;
import cn.dancingsnow.nekoshop.data.ShopCategory;
import cn.dancingsnow.nekoshop.data.ShopOffer;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Map;

/**
 * Isolated soft-dependency bridge for KubeJS 6.
 * Contains zero KubeJS imports so NekoShop runs cleanly without KubeJS installed.
 */
public final class KubeJSBridge {
    public static final String KUBEJS_MOD_ID = "kubejs";

    private static volatile ShopReloadHook reloadHook = null;

    @FunctionalInterface
    public interface ShopReloadHook {
        void apply(List<PhysicalCoinEntry> datapackCoins,
                   Map<ResourceLocation, ShopCategory> categories,
                   Map<ResourceLocation, OfferGroup> groups,
                   Map<ResourceLocation, ShopOffer> offers);
    }

    public static void registerReloadHook(ShopReloadHook hook) {
        reloadHook = hook;
    }

    public static void fireShopReload(List<PhysicalCoinEntry> datapackCoins,
                                      Map<ResourceLocation, ShopCategory> categories,
                                      Map<ResourceLocation, OfferGroup> groups,
                                      Map<ResourceLocation, ShopOffer> offers) {
        ShopReloadHook hook = reloadHook;
        if (hook != null) {
            hook.apply(datapackCoins, categories, groups, offers);
        }
    }

    private KubeJSBridge() {
    }
}
