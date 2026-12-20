package cn.dancingsnow.nekoshop.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;

public record OfferGroup(
        ResourceLocation id,
        Component displayName,
        Component description,
        int maxUses,
        OfferRules.LimitScope limitScope,
        OfferRules.ResetPolicy resetPolicy,
        long resetIntervalSeconds,
        boolean alignFixedResetWindow,
        int mcDayInterval,
        long cooldownSeconds,
        int highlightColor,
        int sortOrder
) {
    public boolean hasUsageLimit() {
        return maxUses > 0 && limitScope != OfferRules.LimitScope.NONE;
    }

    public Component getDisplayNameComponent() {
        return ShopTextUtil.isEmpty(displayName) ? Component.literal(id.getPath()) : displayName;
    }

    public String getLocalizedName() {
        return getDisplayNameComponent().getString();
    }

    public Component getDescriptionComponent() {
        return ShopTextUtil.nonNull(description);
    }

    public static OfferGroup fromJson(ResourceLocation id, JsonObject obj) {
        Component name = ShopTextUtil.parseComponent(obj, "name",
                Component.translatableWithFallback(ShopTextUtil.autoTranslationKey(id, "group", null), id.getPath()));
        Component desc = ShopTextUtil.parseComponent(obj, "description", Component.empty());
        int maxUses = Math.max(0, GsonHelper.getAsInt(obj, "max_uses", 0));
        OfferRules.LimitScope scope = OfferRules.LimitScope.parse(
                GsonHelper.getAsString(obj, "limit_scope", maxUses > 0 ? "player" : "none")
        );
        if (maxUses <= 0) {
            scope = OfferRules.LimitScope.NONE;
        }
        OfferRules.ResetPolicy resetPolicy = OfferRules.ResetPolicy.parse(
                GsonHelper.getAsString(obj, "reset_policy", "never")
        );
        long resetInterval = Math.max(0L, GsonHelper.getAsLong(obj, "reset_interval_seconds", 0L));
        boolean alignFixed = GsonHelper.getAsBoolean(obj, "align_fixed_reset_window", false);
        int mcDayInterval = Math.max(1, GsonHelper.getAsInt(obj, "mc_day_interval", 1));
        long cooldownSec = Math.max(0L, GsonHelper.getAsLong(obj, "cooldown_seconds", 0L));
        int highlightColor = parseColor(obj, "highlight_color", 0xFF55FFFF);
        int sortOrder = GsonHelper.getAsInt(obj, "sort_order", 0);
        return new OfferGroup(
                id, name, desc, maxUses, scope, resetPolicy,
                resetInterval, alignFixed, mcDayInterval, cooldownSec,
                highlightColor, sortOrder
        );
    }

    public void toNetwork(FriendlyByteBuf buf) {
        buf.writeResourceLocation(id);
        buf.writeComponent(ShopTextUtil.nonNull(displayName));
        buf.writeComponent(ShopTextUtil.nonNull(description));
        buf.writeVarInt(maxUses);
        buf.writeEnum(limitScope);
        buf.writeEnum(resetPolicy);
        buf.writeVarLong(resetIntervalSeconds);
        buf.writeBoolean(alignFixedResetWindow);
        buf.writeVarInt(mcDayInterval);
        buf.writeVarLong(cooldownSeconds);
        buf.writeInt(highlightColor);
        buf.writeVarInt(sortOrder);
    }

    public static OfferGroup fromNetwork(FriendlyByteBuf buf) {
        return new OfferGroup(
                buf.readResourceLocation(),
                buf.readComponent(),
                buf.readComponent(),
                buf.readVarInt(),
                buf.readEnum(OfferRules.LimitScope.class),
                buf.readEnum(OfferRules.ResetPolicy.class),
                buf.readVarLong(),
                buf.readBoolean(),
                buf.readVarInt(),
                buf.readVarLong(),
                buf.readInt(),
                buf.readVarInt()
        );
    }

    private static int parseColor(JsonObject obj, String key, int defaultColor) {
        if (!obj.has(key)) {
            return defaultColor;
        }
        JsonElement el = obj.get(key);
        if (el.isJsonPrimitive() && el.getAsJsonPrimitive().isNumber()) {
            return el.getAsInt();
        }
        if (el.isJsonPrimitive() && el.getAsJsonPrimitive().isString()) {
            String s = el.getAsString().trim();
            if (s.startsWith("#")) s = s.substring(1);
            else if (s.startsWith("0x") || s.startsWith("0X")) s = s.substring(2);
            try {
                long v = Long.parseLong(s, 16);
                return s.length() <= 6 ? (int) (0xFF000000L | v) : (int) v;
            } catch (NumberFormatException ignored) {
                return defaultColor;
            }
        }
        return defaultColor;
    }
}
