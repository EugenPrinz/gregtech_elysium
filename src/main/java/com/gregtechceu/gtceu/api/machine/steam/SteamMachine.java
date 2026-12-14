package com.gregtechceu.gtceu.api.machine.steam;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.fluids.SteamGrade;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.feature.ITieredMachine;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableFluidTank;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;

import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidType;

import lombok.Getter;

/**
 * A singleblock machine with a steam tank.
 */
public abstract class SteamMachine extends MetaMachine implements ITieredMachine {

    @Getter
    public final boolean isHighPressure;
    @SaveField
    public final NotifiableFluidTank steamTank;

    public SteamMachine(BlockEntityCreationInfo info, boolean isHighPressure,
                        NotifiableFluidTank steamTank) {
        super(info);
        this.isHighPressure = isHighPressure;
        this.steamTank = attachTrait(steamTank);
        this.steamTank.setFilter(getSteamGrade()::matches);
    }

    public SteamMachine(BlockEntityCreationInfo info, boolean isHighPressure) {
        this(info, isHighPressure, new NotifiableFluidTank(1, 16 * FluidType.BUCKET_VOLUME, IO.IN));
    }

    //////////////////////////////////////
    // ***** Initialization *****//
    //////////////////////////////////////

    @Override
    public void onLoad() {
        super.onLoad();
        // machines from before high pressure steam existed hold ordinary steam, which would block their tank forever
        if (!isRemote() && !steamTank.isEmpty() && !getSteamGrade().matches(steamTank.getFluidInTank(0))) {
            steamTank.setFluidInTank(0, FluidStack.EMPTY);
        }
    }

    /**
     * @return the steam this machine works with or produces
     */
    public SteamGrade getSteamGrade() {
        return isHighPressure ? SteamGrade.HIGH : SteamGrade.LOW;
    }

    @Override
    public int getTier() {
        return isHighPressure ? 1 : 0;
    }
}
