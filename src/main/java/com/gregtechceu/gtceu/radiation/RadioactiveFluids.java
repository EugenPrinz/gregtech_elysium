package com.gregtechceu.gtceu.radiation;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.common.blockentity.FluidPipeBlockEntity;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidType;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.fluids.capability.IFluidHandler;

import com.google.gson.JsonElement;

import java.util.Map;

/**
 * The radiation of fluids: mSv/h at 1 block from one bucket.
 * <p>
 * Loaded from {@code data/<namespace>/radiation/fluids/*.json}: {@code { "values": { "gtceu:radioactive_sodium": 10 } }}.
 * All other fluids of radioactive materials are as radioactive as the same amount of their ingots.
 */
public class RadioactiveFluids extends RadiationValuesLoader {

    /** Fluids move all the time, so their radiation only changes in steps. Otherwise it would be sent all the time. */
    private static final double STEP = 1.25;

    // also read by the render thread of the client, so it's always replaced as a whole
    private static volatile Map<ResourceLocation, Double> strengths = Map.of();

    RadioactiveFluids() {
        super("radiation/fluids");
    }

    public static double getStrength(FluidStack stack) {
        if (stack.isEmpty()) return 0;
        Double strength = strengths.get(BuiltInRegistries.FLUID.getKey(stack.getFluid()));
        if (strength != null) return strength * stack.getAmount() / FluidType.BUCKET_VOLUME;
        Material material = ChemicalHelper.getMaterial(stack.getFluid());
        return material == null ? 0 : RadioactiveMaterials.getStrength(material) * stack.getAmount() / GTValues.L;
    }

    /**
     * @return the radiation of the fluid in buckets, cells and tanks in item form
     */
    public static double getStrength(ItemStack stack) {
        // everything else that can contain fluids has them in its tag
        if (!stack.hasTag() && !(stack.getItem() instanceof BucketItem)) return 0;
        if (!stack.getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM).isPresent()) return 0;
        return FluidUtil.getFluidContained(stack).map(RadioactiveFluids::getStrength).orElse(0.0) * stack.getCount();
    }

    /**
     * @return the radiation of all fluids in a tank, pipe or machine, rounded up to the next step
     */
    static double getStrength(BlockEntity blockEntity) {
        double strength = 0;
        if (blockEntity instanceof FluidPipeBlockEntity pipe) {
            for (FluidStack fluid : pipe.getContainedFluids()) {
                strength += getStrength(fluid);
            }
        } else {
            IFluidHandler handler = blockEntity.getCapability(ForgeCapabilities.FLUID_HANDLER).orElse(null);
            if (handler == null) return 0;
            for (int tank = 0; tank < handler.getTanks(); tank++) {
                strength += getStrength(handler.getFluidInTank(tank));
            }
        }
        return strength <= 0 ? 0 : Math.pow(STEP, Math.ceil(Math.log(strength) / Math.log(STEP) - 1.0E-6));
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
        setStrengths(readIds(files, 0, RadiationField.MAX_RADIATION, BuiltInRegistries.FLUID::containsKey));
    }
}
