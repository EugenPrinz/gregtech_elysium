package com.gregtechceu.gtceu.api.machine.steam;

import com.gregtechceu.gtceu.api.capability.recipe.EURecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.IRecipeHandler;
import com.gregtechceu.gtceu.api.capability.recipe.RecipeCapability;
import com.gregtechceu.gtceu.api.fluids.SteamGrade;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableFluidTank;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.ingredient.EnergyStack;
import com.gregtechceu.gtceu.api.recipe.ingredient.FluidIngredient;
import com.gregtechceu.gtceu.utils.GTMath;

import net.minecraftforge.fluids.FluidStack;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

public class SteamEnergyRecipeHandler implements IRecipeHandler<EnergyStack> {

    @Getter
    private final NotifiableFluidTank steamTank;
    private final double conversionRate; // mB steam per EU
    private final SteamGrade grade;
    /** Gets the amount of steam in mB each time some is used */
    @Setter
    private IntConsumer onSteamUsed = amount -> {};

    public SteamEnergyRecipeHandler(NotifiableFluidTank steamTank, double conversionRate) {
        this(steamTank, conversionRate, SteamGrade.LOW);
    }

    /**
     * @param conversionRate mB of the given grade per EU
     */
    public SteamEnergyRecipeHandler(NotifiableFluidTank steamTank, double conversionRate, SteamGrade grade) {
        this.grade = grade;
        this.steamTank = steamTank;
        this.conversionRate = conversionRate;
    }

    @Override
    public List<EnergyStack> handleRecipeInner(IO io, GTRecipe recipe, List<EnergyStack> left,
                                               boolean simulate) {
        for (var it = left.listIterator(); it.hasNext();) {
            EnergyStack stack = it.next();
            if (stack.isEmpty()) {
                it.remove();
                continue;
            }

            long totalEU = stack.getTotalEU();
            int totalSteam = GTMath.saturatedCast((long) Math.ceil(totalEU * conversionRate));
            if (totalSteam > 0) {
                var steam = io == IO.IN ? FluidIngredient.of(grade.getFluidTag(), totalSteam) :
                        FluidIngredient.of(grade.getFluid(totalSteam));
                var list = new ArrayList<FluidIngredient>();
                list.add(steam);
                var leftSteam = steamTank.handleRecipeInner(io, recipe, list, simulate);
                if (!simulate && io == IO.IN) {
                    onSteamUsed.accept(totalSteam - (leftSteam.isEmpty() ? 0 : leftSteam.get(0).getAmount()));
                }
                if (leftSteam.isEmpty()) {
                    it.remove();
                } else {
                    totalEU = (long) (leftSteam.get(0).getAmount() / conversionRate);
                    it.set(new EnergyStack(totalEU));
                }
            }
        }
        return left;
    }

    @Override
    public List<Object> getContents() {
        List<FluidStack> tankContents = new ArrayList<>();
        for (int i = 0; i < steamTank.getTanks(); ++i) {
            FluidStack stack = steamTank.getFluidInTank(i);
            if (!stack.isEmpty()) {
                tankContents.add(stack);
            }
        }
        long sum = tankContents.stream().mapToLong(FluidStack::getAmount).sum();
        long realSum = (long) Math.ceil(sum * conversionRate);
        return List.of(realSum);
    }

    @Override
    public double getTotalContentAmount() {
        List<FluidStack> tankContents = new ArrayList<>();
        for (int i = 0; i < steamTank.getTanks(); ++i) {
            FluidStack stack = steamTank.getFluidInTank(i);
            if (!stack.isEmpty()) {
                tankContents.add(stack);
            }
        }
        long sum = tankContents.stream().mapToLong(FluidStack::getAmount).sum();
        return (long) Math.ceil(sum * conversionRate);
    }

    @Override
    public RecipeCapability<EnergyStack> getCapability() {
        return EURecipeCapability.CAP;
    }

    public long getCapacity() {
        return steamTank.getTankCapacity(0);
    }

    public long getStored() {
        FluidStack stack = steamTank.getFluidInTank(0);
        if (stack != FluidStack.EMPTY) {
            return stack.getAmount();
        }
        return 0;
    }
}
