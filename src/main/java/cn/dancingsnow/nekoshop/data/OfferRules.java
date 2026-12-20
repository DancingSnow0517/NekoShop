package cn.dancingsnow.nekoshop.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public record OfferRules(
        int maxUses,
        LimitScope limitScope,
        ResetPolicy resetPolicy,
        long resetIntervalSeconds,
        boolean alignFixedResetWindow,
        int mcDayInterval,
        long cooldownSeconds,
        AccountPolicy accountPolicy,
        PriceScaling priceScaling,
        @Nullable ResourceLocation requiredAdvancement,
        int minPermissionLevel,
        List<ResourceLocation> allowedDimensions,
        boolean requireUnlock,
        @Nullable ResourceLocation unlockKey,
        Component lockHint,
        @Nullable String requiredFtbQuest,
        boolean hideWhenLocked,
        boolean hideWhenSoldOut,
        boolean allowBulk,
        int maxPerTransaction,
        boolean dropOverflow
) {
    public static final OfferRules DEFAULT = new OfferRules(
            0, LimitScope.NONE, ResetPolicy.NEVER,
            0L, false, 1, 0L,
            AccountPolicy.ANY, PriceScaling.NONE,
            null, 0, List.of(),
            false, null, Component.empty(), null,
            false, false, true, 64, false
    );

    public enum LimitScope {
        NONE,
        PLAYER,
        TEAM,
        GLOBAL;

        public static LimitScope parse(String raw) {
            if (raw == null || raw.isBlank()) {
                return NONE;
            }
            try {
                return valueOf(raw.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                return NONE;
            }
        }
    }

    public enum ResetPolicy {
        NEVER,
        INTERVAL,
        DAILY,
        WEEKLY,
        MONTHLY,
        MC_DAY;

        public static ResetPolicy parse(String raw) {
            if (raw == null || raw.isBlank()) {
                return NEVER;
            }
            try {
                return valueOf(raw.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                return NEVER;
            }
        }
    }

    public enum AccountPolicy {
        ANY,
        PERSONAL_ONLY,
        TEAM_ONLY;

        public static AccountPolicy parse(String raw) {
            if (raw == null || raw.isBlank()) {
                return ANY;
            }
            try {
                return valueOf(raw.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                return ANY;
            }
        }
    }

    public enum ScalingMode {
        NONE,
        LINEAR,
        MULTIPLICATIVE;

        public static ScalingMode parse(String raw) {
            if (raw == null || raw.isBlank()) {
                return NONE;
            }
            try {
                return valueOf(raw.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                return NONE;
            }
        }
    }

    public record PriceScaling(ScalingMode mode, double step, double maxMultiplier) {
        public static final PriceScaling NONE = new PriceScaling(ScalingMode.NONE, 0.0, 1.0);

        public long computeSingleCost(long baseCost, int currentUsedIndex) {
            if (mode == ScalingMode.NONE || currentUsedIndex <= 0 || baseCost <= 0) {
                return baseCost;
            }
            double multiplier = switch (mode) {
                case LINEAR -> 1.0 + step * currentUsedIndex;
                case MULTIPLICATIVE -> Math.pow(Math.max(1.0, step), currentUsedIndex);
                default -> 1.0;
            };
            if (maxMultiplier > 0.0) {
                multiplier = Math.min(multiplier, maxMultiplier);
            }
            return Math.max(1L, Math.round(baseCost * multiplier));
        }

        public long computeTotalCost(long baseCost, int alreadyUsed, int quantity) {
            if (mode == ScalingMode.NONE) {
                return Math.multiplyExact(baseCost, (long) quantity);
            }
            long total = 0L;
            for (int i = 0; i < quantity; i++) {
                total = Math.addExact(total, computeSingleCost(baseCost, alreadyUsed + i));
            }
            return total;
        }

        public static PriceScaling fromJson(JsonObject obj) {
            ScalingMode mode = ScalingMode.parse(GsonHelper.getAsString(obj, "mode", "none"));
            double step = GsonHelper.getAsDouble(obj, "step", mode == ScalingMode.MULTIPLICATIVE ? 1.15 : 0.1);
            double maxMul = GsonHelper.getAsDouble(obj, "max_multiplier", 5.0);
            return new PriceScaling(mode, step, maxMul);
        }

        public void toNetwork(FriendlyByteBuf buf) {
            buf.writeEnum(mode);
            buf.writeDouble(step);
            buf.writeDouble(maxMultiplier);
        }

        public static PriceScaling fromNetwork(FriendlyByteBuf buf) {
            return new PriceScaling(buf.readEnum(ScalingMode.class), buf.readDouble(), buf.readDouble());
        }
    }

    public boolean hasUsageLimit() {
        return maxUses > 0 && limitScope != LimitScope.NONE;
    }

    public ResourceLocation resolveUnlockKey(ResourceLocation offerId) {
        return unlockKey != null ? unlockKey : offerId;
    }

    public static OfferRules fromJson(@Nullable JsonObject obj) {
        if (obj == null) {
            return DEFAULT;
        }
        int maxUses = Math.max(0, GsonHelper.getAsInt(obj, "max_uses", 0));
        LimitScope scope = LimitScope.parse(GsonHelper.getAsString(obj, "limit_scope", maxUses > 0 ? "player" : "none"));
        if (maxUses <= 0) {
            scope = LimitScope.NONE;
        }
        ResetPolicy resetPolicy = ResetPolicy.parse(GsonHelper.getAsString(obj, "reset_policy", "never"));
        long resetIntervalSeconds = Math.max(0L, GsonHelper.getAsLong(obj, "reset_interval_seconds", 0L));
        boolean alignFixed = GsonHelper.getAsBoolean(obj, "align_fixed_reset_window", false);
        int mcDayInterval = Math.max(1, GsonHelper.getAsInt(obj, "mc_day_interval", 1));
        long cooldownSeconds = Math.max(0L, GsonHelper.getAsLong(obj, "cooldown_seconds", 0L));
        AccountPolicy accountPolicy = AccountPolicy.parse(GsonHelper.getAsString(obj, "account_policy", "any"));
        PriceScaling scaling = obj.has("price_scaling") && obj.get("price_scaling").isJsonObject()
                ? PriceScaling.fromJson(obj.getAsJsonObject("price_scaling"))
                : PriceScaling.NONE;
        ResourceLocation reqAdv = obj.has("required_advancement") && !obj.get("required_advancement").isJsonNull()
                ? ResourceLocation.parse(GsonHelper.getAsString(obj, "required_advancement"))
                : null;
        int minPerm = Math.max(0, GsonHelper.getAsInt(obj, "min_permission_level", 0));
        List<ResourceLocation> dims = new ArrayList<>();
        if (obj.has("allowed_dimensions") && obj.get("allowed_dimensions").isJsonArray()) {
            JsonArray arr = obj.getAsJsonArray("allowed_dimensions");
            for (JsonElement el : arr) {
                if (el.isJsonPrimitive()) {
                    dims.add(ResourceLocation.parse(el.getAsString()));
                }
            }
        }
        boolean requireUnlock = GsonHelper.getAsBoolean(obj, "require_unlock", false);
        ResourceLocation unlockKey = obj.has("unlock_key") && !obj.get("unlock_key").isJsonNull()
                ? ResourceLocation.parse(GsonHelper.getAsString(obj, "unlock_key"))
                : null;
        if (unlockKey != null && !obj.has("require_unlock")) {
            requireUnlock = true;
        }
        Component lockHint = ShopTextUtil.parseComponent(obj, "lock_hint", Component.empty());
        String reqQuest = obj.has("required_ftb_quest") && !obj.get("required_ftb_quest").isJsonNull()
                ? GsonHelper.getAsString(obj, "required_ftb_quest").trim()
                : null;
        if (reqQuest != null && reqQuest.isEmpty()) {
            reqQuest = null;
        }
        boolean hideLocked = GsonHelper.getAsBoolean(obj, "hide_when_locked", false);
        boolean hideSoldOut = GsonHelper.getAsBoolean(obj, "hide_when_sold_out", false);
        boolean allowBulk = GsonHelper.getAsBoolean(obj, "allow_bulk", true);
        int maxPerTx = Math.max(1, GsonHelper.getAsInt(obj, "max_per_transaction", 64));
        boolean dropOverflow = GsonHelper.getAsBoolean(obj, "drop_overflow", false);
        return new OfferRules(
                maxUses, scope, resetPolicy, resetIntervalSeconds, alignFixed, mcDayInterval,
                cooldownSeconds, accountPolicy, scaling, reqAdv, minPerm, List.copyOf(dims),
                requireUnlock, unlockKey, lockHint, reqQuest,
                hideLocked, hideSoldOut, allowBulk, maxPerTx, dropOverflow
        );
    }

    public void toNetwork(FriendlyByteBuf buf) {
        buf.writeVarInt(maxUses);
        buf.writeEnum(limitScope);
        buf.writeEnum(resetPolicy);
        buf.writeVarLong(resetIntervalSeconds);
        buf.writeBoolean(alignFixedResetWindow);
        buf.writeVarInt(mcDayInterval);
        buf.writeVarLong(cooldownSeconds);
        buf.writeEnum(accountPolicy);
        priceScaling.toNetwork(buf);
        buf.writeBoolean(requiredAdvancement != null);
        if (requiredAdvancement != null) {
            buf.writeResourceLocation(requiredAdvancement);
        }
        buf.writeVarInt(minPermissionLevel);
        buf.writeVarInt(allowedDimensions.size());
        for (ResourceLocation dim : allowedDimensions) {
            buf.writeResourceLocation(dim);
        }
        buf.writeBoolean(requireUnlock);
        buf.writeBoolean(unlockKey != null);
        if (unlockKey != null) {
            buf.writeResourceLocation(unlockKey);
        }
        buf.writeComponent(ShopTextUtil.nonNull(lockHint));
        buf.writeBoolean(requiredFtbQuest != null);
        if (requiredFtbQuest != null) {
            buf.writeUtf(requiredFtbQuest);
        }
        buf.writeBoolean(hideWhenLocked);
        buf.writeBoolean(hideWhenSoldOut);
        buf.writeBoolean(allowBulk);
        buf.writeVarInt(maxPerTransaction);
        buf.writeBoolean(dropOverflow);
    }

    public static OfferRules fromNetwork(FriendlyByteBuf buf) {
        int maxUses = buf.readVarInt();
        LimitScope scope = buf.readEnum(LimitScope.class);
        ResetPolicy resetPolicy = buf.readEnum(ResetPolicy.class);
        long resetIntervalSeconds = buf.readVarLong();
        boolean alignFixed = buf.readBoolean();
        int mcDayInterval = buf.readVarInt();
        long cooldownSeconds = buf.readVarLong();
        AccountPolicy accountPolicy = buf.readEnum(AccountPolicy.class);
        PriceScaling scaling = PriceScaling.fromNetwork(buf);
        ResourceLocation reqAdv = buf.readBoolean() ? buf.readResourceLocation() : null;
        int minPerm = buf.readVarInt();
        int dimCount = buf.readVarInt();
        List<ResourceLocation> dims = new ArrayList<>(dimCount);
        for (int i = 0; i < dimCount; i++) {
            dims.add(buf.readResourceLocation());
        }
        boolean requireUnlock = buf.readBoolean();
        ResourceLocation unlockKey = buf.readBoolean() ? buf.readResourceLocation() : null;
        Component lockHint = buf.readComponent();
        String reqQuest = buf.readBoolean() ? buf.readUtf() : null;
        boolean hideLocked = buf.readBoolean();
        boolean hideSoldOut = buf.readBoolean();
        boolean allowBulk = buf.readBoolean();
        int maxPerTx = buf.readVarInt();
        boolean dropOverflow = buf.readBoolean();
        return new OfferRules(
                maxUses, scope, resetPolicy, resetIntervalSeconds, alignFixed, mcDayInterval,
                cooldownSeconds, accountPolicy, scaling, reqAdv, minPerm, List.copyOf(dims),
                requireUnlock, unlockKey, lockHint, reqQuest,
                hideLocked, hideSoldOut, allowBulk, maxPerTx, dropOverflow
        );
    }
}
