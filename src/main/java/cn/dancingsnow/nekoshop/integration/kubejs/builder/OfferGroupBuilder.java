package cn.dancingsnow.nekoshop.integration.kubejs.builder;

import cn.dancingsnow.nekoshop.integration.kubejs.wrapper.ShopText;
import cn.dancingsnow.nekoshop.data.OfferGroup;
import cn.dancingsnow.nekoshop.data.OfferRules;
import cn.dancingsnow.nekoshop.data.ShopTextUtil;
import dev.latvian.mods.rhino.mod.util.color.Color;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

@Setter
@Accessors(chain = true, fluent = true)
public class OfferGroupBuilder {
    @Getter
    @Setter(AccessLevel.NONE)
    private final ResourceLocation id;

    @Setter(AccessLevel.NONE)
    private Component displayName;

    @Setter(AccessLevel.NONE)
    private Component description = Component.empty();

    @Setter(AccessLevel.NONE)
    private int maxUses = 0;

    @Setter(AccessLevel.NONE)
    private OfferRules.LimitScope limitScope = OfferRules.LimitScope.NONE;

    @Setter(AccessLevel.NONE)
    private OfferRules.ResetPolicy resetPolicy = OfferRules.ResetPolicy.NEVER;

    private long resetInterval = 0L;
    private boolean alignFixedWindow = false;
    private int mcDayInterval = 1;
    private long cooldown = 0L;

    @Setter(AccessLevel.NONE)
    private int highlightColor = 0xFF55FFFF;

    private int sortOrder = 0;

    public OfferGroupBuilder(ResourceLocation id) {
        this.id = id;
        this.displayName = Component.translatableWithFallback(defaultNameKey(), id.getPath());
    }

    public String defaultNameKey() {
        return ShopTextUtil.autoTranslationKey(id, "group", null);
    }

    public String defaultDescriptionKey() {
        return ShopTextUtil.autoTranslationKey(id, "group", "desc");
    }

    public OfferGroupBuilder name(ShopText text) {
        this.displayName = text == null ? Component.empty() : text.resolve(defaultNameKey());
        return this;
    }

    public OfferGroupBuilder name(String translationKey, String fallback) {
        this.displayName = Component.translatableWithFallback(translationKey, fallback);
        return this;
    }

    public OfferGroupBuilder description(ShopText text) {
        this.description = text == null ? Component.empty() : text.resolve(defaultDescriptionKey());
        return this;
    }

    public OfferGroupBuilder description(String translationKey, String fallback) {
        this.description = Component.translatableWithFallback(translationKey, fallback);
        return this;
    }

    public OfferGroupBuilder maxUses(int maxUses) {
        this.maxUses = Math.max(0, maxUses);
        if (this.maxUses > 0 && this.limitScope == OfferRules.LimitScope.NONE) {
            this.limitScope = OfferRules.LimitScope.PLAYER;
        }
        return this;
    }

    public OfferGroupBuilder limitScope(String scope) {
        this.limitScope = OfferRules.LimitScope.parse(scope);
        return this;
    }

    public OfferGroupBuilder playerLimit() {
        this.limitScope = OfferRules.LimitScope.PLAYER;
        return this;
    }

    public OfferGroupBuilder teamLimit() {
        this.limitScope = OfferRules.LimitScope.TEAM;
        return this;
    }

    public OfferGroupBuilder globalLimit() {
        this.limitScope = OfferRules.LimitScope.GLOBAL;
        return this;
    }

    public OfferGroupBuilder resetPolicy(String policy) {
        this.resetPolicy = OfferRules.ResetPolicy.parse(policy);
        return this;
    }

    public OfferGroupBuilder neverReset() {
        this.resetPolicy = OfferRules.ResetPolicy.NEVER;
        return this;
    }

    public OfferGroupBuilder dailyReset() {
        this.resetPolicy = OfferRules.ResetPolicy.DAILY;
        return this;
    }

    public OfferGroupBuilder weeklyReset() {
        this.resetPolicy = OfferRules.ResetPolicy.WEEKLY;
        return this;
    }

    public OfferGroupBuilder monthlyReset() {
        this.resetPolicy = OfferRules.ResetPolicy.MONTHLY;
        return this;
    }

    public OfferGroupBuilder intervalReset(long seconds) {
        this.resetPolicy = OfferRules.ResetPolicy.INTERVAL;
        this.resetInterval = Math.max(1L, seconds);
        return this;
    }

    public OfferGroupBuilder mcDayReset(int days) {
        this.resetPolicy = OfferRules.ResetPolicy.MC_DAY;
        this.mcDayInterval = Math.max(1, days);
        return this;
    }

    public OfferGroupBuilder highlightColor(Color color) {
        if (color != null) {
            int argb = color.getArgbJS();
            this.highlightColor = (argb & 0xFF000000) == 0 ? (0xFF000000 | argb) : argb;
        }
        return this;
    }

    public OfferGroup build() {
        OfferRules.LimitScope effectiveScope = maxUses > 0
                ? (limitScope == OfferRules.LimitScope.NONE ? OfferRules.LimitScope.PLAYER : limitScope)
                : OfferRules.LimitScope.NONE;
        return new OfferGroup(
                id,
                displayName,
                description,
                maxUses,
                effectiveScope,
                resetPolicy,
                Math.max(0L, resetInterval),
                alignFixedWindow,
                Math.max(1, mcDayInterval),
                Math.max(0L, cooldown),
                highlightColor,
                sortOrder
        );
    }
}
