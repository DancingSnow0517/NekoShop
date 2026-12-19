package cn.dancingsnow.nekoshop.data;

import cn.dancingsnow.nekoshop.NekoShopConfig;
import cn.dancingsnow.nekoshop.registry.ModItems;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public record ShopOffer(
        ResourceLocation id,
        ResourceLocation categoryId,
        @Nullable ResourceLocation groupId,
        String displayName,
        String description,
        OfferType type,
        long currencyInput,
        List<ItemRequirement> itemInputs,
        long currencyOutput,
        List<ItemReward> itemOutputs,
        OfferRules rules,
        int sortOrder,
        boolean enabled
) {
    public enum OfferType {
        BUY,
        BARTER,
        SELL,
        MIXED;

        public static OfferType parse(@Nullable String raw,
                                      long curIn,
                                      List<ItemRequirement> itemIn,
                                      long curOut,
                                      List<ItemReward> itemOut) {
            if (raw != null && !raw.isBlank()) {
                try {
                    return valueOf(raw.trim().toUpperCase(Locale.ROOT));
                } catch (IllegalArgumentException ignored) {
                }
            }
            boolean hasCurIn = curIn > 0L;
            boolean hasItemIn = !itemIn.isEmpty();
            boolean hasCurOut = curOut > 0L;
            boolean hasItemOut = !itemOut.isEmpty();
            if (hasCurIn && !hasItemIn && hasItemOut && !hasCurOut) {
                return BUY;
            }
            if (!hasCurIn && hasItemIn && hasItemOut && !hasCurOut) {
                return BARTER;
            }
            if (!hasCurIn && hasItemIn && !hasItemOut && hasCurOut) {
                return SELL;
            }
            return MIXED;
        }
    }

    public record ItemReward(ResourceLocation itemId, int count, @Nullable CompoundTag nbt) {
        public List<ItemStack> createStacks(int multiplier) {
            Item item = ForgeRegistries.ITEMS.getValue(itemId);
            if (item == null || item == Items.AIR) {
                return List.of();
            }
            long total = (long) count * Math.max(1, multiplier);
            ItemStack template = new ItemStack(item, 1);
            if (nbt != null && !nbt.isEmpty()) {
                template.setTag(nbt.copy());
            }
            int maxStack = Math.max(1, template.getMaxStackSize());
            List<ItemStack> result = new ArrayList<>();
            while (total > 0) {
                int take = (int) Math.min(maxStack, total);
                ItemStack s = template.copy();
                s.setCount(take);
                result.add(s);
                total -= take;
            }
            return result;
        }

        public ItemStack getDisplayStack() {
            Item item = ForgeRegistries.ITEMS.getValue(itemId);
            if (item == null || item == Items.AIR) {
                return new ItemStack(Items.BARRIER);
            }
            ItemStack stack = new ItemStack(item, Math.max(1, Math.min(count, 64)));
            if (nbt != null && !nbt.isEmpty()) {
                stack.setTag(nbt.copy());
            }
            return stack;
        }

        public static ItemReward fromJson(JsonObject obj) {
            ResourceLocation itemId = ResourceLocation.parse(GsonHelper.getAsString(obj, "item"));
            int count = Math.max(1, GsonHelper.getAsInt(obj, "count", 1));
            CompoundTag nbt = PhysicalCoinEntry.parseNbt(obj, "nbt");
            return new ItemReward(itemId, count, nbt);
        }

        public void toNetwork(FriendlyByteBuf buf) {
            buf.writeResourceLocation(itemId);
            buf.writeVarInt(count);
            buf.writeBoolean(nbt != null);
            if (nbt != null) {
                buf.writeNbt(nbt);
            }
        }

        public static ItemReward fromNetwork(FriendlyByteBuf buf) {
            ResourceLocation itemId = buf.readResourceLocation();
            int count = buf.readVarInt();
            CompoundTag nbt = buf.readBoolean() ? buf.readNbt() : null;
            return new ItemReward(itemId, count, nbt);
        }
    }

    public ItemStack getPrimaryIconStack() {
        if (!itemOutputs.isEmpty()) {
            return itemOutputs.get(0).getDisplayStack();
        }
        if (!itemInputs.isEmpty()) {
            return itemInputs.get(0).getDisplayStack();
        }
        if (currencyOutput > 0L || currencyInput > 0L) {
            return new ItemStack(ModItems.GOLD_COIN.get());
        }
        return new ItemStack(Items.EMERALD);
    }

    public Component getResolvedTitleComponent() {
        if (displayName != null && !displayName.isBlank()) {
            return Component.translatable(displayName);
        }
        if (!itemOutputs.isEmpty()) {
            ItemReward r = itemOutputs.get(0);
            Component base = r.getDisplayStack().getHoverName();
            return r.count() > 1 ? base.copy().append(" x" + r.count()) : base;
        }
        if (currencyOutput > 0L) {
            return Component.literal(NekoShopConfig.formatCurrency(currencyOutput));
        }
        return Component.literal(id.getPath());
    }

    public String getResolvedTitle() {
        return getResolvedTitleComponent().getString();
    }

    public Component getDescriptionComponent() {
        return description == null || description.isBlank()
                ? Component.empty()
                : Component.translatable(description);
    }

    public String getLocalizedDescription() {
        return getDescriptionComponent().getString();
    }

    public static ShopOffer fromJson(ResourceLocation id, JsonObject obj) {
        ResourceLocation categoryId = ResourceLocation.parse(GsonHelper.getAsString(obj, "category", "nekoshop:general"));
        ResourceLocation groupId = obj.has("group") && !obj.get("group").isJsonNull()
                ? ResourceLocation.parse(GsonHelper.getAsString(obj, "group"))
                : null;
        String displayName = GsonHelper.getAsString(obj, "name", "");
        String description = GsonHelper.getAsString(obj, "description", "");
        String rawType = obj.has("type") ? GsonHelper.getAsString(obj, "type") : null;

        long curIn = 0L;
        List<ItemRequirement> itemIn = new ArrayList<>();
        long curOut = 0L;
        List<ItemReward> itemOut = new ArrayList<>();

        if (obj.has("inputs") && obj.get("inputs").isJsonObject()) {
            JsonObject inObj = obj.getAsJsonObject("inputs");
            curIn += parseCurrencyField(inObj, "currency");
            parseItemReqArray(inObj, "items", itemIn);
            if (inObj.has("item") && inObj.get("item").isJsonObject()) {
                itemIn.add(ItemRequirement.fromJson(inObj.getAsJsonObject("item")));
            }
        }
        curIn += parseCurrencyField(obj, "currency_input");
        parseItemReqArray(obj, "item_inputs", itemIn);

        if (obj.has("outputs") && obj.get("outputs").isJsonObject()) {
            JsonObject outObj = obj.getAsJsonObject("outputs");
            curOut += parseCurrencyField(outObj, "currency");
            parseItemRewardArray(outObj, "items", itemOut);
            if (outObj.has("item") && outObj.get("item").isJsonObject()) {
                itemOut.add(ItemReward.fromJson(outObj.getAsJsonObject("item")));
            }
        }
        curOut += parseCurrencyField(obj, "currency_output");
        parseItemRewardArray(obj, "item_outputs", itemOut);

        OfferType type = OfferType.parse(rawType, curIn, itemIn, curOut, itemOut);
        OfferRules rules = obj.has("rules") && obj.get("rules").isJsonObject()
                ? OfferRules.fromJson(obj.getAsJsonObject("rules"))
                : OfferRules.DEFAULT;
        int sortOrder = GsonHelper.getAsInt(obj, "sort_order", 0);
        boolean enabled = GsonHelper.getAsBoolean(obj, "enabled", true);

        return new ShopOffer(
                id, categoryId, groupId, displayName, description, type,
                Math.max(0L, curIn), List.copyOf(itemIn),
                Math.max(0L, curOut), List.copyOf(itemOut),
                rules, sortOrder, enabled
        );
    }

    private static long parseCurrencyField(JsonObject obj, String key) {
        if (!obj.has(key) || obj.get(key).isJsonNull()) {
            return 0L;
        }
        JsonElement el = obj.get(key);
        if (el.isJsonPrimitive() && el.getAsJsonPrimitive().isNumber()) {
            return Math.max(0L, el.getAsLong());
        }
        if (el.isJsonObject()) {
            return Math.max(0L, GsonHelper.getAsLong(el.getAsJsonObject(), "amount", 0L));
        }
        return 0L;
    }

    private static void parseItemReqArray(JsonObject obj, String key, List<ItemRequirement> target) {
        if (obj.has(key) && obj.get(key).isJsonArray()) {
            JsonArray arr = obj.getAsJsonArray(key);
            for (JsonElement el : arr) {
                if (el.isJsonObject()) {
                    target.add(ItemRequirement.fromJson(el.getAsJsonObject()));
                }
            }
        }
    }

    private static void parseItemRewardArray(JsonObject obj, String key, List<ItemReward> target) {
        if (obj.has(key) && obj.get(key).isJsonArray()) {
            JsonArray arr = obj.getAsJsonArray(key);
            for (JsonElement el : arr) {
                if (el.isJsonObject()) {
                    target.add(ItemReward.fromJson(el.getAsJsonObject()));
                }
            }
        }
    }

    public void toNetwork(FriendlyByteBuf buf) {
        buf.writeResourceLocation(id);
        buf.writeResourceLocation(categoryId);
        buf.writeBoolean(groupId != null);
        if (groupId != null) {
            buf.writeResourceLocation(groupId);
        }
        buf.writeUtf(displayName);
        buf.writeUtf(description);
        buf.writeEnum(type);
        buf.writeVarLong(currencyInput);
        buf.writeVarInt(itemInputs.size());
        for (ItemRequirement ir : itemInputs) ir.toNetwork(buf);
        buf.writeVarLong(currencyOutput);
        buf.writeVarInt(itemOutputs.size());
        for (ItemReward ir : itemOutputs) ir.toNetwork(buf);
        rules.toNetwork(buf);
        buf.writeVarInt(sortOrder);
        buf.writeBoolean(enabled);
    }

    public static ShopOffer fromNetwork(FriendlyByteBuf buf) {
        ResourceLocation id = buf.readResourceLocation();
        ResourceLocation categoryId = buf.readResourceLocation();
        ResourceLocation groupId = buf.readBoolean() ? buf.readResourceLocation() : null;
        String displayName = buf.readUtf();
        String description = buf.readUtf();
        OfferType type = buf.readEnum(OfferType.class);

        long curIn = buf.readVarLong();
        int iInSize = buf.readVarInt();
        List<ItemRequirement> itemIn = new ArrayList<>(iInSize);
        for (int i = 0; i < iInSize; i++) itemIn.add(ItemRequirement.fromNetwork(buf));

        long curOut = buf.readVarLong();
        int iOutSize = buf.readVarInt();
        List<ItemReward> itemOut = new ArrayList<>(iOutSize);
        for (int i = 0; i < iOutSize; i++) itemOut.add(ItemReward.fromNetwork(buf));

        OfferRules rules = OfferRules.fromNetwork(buf);
        int sortOrder = buf.readVarInt();
        boolean enabled = buf.readBoolean();

        return new ShopOffer(
                id, categoryId, groupId, displayName, description, type,
                curIn, List.copyOf(itemIn), curOut, List.copyOf(itemOut),
                rules, sortOrder, enabled
        );
    }
}
