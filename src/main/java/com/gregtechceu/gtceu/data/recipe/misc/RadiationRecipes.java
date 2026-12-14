package com.gregtechceu.gtceu.data.recipe.misc;

import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.data.chemical.material.stack.MaterialEntry;
import com.gregtechceu.gtceu.api.recipe.ingredient.FluidIngredient;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.machines.GTMultiMachines;
import com.gregtechceu.gtceu.config.ConfigHolder;
import com.gregtechceu.gtceu.data.recipe.CustomTags;
import com.gregtechceu.gtceu.data.recipe.VanillaRecipeHelper;
import com.gregtechceu.gtceu.radiation.RadiationContent;
import com.gregtechceu.gtceu.radiation.reactor.FastReactorMachine;

import net.minecraft.data.recipes.FinishedRecipe;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.common.Tags;
import net.minecraftforge.fluids.FluidStack;

import com.tterrag.registrate.util.entry.ItemEntry;

import java.util.List;
import java.util.function.Consumer;

import static com.gregtechceu.gtceu.api.GTValues.*;
import static com.gregtechceu.gtceu.api.data.tag.TagPrefix.*;
import static com.gregtechceu.gtceu.common.data.GTMaterials.*;
import static com.gregtechceu.gtceu.common.data.GTRecipeTypes.*;

public class RadiationRecipes {

    private RadiationRecipes() {}

    public static void init(Consumer<FinishedRecipe> provider) {
        VanillaRecipeHelper.addShapedRecipe(provider, true, "geiger_counter",
                RadiationContent.GEIGER_COUNTER.asStack(),
                " GS", "PCP", "PBP",
                'G', GTItems.GLASS_TUBE.asStack(),
                'S', GTItems.SENSOR_LV.asStack(),
                'P', new MaterialEntry(plate, Steel),
                'C', CustomTags.LV_CIRCUITS,
                'B', CustomTags.LV_BATTERIES);

        Material[] materials = { Steel, Aluminium, StainlessSteel, Titanium, TungstenSteel };
        for (int i = 0; i < materials.length; i++) {
            var container = RadiationContent.SHIELDED_CONTAINERS.get(i);
            VanillaRecipeHelper.addShapedRecipe(provider, true, container.getId().getPath(), container.asStack(),
                    "PLP", "LCL", "PLP",
                    'P', new MaterialEntry(plate, materials[i]),
                    'L', new MaterialEntry(plate, Lead),
                    'C', Tags.Items.CHESTS_WOODEN);
        }

        // thermocouples are made of copper and a copper-nickel alloy
        VanillaRecipeHelper.addShapedRecipe(provider, true, "rtg", GTMachines.RTG.asStack(),
                "LWL", "CMC", "LNL",
                'L', new MaterialEntry(plate, Lead),
                'W', new MaterialEntry(wireGtDouble, Copper),
                'N', new MaterialEntry(wireGtDouble, Cupronickel),
                'C', CustomTags.HV_CIRCUITS,
                'M', GTMachines.HULL[HV].asStack());

        ASSEMBLER_RECIPES.recipeBuilder("empty_rtg_capsule")
                .inputItems(plate, StainlessSteel, 2)
                .inputItems(plate, Lead, 2)
                .circuitMeta(3) // otherwise longer recipes with the same items cannot be found
                .outputItems(RadiationContent.EMPTY_CAPSULE)
                .duration(200).EUt(VA[HV]).save(provider);

        addCapsule(provider, Plutonium241, RadiationContent.PLUTONIUM_241_CAPSULE);
        addCapsule(provider, Americium, RadiationContent.AMERICIUM_CAPSULE);
        addCapsule(provider, Plutonium239, RadiationContent.PLUTONIUM_CAPSULE);
        addCapsule(provider, Strontium, RadiationContent.STRONTIUM_CAPSULE);

        addReactor(provider);
        addHeatExchanger(provider);
    }

