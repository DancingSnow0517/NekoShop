package cn.dancingsnow.nekoshop.integration.kubejs.wrapper;

import cn.dancingsnow.nekoshop.integration.kubejs.builder.CategoryBuilder;
import cn.dancingsnow.nekoshop.integration.kubejs.builder.OfferBuilder;
import cn.dancingsnow.nekoshop.data.ShopCategory;
import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nullable;

/**
 * KubeJS TypeWrapper accepting a {@link CategoryBuilder}, {@link ShopCategory}, {@link ResourceLocation}, or string ID.
 */
public record CategoryRef(@Nullable ResourceLocation id) {
    public static final CategoryRef EMPTY = new CategoryRef(null);

    public static CategoryRef wrap(@Nullable Object o) {
        if (o == null) {
            return EMPTY;
        }
        if (o instanceof CategoryRef ref) {
            return ref;
        }
        if (o instanceof CategoryBuilder builder) {
            return new CategoryRef(builder.id());
        }
        if (o instanceof ShopCategory category) {
            return new CategoryRef(category.id());
        }
        if (o instanceof ResourceLocation rl) {
            return new CategoryRef(rl);
        }
        return new CategoryRef(OfferBuilder.parseResource(o.toString(), "kubejs"));
    }
}
