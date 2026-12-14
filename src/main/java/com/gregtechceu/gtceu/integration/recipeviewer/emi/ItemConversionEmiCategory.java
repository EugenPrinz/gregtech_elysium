package com.gregtechceu.gtceu.integration.recipeviewer.emi;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.integration.recipeviewer.widgets.ItemConversionWidget;
import com.gregtechceu.gtceu.radiation.ItemConversions;

import net.minecraft.network.chat.Component;

import brachy.modularui.integration.emi.recipe.ModularUIEmiRecipe;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/** Items that become other items because of radiation or radioactive decay. */
public class ItemConversionEmiCategory extends EmiRecipeCategory {

    public static final ItemConversionEmiCategory IRRADIATION = new ItemConversionEmiCategory(
            ItemConversions.IRRADIATION);
    public static final ItemConversionEmiCategory DECAY = new ItemConversionEmiCategory(ItemConversions.DECAY);

    private final ItemConversions conversions;

    private ItemConversionEmiCategory(ItemConversions conversions) {
        super(GTCEu.id(conversions.getName()), EmiStack.of(conversions.getIcon()));
        this.conversions = conversions;
    }

    public void register(EmiRegistry registry) {
        registry.addCategory(this);
        for (ItemConversions.Page page : conversions.getPages()) {
            registry.addRecipe(new Recipe(page));
        }
    }

    @Override
    public Component getName() {
        return conversions.getTitle();
    }

    private class Recipe extends ModularUIEmiRecipe {

        private final ItemConversions.Page page;

        private Recipe(ItemConversions.Page page) {
            super(page.getId().withPrefix("/"), () -> new ItemConversionWidget(conversions, page));
            this.page = page;
            calculateSize();
        }

        @Override
        public EmiRecipeCategory getCategory() {
            return ItemConversionEmiCategory.this;
        }

        @Override
        public List<EmiIngredient> getInputs() {
            return List.of(EmiStack.of(page.input()));
        }

        @Override
        public @NotNull List<EmiStack> getOutputs() {
            return List.of(EmiStack.of(page.conversion().result()));
        }
    }
}
