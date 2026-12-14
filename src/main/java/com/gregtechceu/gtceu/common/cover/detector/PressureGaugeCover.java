package com.gregtechceu.gtceu.common.cover.detector;

import com.gregtechceu.gtceu.api.capability.ICoverable;
import com.gregtechceu.gtceu.api.cover.CoverDefinition;
import com.gregtechceu.gtceu.api.machine.multiblock.part.MultiblockPartMachine;
import com.gregtechceu.gtceu.api.machine.steam.SteamBoilerMachine;
import com.gregtechceu.gtceu.api.sync_system.annotations.RerenderOnChanged;
import com.gregtechceu.gtceu.api.sync_system.annotations.SyncToClient;
import com.gregtechceu.gtceu.common.blockentity.FluidPipeBlockEntity;
import com.gregtechceu.gtceu.common.machine.multiblock.steam.LargeBoilerMachine;

import net.minecraft.core.Direction;
import net.minecraft.util.Mth;

import lombok.Getter;

/**
 * Shows the pressure of a pipe or a boiler in percent of what is normal for it. Every 10% give one level of redstone,
 * so a signal of 11 and above means danger.
 */
public class PressureGaugeCover extends DetectorCover {

    /** Positions of the needle */
    public static final int EMPTY = 0, NORMAL = 1, HIGH = 2, DANGER = 3;

    @SyncToClient
    @RerenderOnChanged
    @Getter
    private int needle = EMPTY;

    public PressureGaugeCover(CoverDefinition definition, ICoverable coverHolder, Direction attachedSide) {
        super(definition, coverHolder, attachedSide);
    }

    @Override
    public boolean canAttach() {
        return super.canAttach() && readPressure() >= 0;
    }

    @Override
    protected void update() {
        if (coverHolder.getOffsetTimer() % 10 != 0) return;

        float percent = Math.max(0, readPressure());
        int signal = Mth.clamp((int) (percent / 10), 0, 15);
        if (isInverted()) signal = 15 - signal;
        if (signal != getRedstoneSignalOutput()) setRedstoneSignalOutput(signal);

        int newNeedle = getNeedle(percent);
        if (newNeedle != needle) {
            needle = newNeedle;
            syncDataHolder.markClientSyncFieldDirty("needle");
        }
    }

    private static int getNeedle(float percent) {
        if (percent < 1) return EMPTY;
        if (percent <= LargeBoilerMachine.NORMAL_PRESSURE) return NORMAL;
        return percent < LargeBoilerMachine.WARNING_PRESSURE ? HIGH : DANGER;
    }

    /**
     * @return pressure in percent, negative if there is nothing to measure
     */
    private float readPressure() {
        var blockEntity = coverHolder.getLevel().getBlockEntity(coverHolder.getBlockPos());
        if (blockEntity instanceof FluidPipeBlockEntity pipe) {
            return pipe.getPressurePercent();
        } else if (blockEntity instanceof SteamBoilerMachine boiler) {
            return (float) boiler.getSteamFill() * 100;
        } else if (blockEntity instanceof LargeBoilerMachine boiler) {
            return boiler.getPressure();
        } else if (blockEntity instanceof MultiblockPartMachine part) {
            for (var controller : part.getControllers()) {
                if (controller instanceof LargeBoilerMachine boiler) return boiler.getPressure();
            }
        }
        return -1;
    }
}
