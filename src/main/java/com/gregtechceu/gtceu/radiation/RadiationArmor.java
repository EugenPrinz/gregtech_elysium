package com.gregtechceu.gtceu.radiation;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import com.google.gson.JsonElement;

import java.util.Map;

/**
 * Which part of the radiation a piece of armor stops, from 0 to 1. The pieces are added together.
 * <p>
 * Loaded from {@code data/<namespace>/radiation/armor/*.json}:
 * {@code { "values": { "gtceu:hazmat_boots": 0.125 } }}.
 */
public class RadiationArmor extends RadiationValuesLoader {

    // also read by the render thread of the client, so it's always replaced as a whole
    private static volatile Map<ResourceLocation, Double> protections = Map.of();

    public RadiationArmor() {
        super("radiation/armor");
    }

    public static double getProtection(ItemStack stack) {
        return stack.isEmpty() ? 0 :
                protections.getOrDefault(BuiltInRegistries.ITEM.getKey(stack.getItem()), 0.0);
    }

    /**
     * @return the part of the radiation that the armor of the entity stops
     */
    public static double getProtection(LivingEntity entity) {
        double protection = 0;
        for (ItemStack armor : entity.getArmorSlots()) {
            protection += getProtection(armor);
        }
        return Math.min(protection, 1);
    }

    static Map<ResourceLocation, Double> getProtections() {
        return protections;
    }

    static void setProtections(Map<ResourceLocation, Double> newProtections) {
        protections = Map.copyOf(newProtections);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager resourceManager,
                         ProfilerFiller profiler) {
        setProtections(readIds(files, 0, 1, BuiltInRegistries.ITEM::containsKey));
    }
}
