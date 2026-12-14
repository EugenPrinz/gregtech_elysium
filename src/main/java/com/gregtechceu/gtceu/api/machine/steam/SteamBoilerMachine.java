package com.gregtechceu.gtceu.api.machine.steam;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.TickableSubscription;
import com.gregtechceu.gtceu.api.machine.feature.*;
import com.gregtechceu.gtceu.api.machine.mui.MachineUIPanelBuilder;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableFluidTank;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import com.gregtechceu.gtceu.api.recipe.modifier.RecipeModifier;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.api.sync_system.annotations.SyncToClient;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.item.behavior.PortableScannerBehavior;
import com.gregtechceu.gtceu.common.mui.GTBoilerWidgets;
import com.gregtechceu.gtceu.common.mui.GTGuiTextures;
import com.gregtechceu.gtceu.common.mui.GTGuiTheme;
import com.gregtechceu.gtceu.config.ConfigHolder;
import com.gregtechceu.gtceu.utils.*;
import com.gregtechceu.gtceu.utils.lang.FormattingUtil;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.fluids.FluidType;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;

import brachy.modularui.drawable.UITexture;
import brachy.modularui.factory.PosGuiData;
import brachy.modularui.screen.UISettings;
import brachy.modularui.utils.Alignment;
import brachy.modularui.value.sync.FluidSlotSyncHandler;
import brachy.modularui.value.sync.PanelSyncManager;
import brachy.modularui.widget.ParentWidget;
import brachy.modularui.widgets.layout.Flow;
import brachy.modularui.widgets.slot.FluidSlot;
import lombok.Getter;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The base class for steam boilers
 */
