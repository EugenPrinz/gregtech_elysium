package com.gregtechceu.gtceu.api.fluids;

import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.common.data.GTMaterials;

import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.fluids.FluidStack;

import lombok.Getter;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.function.Supplier;

/**
 * Grades of steam. Each grade is a separate fluid with a fixed pressure.
 */
public enum SteamGrade {

    LOW(10, 1, () -> GTMaterials.Steam),
    HIGH(40, 4, () -> GTMaterials.HighPressureSteam),
    SUPERHEATED(100, 10, () -> GTMaterials.SuperheatedSteam);

    /**
     * Pressure of this grade in bar
     */
    @Getter
    private final int pressure;
    /**
     * How many mB of {@link #LOW} pressure steam hold the same energy as 1 mB of this grade
     */
    @Getter
    private final int density;
    private final Supplier<Material> material;

    SteamGrade(int pressure, int density, Supplier<Material> material) {
        this.pressure = pressure;
        this.density = density;
        this.material = material;
    }

    public Component getDisplayName() {
        return Component.translatable("gtceu.steam_grade." + name().toLowerCase(Locale.ROOT));
    }

    /**
     * @return a tooltip line which says what steam a machine works with
     */
    public Component getTooltip() {
        return Component.translatable("gtceu.steam_grade.tooltip", getDisplayName(), pressure);
    }

    /**
     * @return the next weaker grade, {@code null} for the lowest one
     */
    public @Nullable SteamGrade getLower() {
        return this == LOW ? null : values()[ordinal() - 1];
    }

    /**
     * @return the grade of a fluid, {@code null} if it isn't steam
     */
    public static @Nullable SteamGrade of(FluidStack stack) {
        for (SteamGrade grade : values()) {
            if (grade.matches(stack)) return grade;
        }
        return null;
    }

    public FluidStack getFluid(int amount) {
        return material.get().getFluid(amount);
    }

    public TagKey<Fluid> getFluidTag() {
        return material.get().getFluidTag();
    }

    public boolean matches(FluidStack stack) {
        return stack.getFluid().is(getFluidTag());
    }

    /**
     * @param maxPressure the pressure limit of a container in bar
     * @return the highest grade which fits the limit, {@code null} if even low pressure steam doesn't
     */
    public static @Nullable SteamGrade highestWithin(float maxPressure) {
        SteamGrade highest = null;
        for (SteamGrade grade : values()) {
            if (grade.pressure <= maxPressure) highest = grade;
        }
        return highest;
    }

    /**
     * Ordinary tanks hold fluids without pressure and low pressure steam. Everything above needs pipes, drums and tanks
     * which are strong enough. Otherwise any big tank would replace them.
     *
     * @return if the fluid can't be stored in an ordinary tank
     */
    public static boolean needsPressureVessel(Fluid fluid) {
        return GTFluid.getPressure(fluid) > LOW.pressure;
    }
}
