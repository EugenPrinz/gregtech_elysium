package com.gregtechceu.gtceu.radiation.reactor;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.config.ConfigHolder;
import com.gregtechceu.gtceu.radiation.reactor.ReactorAssembly.ReactorType;

import net.minecraft.world.level.material.Fluids;

/**
 * A reactor with slow neutrons, that boils water or the distilled water of large turbines. See {@link WaterReactorCore} for what makes it
 * safe or
 * not.
 */
public class WaterReactorMachine extends ReactorMachine {

    /** The energy of steam is the same as everywhere else, 2 mB for 1 EU. */
    private static final int STEAM_PER_HEAT = 2;

    @SaveField
    private double water = 1;
    /** Less than 1 mB that already became steam, but wasn't taken out of the hatches yet. */
    @SaveField
    private double waterDebt;

    public WaterReactorMachine(BlockEntityCreationInfo info) {
        super(info, new WaterReactorCore(), ReactorType.WATER, 1_000, 1);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        ((WaterReactorCore) core).setWater(water);
    }

    private static int getSteamPerWater() {
        return ConfigHolder.INSTANCE.machines.largeBoilers.steamPerWater;
    }

    @Override
    protected double getMaxCooling() {
        water = ((WaterReactorCore) core).getWater();
        long available = (long) countInput(Fluids.WATER) + countInput(GTMaterials.DistilledWater.getFluid());
        long steam = available * getSteamPerWater();
        int space = countSpace(GTMaterials.Steam.getFluid(), (int) Math.min(steam, Integer.MAX_VALUE));
        return (double) space / STEAM_PER_HEAT / UPDATE_INTERVAL;
    }

    @Override
    protected int useCoolant(double heat) {
        int steam = (int) Math.round(heat * UPDATE_INTERVAL * STEAM_PER_HEAT);
        if (steam == 0) return 0;
        // large turbines give back exactly this much, so none of it may get lost by rounding
        waterDebt += (double) steam / getSteamPerWater();
        int needed = (int) waterDebt;
        int distilled = drainInput(GTMaterials.DistilledWater.getFluid(), needed);
        waterDebt -= distilled + drainInput(Fluids.WATER, needed - distilled);
        fillOutput(GTMaterials.Steam.getFluid(), steam);
        return steam / UPDATE_INTERVAL;
    }

    @Override
    protected String getCoolantName() {
        return "gtceu.reactor.steam";
    }
}
