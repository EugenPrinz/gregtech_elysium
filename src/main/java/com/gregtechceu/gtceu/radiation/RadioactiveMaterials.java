package com.gregtechceu.gtceu.radiation;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.radiation.reactor.ReactorAssembly;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemStack;

import com.google.gson.JsonElement;

import java.util.Map;

/**
 * The radiation of materials: mSv/h at 1 block from one ingot's worth of the material.
 * <p>
 * Loaded from {@code data/<namespace>/radiation/materials/*.json}: {@code { "values": { "gtceu:uranium_235": 1 } }}.
 */
public class RadioactiveMaterials extends RadiationValuesLoader {

    // also read by the render thread of the client, so it's always replaced as a whole
    private static volatile Map<ResourceLocation, Double> strengths = Map.of();

    public RadioactiveMaterials() {
        super("radiation/materials");
    }

    public static double getStrength(Material material) {
        return strengths.getOrDefault(material.getResourceLocation(), 0.0);
    }

    /**
     * @return the radiation of the whole stack, depends on how much material its items have. Also works for the capsules
     *         of {@link RtgFuel}, the assemblies of reactors, and everything with a radioactive fluid inside.
     */
    public static double getStrength(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        if (stack.getItem() instanceof ShieldedContainerItem container) {
            return RadiationContainers.getTransmission(stack) *
                    container.getContents(stack).stream().mapToDouble(RadioactiveMaterials::getStrength).sum();
        }
        double special = RtgFuel.getStrength(stack) + ReactorAssembly.getStrength(stack);
        if (special > 0) return special;
        var entry = ChemicalHelper.getMaterialEntry(stack.getItem());
        if (entry == null) return RadioactiveFluids.getStrength(stack);
        double strength = getStrength(entry.material());
        if (strength == 0) return 0;
        return strength * entry.tagPrefix().getMaterialAmount(entry.material()) / GTValues.M * stack.getCount();
    }

    /**
     * @return whether the radiation module handles this material, instead of the old carcinogen hazard
     */
    public static boolean replacesHazard(Material material) {
        return RadiationModule.isEnabled() && getStrength(material) > 0;
    }

    static Map<ResourceLocation, Double> getStrengths() {
        return strengths;
    }

    static void setStrengths(Map<ResourceLocation, Double> newStrengths) {
        strengths = Map.copyOf(newStrengths);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager resourceManager,
                         ProfilerFiller profiler) {
        setStrengths(readIds(files, 0, RadiationField.MAX_RADIATION, GTRegistries.MATERIALS::containsKey));
    }
}
