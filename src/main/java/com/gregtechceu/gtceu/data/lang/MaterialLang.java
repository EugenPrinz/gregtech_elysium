package com.gregtechceu.gtceu.data.lang;

import com.gregtechceu.gtceu.api.registry.registrate.provider.GTLangProvider;

public class MaterialLang {

    public static void init(GTLangProvider provider) {
        generateCustomMaterialNames(provider);
        generateFluidKeys(provider);

        // Cauldron Washing
        provider.add("tooltip.gtceu.purify_impure_dust", "Right click a Cauldron to get clean Dust");
        provider.add("tooltip.gtceu.purify_crushed_ore", "Right click a Cauldron to get Purified Ore");
    }

    private static void generateCustomMaterialNames(GTLangProvider provider) {
        provider.add("item.gtceu.nether_quartz_netherrack", "Nether Quartz Ore");
    }

    private static void generateFluidKeys(GTLangProvider provider) {
        // Fluid Types
        provider.add("material.gtceu.fluid_type.liquid_generic", "Liquid %s");

        provider.add("material.gtceu.fluid_type.generic", "%s");

        provider.add("material.gtceu.fluid_type.gas_generic", "%s Gas");
        provider.add("material.gtceu.fluid_type.gas_vapor", "%s Vapor");
        provider.add("material.gtceu.fluid_type.plasma", "%s Plasma");
        provider.add("material.gtceu.fluid_type.molten", "Molten %s");

        // Fluid Tooltips
        provider.add("material.gtceu.fluid_state.gas", "State: Gaseous");
        provider.add("material.gtceu.fluid_state.liquid", "State: Liquid");
        provider.add("material.gtceu.fluid_state.plasma", "State: Plasma");
        provider.add("material.gtceu.fluid_property.temperature", "Temperature: %s");
        provider.add("material.gtceu.fluid_property.pressure", "Pressure: %s bar");
        provider.add("gtceu.steam_grade.tooltip", "§6Steam: §f%s, %s bar");
        provider.add("gtceu.steam_grade.exhaust",
                "§6Exhaust: §f%s bar, can be collected with a pipe or a machine at the vent");
        provider.add("gtceu.steam_grade.low", "low pressure steam");
        provider.add("gtceu.steam_grade.high", "high pressure steam");
        provider.add("gtceu.steam_grade.superheated", "superheated steam");
        provider.add("material.gtceu.fluid_property.cryogenic", "Cryogenic! Handle with care!");
        provider.add("material.gtceu.fluid_property.acid", "Acidic! Handle with care!");
        provider.add("material.gtceu.fluid_requires_metal_freezing", "Requires metal freezing");
    }
}
