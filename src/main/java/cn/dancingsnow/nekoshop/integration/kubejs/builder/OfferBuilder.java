package cn.dancingsnow.nekoshop.integration.kubejs.builder;

import cn.dancingsnow.nekoshop.integration.kubejs.wrapper.CategoryRef;
import cn.dancingsnow.nekoshop.integration.kubejs.wrapper.GroupRef;
import cn.dancingsnow.nekoshop.integration.kubejs.wrapper.ShopText;
import cn.dancingsnow.nekoshop.data.ItemRequirement;
import cn.dancingsnow.nekoshop.data.OfferRules;
import cn.dancingsnow.nekoshop.data.ShopOffer;
import cn.dancingsnow.nekoshop.data.ShopTextUtil;
import dev.latvian.mods.kubejs.item.InputItem;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

@Setter
@Accessors(chain = true, fluent = true)
public class OfferBuilder {
    @Getter
    @Setter(AccessLevel.NONE)
    private final ResourceLocation id;

    @Getter
    @Setter(AccessLevel.NONE)
    private ResourceLocation categoryId = ResourceLocation.fromNamespaceAndPath("nekoshop", "general");

    @Nullable
    @Getter
    @Setter(AccessLevel.NONE)
    private ResourceLocation groupId = null;

    @Setter(AccessLevel.NONE)
    private Component displayName = Component.empty();

    @Setter(AccessLevel.NONE)
    private Component description = Component.empty();

    @Nullable
    private String type = null;

    private long costCurrency = 0L;

    @Setter(AccessLevel.NONE)
    private final List<ItemRequirement> itemInputs = new ArrayList<>();

    private long rewardCurrency = 0L;

    @Setter(AccessLevel.NONE)
    private final List<ShopOffer.ItemReward> itemOutputs = new ArrayList<>();

    // Rules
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
    private OfferRules.AccountPolicy accountPolicy = OfferRules.AccountPolicy.ANY;

    @Setter(AccessLevel.NONE)
    private OfferRules.PriceScaling priceScaling = OfferRules.PriceScaling.NONE;

    @Nullable
    @Setter(AccessLevel.NONE)
    private ResourceLocation requiredAdvancement = null;

    private int minPermissionLevel = 0;

    @Setter(AccessLevel.NONE)
    private final List<ResourceLocation> allowedDimensions = new ArrayList<>();

    private boolean requireUnlock = false;

    @Nullable
    @Setter(AccessLevel.NONE)
    private ResourceLocation unlockKey = null;

    @Setter(AccessLevel.NONE)
    private Component lockHint = Component.empty();

    @Nullable
    @Setter(AccessLevel.NONE)
    private String requiredFtbQuest = null;

    private boolean hideWhenLocked = false;
    private boolean hideWhenSoldOut = false;
    private boolean allowBulk = true;
    private int maxPerTransaction = 64;
    private boolean dropOverflow = false;

    private int sortOrder = 0;
    private boolean enabled = true;

    public OfferBuilder(ResourceLocation id) {
        this.id = id;
    }

    public String defaultNameKey() {
        return ShopTextUtil.autoTranslationKey(id, "offer", null);
    }

    public String defaultDescriptionKey() {
        return ShopTextUtil.autoTranslationKey(id, "offer", "desc");
    }

    public String defaultLockHintKey() {
        return ShopTextUtil.autoTranslationKey(id, "offer", "lock_hint");
    }

    // ==================== CATEGORY & GROUP ====================

    public OfferBuilder category(CategoryRef ref) {
        if (ref != null && ref.id() != null) {
            this.categoryId = ref.id();
        }
        return this;
    }

    public OfferBuilder group(@Nullable GroupRef ref) {
        this.groupId = (ref == null) ? null : ref.id();
        return this;
    }

    // ==================== TEXT (COMPONENT + AUTO TRANSLATION KEY + FALLBACK) ====================

    public OfferBuilder name(ShopText text) {
        this.displayName = text == null ? Component.empty() : text.resolve(defaultNameKey());
        return this;
    }

    public OfferBuilder name(String translationKey, String fallback) {
        this.displayName = Component.translatableWithFallback(translationKey, fallback);
        return this;
    }

    public OfferBuilder description(ShopText text) {
        this.description = text == null ? Component.empty() : text.resolve(defaultDescriptionKey());
        return this;
    }

    public OfferBuilder description(String translationKey, String fallback) {
        this.description = Component.translatableWithFallback(translationKey, fallback);
        return this;
    }

