package cn.dancingsnow.nekoshop.integration.kubejs.builder;

import cn.dancingsnow.nekoshop.integration.kubejs.wrapper.ShopText;
import cn.dancingsnow.nekoshop.data.ShopCategory;
import cn.dancingsnow.nekoshop.data.ShopTextUtil;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;

@Setter
@Accessors(chain = true, fluent = true)
public class CategoryBuilder {
    @Getter
    @Setter(AccessLevel.NONE)
    private final ResourceLocation id;

    @Setter(AccessLevel.NONE)
    private Component displayName;

    @Setter(AccessLevel.NONE)
    private Component description = Component.empty();

    @Setter(AccessLevel.NONE)
    private ResourceLocation iconItemId = ResourceLocation.fromNamespaceAndPath("minecraft", "emerald");

    private int sortOrder = 0;

    @Nullable
    @Setter(AccessLevel.NONE)
    private ResourceLocation requiredAdvancement = null;

    private int minPermissionLevel = 0;
    private boolean enabled = true;

    public CategoryBuilder(ResourceLocation id) {
        this.id = id;
        this.displayName = Component.translatableWithFallback(defaultNameKey(), id.getPath());
    }

    public String defaultNameKey() {
        return ShopTextUtil.autoTranslationKey(id, "category", null);
    }

    public String defaultDescriptionKey() {
        return ShopTextUtil.autoTranslationKey(id, "category", "desc");
    }

    public CategoryBuilder name(ShopText text) {
        this.displayName = text == null ? Component.empty() : text.resolve(defaultNameKey());
        return this;
    }

    public CategoryBuilder name(String translationKey, String fallback) {
        this.displayName = Component.translatableWithFallback(translationKey, fallback);
        return this;
    }

    public CategoryBuilder description(ShopText text) {
        this.description = text == null ? Component.empty() : text.resolve(defaultDescriptionKey());
        return this;
    }

    public CategoryBuilder description(String translationKey, String fallback) {
        this.description = Component.translatableWithFallback(translationKey, fallback);
        return this;
    }

    public CategoryBuilder icon(ItemStack stack) {
        if (stack != null && !stack.isEmpty()) {
            ResourceLocation key = ForgeRegistries.ITEMS.getKey(stack.getItem());
            if (key != null) {
                this.iconItemId = key;
            }
        }
        return this;
    }

    public CategoryBuilder iconItem(String itemId) {
        ResourceLocation parsed = ResourceLocation.tryParse(itemId);
        if (parsed != null) {
            this.iconItemId = parsed;
        }
        return this;
    }

    public CategoryBuilder requiredAdvancement(@Nullable String advancementId) {
        this.requiredAdvancement = (advancementId == null || advancementId.isBlank())
                ? null
                : ResourceLocation.tryParse(advancementId.trim());
        return this;
    }

    public ShopCategory build() {
        return new ShopCategory(
                id,
                displayName,
                description,
                iconItemId,
                sortOrder,
                enabled,
                requiredAdvancement,
                Math.max(0, minPermissionLevel)
        );
    }
}
