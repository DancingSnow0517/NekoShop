package cn.dancingsnow.nekoshop.integration.kubejs.event;

import cn.dancingsnow.nekoshop.integration.kubejs.builder.CategoryBuilder;
import cn.dancingsnow.nekoshop.integration.kubejs.builder.OfferBuilder;
import cn.dancingsnow.nekoshop.integration.kubejs.builder.OfferGroupBuilder;
import cn.dancingsnow.nekoshop.integration.kubejs.wrapper.CategoryRef;
import cn.dancingsnow.nekoshop.integration.kubejs.wrapper.GroupRef;
import cn.dancingsnow.nekoshop.integration.kubejs.wrapper.OfferRef;
import cn.dancingsnow.nekoshop.data.OfferGroup;
import cn.dancingsnow.nekoshop.data.PhysicalCoinEntry;
import cn.dancingsnow.nekoshop.data.ShopCategory;
import cn.dancingsnow.nekoshop.data.ShopOffer;
import dev.latvian.mods.kubejs.event.EventJS;
import dev.latvian.mods.kubejs.item.InputItem;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * KubeJS ServerEvent for registering, modifying, or removing NekoShop categories, groups, offers, and physical coins.
 * Fired on datapack reload and on {@code /kubejs reload server_scripts}.
 */
public class NekoShopRegisterEventJS extends EventJS {
    private final List<PhysicalCoinEntry> datapackCoins;
    private final Map<ResourceLocation, ShopCategory> categories;
    private final Map<ResourceLocation, OfferGroup> groups;
    private final Map<ResourceLocation, ShopOffer> offers;

    private final List<CategoryBuilder> pendingCategories = new ArrayList<>();
    private final List<OfferGroupBuilder> pendingGroups = new ArrayList<>();
    private final List<OfferBuilder> pendingOffers = new ArrayList<>();

    public NekoShopRegisterEventJS(List<PhysicalCoinEntry> datapackCoins,
                                   Map<ResourceLocation, ShopCategory> categories,
                                   Map<ResourceLocation, OfferGroup> groups,
                                   Map<ResourceLocation, ShopOffer> offers) {
        this.datapackCoins = datapackCoins;
        this.categories = categories;
        this.groups = groups;
        this.offers = offers;
    }

    // ==================== CATEGORIES ====================

    public CategoryBuilder addCategory(String id) {
        ResourceLocation rl = requireId(id);
        CategoryBuilder builder = new CategoryBuilder(rl);
        pendingCategories.add(builder);
        return builder;
    }

    public CategoryBuilder category(String id, Consumer<CategoryBuilder> consumer) {
        CategoryBuilder builder = addCategory(id);
        if (consumer != null) {
            consumer.accept(builder);
        }
        return builder;
    }

    public void removeCategory(CategoryRef ref) {
        ResourceLocation rl = ref == null ? null : ref.id();
        if (rl != null) {
            categories.remove(rl);
            pendingCategories.removeIf(b -> rl.equals(b.id()));
        }
    }

    // ==================== GROUPS ====================

    public OfferGroupBuilder addGroup(String id) {
        ResourceLocation rl = requireId(id);
        OfferGroupBuilder builder = new OfferGroupBuilder(rl);
        pendingGroups.add(builder);
        return builder;
    }

    public OfferGroupBuilder group(String id, Consumer<OfferGroupBuilder> consumer) {
        OfferGroupBuilder builder = addGroup(id);
        if (consumer != null) {
            consumer.accept(builder);
        }
        return builder;
    }

    public void removeGroup(GroupRef ref) {
        ResourceLocation rl = ref == null ? null : ref.id();
        if (rl != null) {
            groups.remove(rl);
            pendingGroups.removeIf(b -> rl.equals(b.id()));
        }
    }

    // ==================== OFFERS ====================

    public OfferBuilder addOffer(String id) {
        ResourceLocation rl = requireId(id);
        OfferBuilder builder = new OfferBuilder(rl);
        pendingOffers.add(builder);
        return builder;
    }

