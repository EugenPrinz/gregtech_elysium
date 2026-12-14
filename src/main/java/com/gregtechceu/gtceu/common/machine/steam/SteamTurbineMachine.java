package com.gregtechceu.gtceu.common.machine.steam;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.fluids.GTFluid;
import com.gregtechceu.gtceu.api.fluids.SteamGrade;
import com.gregtechceu.gtceu.api.machine.SimpleGeneratorMachine;
import com.gregtechceu.gtceu.api.machine.TickableSubscription;

import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidType;

import it.unimi.dsi.fastutil.ints.Int2IntFunction;
import org.jetbrains.annotations.Nullable;

/**
 * A singleblock steam turbine. Better tiers are built for higher pressure.
 */
public class SteamTurbineMachine extends SimpleGeneratorMachine {

    private static final int CHECK_INTERVAL = 20;
    /** After this time without any change, steam which isn't enough for a single recipe is let out */
    private static final int LEFTOVER_TICKS = 10 * 20;

    @Nullable
    private TickableSubscription leftoverSubs;
    private FluidStack leftover = FluidStack.EMPTY;
    private int leftoverTicks = 0;

    public SteamTurbineMachine(BlockEntityCreationInfo info, int tier, Int2IntFunction tankScalingFunction) {
        super(info, tier, 0, tankScalingFunction);
        int maxPressure = getMaxSteamGrade(tier).getPressure();
        importFluids.setFilter(stack -> GTFluid.getPressure(stack.getFluid()) <= maxPressure);
    }

    /**
     * @return the best steam a turbine of this tier can use, it takes all lower grades as well
     */
    public static SteamGrade getMaxSteamGrade(int tier) {
        return tier <= GTValues.LV ? SteamGrade.LOW : SteamGrade.HIGH;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (!isRemote()) leftoverSubs = subscribeServerTick(leftoverSubs, this::checkLeftover);
    }

    @Override
    public void onUnload() {
        super.onUnload();
        if (leftoverSubs != null) {
            leftoverSubs.unsubscribe();
            leftoverSubs = null;
        }
    }

    /**
     * A few mB of one steam would keep every other steam out forever, so they have to go at some point.
     */
    private void checkLeftover() {
        if (getOffsetTimer() % CHECK_INTERVAL != 0) return;

        FluidStack stored = importFluids.getFluidInTank(0);
        boolean stuck = !stored.isEmpty() && !recipeLogic.isWorking() && stored.getAmount() < FluidType.BUCKET_VOLUME &&
                stored.isFluidStackIdentical(leftover);
        if (!stuck) {
            leftover = stored.copy();
            leftoverTicks = 0;
            return;
        }
        leftoverTicks += CHECK_INTERVAL;
        if (leftoverTicks >= LEFTOVER_TICKS && recipeLogic.isWorkingEnabled()) {
            importFluids.setFluidInTank(0, FluidStack.EMPTY);
            leftover = FluidStack.EMPTY;
            leftoverTicks = 0;
        }
    }
}
