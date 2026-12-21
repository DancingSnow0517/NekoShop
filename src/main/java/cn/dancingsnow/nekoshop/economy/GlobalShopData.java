package cn.dancingsnow.nekoshop.economy;

import cn.dancingsnow.nekoshop.NekoShop;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import javax.annotation.Nullable;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Lightweight world-level storage containing ONLY truly server-wide state:
 * 1. GLOBAL-scoped offer/group usage limits & cooldowns
 * 2. Transient pending queues for offline players (e.g. offline team quest unlocks or disbanded team refunds),
 *    which are drained immediately into the player's Capability on login.
 */
public final class GlobalShopData extends SavedData {
    private static final String DATA_NAME = NekoShop.MOD_ID + "_global_data";

    private final Map<String, LimitRecord> globalLimits = new HashMap<>();
    private final Map<UUID, Set<ResourceLocation>> pendingUnlocks = new HashMap<>();
    private final Map<UUID, Long> pendingBalances = new HashMap<>();

    public static GlobalShopData get(MinecraftServer server) {
        ServerLevel overworld = server.overworld();
        return overworld.getDataStorage().computeIfAbsent(GlobalShopData::load, GlobalShopData::new, DATA_NAME);
    }

    @Nullable
    public LimitRecord getLimitRecord(String key) {
        return globalLimits.get(key);
    }

    public LimitRecord getOrCreateLimitRecord(String key) {
        return globalLimits.computeIfAbsent(key, k -> new LimitRecord());
    }

    public Set<String> getLimitRecordKeys() {
        return Set.copyOf(globalLimits.keySet());
    }

    public boolean clearLimitRecord(String key) {
        if (key != null && globalLimits.remove(key) != null) {
            setDirty();
            return true;
        }
        return false;
    }

    public int clearAllLimitRecords() {
        int count = globalLimits.size();
        if (count > 0) {
            globalLimits.clear();
            setDirty();
        }
        return count;
    }

    public void touch() {
        setDirty();
    }

    public boolean addPendingUnlock(UUID playerId, ResourceLocation unlockKey) {
        if (playerId == null || unlockKey == null) {
            return false;
        }
        boolean added = pendingUnlocks.computeIfAbsent(playerId, k -> new LinkedHashSet<>()).add(unlockKey);
        if (added) {
            setDirty();
        }
        return added;
    }

    public Set<ResourceLocation> drainPendingUnlocks(UUID playerId) {
        Set<ResourceLocation> removed = pendingUnlocks.remove(playerId);
        if (removed == null || removed.isEmpty()) {
            return Collections.emptySet();
        }
        setDirty();
        return removed;
    }

    public void addPendingBalance(UUID playerId, long amount) {
        if (playerId == null || amount <= 0L) {
            return;
        }
        long current = pendingBalances.getOrDefault(playerId, 0L);
        long next;
        try {
            next = Math.addExact(current, amount);
        } catch (ArithmeticException ex) {
            next = Long.MAX_VALUE;
        }
        pendingBalances.put(playerId, next);
        setDirty();
    }

    public long drainPendingBalance(UUID playerId) {
        Long removed = pendingBalances.remove(playerId);
        if (removed == null || removed <= 0L) {
            return 0L;
        }
        setDirty();
        return removed;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        CompoundTag limitsTag = new CompoundTag();
        for (Map.Entry<String, LimitRecord> entry : globalLimits.entrySet()) {
            limitsTag.put(entry.getKey(), entry.getValue().save());
        }
        tag.put("GlobalLimits", limitsTag);

        if (!pendingUnlocks.isEmpty()) {
            CompoundTag unlocksTag = new CompoundTag();
            for (Map.Entry<UUID, Set<ResourceLocation>> entry : pendingUnlocks.entrySet()) {
                if (!entry.getValue().isEmpty()) {
                    ListTag list = new ListTag();
                    for (ResourceLocation rl : entry.getValue()) {
                        list.add(StringTag.valueOf(rl.toString()));
                    }
                    unlocksTag.put(entry.getKey().toString(), list);
                }
            }
            tag.put("PendingUnlocks", unlocksTag);
        }

        if (!pendingBalances.isEmpty()) {
            CompoundTag balTag = new CompoundTag();
            for (Map.Entry<UUID, Long> entry : pendingBalances.entrySet()) {
                if (entry.getValue() > 0L) {
                    balTag.putLong(entry.getKey().toString(), entry.getValue());
                }
            }
            tag.put("PendingBalances", balTag);
        }
        return tag;
    }

    public static GlobalShopData load(CompoundTag tag) {
        GlobalShopData data = new GlobalShopData();

        CompoundTag limitsTag = tag.getCompound("GlobalLimits");
        for (String key : limitsTag.getAllKeys()) {
            data.globalLimits.put(key, LimitRecord.load(limitsTag.getCompound(key)));
        }

        CompoundTag unlocksTag = tag.getCompound("PendingUnlocks");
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
                    data.pendingUnlocks.put(uuid, set);
                }
            } catch (Exception ignored) {
            }
        }

        CompoundTag balTag = tag.getCompound("PendingBalances");
        for (String uuidStr : balTag.getAllKeys()) {
            try {
                UUID uuid = UUID.fromString(uuidStr);
                long amount = balTag.getLong(uuidStr);
                if (amount > 0L) {
                    data.pendingBalances.put(uuid, amount);
                }
            } catch (Exception ignored) {
            }
        }
        return data;
    }
}
