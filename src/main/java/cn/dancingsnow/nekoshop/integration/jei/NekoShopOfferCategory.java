package cn.dancingsnow.nekoshop.integration.jei;

import cn.dancingsnow.nekoshop.NekoShop;
import cn.dancingsnow.nekoshop.data.ItemRequirement;
import cn.dancingsnow.nekoshop.data.ShopOffer;
import cn.dancingsnow.nekoshop.integration.xei.ShopOfferXeiWidget;
import cn.dancingsnow.nekoshop.registry.ModItems;
import com.lowdragmc.lowdraglib.jei.ModularUIRecipeCategory;
import com.lowdragmc.lowdraglib.jei.ModularWrapper;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.List;

public final class NekoShopOfferCategory extends ModularUIRecipeCategory<ShopOffer> {
    public static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath(NekoShop.MOD_ID, "shop_offers");
    public static final RecipeType<ShopOffer> RECIPE_TYPE = RecipeType.create(NekoShop.MOD_ID, "shop_offers", ShopOffer.class);

    public static final int WIDTH = ShopOfferXeiWidget.WIDTH;
    public static final int HEIGHT = ShopOfferXeiWidget.HEIGHT;

    private final IDrawable background;
    private final IDrawable icon;

    public NekoShopOfferCategory(IGuiHelper guiHelper) {
        super(offer -> new ModularWrapper<>(new ShopOfferXeiWidget(offer)));
        this.background = guiHelper.createBlankDrawable(WIDTH, HEIGHT);
        this.icon = guiHelper.createDrawableIngredient(VanillaTypes.ITEM_STACK, new ItemStack(ModItems.SHOP_TERMINAL.get()));
    }

    @Override
    public RecipeType<ShopOffer> getRecipeType() {
        return RECIPE_TYPE;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("nekoshop.jei.category_title");
    }

    @Override
    @SuppressWarnings("removal")
    public IDrawable getBackground() {
        return background;
    }

    @Override
    public int getWidth() {
        return WIDTH;
    }

    @Override
    public int getHeight() {
        return HEIGHT;
    }

    @Override
    public boolean needsRecipeBorder() {
        return false;
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public @Nullable ResourceLocation getRegistryName(ShopOffer recipe) {
        return recipe.id();
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, ShopOffer offer, IFocusGroup focuses) {
        super.setRecipe(builder, offer, focuses);

        // Keep overflow inputs/outputs beyond visible slots searchable with R / U in JEI
        List<ItemRequirement> inputs = offer.itemInputs();
        for (int i = ShopOfferXeiWidget.MAX_SLOTS_PER_SIDE; i < inputs.size(); i++) {
            builder.addInvisibleIngredients(RecipeIngredientRole.INPUT).addIngredients(inputs.get(i).ingredient());
        }
        List<ShopOffer.ItemReward> outputs = offer.itemOutputs();
        for (int i = ShopOfferXeiWidget.MAX_SLOTS_PER_SIDE; i < outputs.size(); i++) {
            builder.addInvisibleIngredients(RecipeIngredientRole.OUTPUT).addItemStack(outputs.get(i).getDisplayStack());
        }
    }
}
