package com.gregtechceu.gtceu.radiation.reactor;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.radiation.reactor.ReactorAssembly.ReactorType;

/**
 * A reactor with fast neutrons, that can make more plutonium than it burns. It needs liquid sodium to stay cool, and the
 * sodium comes out radioactive.
 */
public class FastReactorMachine extends ReactorMachine {

    /** How much heat 1 mB of sodium takes out of the reactor, in EU. */
    public static final int HEAT_PER_SODIUM = 16;

    public FastReactorMachine(BlockEntityCreationInfo info) {
        super(info, new ReactorCore(), ReactorType.FAST, 2_000, 0);
    }

    @Override
    protected double getMaxCooling() {
        int sodium = countSpace(GTMaterials.RadioactiveSodium.getFluid(), countInput(GTMaterials.Sodium.getFluid()));
        return (double) sodium * HEAT_PER_SODIUM / UPDATE_INTERVAL;
    }

    @Override
    protected int useCoolant(double heat) {
        int sodium = drainInput(GTMaterials.Sodium.getFluid(),
                (int) Math.round(heat * UPDATE_INTERVAL / HEAT_PER_SODIUM));
        fillOutput(GTMaterials.RadioactiveSodium.getFluid(), sodium);
        return sodium / UPDATE_INTERVAL;
    }

    @Override
    protected String getCoolantName() {
        return "gtceu.reactor.sodium";
    }
}
