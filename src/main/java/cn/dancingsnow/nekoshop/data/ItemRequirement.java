package cn.dancingsnow.nekoshop.data;

import com.google.gson.JsonObject;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.tags.ITag;
import javax.annotation.Nullable;

import java.util.Objects;

public record ItemRequirement(
        @Nullable ResourceLocation itemId,
        @Nullable ResourceLocation tagId,
        int count,
        @Nullable CompoundTag nbt,
        boolean strictNbt
) {
    public boolean matches(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        if (itemId != null) {
            ResourceLocation key = ForgeRegistries.ITEMS.getKey(stack.getItem());
            if (!itemId.equals(key)) {
                return false;
            }
        } else if (tagId != null) {
            TagKey<Item> tagKey = TagKey.create(Registries.ITEM, tagId);
            if (!stack.is(tagKey)) {
                return false;
            }
        } else {
            return false;
        }

        if (nbt != null && !nbt.isEmpty()) {
            if (!stack.hasTag()) {
                return false;
            }
            if (strictNbt) {
                return Objects.equals(nbt, stack.getTag());
            }
            return NbtUtils.compareNbt(nbt, stack.getTag(), true);
        } else if (strictNbt) {
            return !stack.hasTag() || stack.getTag().isEmpty();
        }
        return true;
    }

    public ItemStack getDisplayStack() {
        Item item = Items.BARRIER;
        if (itemId != null) {
            Item resolved = ForgeRegistries.ITEMS.getValue(itemId);
            if (resolved != null && resolved != Items.AIR) {
                item = resolved;
            }
        } else if (tagId != null && ForgeRegistries.ITEMS.tags() != null) {
            TagKey<Item> tagKey = TagKey.create(Registries.ITEM, tagId);
            ITag<Item> tag = ForgeRegistries.ITEMS.tags().getTag(tagKey);
            if (!tag.isEmpty()) {
                item = tag.stream().findFirst().orElse(Items.BARRIER);
            }
        }
        ItemStack stack = new ItemStack(item, Math.max(1, Math.min(count, 64)));
        if (nbt != null && !nbt.isEmpty()) {
            stack.setTag(nbt.copy());
        }
        return stack;
    }

    public String getShortLabel() {
        if (tagId != null) {
            return "#" + tagId + " x" + count;
        }
        ItemStack stack = getDisplayStack();
        return stack.getHoverName().getString() + " x" + count;
    }

    public static ItemRequirement fromJson(JsonObject obj) {
        ResourceLocation itemId = null;
        ResourceLocation tagId = null;
        if (obj.has("item")) {
            itemId = ResourceLocation.parse(GsonHelper.getAsString(obj, "item"));
        } else if (obj.has("tag")) {
            String raw = GsonHelper.getAsString(obj, "tag");
            if (raw.startsWith("#")) {
                raw = raw.substring(1);
            }
            tagId = ResourceLocation.parse(raw);
        } else {
            throw new IllegalArgumentException("ItemRequirement requires either 'item' or 'tag'");
        }
        int count = Math.max(1, GsonHelper.getAsInt(obj, "count", 1));
        CompoundTag nbt = PhysicalCoinEntry.parseNbt(obj, "nbt");
        boolean strictNbt = GsonHelper.getAsBoolean(obj, "strict_nbt", false);
        return new ItemRequirement(itemId, tagId, count, nbt, strictNbt);
    }

    public void toNetwork(FriendlyByteBuf buf) {
        buf.writeBoolean(itemId != null);
        if (itemId != null) {
            buf.writeResourceLocation(itemId);
        }
        buf.writeBoolean(tagId != null);
        if (tagId != null) {
            buf.writeResourceLocation(tagId);
        }
        buf.writeVarInt(count);
        buf.writeBoolean(nbt != null);
        if (nbt != null) {
            buf.writeNbt(nbt);
        }
        buf.writeBoolean(strictNbt);
    }

    public static ItemRequirement fromNetwork(FriendlyByteBuf buf) {
        ResourceLocation itemId = buf.readBoolean() ? buf.readResourceLocation() : null;
        ResourceLocation tagId = buf.readBoolean() ? buf.readResourceLocation() : null;
        int count = buf.readVarInt();
        CompoundTag nbt = buf.readBoolean() ? buf.readNbt() : null;
        boolean strictNbt = buf.readBoolean();
        return new ItemRequirement(itemId, tagId, count, nbt, strictNbt);
    }
}
