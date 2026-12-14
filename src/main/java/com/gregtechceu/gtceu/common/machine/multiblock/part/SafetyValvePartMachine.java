package com.gregtechceu.gtceu.common.machine.multiblock.part;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.machine.multiblock.part.MultiblockPartMachine;
import com.gregtechceu.gtceu.common.data.GTDamageTypes;
import com.gregtechceu.gtceu.config.ConfigHolder;

import net.minecraft.MethodsReturnNonnullByDefault;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.ParametersAreNonnullByDefault;

/**
 * Lets surplus steam out of a large boiler before the pressure gets dangerous. The fuel for this steam is wasted.
 */
@ParametersAreNonnullByDefault
@MethodsReturnNonnullByDefault
public class SafetyValvePartMachine extends MultiblockPartMachine {

    private static final int TICKS_BETWEEN_EFFECTS = 20;
    private static final float DAMAGE = 6;

    private long nextEffectTime = 0;

    public SafetyValvePartMachine(BlockEntityCreationInfo info) {
        super(info);
    }

    /**
     * Called by the boiler as long as the valve is open.
     */
    public void release() {
        if (!(getLevel() instanceof ServerLevel level) || level.getGameTime() < nextEffectTime) return;
        nextEffectTime = level.getGameTime() + TICKS_BETWEEN_EFFECTS;

        Direction front = getFrontFacing();
        Vec3 pos = Vec3.atCenterOf(getBlockPos()).relative(front, 0.6);
        for (int i = 0; i < 12; i++) {
            // with a count of 0 the offsets are used as the direction of a single particle
            level.sendParticles(ParticleTypes.CLOUD, pos.x, pos.y, pos.z, 0,
                    front.getStepX() + level.random.nextGaussian() * 0.15,
                    front.getStepY() + level.random.nextGaussian() * 0.15,
                    front.getStepZ() + level.random.nextGaussian() * 0.15, 0.3);
        }
        if (ConfigHolder.INSTANCE.machines.machineSounds) {
            level.playSound(null, getBlockPos(), SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.6f, 1.0f);
        }
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class,
                new AABB(getBlockPos().relative(front)))) {
            entity.hurt(GTDamageTypes.HEAT.source(level), DAMAGE);
        }
    }
}