    public OfferBuilder lockHint(ShopText text) {
        this.lockHint = text == null ? Component.empty() : text.resolve(defaultLockHintKey());
        return this;
    }

    public OfferBuilder lockHint(String translationKey, String fallback) {
        this.lockHint = Component.translatableWithFallback(translationKey, fallback);
        return this;
    }

    // ==================== INPUTS & OUTPUTS ====================

    public OfferBuilder currencyInput(long amount) {
        this.costCurrency = Math.max(0L, amount);
        return this;
    }

    public OfferBuilder costItem(InputItem input) {
        if (input != null && !input.isEmpty()) {
            this.itemInputs.add(ItemRequirement.of(input.ingredient, Math.max(1, input.count)));
        }
        return this;
    }

    public OfferBuilder costItem(ItemStack stack, boolean strictNbt) {
        if (stack != null && !stack.isEmpty()) {
            ResourceLocation key = ForgeRegistries.ITEMS.getKey(stack.getItem());
            if (key != null) {
                CompoundTag nbt = stack.hasTag() ? stack.getTag().copy() : null;
                this.itemInputs.add(ItemRequirement.ofItem(key, Math.max(1, stack.getCount()), nbt, strictNbt));
            }
        }
        return this;
    }

    public OfferBuilder costIngredient(Ingredient ingredient, int count) {
        if (ingredient != null && !ingredient.isEmpty()) {
            this.itemInputs.add(ItemRequirement.of(ingredient, Math.max(1, count)));
        }
        return this;
    }

    public OfferBuilder costTag(String tagId, int count) {
        if (tagId != null && !tagId.isBlank()) {
            String raw = tagId.trim();
            if (raw.startsWith("#")) {
                raw = raw.substring(1);
            }
            ResourceLocation parsed = ResourceLocation.tryParse(raw);
            if (parsed != null) {
                this.itemInputs.add(ItemRequirement.ofTag(parsed, Math.max(1, count)));
            }
        }
        return this;
    }

    public OfferBuilder currencyOutput(long amount) {
        this.rewardCurrency = Math.max(0L, amount);
        return this;
    }

    public OfferBuilder rewardItem(ItemStack stack) {
        if (stack != null && !stack.isEmpty()) {
            ResourceLocation key = ForgeRegistries.ITEMS.getKey(stack.getItem());
            if (key != null) {
                CompoundTag nbt = stack.hasTag() ? stack.getTag().copy() : null;
                this.itemOutputs.add(new ShopOffer.ItemReward(key, Math.max(1, stack.getCount()), nbt));
            }
        }
        return this;
    }

    public OfferBuilder outputItem(ItemStack stack) {
        return rewardItem(stack);
    }

    // ==================== RULES ====================

    public OfferBuilder maxUses(int maxUses) {
        this.maxUses = Math.max(0, maxUses);
        if (this.maxUses > 0 && this.limitScope == OfferRules.LimitScope.NONE) {
            this.limitScope = OfferRules.LimitScope.PLAYER;
        }
        return this;
    }

    public OfferBuilder limitScope(String scope) {
        this.limitScope = OfferRules.LimitScope.parse(scope);
        return this;
    }

    public OfferBuilder playerLimit() {
        this.limitScope = OfferRules.LimitScope.PLAYER;
        return this;
    }

    public OfferBuilder teamLimit() {
        this.limitScope = OfferRules.LimitScope.TEAM;
        return this;
    }

    public OfferBuilder globalLimit() {
        this.limitScope = OfferRules.LimitScope.GLOBAL;
        return this;
    }

    public OfferBuilder resetPolicy(String policy) {
        this.resetPolicy = OfferRules.ResetPolicy.parse(policy);
        return this;
    }

    public OfferBuilder neverReset() {
        this.resetPolicy = OfferRules.ResetPolicy.NEVER;
        return this;
    }

    public OfferBuilder dailyReset() {
        this.resetPolicy = OfferRules.ResetPolicy.DAILY;
        return this;
    }

    public OfferBuilder weeklyReset() {
        this.resetPolicy = OfferRules.ResetPolicy.WEEKLY;
        return this;
    }

    public OfferBuilder monthlyReset() {
        this.resetPolicy = OfferRules.ResetPolicy.MONTHLY;
        return this;
    }

    public OfferBuilder intervalReset(long seconds) {
        this.resetPolicy = OfferRules.ResetPolicy.INTERVAL;
        this.resetInterval = Math.max(1L, seconds);
        return this;
    }

