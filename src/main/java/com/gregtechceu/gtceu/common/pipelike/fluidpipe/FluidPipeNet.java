package com.gregtechceu.gtceu.common.pipelike.fluidpipe;

import com.gregtechceu.gtceu.api.data.chemical.material.properties.FluidPipeProperties;
import com.gregtechceu.gtceu.api.pipenet.LevelPipeNet;
import com.gregtechceu.gtceu.api.pipenet.PipeNet;
import com.gregtechceu.gtceu.common.blockentity.FluidPipeBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.material.Fluid;

public class FluidPipeNet extends PipeNet<FluidPipeProperties> {

    public FluidPipeNet(LevelPipeNet<FluidPipeProperties, FluidPipeNet> world) {
        super(world);
    }

    /////////////////////////////////////
    // ********* Pressure *********//
    /////////////////////////////////////

    /** Ticks between two hisses of one net, so that a long line doesn't play a hundred sounds at once */
    private static final int HISS_INTERVAL = 10;

    private long nextHissTime = 0;

    public boolean tryHiss() {
        long time = getLevel().getGameTime();
        if (time < nextHissTime) return false;
        nextHissTime = time + HISS_INTERVAL;
        return true;
    }

    /**
     * Let the given fluid out of every loaded pipe of this net.
     *
     * @return if there was any of the fluid
     */
    public boolean ventFluid(Fluid fluid) {
        boolean vented = false;
        for (BlockPos pos : getAllNodes().keySet()) {
            if (getLevel().isLoaded(pos) && getLevel().getBlockEntity(pos) instanceof FluidPipeBlockEntity pipe) {
                vented |= pipe.ventFluid(fluid);
            }
        }
        return vented;
    }

    /////////////////////////////////////
    // *********** NBT ***********//
    /////////////////////////////////////

    @Override
    protected void writeNodeData(FluidPipeProperties nodeData, CompoundTag tagCompound) {
        tagCompound.putInt("max_temperature", nodeData.getMaxFluidTemperature());
        tagCompound.putInt("throughput", nodeData.getThroughput());
        tagCompound.putBoolean("gas_proof", nodeData.isGasProof());
        tagCompound.putBoolean("acid_proof", nodeData.isAcidProof());
        tagCompound.putBoolean("cryo_proof", nodeData.isCryoProof());
        tagCompound.putBoolean("plasma_proof", nodeData.isPlasmaProof());
        tagCompound.putInt("channels", nodeData.getChannels());
        tagCompound.putFloat("max_pressure", nodeData.getMaxPressure());
    }

    @Override
    protected FluidPipeProperties readNodeData(CompoundTag tagCompound) {
        int maxTemperature = tagCompound.getInt("max_temperature");
        int throughput = tagCompound.getInt("throughput");
        boolean gasProof = tagCompound.getBoolean("gas_proof");
        boolean acidProof = tagCompound.getBoolean("acid_proof");
        boolean cryoProof = tagCompound.getBoolean("cryo_proof");
        boolean plasmaProof = tagCompound.getBoolean("plasma_proof");
        int channels = tagCompound.getInt("channels");
        if (!tagCompound.contains("max_pressure")) {
            // saved before pipes had a pressure limit
            return new FluidPipeProperties(maxTemperature, throughput, gasProof, acidProof, cryoProof, plasmaProof,
                    channels);
        }
        return new FluidPipeProperties(maxTemperature, throughput, gasProof, acidProof, cryoProof, plasmaProof,
                channels, tagCompound.getFloat("max_pressure"));
    }
}
