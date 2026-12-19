package cn.dancingsnow.nekoshop.economy;

import cn.dancingsnow.nekoshop.NekoShop;
import cn.dancingsnow.nekoshop.NekoShopConfig;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class ShopSavedData extends SavedData {
    private static final String DATA_NAME = NekoShop.MOD_ID + "_economy_data";

    // AccountKey -> Balance (single global virtual currency)
    private final Map<AccountKey, Long> balances = new HashMap<>();

    // LimitStorageKey ("offerId|SCOPE:uuid") -> LimitRecord
    private final Map<String, LimitRecord> limits = new HashMap<>();

    // Players who already received their initial balance
    private final Set<UUID> initializedPlayers = new HashSet<>();

    // Player UUID -> Favorite Offer IDs
    private final Map<UUID, Set<ResourceLocation>> favorites = new HashMap<>();

    // Player UUID -> Unlocked Offer / Unlock Keys
    private final Map<UUID, Set<ResourceLocation>> playerUnlocks = new HashMap<>();

    private long changeCounter = 0L;

    public static ShopSavedData get(MinecraftServer server) {
        ServerLevel overworld = server.overworld();
        return overworld.getDataStorage().computeIfAbsent(ShopSavedData::load, ShopSavedData::new, DATA_NAME);
    }

    public long getChangeCounter() {
        return changeCounter;
    }

    private void markChanged() {
        changeCounter++;
        setDirty();
    }

    public void ensureInitialBalance(UUID playerId) {
        if (!initializedPlayers.contains(playerId)) {
            initializedPlayers.add(playerId);
            long initial = NekoShopConfig.getInitialBalance();
            if (initial > 0L) {
                AccountKey personal = AccountKey.personal(playerId);
                long current = balances.getOrDefault(personal, 0L);
                long next = Math.min(NekoShopConfig.getMaxBalance(), current + initial);
                balances.put(personal, next);
            }
            markChanged();
        }
    }

    public long getBalance(AccountKey account) {
        return balances.getOrDefault(account, 0L);
    }

    public void setBalance(AccountKey account, long amount) {
        long clamped = Math.max(0L, Math.min(amount, NekoShopConfig.getMaxBalance()));
        long prev = balances.getOrDefault(account, 0L);
        if (prev != clamped) {
            balances.put(account, clamped);
            markChanged();
        }
    }

    public long addBalance(AccountKey account, long delta) {
        if (delta <= 0L) {
            return 0L;
        }
        long current = getBalance(account);
        long max = NekoShopConfig.getMaxBalance();
        long space = Math.max(0L, max - current);
        long added = Math.min(space, delta);
        if (added > 0L) {
            balances.put(account, current + added);
            markChanged();
        }
        return added;
    }

    public boolean subtractBalance(AccountKey account, long amount) {
        if (amount < 0L) {
            return false;
        }
        if (amount == 0L) {
            return true;
        }
        long current = getBalance(account);
        if (current < amount) {
            return false;
        }
        balances.put(account, current - amount);
        markChanged();
        return true;
    }

    public LimitRecord getOrCreateLimitRecord(String key) {
        return limits.computeIfAbsent(key, k -> new LimitRecord());
    }

    public LimitRecord getLimitRecord(String key) {
        return limits.get(key);
    }

    public void touchLimitRecord() {
        markChanged();
    }

    public Set<ResourceLocation> getFavorites(UUID playerId) {
        Set<ResourceLocation> set = favorites.get(playerId);
        return set == null ? Collections.emptySet() : Collections.unmodifiableSet(set);
    }

    public boolean toggleFavorite(UUID playerId, ResourceLocation offerId) {
        Set<ResourceLocation> set = favorites.computeIfAbsent(playerId, k -> new LinkedHashSet<>());
        boolean added;
        if (set.contains(offerId)) {
            set.remove(offerId);
            added = false;
        } else {
            set.add(offerId);
            added = true;
        }
        markChanged();
        return added;
    }

    public boolean isUnlocked(UUID playerId, ResourceLocation unlockKey) {
        Set<ResourceLocation> set = playerUnlocks.get(playerId);
        return set != null && set.contains(unlockKey);
    }

    public boolean unlock(UUID playerId, ResourceLocation unlockKey) {
        if (playerId == null || unlockKey == null) {
            return false;
        }
        Set<ResourceLocation> set = playerUnlocks.computeIfAbsent(playerId, k -> new LinkedHashSet<>());
        if (set.add(unlockKey)) {
            markChanged();
            return true;
        }
        return false;
    }

    public int unlockForAll(Collection<UUID> playerIds, ResourceLocation unlockKey) {
        if (playerIds == null || playerIds.isEmpty() || unlockKey == null) {
            return 0;
        }
        int newlyUnlocked = 0;
        for (UUID id : playerIds) {
            if (id != null && playerUnlocks.computeIfAbsent(id, k -> new LinkedHashSet<>()).add(unlockKey)) {
                newlyUnlocked++;
            }
        }
        if (newlyUnlocked > 0) {
            markChanged();
        }
        return newlyUnlocked;
    }

    public Set<ResourceLocation> getUnlocks(UUID playerId) {
        Set<ResourceLocation> set = playerUnlocks.get(playerId);
        return set == null ? Collections.emptySet() : Collections.unmodifiableSet(set);
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        CompoundTag balancesTag = new CompoundTag();
        for (Map.Entry<AccountKey, Long> entry : balances.entrySet()) {
            balancesTag.putLong(entry.getKey().toStorageKey(), entry.getValue());
        }
        tag.put("Balances", balancesTag);

        CompoundTag limitsTag = new CompoundTag();
        for (Map.Entry<String, LimitRecord> entry : limits.entrySet()) {
            limitsTag.put(entry.getKey(), entry.getValue().save());
        }
        tag.put("Limits", limitsTag);

        ListTag initList = new ListTag();
        for (UUID uuid : initializedPlayers) {
            initList.add(StringTag.valueOf(uuid.toString()));
        }
        tag.put("InitializedPlayers", initList);

        CompoundTag favTag = new CompoundTag();
        for (Map.Entry<UUID, Set<ResourceLocation>> entry : favorites.entrySet()) {
            if (!entry.getValue().isEmpty()) {
                ListTag list = new ListTag();
                for (ResourceLocation rl : entry.getValue()) {
                    list.add(StringTag.valueOf(rl.toString()));
                }
                favTag.put(entry.getKey().toString(), list);
            }
        }
        tag.put("Favorites", favTag);

        CompoundTag unlocksTag = new CompoundTag();
        for (Map.Entry<UUID, Set<ResourceLocation>> entry : playerUnlocks.entrySet()) {
            if (!entry.getValue().isEmpty()) {
                ListTag list = new ListTag();
                for (ResourceLocation rl : entry.getValue()) {
                    list.add(StringTag.valueOf(rl.toString()));
                }
                unlocksTag.put(entry.getKey().toString(), list);
            }
        }
        tag.put("PlayerUnlocks", unlocksTag);
        return tag;
    }

    public static ShopSavedData load(CompoundTag tag) {
        ShopSavedData data = new ShopSavedData();
        CompoundTag balancesTag = tag.getCompound("Balances");
        for (String accKeyStr : balancesTag.getAllKeys()) {
            try {
                AccountKey accKey = AccountKey.fromStorageKey(accKeyStr);
                if (balancesTag.contains(accKeyStr, Tag.TAG_LONG)) {
                    data.balances.put(accKey, Math.max(0L, balancesTag.getLong(accKeyStr)));
                }
            } catch (Exception ignored) {
            }
        }

        CompoundTag limitsTag = tag.getCompound("Limits");
        for (String limitKey : limitsTag.getAllKeys()) {
            data.limits.put(limitKey, LimitRecord.load(limitsTag.getCompound(limitKey)));
        }

        ListTag initList = tag.getList("InitializedPlayers", Tag.TAG_STRING);
        for (int i = 0; i < initList.size(); i++) {
            try {
                data.initializedPlayers.add(UUID.fromString(initList.getString(i)));
            } catch (Exception ignored) {
            }
        }

        CompoundTag favTag = tag.getCompound("Favorites");
        for (String uuidStr : favTag.getAllKeys()) {
            try {
                UUID uuid = UUID.fromString(uuidStr);
                ListTag list = favTag.getList(uuidStr, Tag.TAG_STRING);
                Set<ResourceLocation> set = new LinkedHashSet<>();
                for (int i = 0; i < list.size(); i++) {
                    ResourceLocation rl = ResourceLocation.tryParse(list.getString(i));
                    if (rl != null) {
                        set.add(rl);
                    }
                }
                if (!set.isEmpty()) {
                    data.favorites.put(uuid, set);
                }
            } catch (Exception ignored) {
            }
        }

        CompoundTag unlocksTag = tag.getCompound("PlayerUnlocks");
        for (String uuidStr : unlocksTag.getAllKeys()) {
            try {
                UUID uuid = UUID.fromString(uuidStr);
                ListTag list = unlocksTag.getList(uuidStr, Tag.TAG_STRING);
                Set<ResourceLocation> set = new LinkedHashSet<>();
                for (int i = 0; i < list.size(); i++) {
                    ResourceLocation rl = ResourceLocation.tryParse(list.getString(i));
                    if (rl != null) {
                        set.add(rl);
                    }
                }
                if (!set.isEmpty()) {
                    data.playerUnlocks.put(uuid, set);
                }
            } catch (Exception ignored) {
            }
        }
        return data;
    }
}
