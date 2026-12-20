package cn.dancingsnow.nekoshop.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.common.crafting.CraftingHelper;
import net.minecraftforge.common.crafting.PartialNBTIngredient;
import net.minecraftforge.common.crafting.StrictNBTIngredient;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;

public record ItemRequirement(
        Ingredient ingredient,
        int count,
        @Nullable Component label
) {
    public ItemRequirement {
        ingredient = ingredient == null ? Ingredient.EMPTY : ingredient;
        count = Math.max(1, count);
    }

    public static ItemRequirement of(Ingredient ingredient, int count) {
        return new ItemRequirement(ingredient, count, inferLabel(ingredient));
    }

    public static ItemRequirement of(Ingredient ingredient, int count, @Nullable Component label) {
        return new ItemRequirement(ingredient, count, label != null ? label : inferLabel(ingredient));
    }

    public static ItemRequirement ofItem(ResourceLocation itemId, int count, @Nullable CompoundTag nbt, boolean strictNbt) {
        Item item = ForgeRegistries.ITEMS.getValue(itemId);
        if (item == null || item == Items.AIR) {
            return new ItemRequirement(Ingredient.EMPTY, count, Component.literal(itemId.toString()));
        }
        Ingredient ing;
        if (strictNbt) {
            ItemStack stack = new ItemStack(item);
            if (nbt != null && !nbt.isEmpty()) {
                stack.setTag(nbt.copy());
            }
            ing = StrictNBTIngredient.of(stack);
        } else if (nbt != null && !nbt.isEmpty()) {
            ing = PartialNBTIngredient.of(item, nbt.copy());
        } else {
            ing = Ingredient.of(item);
        }
        return new ItemRequirement(ing, count, null);
    }

    public static ItemRequirement ofTag(ResourceLocation tagId, int count) {
        TagKey<Item> tagKey = TagKey.create(Registries.ITEM, tagId);
        return new ItemRequirement(Ingredient.of(tagKey), count, Component.literal("#" + tagId));
    }

    public boolean matches(ItemStack stack) {
        if (stack.isEmpty() || ingredient.isEmpty()) {
            return false;
        }
        return ingredient.test(stack);
    }

    public ItemStack getDisplayStack() {
        ItemStack[] items = ingredient.getItems();
        if (items.length == 0) {
            return new ItemStack(Items.BARRIER, Math.max(1, Math.min(count, 64)));
        }
        ItemStack copy = items[0].copy();
        copy.setCount(Math.max(1, Math.min(count, 64)));
        return copy;
    }

    public Component getDisplayName() {
        if (!ShopTextUtil.isEmpty(label)) {
            return label;
        }
        return getDisplayStack().getHoverName();
    }

    public String getShortLabel() {
        return getDisplayName().getString() + " x" + count;
    }

    @Nullable
    private static Component inferLabel(@Nullable Ingredient ingredient) {
        if (ingredient == null || ingredient.isEmpty()) {
            return null;
        }
        try {
            JsonElement json = ingredient.toJson();
            if (json.isJsonObject()) {
                JsonObject obj = json.getAsJsonObject();
                if (obj.has("tag") && obj.get("tag").isJsonPrimitive()) {
                    return Component.literal("#" + obj.get("tag").getAsString());
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    public static ItemRequirement fromJson(JsonObject obj) {
        int count = Math.max(1, GsonHelper.getAsInt(obj, "count", 1));
        Component explicitLabel = obj.has("label") ? ShopTextUtil.parseComponent(obj, "label", null) : null;

        if (obj.has("ingredient")) {
            Ingredient ing = CraftingHelper.getIngredient(obj.get("ingredient"), false);
            return new ItemRequirement(ing, count, explicitLabel != null ? explicitLabel : inferLabel(ing));
        }

        if (obj.has("item")) {
            ResourceLocation itemId = ResourceLocation.parse(GsonHelper.getAsString(obj, "item"));
            CompoundTag nbt = PhysicalCoinEntry.parseNbt(obj, "nbt");
            boolean strictNbt = GsonHelper.getAsBoolean(obj, "strict_nbt", false);
            ItemRequirement req = ofItem(itemId, count, nbt, strictNbt);
            return explicitLabel != null ? new ItemRequirement(req.ingredient(), count, explicitLabel) : req;
        }

        if (obj.has("tag")) {
            String raw = GsonHelper.getAsString(obj, "tag");
            if (raw.startsWith("#")) {
                raw = raw.substring(1);
            }
            ResourceLocation tagId = ResourceLocation.parse(raw);
            ItemRequirement req = ofTag(tagId, count);
            return explicitLabel != null ? new ItemRequirement(req.ingredient(), count, explicitLabel) : req;
        }

        throw new IllegalArgumentException("ItemRequirement requires 'ingredient', 'item', or 'tag'");
    }

    public void toNetwork(FriendlyByteBuf buf) {
        ingredient.toNetwork(buf);
        buf.writeVarInt(count);
        boolean hasLabel = !ShopTextUtil.isEmpty(label);
        buf.writeBoolean(hasLabel);
        if (hasLabel) {
            buf.writeComponent(label);
        }
    }

    public static ItemRequirement fromNetwork(FriendlyByteBuf buf) {
        Ingredient ingredient = Ingredient.fromNetwork(buf);
        int count = buf.readVarInt();
        Component label = buf.readBoolean() ? buf.readComponent() : null;
        return new ItemRequirement(ingredient, count, label);
    }
}
