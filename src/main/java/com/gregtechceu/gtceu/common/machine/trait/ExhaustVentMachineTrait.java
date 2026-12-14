package com.gregtechceu.gtceu.common.machine.trait;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.fluids.SteamGrade;
import com.gregtechceu.gtceu.api.machine.trait.MachineTrait;
import com.gregtechceu.gtceu.api.machine.trait.feature.IRecipeLogicModifierTrait;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.common.blockentity.FluidPipeBlockEntity;
import com.gregtechceu.gtceu.common.data.GTDamageTypes;
import com.gregtechceu.gtceu.common.recipe.condition.VentCondition;
import com.gregtechceu.gtceu.config.ConfigHolder;
import com.gregtechceu.gtceu.utils.GTTransferUtils;
import com.gregtechceu.gtceu.utils.GTUtil;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidType;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;

import lombok.Getter;
import lombok.Setter;
import org.jetbrains.annotations.Nullable;

/**
 * Machine trait that adds an exhaust vent to a specific side of a machine.
 * 
 * @see VentCondition
 */
public class ExhaustVentMachineTrait extends MachineTrait implements IRecipeLogicModifierTrait {

    @Getter
    @Setter
    private Direction ventingDirection = Direction.UP;
    @Getter
    @Setter
    @SaveField
    private boolean needsVenting;
    @Getter
    @Setter
    private float ventingDamageAmount;

    private static final int EXHAUST_INTERVAL = 10;
    private static final int MAX_PENDING_EXHAUST = 16 * FluidType.BUCKET_VOLUME;

    /** Steam which a pipe or a machine at the vent can collect, {@code null} if the exhaust is of no use anymore */
    @Setter
    private @Nullable SteamGrade exhaustGrade = null;
    @SaveField
    private int pendingExhaust = 0;
    private boolean collectedExhaust = false;

    public ExhaustVentMachineTrait() {
        super();

        this.needsVenting = false;
        this.ventingDamageAmount = 0;
    }

    @Override
    public void onMachineLoad() {
        this.ventingDirection = getMachine().getFrontFacing().getOpposite();
    }

    @Override
    public void afterWorking() {
        needsVenting = true;
        checkVenting();
    }

    /**
     * Count used steam which is going to leave through the vent.
     */
    public void addExhaust(int amount) {
        if (exhaustGrade == null) return;
        pendingExhaust = Math.min(MAX_PENDING_EXHAUST, pendingExhaust + amount);
        if (getMachine().getOffsetTimer() % EXHAUST_INTERVAL == 0) giveAwayExhaust();
    }

    private void giveAwayExhaust() {
        IFluidHandler collector = getCollector();
        if (collector == null || pendingExhaust <= 0) return;
        int collected = collector.fill(exhaustGrade.getFluid(pendingExhaust), FluidAction.EXECUTE);
        if (collected > 0) {
            pendingExhaust -= collected;
            collectedExhaust = true;
        }
    }

    /**
     * @return a tank or pipe in front of the vent which is made for this steam. It may be full, the surplus is lost then
     *         and the machine keeps running.
     */
    private @Nullable IFluidHandler getCollector() {
        if (exhaustGrade == null) return null;
        BlockPos pos = getBlockPos().relative(getVentingDirection());
        FluidStack steam = exhaustGrade.getFluid(1);
        // a supply line may be empty for a moment, weak steam would block it for good
        if (getLevel().getBlockEntity(pos) instanceof FluidPipeBlockEntity pipe &&
                pipe.carriesOtherSteam(steam.getFluid())) {
            return null;
        }
        IFluidHandler handler = GTTransferUtils.getAdjacentFluidHandler(getLevel(), getBlockPos(),
                getVentingDirection()).resolve().orElse(null);
        if (handler == null) return null;
        for (int i = 0; i < handler.getTanks(); i++) {
            if (handler.isFluidValid(i, steam)) return handler;
        }
        return null;
    }

    public boolean isVentingBlocked() {
        if (getCollector() != null) return false;

        BlockPos ventingBlockPos = getBlockPos().relative(getVentingDirection());
        BlockState state = getLevel().getBlockState(ventingBlockPos);

        return state.canOcclude() || Shapes.blockOccudes(state.getCollisionShape(getLevel(), ventingBlockPos),
                Shapes.block(), getVentingDirection().getOpposite());
    }

    public boolean checkVenting() {
        if (!needsVenting) return true;

        if (!isVentingBlocked()) {
            performVenting();
            return true;
        }

        BlockPos ventingPos = getBlockPos().relative(getVentingDirection());
        if (GTUtil.tryBreakSnow(getLevel(), ventingPos, getLevel().getBlockState(ventingPos), false)) {
            performVenting();
            return true;
        }
        return false;
    }

    private void performVenting() {
        giveAwayExhaust();
        boolean quiet = collectedExhaust && pendingExhaust == 0;
        collectedExhaust = false;
        pendingExhaust = 0;
        if (quiet) {
            needsVenting = false;
            return;
        }

        doVentingDamage();
        createVentingParticles();
        if (ConfigHolder.INSTANCE.machines.machineSounds) {
            playVentingSound();
        }
        needsVenting = false;
    }

    private void doVentingDamage() {
        for (LivingEntity entity : getLevel().getEntitiesOfClass(LivingEntity.class,
                new AABB(getBlockPos().relative(getVentingDirection())),
                entity -> !(entity instanceof Player player) || !player.isSpectator() && !player.isCreative())) {
            entity.hurt(GTDamageTypes.HEAT.source(getLevel()), ventingDamageAmount);
        }
    }

    private void createVentingParticles() {
        var level = getLevel();
        var pos = getBlockPos();
        Direction ventingDirection = getVentingDirection();
        double posX = pos.getX() + 0.5 + ventingDirection.getStepX() * 0.6;
        double posY = pos.getY() + 0.5 + ventingDirection.getStepY() * 0.6;
        double posZ = pos.getZ() + 0.5 + ventingDirection.getStepZ() * 0.6;
        var count = 7 + level.random.nextInt(3);
        if (level instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.CLOUD, posX, posY, posZ,
                    count,
                    ventingDirection.getStepX() / 2.0,
                    ventingDirection.getStepY() / 2.0,
                    ventingDirection.getStepZ() / 2.0, 0.1);
        } else {
            for (int i = 0; i < count; ++i) {
                double d1 = level.random.nextGaussian() * (double) ventingDirection.getStepX() / 2.0;
                double d3 = level.random.nextGaussian() * (double) ventingDirection.getStepY() / 2.0;
                double d5 = level.random.nextGaussian() * (double) ventingDirection.getStepZ() / 2.0;
                double d6 = level.random.nextGaussian() * 0.1;
                double d7 = level.random.nextGaussian() * 0.1;
                double d8 = level.random.nextGaussian() * 0.1;
                try {
                    level.addParticle(ParticleTypes.CLOUD, posX + d1, posY + d3, posZ + d5, d6, d7, d8);
                    continue;
                } catch (Throwable throwable) {
                    GTCEu.LOGGER.warn("Could not spawn particle effect {}", ParticleTypes.CLOUD);
                    return;
                }
            }
        }
    }

    private void playVentingSound() {
        var pos = getBlockPos();
        var level = getLevel();
        double posX = pos.getX() + 0.5 + ventingDirection.getStepX() * 0.6;
        double posY = pos.getY() + 0.5 + ventingDirection.getStepY() * 0.6;
        double posZ = pos.getZ() + 0.5 + ventingDirection.getStepZ() * 0.6;
        level.playSound(null, posX, posY, posZ, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 1F, 1F);
    }
}