    private static void addHeatExchanger(Consumer<FinishedRecipe> provider) {
        VanillaRecipeHelper.addShapedRecipe(provider, true, "heat_exchanger", GTMultiMachines.HEAT_EXCHANGER.asStack(),
                "PCP", "UMU", "PCP",
                'P', new MaterialEntry(pipeLargeFluid, StainlessSteel),
                'C', CustomTags.HV_CIRCUITS,
                'U', GTItems.ELECTRIC_PUMP_HV.asStack(),
                'M', GTBlocks.CASING_STAINLESS_CLEAN.asStack());

        // 2 mB of steam are 1 EU
        int sodiumSteam = 500 * FastReactorMachine.HEAT_PER_SODIUM * 2;
        HEAT_EXCHANGER_RECIPES.recipeBuilder("radioactive_sodium")
                .inputFluids(RadioactiveSodium.getFluid(500))
                .inputFluids(boilingWater(sodiumSteam))
                .outputFluids(Sodium.getFluid(500))
                .outputFluids(Steam.getFluid(sodiumSteam))
                .duration(5).save(provider);
        // a bit more than in small boilers, which get at most 13 500 mB out of it
        int lavaSteam = 15_000;
        HEAT_EXCHANGER_RECIPES.recipeBuilder("lava")
                .inputFluids(new FluidStack(Fluids.LAVA, 100))
                .inputFluids(boilingWater(lavaSteam))
                .chancedOutput(new ItemStack(Blocks.OBSIDIAN), 1_000)
                .outputFluids(Steam.getFluid(lavaSteam))
                .duration(5).save(provider);
    }

    /** Also the distilled water that large turbines give back, then the same water can be used again and again. */
    private static FluidIngredient boilingWater(int steam) {
        return FluidIngredient.of(List.of(Fluids.WATER, DistilledWater.getFluid()),
                Mth.positiveCeilDiv(steam, ConfigHolder.INSTANCE.machines.largeBoilers.steamPerWater), null);
    }

