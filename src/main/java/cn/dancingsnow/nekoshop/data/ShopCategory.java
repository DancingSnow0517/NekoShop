package cn.dancingsnow.nekoshop.data;

import com.google.gson.JsonObject;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;

public record ShopCategory(
        ResourceLocation id,
        String displayName,
        String description,
        ResourceLocation iconItem,
        int sortOrder,
        boolean enabled,
        @Nullable ResourceLocation requiredAdvancement,
        int minPermissionLevel
) {
    public Component getDisplayNameComponent() {
        return Component.translatable(displayName);
    }

    public String getLocalizedName() {
        return getDisplayNameComponent().getString();
    }

    public Component getDescriptionComponent() {
        return description.isBlank() ? Component.empty() : Component.translatable(description);
    }

    public ItemStack getIconStack() {
        Item item = ForgeRegistries.ITEMS.getValue(iconItem);
        if (item == null || item == Items.AIR) {
            return new ItemStack(Items.EMERALD);
        }
        return new ItemStack(item);
    }

    public static ShopCategory fromJson(ResourceLocation id, JsonObject obj) {
        String name = GsonHelper.getAsString(obj, "name", id.getPath());
        String desc = GsonHelper.getAsString(obj, "description", "");
        ResourceLocation icon = ResourceLocation.parse(GsonHelper.getAsString(obj, "icon_item", "minecraft:emerald"));
        int sortOrder = GsonHelper.getAsInt(obj, "sort_order", 0);
        boolean enabled = GsonHelper.getAsBoolean(obj, "enabled", true);
        ResourceLocation adv = obj.has("required_advancement") && !obj.get("required_advancement").isJsonNull()
                ? ResourceLocation.parse(GsonHelper.getAsString(obj, "required_advancement"))
                : null;
        int minPerm = Math.max(0, GsonHelper.getAsInt(obj, "min_permission_level", 0));
        return new ShopCategory(id, name, desc, icon, sortOrder, enabled, adv, minPerm);
    }

    public void toNetwork(FriendlyByteBuf buf) {
        buf.writeResourceLocation(id);
        buf.writeUtf(displayName);
        buf.writeUtf(description);
        buf.writeResourceLocation(iconItem);
        buf.writeVarInt(sortOrder);
        buf.writeBoolean(enabled);
        buf.writeBoolean(requiredAdvancement != null);
        if (requiredAdvancement != null) {
            buf.writeResourceLocation(requiredAdvancement);
        }
        buf.writeVarInt(minPermissionLevel);
    }

    public static ShopCategory fromNetwork(FriendlyByteBuf buf) {
        ResourceLocation id = buf.readResourceLocation();
        String name = buf.readUtf();
        String desc = buf.readUtf();
        ResourceLocation icon = buf.readResourceLocation();
        int sortOrder = buf.readVarInt();
        boolean enabled = buf.readBoolean();
        ResourceLocation adv = buf.readBoolean() ? buf.readResourceLocation() : null;
        int minPerm = buf.readVarInt();
        return new ShopCategory(id, name, desc, icon, sortOrder, enabled, adv, minPerm);
    }
}
