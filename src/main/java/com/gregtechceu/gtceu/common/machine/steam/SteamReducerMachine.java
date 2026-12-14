package com.gregtechceu.gtceu.common.machine.steam;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.fluids.SteamGrade;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.TickableSubscription;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableFluidTank;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.utils.GTTransferUtils;
import com.gregtechceu.gtceu.utils.ISubscription;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidType;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.ParametersAreNonnullByDefault;

/**
 * Expands steam to the next weaker grade, so that a strong boiler can feed old machines and weak pipes.
 * Steam goes in at the back and out at the front. No energy is lost.
 */
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class SteamReducerMachine extends MetaMachine {

    /** Input in mB per tick */
    public static final int MAX_FLOW = 100;
    private static final int TICKS_PER_CYCLE = 5;

    @SaveField
    public final NotifiableFluidTank inputTank;
    @SaveField
    public final NotifiableFluidTank outputTank;
    /** Energy which isn't enough for a whole mB of the weaker steam, measured in mB of low pressure steam */
    @SaveField
    private int remainder = 0;
    @Nullable
    private TickableSubscription reduceSubs;
    private final List<ISubscription> tankSubs = new ArrayList<>();

    public SteamReducerMachine(BlockEntityCreationInfo info) {
        super(info);
        this.inputTank = attachTrait(new NotifiableFluidTank(1, 4 * FluidType.BUCKET_VOLUME, IO.IN));
        this.inputTank.setFilter(stack -> getOutputGrade(stack) != null);
        this.inputTank.setCapabilityValidator(side -> side == null || side == getFrontFacing().getOpposite());
        this.outputTank = attachTrait(new NotifiableFluidTank(1, 16 * FluidType.BUCKET_VOLUME, IO.OUT));
        this.outputTank.setFilter(stack -> SteamGrade.of(stack) != null);
        this.outputTank.setCapabilityValidator(side -> side == null || side == getFrontFacing());
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (isRemote()) return;
        scheduleForNextServerTick(this::updateSubscription);
        tankSubs.add(inputTank.addChangedListener(this::updateSubscription));
        tankSubs.add(outputTank.addChangedListener(this::updateSubscription));
    }

    @Override
    public void onUnload() {
        super.onUnload();
        tankSubs.forEach(ISubscription::unsubscribe);
        tankSubs.clear();
        if (reduceSubs != null) {
            reduceSubs.unsubscribe();
            reduceSubs = null;
        }
    }

    @Override
    public void onNeighborChanged(Block block, BlockPos fromPos, boolean isMoving) {
        super.onNeighborChanged(block, fromPos, isMoving);
        updateSubscription();
    }

    private void updateSubscription() {
        if (isRemote()) return;
        if (getReducibleAmount() > 0 || canExport()) {
            reduceSubs = subscribeServerTick(reduceSubs, this::tickReducer);
        } else if (reduceSubs != null) {
            reduceSubs.unsubscribe();
            reduceSubs = null;
        }
    }

    private boolean canExport() {
        return !outputTank.isEmpty() &&
                GTTransferUtils.hasAdjacentFluidHandler(getLevel(), getBlockPos(), getFrontFacing());
    }

    private static @Nullable SteamGrade getOutputGrade(FluidStack input) {
        SteamGrade grade = SteamGrade.of(input);
        return grade == null ? null : grade.getLower();
    }

    /**
     * @return input which fits into the output tank after the expansion, so nothing is lost if nobody takes the steam
     */
    private int getReducibleAmount() {
        FluidStack input = inputTank.getFluidInTank(0);
        SteamGrade outputGrade = getOutputGrade(input);
        if (outputGrade == null) return 0;

        FluidStack output = outputTank.getFluidInTank(0);
        // the other steam has to leave first
        if (!output.isEmpty() && !outputGrade.matches(output)) return 0;
        int room = outputTank.getTankCapacity(0) - output.getAmount();
        int density = SteamGrade.of(input).getDensity();
        return Math.min(input.getAmount(), Math.max(0, room * outputGrade.getDensity() - remainder) / density);
    }

    private void tickReducer() {
        if (getOffsetTimer() % TICKS_PER_CYCLE != 0) return;

        int amount = Math.min(getReducibleAmount(), MAX_FLOW * TICKS_PER_CYCLE);
        if (amount > 0) {
            SteamGrade inputGrade = SteamGrade.of(inputTank.getFluidInTank(0));
            SteamGrade outputGrade = inputGrade.getLower();
            int energy = amount * inputGrade.getDensity() + remainder;
            inputTank.drainInternal(amount, FluidAction.EXECUTE);
            outputTank.fillInternal(outputGrade.getFluid(energy / outputGrade.getDensity()), FluidAction.EXECUTE);
            remainder = energy % outputGrade.getDensity();
        }
        Direction front = getFrontFacing();
        outputTank.exportToNearby(front);
        updateSubscription();
    }
}
