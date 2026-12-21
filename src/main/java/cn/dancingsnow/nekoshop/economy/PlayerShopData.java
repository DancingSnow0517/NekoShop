package cn.dancingsnow.nekoshop.economy;

import cn.dancingsnow.nekoshop.config.NekoShopConfig;
import com.google.common.math.LongMath;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nullable;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Per-player shop state stored natively inside the player's entity data via Forge Capability.
 * Loaded on demand when the player joins and unloaded automatically when the player disconnects.
 */
public final class PlayerShopData {
    private long balance = 0L;
    private boolean initialized = false;
    private AccountType preferredAccount = AccountType.PERSONAL;
    private final Set<ResourceLocation> favorites = new LinkedHashSet<>();
    private final Set<ResourceLocation> unlocks = new LinkedHashSet<>();
    private final Map<String, LimitRecord> limits = new HashMap<>();

    public void ensureInitialBalance() {
        if (!initialized) {
            initialized = true;
            long initial = NekoShopConfig.getInitialBalance();
            if (initial > 0L) {
                balance = Math.min(NekoShopConfig.getMaxBalance(), LongMath.saturatedAdd(balance, initial));
            }
        }
    }

    public long getBalance() {
        return balance;
    }

    public void setBalance(long amount) {
        this.balance = Math.max(0L, Math.min(amount, NekoShopConfig.getMaxBalance()));
    }

    public long addBalance(long delta) {
        if (delta <= 0L) {
            return 0L;
        }
        long max = NekoShopConfig.getMaxBalance();
        long space = Math.max(0L, max - balance);
        long added = Math.min(space, delta);
        balance += added;
        return added;
    }

    public boolean subtractBalance(long amount) {
        if (amount < 0L) {
            return false;
        }
        if (amount == 0L) {
            return true;
        }
        if (balance < amount) {
            return false;
        }
        balance -= amount;
        return true;
    }

    public Set<ResourceLocation> getFavorites() {
        return Collections.unmodifiableSet(favorites);
    }

    public boolean toggleFavorite(ResourceLocation offerId) {
        if (favorites.contains(offerId)) {
            favorites.remove(offerId);
            return false;
        }
        favorites.add(offerId);
        return true;
    }

    public boolean isUnlocked(ResourceLocation unlockKey) {
        return unlocks.contains(unlockKey);
    }

    public boolean unlock(ResourceLocation unlockKey) {
        return unlockKey != null && unlocks.add(unlockKey);
    }

    public Set<ResourceLocation> getUnlocks() {
        return Collections.unmodifiableSet(unlocks);
    }

    @Nullable
    public LimitRecord getLimitRecord(String key) {
        return limits.get(key);
    }

    public AccountType getPreferredAccount() {
        return preferredAccount == null ? AccountType.PERSONAL : preferredAccount;
    }

    public void setPreferredAccount(@Nullable AccountType accountType) {
        this.preferredAccount = accountType == null ? AccountType.PERSONAL : accountType;
    }

    public LimitRecord getOrCreateLimitRecord(String key) {
        return limits.computeIfAbsent(key, k -> new LimitRecord());
    }

    public Set<String> getLimitRecordKeys() {
        return Set.copyOf(limits.keySet());
    }

    public boolean clearLimitRecord(String key) {
        return key != null && limits.remove(key) != null;
    }

    public int clearAllLimitRecords() {
        int count = limits.size();
        limits.clear();
        return count;
    }

    public void copyFrom(PlayerShopData other) {
        deserializeNBT(other.serializeNBT());
        this.preferredAccount = other.getPreferredAccount();
    }

    public CompoundTag serializeNBT() {
        CompoundTag tag = new CompoundTag();
        tag.putLong("Balance", balance);
        tag.putBoolean("Initialized", initialized);

        if (!favorites.isEmpty()) {
            ListTag favList = new ListTag();
            for (ResourceLocation rl : favorites) {
                favList.add(StringTag.valueOf(rl.toString()));
            }
            tag.put("Favorites", favList);
        }

        if (!unlocks.isEmpty()) {
            ListTag unlockList = new ListTag();
            for (ResourceLocation rl : unlocks) {
                unlockList.add(StringTag.valueOf(rl.toString()));
            }
            tag.put("Unlocks", unlockList);
        }

        if (!limits.isEmpty()) {
            CompoundTag limitsTag = new CompoundTag();
            for (Map.Entry<String, LimitRecord> entry : limits.entrySet()) {
                limitsTag.put(entry.getKey(), entry.getValue().save());
            }
            tag.put("Limits", limitsTag);
        }
        return tag;
    }

    public void deserializeNBT(CompoundTag tag) {
        this.balance = Math.max(0L, tag.getLong("Balance"));
        this.initialized = tag.getBoolean("Initialized");

        this.favorites.clear();
        ListTag favList = tag.getList("Favorites", Tag.TAG_STRING);
        for (int i = 0; i < favList.size(); i++) {
            ResourceLocation rl = ResourceLocation.tryParse(favList.getString(i));
            if (rl != null) {
                this.favorites.add(rl);
            }
        }

        this.unlocks.clear();
        ListTag unlockList = tag.getList("Unlocks", Tag.TAG_STRING);
        for (int i = 0; i < unlockList.size(); i++) {
            ResourceLocation rl = ResourceLocation.tryParse(unlockList.getString(i));
            if (rl != null) {
                this.unlocks.add(rl);
            }
        }

        this.limits.clear();
        CompoundTag limitsTag = tag.getCompound("Limits");
        for (String key : limitsTag.getAllKeys()) {
            this.limits.put(key, LimitRecord.load(limitsTag.getCompound(key)));
        }
    }
}
