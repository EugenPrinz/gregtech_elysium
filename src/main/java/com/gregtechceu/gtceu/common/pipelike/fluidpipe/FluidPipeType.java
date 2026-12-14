package com.gregtechceu.gtceu.common.pipelike.fluidpipe;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.block.PipeBlock;
import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.data.chemical.material.properties.FluidPipeProperties;
import com.gregtechceu.gtceu.api.data.chemical.material.properties.PropertyKey;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.pipenet.IMaterialPipeType;
import com.gregtechceu.gtceu.api.registry.registrate.provider.GTBlockstateProvider;
import com.gregtechceu.gtceu.client.model.pipe.PipeModel;

import net.minecraft.resources.ResourceLocation;

import lombok.Getter;

import static com.gregtechceu.gtceu.api.data.tag.TagPrefix.*;

public enum FluidPipeType implements IMaterialPipeType<FluidPipeProperties> {

    TINY("tiny", 0.25f, 1, 2.0f, pipeTinyFluid),
    SMALL("small", 0.375f, 2, 1.5f, pipeSmallFluid),
    NORMAL("normal", 0.5f, 6, 1.0f, pipeNormalFluid),
    LARGE("large", 0.625f, 12, 0.75f, pipeLargeFluid),
    HUGE("huge", 0.75f, 24, 0.5f, pipeHugeFluid),
    // every channel is a small pipe
    QUADRUPLE("quadruple", 0.875f, 2, 1.5f, pipeQuadrupleFluid, 4),
    NONUPLE("nonuple", 0.875f, 2, 1.5f, pipeNonupleFluid, 9);

    public static final ResourceLocation TYPE_ID = GTCEu.id("fluid");

    public final String name;
    public final float thickness;
    public final int capacityMultiplier;
    /**
     * Wide pipes burst at a lower pressure: with the same wall, the stress in the metal grows with the diameter
     */
    public final float pressureMultiplier;
    @Getter
    public final TagPrefix tagPrefix;
    public final int channels;

    FluidPipeType(String name, float thickness, int capacityMultiplier, float pressureMultiplier,
                  TagPrefix TagPrefix) {
        this(name, thickness, capacityMultiplier, pressureMultiplier, TagPrefix, 1);
    }

    FluidPipeType(String name, float thickness, int capacityMultiplier, float pressureMultiplier,
                  TagPrefix TagPrefix, int channels) {
        this.name = name;
        this.thickness = thickness;
        this.capacityMultiplier = capacityMultiplier;
        this.pressureMultiplier = pressureMultiplier;
        this.tagPrefix = TagPrefix;
        this.channels = channels;
    }

    @Override
    public float getThickness() {
        return thickness;
    }

    @Override
    public FluidPipeProperties modifyProperties(FluidPipeProperties fluidPipeData) {
        return new FluidPipeProperties(
                fluidPipeData.getMaxFluidTemperature(),
                fluidPipeData.getThroughput() * capacityMultiplier,
                fluidPipeData.isGasProof(),
                fluidPipeData.isAcidProof(),
                fluidPipeData.isCryoProof(),
                fluidPipeData.isPlasmaProof(),
                channels,
                fluidPipeData.getMaxPressure() * pressureMultiplier);
    }

    @Override
    public boolean isPaintable() {
        return true;
    }

    @Override
    public ResourceLocation type() {
        return TYPE_ID;
    }

    public PipeModel createPipeModel(PipeBlock<?, ?, ?> block, Material material, GTBlockstateProvider provider) {
        String side = "block/pipe/pipe%s_side";
        String end = "block/pipe/pipe_%s_in".formatted(name);
        if (material.hasProperty(PropertyKey.WOOD)) {
            side += "_wood";
            end += "_wood";
        }
        if (channels == 9) {
            side = side.formatted("_non");
        } else if (channels == 4) {
            side = side.formatted("_quad");
        } else {
            side = side.formatted("");
        }
        return new PipeModel(block, provider, thickness, GTCEu.id(side), GTCEu.id(end));
    }
}