    public OfferBuilder mcDayReset(int days) {
        this.resetPolicy = OfferRules.ResetPolicy.MC_DAY;
        this.mcDayInterval = Math.max(1, days);
        return this;
    }

    public OfferBuilder accountPolicy(String policy) {
        this.accountPolicy = OfferRules.AccountPolicy.parse(policy);
        return this;
    }

    public OfferBuilder personalOnly() {
        this.accountPolicy = OfferRules.AccountPolicy.PERSONAL_ONLY;
        return this;
    }

    public OfferBuilder teamOnly() {
        this.accountPolicy = OfferRules.AccountPolicy.TEAM_ONLY;
        return this;
    }

    public OfferBuilder priceScaling(String mode, double step, double maxMultiplier) {
        this.priceScaling = new OfferRules.PriceScaling(OfferRules.ScalingMode.parse(mode), step, maxMultiplier);
        return this;
    }

    public OfferBuilder linearScaling(double step, double maxMultiplier) {
        this.priceScaling = new OfferRules.PriceScaling(OfferRules.ScalingMode.LINEAR, step, maxMultiplier);
        return this;
    }

    public OfferBuilder multiplicativeScaling(double step, double maxMultiplier) {
        this.priceScaling = new OfferRules.PriceScaling(OfferRules.ScalingMode.MULTIPLICATIVE, step, maxMultiplier);
        return this;
    }

    public OfferBuilder requiredAdvancement(@Nullable String advancementId) {
        this.requiredAdvancement = (advancementId == null || advancementId.isBlank())
                ? null
                : ResourceLocation.tryParse(advancementId.trim());
        return this;
    }

    public OfferBuilder allowedDimension(String dimensionId) {
        ResourceLocation parsed = ResourceLocation.tryParse(dimensionId);
        if (parsed != null && !this.allowedDimensions.contains(parsed)) {
            this.allowedDimensions.add(parsed);
        }
        return this;
    }

    public OfferBuilder allowedDimensions(String... dimensionIds) {
        if (dimensionIds != null) {
            for (String dim : dimensionIds) {
                allowedDimension(dim);
            }
        }
        return this;
    }

    public OfferBuilder requireUnlock() {
        this.requireUnlock = true;
        return this;
    }

    public OfferBuilder unlockKey(@Nullable String key) {
        if (key == null || key.isBlank()) {
            this.unlockKey = null;
        } else {
            this.unlockKey = parseResource(key, "kubejs");
            this.requireUnlock = true;
        }
        return this;
    }

    public OfferBuilder requiredFtbQuest(@Nullable String questHexId) {
        this.requiredFtbQuest = (questHexId == null || questHexId.isBlank()) ? null : questHexId.trim();
        return this;
    }

    public ShopOffer build() {
        OfferRules.LimitScope effectiveScope = maxUses > 0
                ? (limitScope == OfferRules.LimitScope.NONE ? OfferRules.LimitScope.PLAYER : limitScope)
                : OfferRules.LimitScope.NONE;
        OfferRules rules = new OfferRules(
                maxUses,
                effectiveScope,
                resetPolicy,
                Math.max(0L, resetInterval),
                alignFixedWindow,
                Math.max(1, mcDayInterval),
                Math.max(0L, cooldown),
                accountPolicy,
                priceScaling,
                requiredAdvancement,
                Math.max(0, minPermissionLevel),
                List.copyOf(allowedDimensions),
                requireUnlock,
                unlockKey,
                lockHint,
                requiredFtbQuest,
                hideWhenLocked,
                hideWhenSoldOut,
                allowBulk,
                Math.max(1, maxPerTransaction),
                dropOverflow
        );
        long curIn = Math.max(0L, costCurrency);
        long curOut = Math.max(0L, rewardCurrency);
        ShopOffer.OfferType resolvedType = ShopOffer.OfferType.parse(
                type, curIn, itemInputs, curOut, itemOutputs
        );
        return new ShopOffer(
                id,
                categoryId,
                groupId,
                displayName,
                description,
                resolvedType,
                curIn,
                List.copyOf(itemInputs),
                curOut,
                List.copyOf(itemOutputs),
                rules,
                sortOrder,
                enabled
        );
    }

    @Nullable
    public static ResourceLocation parseResource(String raw, String defaultNamespace) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.indexOf(':') >= 0) {
            return ResourceLocation.tryParse(trimmed);
        }
        return ResourceLocation.tryParse(defaultNamespace + ":" + trimmed);
    }
}
