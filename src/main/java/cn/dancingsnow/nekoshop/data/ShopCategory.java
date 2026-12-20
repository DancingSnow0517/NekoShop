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
        Component displayName,
        Component description,
        ResourceLocation iconItem,
        int sortOrder,
        boolean enabled,
        @Nullable ResourceLocation requiredAdvancement,
        int minPermissionLevel
) {
    public Component getDisplayNameComponent() {
        return ShopTextUtil.isEmpty(displayName) ? Component.literal(id.getPath()) : displayName;
    }

    public String getLocalizedName() {
        return getDisplayNameComponent().getString();
    }

    public Component getDescriptionComponent() {
        return ShopTextUtil.nonNull(description);
    }

    public ItemStack getIconStack() {
        Item item = ForgeRegistries.ITEMS.getValue(iconItem);
        if (item == null || item == Items.AIR) {
            return new ItemStack(Items.EMERALD);
        }
        return new ItemStack(item);
    }

    public static ShopCategory fromJson(ResourceLocation id, JsonObject obj) {
        Component name = ShopTextUtil.parseComponent(obj, "name",
                Component.translatableWithFallback(ShopTextUtil.autoTranslationKey(id, "category", null), id.getPath()));
        Component desc = ShopTextUtil.parseComponent(obj, "description", Component.empty());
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
        buf.writeComponent(ShopTextUtil.nonNull(displayName));
        buf.writeComponent(ShopTextUtil.nonNull(description));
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
        Component name = buf.readComponent();
        Component desc = buf.readComponent();
        ResourceLocation icon = buf.readResourceLocation();
        int sortOrder = buf.readVarInt();
        boolean enabled = buf.readBoolean();
        ResourceLocation adv = buf.readBoolean() ? buf.readResourceLocation() : null;
        int minPerm = buf.readVarInt();
        return new ShopCategory(id, name, desc, icon, sortOrder, enabled, adv, minPerm);
    }
}