    private static void addReactor(Consumer<FinishedRecipe> provider) {
        ASSEMBLER_RECIPES.recipeBuilder("reactor_casing")
                .inputItems(plate, TungstenSteel, 4)
                .inputItems(plate, Lead, 4)
                .inputItems(frameGt, Titanium)
                .outputItems(GTBlocks.CASING_REACTOR.asStack(2))
                .duration(100).EUt(VA[IV]).save(provider);
        ASSEMBLER_RECIPES.recipeBuilder("water_reactor_casing")
                .inputItems(plate, StainlessSteel, 4)
                .inputItems(plate, Lead, 4)
                .inputItems(frameGt, Titanium)
                .outputItems(GTBlocks.CASING_WATER_REACTOR.asStack(2))
                .duration(100).EUt(VA[EV]).save(provider);
        ASSEMBLER_RECIPES.recipeBuilder("water_reactor_core")
                .inputItems(pipeSmallFluid, StainlessSteel, 4)
                .inputItems(rodLong, Titanium, 4)
                .inputItems(frameGt, StainlessSteel)
                .outputItems(GTBlocks.WATER_REACTOR_CORE)
                .duration(100).EUt(VA[EV]).save(provider);
        ASSEMBLER_RECIPES.recipeBuilder("control_rod_drive")
                .inputItems(GTItems.ELECTRIC_MOTOR_HV)
                .inputItems(GTItems.ELECTRIC_PISTON_HV)
                .inputItems(rodLong, StainlessSteel, 4)
                .inputItems(dust, Boron, 4)
                .outputItems(GTBlocks.CONTROL_ROD_DRIVE)
                .duration(200).EUt(VA[EV]).save(provider);
        ASSEMBLER_RECIPES.recipeBuilder("reactor_plug")
                .inputItems(plate, TungstenSteel, 4)
                .inputItems(plate, Lead, 4)
                .inputItems(GTItems.ELECTRIC_MOTOR_EV)
                .outputItems(GTBlocks.REACTOR_PLUG)
                .duration(200).EUt(VA[IV]).save(provider);
        VanillaRecipeHelper.addShapedRecipe(provider, true, "water_reactor", GTMultiMachines.WATER_REACTOR.asStack(),
                "CSC", "PMP", "CRC",
                'C', CustomTags.EV_CIRCUITS,
                'S', GTItems.SENSOR_EV.asStack(),
                'P', GTItems.ELECTRIC_PUMP_EV.asStack(),
                'R', GTItems.ROBOT_ARM_EV.asStack(),
                'M', GTMachines.HULL[EV].asStack());
        VanillaRecipeHelper.addShapedRecipe(provider, true, "fast_reactor", GTMultiMachines.FAST_REACTOR.asStack(),
                "CSC", "PMP", "CRC",
                'C', CustomTags.IV_CIRCUITS,
                'S', GTItems.SENSOR_IV.asStack(),
                'P', GTItems.ELECTRIC_PUMP_IV.asStack(),
                'R', GTItems.ROBOT_ARM_IV.asStack(),
                'M', GTMachines.HULL[IV].asStack());

        ASSEMBLER_RECIPES.recipeBuilder("empty_assembly")
                .inputItems(rodLong, StainlessSteel, 4)
                .inputItems(plate, StainlessSteel, 2)
                .circuitMeta(3) // otherwise longer recipes with the same items cannot be found
                .outputItems(RadiationContent.EMPTY_ASSEMBLY)
                .duration(200).EUt(VA[HV]).save(provider);
        ASSEMBLER_RECIPES.recipeBuilder("sodium_channel")
                .inputItems(RadiationContent.EMPTY_ASSEMBLY)
                .inputItems(pipeSmallFluid, StainlessSteel, 4)
                .outputItems(RadiationContent.SODIUM_CHANNEL)
                .duration(200).EUt(VA[HV]).save(provider);
        ASSEMBLER_RECIPES.recipeBuilder("reflector_assembly")
                .inputItems(RadiationContent.EMPTY_ASSEMBLY)
                .inputItems(block, Steel)
                .outputItems(RadiationContent.REFLECTOR_ASSEMBLY)
                .duration(200).EUt(VA[HV]).save(provider);

        addAssembly(provider, Uranium235, RadiationContent.URANIUM_235_ASSEMBLY);
        addAssembly(provider, Plutonium239, RadiationContent.PLUTONIUM_ASSEMBLY);
        addAssembly(provider, Uranium238, RadiationContent.URANIUM_238_ASSEMBLY);
        addAssembly(provider, Boron, RadiationContent.ABSORBER_ASSEMBLY);
        addAssembly(provider, Graphite, RadiationContent.GRAPHITE_ASSEMBLY);

        ASSEMBLER_RECIPES.recipeBuilder("enriched_uranium_assembly")
                .inputItems(RadiationContent.EMPTY_ASSEMBLY)
                .inputItems(dust, Uranium235)
                .inputItems(dust, Uranium238, 7)
                .outputItems(RadiationContent.ENRICHED_URANIUM_ASSEMBLY)
                .duration(400).EUt(VA[HV]).save(provider);
        ASSEMBLER_RECIPES.recipeBuilder("water_channel")
                .inputItems(RadiationContent.EMPTY_ASSEMBLY)
                .inputItems(pipeSmallFluid, Steel, 4)
                .outputItems(RadiationContent.WATER_CHANNEL)
                .duration(200).EUt(VA[HV]).save(provider);
        CENTRIFUGE_RECIPES.recipeBuilder("spent_uranium_assembly")
                .inputItems(RadiationContent.SPENT_URANIUM_ASSEMBLY)
                .outputItems(RadiationContent.EMPTY_ASSEMBLY)
                .outputItems(dust, Plutonium239)
                .outputItems(dust, Uranium238, 6)
                .chancedOutput(dust, Strontium, 2500)
                .duration(1200).EUt(VA[HV]).save(provider);

        // together, one spent and one bred assembly have the plutonium for a new one
        CENTRIFUGE_RECIPES.recipeBuilder("spent_assembly")
                .inputItems(RadiationContent.SPENT_ASSEMBLY)
                .outputItems(RadiationContent.EMPTY_ASSEMBLY)
                .outputItems(dust, Plutonium239, 2)
                .outputItems(dust, Uranium238, 3)
                .chancedOutput(dust, Strontium, 5000)
                .duration(1200).EUt(VA[EV]).save(provider);
        CENTRIFUGE_RECIPES.recipeBuilder("bred_assembly")
                .inputItems(RadiationContent.BRED_ASSEMBLY)
                .outputItems(RadiationContent.EMPTY_ASSEMBLY)
                .outputItems(dust, Plutonium239, 6)
                .outputItems(dust, Uranium238, 2)
                .duration(1200).EUt(VA[EV]).save(provider);
    }

    private static void addAssembly(Consumer<FinishedRecipe> provider, Material material,
                                    ItemEntry<? extends Item> assembly) {
        CANNER_RECIPES.recipeBuilder(assembly.getId().getPath())
                .inputItems(RadiationContent.EMPTY_ASSEMBLY)
                .inputItems(dust, material, 8)
                .outputItems(assembly)
                .duration(400).EUt(VA[HV]).save(provider);
    }

    private static void addCapsule(Consumer<FinishedRecipe> provider, Material isotope, ItemEntry<Item> capsule) {
        CANNER_RECIPES.recipeBuilder(capsule.getId().getPath())
                .inputItems(RadiationContent.EMPTY_CAPSULE)
                .inputItems(dust, isotope)
                .outputItems(capsule)
                .duration(200).EUt(VA[MV]).save(provider);
    }
}
