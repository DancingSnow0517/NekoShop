package cn.dancingsnow.nekoshop.integration.kubejs.wrapper;

import cn.dancingsnow.nekoshop.integration.kubejs.builder.OfferBuilder;
import cn.dancingsnow.nekoshop.data.ShopOffer;
import net.minecraft.resources.ResourceLocation;

import javax.annotation.Nullable;

/**
 * KubeJS TypeWrapper accepting an {@link OfferBuilder}, {@link ShopOffer}, {@link ResourceLocation}, or string ID.
 */
public record OfferRef(@Nullable ResourceLocation id) {
    public static final OfferRef EMPTY = new OfferRef(null);

    public static OfferRef wrap(@Nullable Object o) {
        if (o == null) {
            return EMPTY;
        }
        if (o instanceof OfferRef ref) {
            return ref;
        }
        if (o instanceof OfferBuilder builder) {
            return new OfferRef(builder.id());
        }
        if (o instanceof ShopOffer offer) {
            return new OfferRef(offer.id());
        }
        if (o instanceof ResourceLocation rl) {
            return new OfferRef(rl);
        }
        return new OfferRef(OfferBuilder.parseResource(o.toString(), "kubejs"));
    }
}
