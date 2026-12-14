package com.gregtechceu.gtceu.integration.recipeviewer.jei;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.integration.recipeviewer.widgets.ItemConversionWidget;
import com.gregtechceu.gtceu.radiation.ItemConversions;

import net.minecraft.network.chat.Component;

import brachy.modularui.integration.jei.recipe.ModularUIJeiCategory;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.helpers.IJeiHelpers;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.registration.IRecipeRegistration;
import org.jetbrains.annotations.Nullable;

/** Items that become other items because of radiation or radioactive decay. */
public class ItemConversionJeiCategory extends ModularUIJeiCategory<ItemConversions.Page> {

    private static final RecipeType<ItemConversions.Page> IRRADIATION = createType(ItemConversions.IRRADIATION);
    private static final RecipeType<ItemConversions.Page> DECAY = createType(ItemConversions.DECAY);

    private final ItemConversions conversions;
    private final IDrawable icon;

    public ItemConversionJeiCategory(IJeiHelpers helpers, ItemConversions conversions) {
        super(page -> new ItemConversionWidget(conversions, page), ItemConversions.Page::getId);
        this.conversions = conversions;
        this.icon = helpers.getGuiHelper().createDrawableItemStack(conversions.getIcon());
    }

    private static RecipeType<ItemConversions.Page> createType(ItemConversions conversions) {
        return new RecipeType<>(GTCEu.id(conversions.getName()), ItemConversions.Page.class);
    }

    public static void registerRecipes(IRecipeRegistration registration) {
        registration.addRecipes(IRRADIATION, ItemConversions.IRRADIATION.getPages());
        registration.addRecipes(DECAY, ItemConversions.DECAY.getPages());
    }

    @Override
    public RecipeType<ItemConversions.Page> getRecipeType() {
        return conversions == ItemConversions.DECAY ? DECAY : IRRADIATION;
    }

    @Override
    public Component getTitle() {
        return conversions.getTitle();
    }

    @Override
    public @Nullable IDrawable getIcon() {
        return icon;
    }

    @Override
    public int getMaxWidth() {
        return ItemConversionWidget.WIDTH;
    }

    @Override
    public int getMaxHeight() {
        return ItemConversionWidget.HEIGHT;
    }

    @Override
    public void setupRecipeIngredients(IRecipeLayoutBuilder builder, ItemConversions.Page page, IFocusGroup focuses) {
        builder.addSlot(RecipeIngredientRole.INPUT).addIngredient(VanillaTypes.ITEM_STACK, page.input());
        builder.addSlot(RecipeIngredientRole.OUTPUT).addIngredient(VanillaTypes.ITEM_STACK,
                page.conversion().result());
    }
}
