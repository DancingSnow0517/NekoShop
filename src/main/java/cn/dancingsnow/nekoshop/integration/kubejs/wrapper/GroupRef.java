package cn.dancingsnow.nekoshop.integration.kubejs.wrapper;

import cn.dancingsnow.nekoshop.integration.kubejs.builder.OfferBuilder;
import cn.dancingsnow.nekoshop.integration.kubejs.builder.OfferGroupBuilder;
import cn.dancingsnow.nekoshop.data.OfferGroup;
import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nullable;

/**
 * KubeJS TypeWrapper accepting an {@link OfferGroupBuilder}, {@link OfferGroup}, {@link ResourceLocation}, or string ID.
 */
public record GroupRef(@Nullable ResourceLocation id) {
    public static final GroupRef EMPTY = new GroupRef(null);

    public static GroupRef wrap(@Nullable Object o) {
        if (o == null) {
            return EMPTY;
        }
        if (o instanceof GroupRef ref) {
            return ref;
        }
        if (o instanceof OfferGroupBuilder builder) {
            return new GroupRef(builder.id());
        }
        if (o instanceof OfferGroup group) {
            return new GroupRef(group.id());
        }
        if (o instanceof ResourceLocation rl) {
            return new GroupRef(rl);
        }
        return new GroupRef(OfferBuilder.parseResource(o.toString(), "kubejs"));
    }
}
