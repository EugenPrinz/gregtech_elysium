package com.gregtechceu.gtceu.radiation.reactor;

import com.gregtechceu.gtceu.radiation.IRadiationSource;
import com.gregtechceu.gtceu.radiation.RadiationField;
import com.gregtechceu.gtceu.radiation.RadiationLevel;
import com.gregtechceu.gtceu.radiation.RadiationShape;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class CoriumBlockEntity extends BlockEntity implements IRadiationSource {

    /** Five in-game days. */
    public static final int HALF_LIFE_TICKS = 120_000;

    /** The game time when the core melted, or -1 if it isn't known yet. */
    private long creationTime = -1;
    /** The blocks of one molten core share its radiation. */
    private double initialStrength = RadiationField.MAX_RADIATION;
    private final RadiationShape shape;

    public CoriumBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        this.shape = RadiationShape.point(pos);
    }

    @Override
    public double getRadiationStrength() {
        if (getLevel() == null || creationTime < 0) return initialStrength;
        long age = Math.max(0, getLevel().getGameTime() - creationTime);
        return initialStrength * Math.pow(0.5, (double) age / HALF_LIFE_TICKS);
    }

    @Override
    public RadiationShape getRadiationShape() {
        return shape;
    }

    void setInitialStrength(double strength) {
        initialStrength = strength;
        setChanged();
        if (getLevel() != null) {
            getLevel().sendBlockUpdated(getBlockPos(), getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    public boolean isHarmless() {
        return getRadiationStrength() <= RadiationLevel.ELEVATED.limit;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (getLevel() == null) return;
        if (creationTime < 0 && !getLevel().isClientSide) {
            creationTime = getLevel().getGameTime();
            setChanged();
        }
        RadiationField.get(getLevel()).addSource(this);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (getLevel() != null) RadiationField.get(getLevel()).removeSource(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putLong("creationTime", creationTime);
        tag.putDouble("strength", initialStrength);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("creationTime")) creationTime = tag.getLong("creationTime");
        if (tag.contains("strength")) initialStrength = tag.getDouble("strength");
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
