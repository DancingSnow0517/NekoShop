package cn.dancingsnow.nekoshop.data;

import cn.dancingsnow.nekoshop.compat.JeiBridge;
import cn.dancingsnow.nekoshop.compat.KubeJSBridge;
import cn.dancingsnow.nekoshop.item.PhysicalCoinItem;
import cn.dancingsnow.nekoshop.network.ClientboundSyncShopDataPacket;
import cn.dancingsnow.nekoshop.network.NekoShopNetwork;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import org.slf4j.Logger;

import javax.annotation.Nullable;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ShopDataManager extends SimplePreparableReloadListener<ShopDataManager.LoadedSnapshot> {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private static final ShopDataManager INSTANCE = new ShopDataManager();

    // Datapack-defined physical coins (from data/<ns>/nekoshop/coins/*.json)
    private volatile List<PhysicalCoinEntry> datapackCoins = List.of();
    // Merged physical coins (auto-discovered PhysicalCoinItem subclasses + datapack coins)
    private volatile List<PhysicalCoinEntry> allPhysicalCoins = List.of();
    private volatile Map<ResourceLocation, ShopCategory> categories = Map.of();
    private volatile Map<ResourceLocation, OfferGroup> groups = Map.of();
    private volatile Map<ResourceLocation, ShopOffer> offers = Map.of();
    private volatile int revision = 0;
    @Nullable
    private volatile LoadedSnapshot lastDatapackSnapshot = null;

    public record LoadedSnapshot(
            List<PhysicalCoinEntry> datapackCoins,
            Map<ResourceLocation, ShopCategory> categories,
            Map<ResourceLocation, OfferGroup> groups,
            Map<ResourceLocation, ShopOffer> offers
    ) {
    }

    private ShopDataManager() {
    }

    public static ShopDataManager get() {
        return INSTANCE;
    }

    @Override
    protected LoadedSnapshot prepare(ResourceManager resourceManager, ProfilerFiller profiler) {
        Map<ResourceLocation, PhysicalCoinEntry> loadedCoins = loadFolder(
                resourceManager, "nekoshop/coins", (id, json) -> PhysicalCoinEntry.fromJson(json)
        );
        Map<ResourceLocation, ShopCategory> loadedCategories = loadFolder(
                resourceManager, "nekoshop/categories", ShopCategory::fromJson
        );
        Map<ResourceLocation, OfferGroup> loadedGroups = loadFolder(
                resourceManager, "nekoshop/groups", OfferGroup::fromJson
        );
        Map<ResourceLocation, ShopOffer> loadedOffers = loadFolder(
                resourceManager, "nekoshop/offers", ShopOffer::fromJson
        );
        return new LoadedSnapshot(List.copyOf(loadedCoins.values()), loadedCategories, loadedGroups, loadedOffers);
    }

    @Override
    protected void apply(LoadedSnapshot snapshot, ResourceManager resourceManager, ProfilerFiller profiler) {
        this.lastDatapackSnapshot = snapshot;
        applyWithScriptHooks(snapshot);
        LOGGER.info("NekoShop loaded {} physical coins ({} from datapack/scripts), {} categories, {} groups, {} offers",
                allPhysicalCoins.size(), datapackCoins.size(), categories.size(), groups.size(), offers.size());
    }

    private void applyWithScriptHooks(LoadedSnapshot snapshot) {
        List<PhysicalCoinEntry> mutableCoins = new ArrayList<>(snapshot.datapackCoins());
        Map<ResourceLocation, ShopCategory> mutableCategories = new LinkedHashMap<>(snapshot.categories());
        Map<ResourceLocation, OfferGroup> mutableGroups = new LinkedHashMap<>(snapshot.groups());
        Map<ResourceLocation, ShopOffer> mutableOffers = new LinkedHashMap<>(snapshot.offers());

        KubeJSBridge.fireShopReload(mutableCoins, mutableCategories, mutableGroups, mutableOffers);
        applySnapshot(mutableCoins, mutableCategories.values(), mutableGroups.values(), mutableOffers.values());
    }

    public void reapplyWithScriptHooks(@Nullable MinecraftServer server) {
        LoadedSnapshot snapshot = this.lastDatapackSnapshot;
        if (snapshot == null) {
            return;
        }
        applyWithScriptHooks(snapshot);
        LOGGER.info("NekoShop reloaded with scripts: {} physical coins, {} categories, {} groups, {} offers",
                allPhysicalCoins.size(), categories.size(), groups.size(), offers.size());
        if (server != null && server.getPlayerList() != null) {
            ClientboundSyncShopDataPacket packet = ClientboundSyncShopDataPacket.fromCurrentServerData();
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                NekoShopNetwork.sendToPlayer(player, packet);
            }
        }
    }

    public void applyClientSync(List<PhysicalCoinEntry> syncedDatapackCoins,
                                List<ShopCategory> syncedCategories,
                                List<OfferGroup> syncedGroups,
                                List<ShopOffer> syncedOffers) {
        applySnapshot(syncedDatapackCoins, syncedCategories, syncedGroups, syncedOffers);
        JeiBridge.notifyClientShopDataSynced();
    }

    private void applySnapshot(Collection<PhysicalCoinEntry> datapackCoinList,
                               Collection<ShopCategory> categoryList,
                               Collection<OfferGroup> groupList,
                               Collection<ShopOffer> offerList) {
        List<PhysicalCoinEntry> dpCoins = new ArrayList<>(datapackCoinList);
        this.datapackCoins = List.copyOf(dpCoins);
        this.allPhysicalCoins = buildMergedPhysicalCoins(dpCoins);

        Map<ResourceLocation, ShopCategory> catMap = new LinkedHashMap<>();
        categoryList.stream()
                .filter(ShopCategory::enabled)
                .sorted(Comparator.comparingInt(ShopCategory::sortOrder)
                        .thenComparing(c -> c.id().toString()))
                .forEach(c -> catMap.put(c.id(), c));

        Map<ResourceLocation, OfferGroup> groupMap = new LinkedHashMap<>();
        groupList.stream()
                .sorted(Comparator.comparingInt(OfferGroup::sortOrder)
                        .thenComparing(g -> g.id().toString()))
                .forEach(g -> groupMap.put(g.id(), g));

        Map<ResourceLocation, ShopOffer> offerMap = new LinkedHashMap<>();
        offerList.stream()
                .filter(ShopOffer::enabled)
                .sorted(Comparator.comparingInt(ShopOffer::sortOrder)
                        .thenComparing(o -> o.id().toString()))
                .forEach(o -> offerMap.put(o.id(), o));

        this.categories = Map.copyOf(catMap);
        this.groups = Map.copyOf(groupMap);
        this.offers = Map.copyOf(offerMap);
        this.revision++;
    }

    /**
     * Automatically collects all registered PhysicalCoinItem (and subclasses) as physical coins,
     * then merges datapack coins (allowing datapack entries to add arbitrary items or override built-ins).
     */
    private static List<PhysicalCoinEntry> buildMergedPhysicalCoins(List<PhysicalCoinEntry> dpCoins) {
        List<PhysicalCoinEntry> merged = new ArrayList<>();

        // 1. Add all datapack-defined coins first (higher matching priority for custom overrides / NBT)
        merged.addAll(dpCoins);

        // 2. Auto-discover every registered PhysicalCoinItem and its subclasses
        for (Map.Entry<net.minecraft.resources.ResourceKey<Item>, Item> entry : ForgeRegistries.ITEMS.getEntries()) {
            Item item = entry.getValue();
            if (item instanceof PhysicalCoinItem coinItem) {
                ResourceLocation itemId = entry.getKey().location();
                boolean overriddenWithoutNbt = dpCoins.stream()
                        .anyMatch(c -> c.itemId().equals(itemId) && (c.nbt() == null || c.nbt().isEmpty()));
                if (!overriddenWithoutNbt) {
                    merged.add(new PhysicalCoinEntry(
                            itemId,
                            coinItem.getCoinValue(),
                            null,
                            coinItem.isAllowWithdraw(),
                            coinItem.isAllowDeposit()
                    ));
                }
            }
        }

        merged.sort(Comparator.comparingLong(PhysicalCoinEntry::value)
                .thenComparing(c -> c.itemId().toString()));
        return List.copyOf(merged);
    }

    private static <T> Map<ResourceLocation, T> loadFolder(ResourceManager resourceManager,
                                                           String directory,
                                                           JsonParser<T> parser) {
        Map<ResourceLocation, T> result = new LinkedHashMap<>();
        FileToIdConverter converter = FileToIdConverter.json(directory);
        for (Map.Entry<ResourceLocation, Resource> entry : converter.listMatchingResources(resourceManager).entrySet()) {
            ResourceLocation fileLoc = entry.getKey();
            ResourceLocation id = converter.fileToId(fileLoc);
            try (Reader reader = entry.getValue().openAsReader()) {
                JsonElement element = GsonHelper.fromJson(GSON, reader, JsonElement.class);
                if (element != null && element.isJsonObject()) {
                    JsonObject obj = element.getAsJsonObject();
                    result.put(id, parser.parse(id, obj));
                }
            } catch (Exception e) {
                LOGGER.error("Failed to parse NekoShop datapack file {}: {}", fileLoc, e.getMessage());
            }
        }
        return result;
    }

    @FunctionalInterface
    private interface JsonParser<T> {
        T parse(ResourceLocation id, JsonObject json);
    }

    public int getRevision() {
        return revision;
    }

    public List<PhysicalCoinEntry> getDatapackCoins() {
        return datapackCoins;
    }

    public List<PhysicalCoinEntry> getPhysicalCoins() {
        if (allPhysicalCoins.isEmpty()) {
            // Fallback before first reload (e.g. creative tab tooltip before world load)
            return buildMergedPhysicalCoins(List.of());
        }
        return allPhysicalCoins;
    }

    public List<PhysicalCoinEntry> getWithdrawableCoinsDescending() {
        return getPhysicalCoins().stream()
                .filter(PhysicalCoinEntry::allowWithdraw)
                .sorted(Comparator.comparingLong(PhysicalCoinEntry::value).reversed())
                .toList();
    }

    @Nullable
    public PhysicalCoinEntry findPhysicalCoin(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        // Check datapack / merged entries first (exact NBT matches take precedence)
        PhysicalCoinEntry fallbackNoNbt = null;
        for (PhysicalCoinEntry entry : getPhysicalCoins()) {
            if (entry.matches(stack)) {
                if (entry.nbt() != null && !entry.nbt().isEmpty()) {
                    return entry;
                }
                fallbackNoNbt = entry;
            }
        }
        if (fallbackNoNbt != null) {
            return fallbackNoNbt;
        }
        // Direct check for PhysicalCoinItem subclasses even if stack has custom NBT or before reload
        if (stack.getItem() instanceof PhysicalCoinItem coinItem) {
            ResourceLocation key = ForgeRegistries.ITEMS.getKey(coinItem);
            if (key != null) {
                return new PhysicalCoinEntry(
                        key,
                        coinItem.getCoinValue(),
                        null,
                        coinItem.isAllowWithdraw(),
                        coinItem.isAllowDeposit()
                );
            }
        }
        return null;
    }

    public boolean isValidDepositableCoin(ItemStack stack) {
        PhysicalCoinEntry entry = findPhysicalCoin(stack);
        return entry != null && entry.allowDeposit();
    }

    public List<ShopCategory> getActiveCategories() {
        return List.copyOf(categories.values());
    }

    @Nullable
    public ShopCategory getCategory(ResourceLocation id) {
        return categories.get(id);
    }

    public List<OfferGroup> getGroups() {
        return List.copyOf(groups.values());
    }

    @Nullable
    public OfferGroup getGroup(ResourceLocation id) {
        return groups.get(id);
    }

    public int countOffersInGroup(ResourceLocation groupId) {
        int count = 0;
        for (ShopOffer o : offers.values()) {
            if (groupId.equals(o.groupId())) {
                count++;
            }
        }
        return count;
    }

    public List<ShopOffer> getActiveOffers() {
        return List.copyOf(offers.values());
    }

    public List<ShopOffer> getOffersForCategory(ResourceLocation categoryId) {
        return getActiveOffers().stream()
                .filter(o -> o.categoryId().equals(categoryId))
                .toList();
    }

    @Nullable
    public ShopOffer getOffer(ResourceLocation id) {
        return offers.get(id);
    }
}