public abstract class SteamBoilerMachine extends SteamWorkableMachine
                                         implements IMuiMachine, IDataInfoProvider, IBoilerReadout {

    private static final int STATUS_PANEL_WIDTH = 161;
    private static final int STATUS_PANEL_HEIGHT = 46;
    /** The player is warned if the water lasts for less than this */
    private static final int LOW_WATER_SECONDS = 60;
    private static final int VENTED_STEAM = 4 * FluidType.BUCKET_VOLUME;

    @SaveField
    public final NotifiableFluidTank waterTank;
    @SaveField
    @SyncToClient
    @Getter
    private int currentTemperature;
    @SaveField
    @Getter
    private int timeBeforeCoolingDown;
    @Getter
    private boolean hasNoWater;
    /** If the boiler had to throw steam away and nobody took any since then */
    private boolean venting;
    /** Dense steam doesn't come out in whole mB, the rest waits here. Measured in mB of low pressure steam */
    @SaveField
    private int steamRemainder;
    @Nullable
    protected TickableSubscription temperatureSubs, autoOutputSubs;
    @Nullable
    protected ISubscription steamTankSubs;

    public SteamBoilerMachine(BlockEntityCreationInfo info, boolean isHighPressure) {
        super(info, isHighPressure, new RecipeLogic(),
                new NotifiableFluidTank(1, 16 * FluidType.BUCKET_VOLUME, IO.OUT));
        this.waterTank = attachTrait(createWaterTank());
        this.waterTank.setFilter(fluid -> fluid.getFluid().is(GTMaterials.Water.getFluidTag()) ||
                fluid.getFluid().is(GTMaterials.DistilledWater.getFluidTag()));
    }

    //////////////////////////////////////
    // ***** Initialization *****//
    //////////////////////////////////////

    protected NotifiableFluidTank createWaterTank() {
        return new NotifiableFluidTank(1, 16 * FluidType.BUCKET_VOLUME, IO.IN);
    }

    @Override
    public void onLoad() {
        super.onLoad();

        scheduleForNextServerTick(this::updateAutoOutputSubscription);
        scheduleForNextServerTick(this::updateSteamSubscription);
        steamTankSubs = steamTank.addChangedListener(this::updateAutoOutputSubscription);
    }

    @Override
    public void onUnload() {
        super.onUnload();
        if (steamTankSubs != null) {
            steamTankSubs.unsubscribe();
            steamTankSubs = null;
        }
    }

    @Override
    public boolean hasOutputFacing() {
        return false;
    }

    //////////////////////////////////////
    // ******* Auto Output *******//
    //////////////////////////////////////

    @Override
    public void onNeighborChanged(Block block, BlockPos fromPos, boolean isMoving) {
        super.onNeighborChanged(block, fromPos, isMoving);
        updateAutoOutputSubscription();
    }

    protected void updateAutoOutputSubscription() {
        if (Direction.stream().filter(direction -> direction != getFrontFacing() && direction != Direction.DOWN)
                .anyMatch(direction -> GTTransferUtils.hasAdjacentFluidHandler(getLevel(), getBlockPos(), direction))) {
            autoOutputSubs = subscribeServerTick(autoOutputSubs, this::autoOutput);
        } else if (autoOutputSubs != null) {
            autoOutputSubs.unsubscribe();
            autoOutputSubs = null;
        }
    }

    protected void autoOutput() {
        if (getOffsetTimer() % 5 == 0) {
            steamTank.exportToNearby(Direction.stream()
                    .filter(direction -> direction != getFrontFacing() && direction != Direction.DOWN)
                    .filter(direction -> GTTransferUtils.hasAdjacentFluidHandler(getLevel(), getBlockPos(), direction))
                    .toArray(Direction[]::new));
            updateAutoOutputSubscription();
        }
    }

    //////////////////////////////////////
    // ****** Recipe Logic ******//
    //////////////////////////////////////

    protected void updateSteamSubscription() {
        if (currentTemperature > 0) {
            temperatureSubs = subscribeServerTick(temperatureSubs, this::updateCurrentTemperature);
        } else if (temperatureSubs != null) {
            temperatureSubs.unsubscribe();
            temperatureSubs = null;
        }
    }

    protected void updateCurrentTemperature() {
        if (recipeLogic.isWorking()) {
            if (getOffsetTimer() % 12 == 0) {
                if (currentTemperature < getMaxTemperature())
                    if (isHighPressure) {
                        currentTemperature++;
                    } else if (getOffsetTimer() % 24 == 0) {
                        currentTemperature++;
                    }
            }
        } else if (timeBeforeCoolingDown == 0) {
            if (currentTemperature > 0) {
                currentTemperature -= getCoolDownRate();
                timeBeforeCoolingDown = getCooldownInterval();
            }
        } else {
            --timeBeforeCoolingDown;
        }

        if (getOffsetTimer() % 10 == 0) {
            if (currentTemperature >= 100) {
                boolean hasDrainedWater = !waterTank.drainInternal(1, FluidAction.EXECUTE).isEmpty();
                var filledSteam = 0L;
                if (hasDrainedWater) {
                    int density = getSteamGrade().getDensity();
                    int output = (int) getTotalSteamOutput() + steamRemainder;
                    steamRemainder = output % density;
                    if (output >= density) {
                        filledSteam = steamTank.fillInternal(getSteamGrade().getFluid(output / density),
                                FluidAction.EXECUTE);
                    } else {
                        // too little for a whole mB yet, that's not a full tank
                        filledSteam = 1;
                    }
                }
                if (this.hasNoWater && hasDrainedWater) {
                    GTUtil.doExplosion(getLevel(), getBlockPos(), 2.0f);
                } else {
                    this.hasNoWater = !hasDrainedWater;
                }
                if (filledSteam == 0 && hasDrainedWater && getLevel() instanceof ServerLevel serverLevel) {
                    final float x = getBlockPos().getX() + 0.5F;
                    final float y = getBlockPos().getY() + 0.5F;
                    final float z = getBlockPos().getZ() + 0.5F;

                    serverLevel.sendParticles(ParticleTypes.CLOUD,
                            x + getFrontFacing().getStepX() * 0.6,
                            y + getFrontFacing().getStepY() * 0.6,
                            z + getFrontFacing().getStepZ() * 0.6,
                            7 + GTValues.RNG.nextInt(3),
                            getFrontFacing().getStepX() / 2.0,
                            getFrontFacing().getStepY() / 2.0,
                            getFrontFacing().getStepZ() / 2.0, 0.1);

                    if (ConfigHolder.INSTANCE.machines.machineSounds) {
                        getLevel().playSound(null, x, y, z, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 1.0f,
                                1.0f);
                    }

                    // bypass capability check for special case behavior
                    steamTank.drainInternal(VENTED_STEAM, FluidAction.EXECUTE);
                    venting = true;
                } else if (steamTank.getFluidInTank(0).getAmount() < steamTank.getTankCapacity(0) - VENTED_STEAM) {
                    venting = false;
                }
            } else {
                this.hasNoWater = false;
            }
        }
        updateSteamSubscription();
        syncDataHolder.markClientSyncFieldDirty("currentTemperature");
    }

    protected int getCooldownInterval() {
        return isHighPressure ? 40 : 45;
    }

    protected int getCoolDownRate() {
        return 1;
    }

    public int getMaxTemperature() {
        return isHighPressure ? 1000 : 500;
    }

    private double getTemperaturePercent() {
        return currentTemperature / (getMaxTemperature() * 1.0);
    }

    protected abstract long getBaseSteamOutput();

    /** Returns the current total steam output every 10 ticks, measured in mB of low pressure steam. */
    public long getTotalSteamOutput() {
        if (currentTemperature < 100) return 0;
        return (long) (getBaseSteamOutput() * ((float) currentTemperature / getMaxTemperature()) / 2);
    }

    /**
     * Recipe Modifier for <b>Steam Boiler Machines</b> - can be used as a valid {@link RecipeModifier}
     * <p>
     * Duration is multiplied by {@code 0.5} if the machine is high pressure
     * 
     * @param machine a {@link SteamBoilerMachine}
     * @param recipe  recipe
     * @return A {@link ModifierFunction} for the given Steam Boiler
     */
    public static ModifierFunction recipeModifier(MetaMachine machine, GTRecipe recipe) {
        if (!(machine instanceof SteamBoilerMachine boilerMachine)) {
            return RecipeModifier.nullWrongType(SteamBoilerMachine.class, machine);
        }
        if (!boilerMachine.isHighPressure) return ModifierFunction.IDENTITY;

        return ModifierFunction.builder()
                .durationMultiplier(0.5)
                .build();
    }

    @Override
    public boolean onWorking() {
        boolean value = super.onWorking();
        if (currentTemperature < getMaxTemperature()) {
            currentTemperature = Math.max(1, currentTemperature);
            updateSteamSubscription();
        }
        return value;
    }

    @Override
    public void afterWorking() {
        super.afterWorking();
        this.timeBeforeCoolingDown = getCooldownInterval();
    }

    //////////////////////////////////////
    // ******* Interaction *******//
    //////////////////////////////////////

    @Override
    protected InteractionResult onSoftMalletClick(ExtendedUseOnContext context) {
        if (!isRemote()) {
            context.getPlayer().sendSystemMessage(Component.translatable("common.gtceu.workable.cannot_disable"));
        }
        return InteractionResult.sidedSuccess(getLevel().isClientSide);
    }

    @Override
    public InteractionResult onUseWithItem(ExtendedUseOnContext context) {
        if (FluidUtil.getFluidHandler(context.getItemInHand()).isPresent()) {
            if (isRemote()) {
                return InteractionResult.SUCCESS;
            }
            if (FluidUtil.interactWithFluidHandler(context.getPlayer(), context.getHand(), waterTank)) {
                return InteractionResult.CONSUME;
            }
            return InteractionResult.PASS;
        }
        return super.onUseWithItem(context);
    }

    //////////////////////////////////////
    // ********** GUI ***********//
    //////////////////////////////////////

    @Override
    public MachineUIPanelBuilder getPanelBuilder(PosGuiData data, PanelSyncManager syncManager, UISettings settings) {
        return MachineUIPanelBuilder.defaultSteamMachinePanelBuilder(this);
    }

    @Override
    public void buildMainUI(ParentWidget<?> mainWidget, PosGuiData guiData, PanelSyncManager syncManager,
                            UISettings settings) {
        UITexture emptyGauge = isHighPressure() ? GTGuiTextures.PROGRESS_BAR_BOILER_EMPTY_STEEL :
                GTGuiTextures.PROGRESS_BAR_BOILER_EMPTY_BRONZE;
        UITexture dial = isHighPressure() ? GTGuiTextures.BOILER_DIAL_STEEL : GTGuiTextures.BOILER_DIAL_BRONZE;

        Flow gauges = Flow.row()
                .coverChildren()
                .childPadding(6)
                .crossAxisAlignment(Alignment.CrossAxis.CENTER);
        addHeatSource(gauges, syncManager);
        gauges.child(new FluidSlot()
                .syncHandler(new FluidSlotSyncHandler(waterTank.getStorages()[0]))
                .size(14, GTBoilerWidgets.GAUGE_HEIGHT)
                .alwaysShowFull(false))
                .child(GTBoilerWidgets.createThermometer(this, syncManager, emptyGauge))
                .child(GTBoilerWidgets.createSteamDial(this, syncManager, dial,
                        "gui.gtceu.machine.boiler.steam_tank", 100))
                .child(new FluidSlot()
                        .syncHandler(new FluidSlotSyncHandler(steamTank.getStorages()[0])
                                .canFillSlot(false).canDrainSlot(true))
                        .alwaysShowFull(true)
                        .size(18));

        mainWidget.child(Flow.col()
                .coverChildren()
                .margin(4, 4)
                .childPadding(4)
                .child(gauges)
                .child(new ParentWidget<>()
                        .size(STATUS_PANEL_WIDTH, STATUS_PANEL_HEIGHT)
                        .themeOverride(GTGuiTheme.MULTIBLOCK_DISPLAY.getId())
                        .background(GTGuiTextures.DISPLAY.getSubArea(0f, 0f, 1f, 0.4f))
                        .child(GTBoilerWidgets.createStatusLines(this, syncManager, STATUS_PANEL_WIDTH - 8)
                                .left(4).top(4))));
    }

    /**
     * Add the widgets of whatever heats this boiler to the start of the gauge row.
     */
    protected void addHeatSource(Flow gauges, PanelSyncManager syncManager) {}

    //////////////////////////////////////
    // ******** Readout *********//
    //////////////////////////////////////

    @Override
    public BoilerStatus getBoilerStatus() {
        boolean burning = recipeLogic.isWorking();
        boolean hasWater = !waterTank.getFluidInTank(0).isEmpty();
        if (currentTemperature < BOILING_TEMPERATURE) {
            if (!burning) return BoilerStatus.IDLE;
            return hasWater ? BoilerStatus.HEATING : BoilerStatus.HEATING_NO_WATER;
        }
        if (hasNoWater || !hasWater) return BoilerStatus.DRY;
        if (getWaterSeconds() < LOW_WATER_SECONDS) return BoilerStatus.LOW_WATER;
        if (venting) return BoilerStatus.FULL;
        if (!burning) return BoilerStatus.COOLING;
        return currentTemperature < getMaxTemperature() ? BoilerStatus.WARMING_UP : BoilerStatus.WORKING;
    }

    @Override
    public int getBoilerStatusSeconds() {
        return switch (getBoilerStatus()) {
            case HEATING, HEATING_NO_WATER -> getHeatingSeconds(BOILING_TEMPERATURE);
            case WARMING_UP -> getHeatingSeconds(getMaxTemperature());
            case COOLING -> getCoolingSeconds();
            case DRY -> recipeLogic.isWorking() ? 0 : Math.max(1, getCoolingSeconds());
            case LOW_WATER -> getWaterSeconds();
            case IDLE, PLUG_MELTED, WORKING, FULL, OVERPRESSURE, VALVE_OPEN, OUT_OF_WATER -> 0;
        };
    }

    private int getHeatingSeconds(int temperature) {
        return (temperature - currentTemperature) * (isHighPressure ? 12 : 24) / 20;
    }

    /**
     * @return seconds until the boiler is colder than {@link #BOILING_TEMPERATURE}
     */
    private int getCoolingSeconds() {
        int steps = Mth.positiveCeilDiv(currentTemperature - BOILING_TEMPERATURE + 1, getCoolDownRate());
        return (timeBeforeCoolingDown + (steps - 1) * (getCooldownInterval() + 1)) / 20;
    }

    @Override
    public int getSteamRateTenths() {
        // the output is per 10 ticks already
        return getBoilerStatus() == BoilerStatus.DRY ? 0 : (int) getTotalSteamOutput() / getSteamGrade().getDensity();
    }

    @Override
    public int getWaterSeconds() {
        // 1 mB every 10 ticks
        return currentTemperature < BOILING_TEMPERATURE ? 0 : waterTank.getFluidInTank(0).getAmount() / 2;
    }

    @Override
    public double getSteamFill() {
        return (double) steamTank.getFluidInTank(0).getAmount() / steamTank.getTankCapacity(0);
    }

    //////////////////////////////////////
    // ********* Client *********//
    //////////////////////////////////////

    @Override
    public void animateTick(RandomSource random) {
        if (isActive()) {
            final BlockPos pos = getBlockPos();
            float x = pos.getX() + 0.5F;
            float z = pos.getZ() + 0.5F;

            final var facing = getFrontFacing();
            final float horizontalOffset = random.nextFloat() * 0.6F - 0.3F;
            final float y = pos.getY() + random.nextFloat() * 0.375F;

            if (facing.getAxis() == Direction.Axis.X) {
                if (facing.getAxisDirection() == Direction.AxisDirection.POSITIVE) x += 0.52F;
                else x -= 0.52F;
                z += horizontalOffset;
            } else if (facing.getAxis() == Direction.Axis.Z) {
                if (facing.getAxisDirection() == Direction.AxisDirection.POSITIVE) z += 0.52F;
                else z -= 0.52F;
                x += horizontalOffset;
            }
            randomDisplayTick(random, x, y, z);
        }
    }

    protected void randomDisplayTick(RandomSource random, float x, float y, float z) {
        getLevel().addParticle(isHighPressure ? ParticleTypes.LARGE_SMOKE : ParticleTypes.SMOKE, x, y, z, 0, 0, 0);
        getLevel().addParticle(ParticleTypes.FLAME, x, y, z, 0, 0, 0);
    }

    @Override
    public List<Component> getDataInfo(PortableScannerBehavior.DisplayMode mode) {
        if (mode == PortableScannerBehavior.DisplayMode.SHOW_ALL ||
                mode == PortableScannerBehavior.DisplayMode.SHOW_MACHINE_INFO) {
            return Collections.singletonList(Component.translatable("gui.gtceu.machine.boiler.heat",
                    FormattingUtil.formatNumbers((int) (getTemperaturePercent() * 100))));
        }
        return new ArrayList<>();
    }
}
