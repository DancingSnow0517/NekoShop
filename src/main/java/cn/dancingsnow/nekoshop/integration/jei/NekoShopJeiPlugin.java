package cn.dancingsnow.nekoshop.integration.jei;

import cn.dancingsnow.nekoshop.NekoShop;
import cn.dancingsnow.nekoshop.integration.ModIntegrations;
import cn.dancingsnow.nekoshop.data.ShopDataManager;
import cn.dancingsnow.nekoshop.data.ShopOffer;
import cn.dancingsnow.nekoshop.item.PhysicalCoinItem;
import cn.dancingsnow.nekoshop.registry.ModItems;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.recipe.IRecipeManager;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

@JeiPlugin
public final class NekoShopJeiPlugin implements IModPlugin {
    public static final ResourceLocation PLUGIN_UID = ResourceLocation.fromNamespaceAndPath(NekoShop.MOD_ID, "jei_plugin");

    @Nullable
    private static volatile IJeiRuntime jeiRuntime;
    private static final List<ShopOffer> registeredOffers = new ArrayList<>();
    private static int lastSyncedRevision = -1;

    static {
        ModIntegrations.registerJeiClientSyncHook(() -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc != null) {
                mc.execute(NekoShopJeiPlugin::syncOffersToRuntime);
            }
        });
    }

    @Override
    public ResourceLocation getPluginUid() {
        return PLUGIN_UID;
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(new NekoShopOfferCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        List<ShopOffer> offers = collectVisibleOffers();
        synchronized (registeredOffers) {
            registeredOffers.clear();
            registeredOffers.addAll(offers);
            lastSyncedRevision = ShopDataManager.get().getRevision();
        }
        if (!offers.isEmpty()) {
            registration.addRecipes(NekoShopOfferCategory.RECIPE_TYPE, offers);
        }
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        // Pressing U on the Shop Terminal or any PhysicalCoinItem (built-in or KubeJS) shows all NekoShop offers
        registration.addRecipeCatalyst(new ItemStack(ModItems.SHOP_TERMINAL.get()), NekoShopOfferCategory.RECIPE_TYPE);
        for (Item item : ForgeRegistries.ITEMS.getValues()) {
            if (item instanceof PhysicalCoinItem) {
                registration.addRecipeCatalyst(new ItemStack(item), NekoShopOfferCategory.RECIPE_TYPE);
            }
        }
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        jeiRuntime = runtime;
        syncOffersToRuntime();
    }

    @Override
    public void onRuntimeUnavailable() {
        jeiRuntime = null;
        synchronized (registeredOffers) {
            registeredOffers.clear();
            lastSyncedRevision = -1;
        }
    }

    private static List<ShopOffer> collectVisibleOffers() {
        List<ShopOffer> active = ShopDataManager.get().getActiveOffers();
        List<ShopOffer> visible = new ArrayList<>(active.size());
        for (ShopOffer offer : active) {
            if (offer.enabled() && !offer.rules().hideWhenLocked()) {
                visible.add(offer);
            }
        }
        return visible;
    }

    private static void syncOffersToRuntime() {
        IJeiRuntime runtime = jeiRuntime;
        if (runtime == null) {
            return;
        }
        int currentRev = ShopDataManager.get().getRevision();
        synchronized (registeredOffers) {
            if (currentRev == lastSyncedRevision) {
                return;
            }
            IRecipeManager manager = runtime.getRecipeManager();
            if (!registeredOffers.isEmpty()) {
                manager.hideRecipes(NekoShopOfferCategory.RECIPE_TYPE, List.copyOf(registeredOffers));
                registeredOffers.clear();
            }
            List<ShopOffer> fresh = collectVisibleOffers();
            if (!fresh.isEmpty()) {
                manager.addRecipes(NekoShopOfferCategory.RECIPE_TYPE, fresh);
                registeredOffers.addAll(fresh);
            }
            lastSyncedRevision = currentRev;
        }
    }
}
