package cn.dancingsnow.nekoshop.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;

public record PhysicalCoinEntry(
        ResourceLocation itemId,
        long value,
        @Nullable CompoundTag nbt,
        boolean allowWithdraw,
        boolean allowDeposit
) {
    public ItemStack createStack(int count) {
        Item item = ForgeRegistries.ITEMS.getValue(itemId);
        if (item == null || item == Items.AIR) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = new ItemStack(item, Math.max(1, count));
        if (nbt != null && !nbt.isEmpty()) {
            stack.setTag(nbt.copy());
        }
        return stack;
    }

    public boolean matches(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        ResourceLocation key = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (!itemId.equals(key)) {
            return false;
        }
        if (nbt == null || nbt.isEmpty()) {
            return !stack.hasTag() || stack.getTag().isEmpty();
        }
        return stack.hasTag() && NbtUtils.compareNbt(nbt, stack.getTag(), true);
    }

    public static PhysicalCoinEntry fromJson(JsonObject obj) {
        ResourceLocation itemId = ResourceLocation.parse(GsonHelper.getAsString(obj, "item"));
        long value = Math.max(1L, GsonHelper.getAsLong(obj, "value", 1L));
        CompoundTag nbt = parseNbt(obj, "nbt");
        boolean allowWithdraw = GsonHelper.getAsBoolean(obj, "allow_withdraw", true);
        boolean allowDeposit = GsonHelper.getAsBoolean(obj, "allow_deposit", true);
        return new PhysicalCoinEntry(itemId, value, nbt, allowWithdraw, allowDeposit);
    }

    public void toNetwork(FriendlyByteBuf buf) {
        buf.writeResourceLocation(itemId);
        buf.writeVarLong(value);
        buf.writeBoolean(nbt != null);
        if (nbt != null) {
            buf.writeNbt(nbt);
        }
        buf.writeBoolean(allowWithdraw);
        buf.writeBoolean(allowDeposit);
    }

    public static PhysicalCoinEntry fromNetwork(FriendlyByteBuf buf) {
        ResourceLocation itemId = buf.readResourceLocation();
        long value = buf.readVarLong();
        CompoundTag nbt = buf.readBoolean() ? buf.readNbt() : null;
        boolean allowWithdraw = buf.readBoolean();
        boolean allowDeposit = buf.readBoolean();
        return new PhysicalCoinEntry(itemId, value, nbt, allowWithdraw, allowDeposit);
    }

    @Nullable
    public static CompoundTag parseNbt(JsonObject obj, String key) {
        if (!obj.has(key) || obj.get(key).isJsonNull()) {
            return null;
        }
        JsonElement el = obj.get(key);
        String raw = el.isJsonPrimitive() ? el.getAsString() : el.toString();
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return TagParser.parseTag(raw);
        } catch (CommandSyntaxException e) {
            throw new IllegalArgumentException("Invalid NBT in field '" + key + "': " + raw, e);
        }
    }
}
