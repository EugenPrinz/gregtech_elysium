package com.gregtechceu.gtceu.integration.ae2.utils;

import com.gregtechceu.gtceu.api.fluids.SteamGrade;

import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEKey;
import org.jetbrains.annotations.NotNull;

/**
 * Keeps fluids which need a pressure vessel out of ME networks, they would replace strong pipes and tanks for free.
 */
public class AEPressureUtil {

    public static boolean isBlocked(AEKey what) {
        return what instanceof AEFluidKey fluidKey && SteamGrade.needsPressureVessel(fluidKey.getFluid());
    }

    /**
     * Wraps a tank next to an ME network, so that the network can't see or touch fluids under pressure.
     */
    public static IFluidHandler hidePressurizedFluids(IFluidHandler handler) {
        return new PressureHidingHandler(handler);
    }

    private record PressureHidingHandler(IFluidHandler delegate) implements IFluidHandler {

        private static boolean isHidden(FluidStack stack) {
            return SteamGrade.needsPressureVessel(stack.getFluid());
        }

        @Override
        public int getTanks() {
            return delegate.getTanks();
        }

        @Override
        public @NotNull FluidStack getFluidInTank(int tank) {
            FluidStack stack = delegate.getFluidInTank(tank);
            return isHidden(stack) ? FluidStack.EMPTY : stack;
        }

        @Override
        public int getTankCapacity(int tank) {
            return delegate.getTankCapacity(tank);
        }

        @Override
        public boolean isFluidValid(int tank, @NotNull FluidStack stack) {
            return !isHidden(stack) && delegate.isFluidValid(tank, stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            return isHidden(resource) ? 0 : delegate.fill(resource, action);
        }

        @Override
        public @NotNull FluidStack drain(FluidStack resource, FluidAction action) {
            return isHidden(resource) ? FluidStack.EMPTY : delegate.drain(resource, action);
        }

        @Override
        public @NotNull FluidStack drain(int maxDrain, FluidAction action) {
            if (isHidden(delegate.drain(maxDrain, FluidAction.SIMULATE))) return FluidStack.EMPTY;
            return delegate.drain(maxDrain, action);
        }
    }

    private AEPressureUtil() {}
}