    public OfferBuilder offer(String id, Consumer<OfferBuilder> consumer) {
        OfferBuilder builder = addOffer(id);
        if (consumer != null) {
            consumer.accept(builder);
        }
        return builder;
    }

    public OfferBuilder buy(String id, long currencyCost, ItemStack reward) {
        return addOffer(id).costCurrency(currencyCost).rewardItem(reward);
    }

    public OfferBuilder sell(String id, InputItem input, long currencyReward) {
        return addOffer(id).costItem(input).rewardCurrency(currencyReward);
    }

    public OfferBuilder barter(String id, InputItem input, ItemStack reward) {
        return addOffer(id).costItem(input).rewardItem(reward);
    }

    public void removeOffer(OfferRef ref) {
        ResourceLocation rl = ref == null ? null : ref.id();
        if (rl != null) {
            offers.remove(rl);
            pendingOffers.removeIf(b -> rl.equals(b.id()));
        }
    }

    public void removeOffersByCategory(CategoryRef ref) {
        ResourceLocation rl = ref == null ? null : ref.id();
        if (rl != null) {
            offers.values().removeIf(o -> rl.equals(o.categoryId()));
            pendingOffers.removeIf(b -> rl.equals(b.categoryId()));
        }
    }

    public void removeOffersByGroup(GroupRef ref) {
        ResourceLocation rl = ref == null ? null : ref.id();
        if (rl != null) {
            offers.values().removeIf(o -> rl.equals(o.groupId()));
            pendingOffers.removeIf(b -> rl.equals(b.groupId()));
        }
    }

    public void clearOffers() {
        offers.clear();
        pendingOffers.clear();
    }

    public void clearAll() {
        datapackCoins.clear();
        categories.clear();
        groups.clear();
        offers.clear();
        pendingCategories.clear();
        pendingGroups.clear();
        pendingOffers.clear();
    }

    // ==================== PHYSICAL COINS ====================

    public void addCoin(ItemStack stack, long value) {
        addCoin(stack, value, true, true);
    }

    public void addCoin(ItemStack stack, long value, boolean allowWithdraw, boolean allowDeposit) {
        if (stack == null || stack.isEmpty() || value <= 0L) {
            return;
        }
        ResourceLocation key = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (key == null) {
            return;
        }
        CompoundTag nbt = stack.hasTag() ? stack.getTag().copy() : null;
        datapackCoins.removeIf(c -> c.itemId().equals(key) && Objects.equals(c.nbt(), nbt));
        datapackCoins.add(new PhysicalCoinEntry(key, value, nbt, allowWithdraw, allowDeposit));
    }

    public void removeCoin(String itemId) {
        ResourceLocation rl = ResourceLocation.tryParse(itemId);
        if (rl != null) {
            datapackCoins.removeIf(c -> rl.equals(c.itemId()));
        }
    }

    // ==================== FINALIZE ====================

    public void flushBuilders() {
        Map<ResourceLocation, ShopCategory> builtCats = new LinkedHashMap<>();
        for (CategoryBuilder b : pendingCategories) {
            builtCats.put(b.id(), b.build());
        }
        categories.putAll(builtCats);
        pendingCategories.clear();

        Map<ResourceLocation, OfferGroup> builtGroups = new LinkedHashMap<>();
        for (OfferGroupBuilder b : pendingGroups) {
            builtGroups.put(b.id(), b.build());
        }
        groups.putAll(builtGroups);
        pendingGroups.clear();

        Map<ResourceLocation, ShopOffer> builtOffers = new LinkedHashMap<>();
        for (OfferBuilder b : pendingOffers) {
            builtOffers.put(b.id(), b.build());
        }
        offers.putAll(builtOffers);
        pendingOffers.clear();
    }

    private static ResourceLocation requireId(String raw) {
        ResourceLocation rl = OfferBuilder.parseResource(raw, "kubejs");
        if (rl == null) {
            throw new IllegalArgumentException("Invalid NekoShop resource id: " + raw);
        }
        return rl;
    }
}
