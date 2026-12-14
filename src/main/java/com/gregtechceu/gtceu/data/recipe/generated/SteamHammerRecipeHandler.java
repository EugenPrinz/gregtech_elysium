package com.gregtechceu.gtceu.data.recipe.generated;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.data.chemical.material.info.MaterialFlags;
import com.gregtechceu.gtceu.api.data.chemical.material.properties.PropertyKey;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.common.machine.multiblock.steam.SteamHammerMachine;

import net.minecraft.data.recipes.FinishedRecipe;

import org.jetbrains.annotations.NotNull;

import java.util.function.Consumer;

import static com.gregtechceu.gtceu.api.data.tag.TagPrefix.*;
import static com.gregtechceu.gtceu.common.data.GTRecipeTypes.STEAM_HAMMER_RECIPES;

/**
 * Forging in batches without any loss of metal.
 */
public final class SteamHammerRecipeHandler {

    /** Metals which need more heat than this are too hard for a steam hammer, steel is the limit */
    private static final int MAX_BLAST_TEMPERATURE = 1000;
    /** Steam for thin and for thick work, in mB per blow */
    private static final int LIGHT_BLOW = 500, HEAVY_BLOW = 1500;

    public static void run(@NotNull Consumer<FinishedRecipe> provider, @NotNull Material material) {
        if (!material.hasProperty(PropertyKey.INGOT) || !material.hasFlag(MaterialFlags.GENERATE_PLATE) ||
                material.hasFlag(MaterialFlags.NO_SMASHING) || material.hasFlag(MaterialFlags.NO_WORKING)) {
            return;
        }
        if (material.hasProperty(PropertyKey.BLAST) &&
                material.getProperty(PropertyKey.BLAST).getBlastTemperature() > MAX_BLAST_TEMPERATURE) {
            return;
        }
        forge(provider, material, ingot, 8, plate, 8, 2, LIGHT_BLOW);
        forge(provider, material, plate, 8, plateDouble, 4, 3, HEAVY_BLOW);
        forge(provider, material, plateDouble, 9, plateDense, 2, 5, HEAVY_BLOW);
        forge(provider, material, rod, 8, rodLong, 4, 2, LIGHT_BLOW);
    }

    private static void forge(Consumer<FinishedRecipe> provider, Material material, TagPrefix from, int inputAmount,
                              TagPrefix to, int outputAmount, int blows, int steamPerBlow) {
        if (ChemicalHelper.get(from, material).isEmpty() || ChemicalHelper.get(to, material).isEmpty()) return;
        STEAM_HAMMER_RECIPES.recipeBuilder(GTCEu.id("forge_" + material.getName() + "_to_" + to.name))
                .inputItems(from, material, inputAmount)
                .outputItems(to, material, outputAmount)
                .duration(blows * SteamHammerMachine.BLOW_TICKS)
                .addData(SteamHammerMachine.BLOWS, blows)
                .addData(SteamHammerMachine.STEAM_PER_BLOW, steamPerBlow)
                .save(provider);
    }

    private SteamHammerRecipeHandler() {}
}
