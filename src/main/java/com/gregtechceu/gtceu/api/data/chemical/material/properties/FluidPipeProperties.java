package com.gregtechceu.gtceu.api.data.chemical.material.properties;

import com.gregtechceu.gtceu.api.capability.IPropertyFluidFilter;
import com.gregtechceu.gtceu.api.fluids.FluidState;
import com.gregtechceu.gtceu.api.fluids.SteamGrade;
import com.gregtechceu.gtceu.api.fluids.attribute.FluidAttribute;
import com.gregtechceu.gtceu.api.fluids.attribute.FluidAttributes;
import com.gregtechceu.gtceu.utils.GTMath;

import it.unimi.dsi.fastutil.objects.Object2BooleanMap;
import it.unimi.dsi.fastutil.objects.Object2BooleanOpenHashMap;
import lombok.Getter;
import lombok.Setter;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.UnmodifiableView;

import java.util.Collection;

public class FluidPipeProperties implements IMaterialProperty, IPropertyFluidFilter {

    /**
     * The maximum number of channels any fluid pipe can have
     */
    public static final int MAX_PIPE_CHANNELS = 9;

    @Getter
    @Setter
    private int throughput;
    @Getter
    @Setter
    private int channels;
    @Getter
    @Setter
    private int maxFluidTemperature;
    @Getter
    @Setter
    private boolean gasProof;
    @Getter
    @Setter
    private boolean cryoProof;
    @Getter
    @Setter
    private boolean plasmaProof;
    /**
     * The maximum pressure in bar this pipe can hold without bursting
     */
    @Getter
    @Setter
    private float maxPressure;

    private final Object2BooleanMap<FluidAttribute> containmentPredicate = new Object2BooleanOpenHashMap<>();

    public FluidPipeProperties(int maxFluidTemperature, int throughput, boolean gasProof, boolean acidProof,
                               boolean cryoProof, boolean plasmaProof, int channels, float maxPressure) {
        this.maxFluidTemperature = maxFluidTemperature;
        this.throughput = throughput;
        this.gasProof = gasProof;
        if (acidProof) setCanContain(FluidAttributes.ACID, true);
        this.cryoProof = cryoProof;
        this.plasmaProof = plasmaProof;
        this.channels = channels;
        this.maxPressure = maxPressure;
    }

    public FluidPipeProperties(int maxFluidTemperature, int throughput, boolean gasProof, boolean acidProof,
                               boolean cryoProof, boolean plasmaProof, int channels) {
        this(maxFluidTemperature, throughput, gasProof, acidProof, cryoProof, plasmaProof, channels,
                getDefaultMaxPressure(throughput, gasProof));
    }

    /**
     * Default property constructor.
     */
    public FluidPipeProperties(int maxFluidTemperature, int throughput, boolean gasProof, boolean acidProof,
                               boolean cryoProof, boolean plasmaProof) {
        this(maxFluidTemperature, throughput, gasProof, acidProof, cryoProof, plasmaProof, 1);
    }

    /**
     * The limit for materials which don't set their own one: stronger materials usually have a higher throughput.
     * Never below the pressure of ordinary steam, so that pipes added by addons can still carry it.
     */
    private static float getDefaultMaxPressure(int throughput, boolean gasProof) {
        return gasProof ? Math.max(SteamGrade.LOW.getPressure(), throughput) : 0;
    }

    @Override
    public void verifyProperty(MaterialProperties properties) {
        if (!properties.hasProperty(PropertyKey.WOOD)) {
            properties.ensureSet(PropertyKey.INGOT, true);
        }

        if (properties.hasProperty(PropertyKey.ITEM_PIPE)) {
            throw new IllegalStateException(
                    "Material " + properties.getMaterial() +
                            " has both Fluid and Item Pipe Property, which is not allowed!");
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof FluidPipeProperties that)) return false;
        return maxFluidTemperature == that.maxFluidTemperature &&
                throughput == that.throughput && gasProof == that.gasProof && channels == that.channels &&
                maxPressure == that.maxPressure;
    }

    @Override
    public int hashCode() {
        return GTMath.hashInts(maxFluidTemperature, throughput, Boolean.hashCode(gasProof), channels,
                Float.hashCode(maxPressure));
    }

    @Override
    public String toString() {
        return "FluidPipeProperties{" +
                "maxFluidTemperature=" + maxFluidTemperature +
                ", throughput=" + throughput +
                ", gasProof=" + gasProof +
                ", acidProof=" + isAcidProof() +
                ", cryoProof=" + cryoProof +
                ", plasmaProof=" + plasmaProof +
                ", channels=" + channels +
                ", maxPressure=" + maxPressure +
                '}';
    }

    @Override
    public boolean canContain(@NotNull FluidState state) {
        return switch (state) {
            case LIQUID -> true;
            case GAS -> gasProof;
            case PLASMA -> plasmaProof;
        };
    }

    public boolean isAcidProof() {
        return canContain(FluidAttributes.ACID);
    }

    @Override
    public boolean canContain(@NotNull FluidAttribute attribute) {
        return containmentPredicate.getBoolean(attribute);
    }

    @Override
    public void setCanContain(@NotNull FluidAttribute attribute, boolean canContain) {
        containmentPredicate.put(attribute, canContain);
    }

    @Override
    public @NotNull @UnmodifiableView Collection<@NotNull FluidAttribute> getContainedAttributes() {
        return containmentPredicate.keySet();
    }
}
