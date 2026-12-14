package com.gregtechceu.gtceu.common.machine.multiblock.steam;

import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.recipe.*;
import com.gregtechceu.gtceu.api.fluids.GTFluid;
import com.gregtechceu.gtceu.api.fluids.SteamGrade;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.TickableSubscription;
import com.gregtechceu.gtceu.api.machine.feature.IMuiMachine;
import com.gregtechceu.gtceu.api.machine.feature.IVoidable;
import com.gregtechceu.gtceu.api.machine.multiblock.WorkableMultiblockMachine;
import com.gregtechceu.gtceu.api.machine.steam.BoilerStatus;
import com.gregtechceu.gtceu.api.machine.steam.IBoilerReadout;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableFluidTank;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.api.recipe.GTRecipe;
import com.gregtechceu.gtceu.api.recipe.ingredient.FluidIngredient;
import com.gregtechceu.gtceu.api.recipe.modifier.ModifierFunction;
import com.gregtechceu.gtceu.api.recipe.modifier.RecipeModifier;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.api.sync_system.annotations.SyncToClient;
import com.gregtechceu.gtceu.api.transfer.item.CustomItemStackHandler;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.machine.multiblock.part.SafetyValvePartMachine;
import com.gregtechceu.gtceu.common.mui.GTBoilerWidgets;
import com.gregtechceu.gtceu.common.mui.GTGuiTextures;
import com.gregtechceu.gtceu.config.ConfigHolder;
import com.gregtechceu.gtceu.utils.GTUtil;

import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fluids.FluidStack;

import brachy.modularui.api.drawable.Text;
import brachy.modularui.api.widget.IWidget;
import brachy.modularui.drawable.progress.ProgressDrawable;
import brachy.modularui.factory.PosGuiData;
import brachy.modularui.screen.UISettings;
import brachy.modularui.utils.Alignment;
import brachy.modularui.utils.Color;
import brachy.modularui.value.sync.BooleanSyncValue;
import brachy.modularui.value.sync.DoubleSyncValue;
import brachy.modularui.value.sync.EnumSyncValue;
import brachy.modularui.value.sync.IntSyncValue;
import brachy.modularui.value.sync.PanelSyncManager;
import brachy.modularui.widget.ParentWidget;
import brachy.modularui.widgets.ButtonWidget;
import brachy.modularui.widgets.ProgressWidget;
import brachy.modularui.widgets.SliderWidget;
import brachy.modularui.widgets.layout.Flow;
import brachy.modularui.widgets.slot.ItemSlot;
import brachy.modularui.widgets.slot.ModularSlot;
import lombok.Getter;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.function.ObjIntConsumer;
import java.util.function.Predicate;

public class LargeBoilerMachine extends WorkableMultiblockMachine
                                implements IMuiMachine, IVoidable, IBoilerReadout {

    public static final int TICKS_PER_STEAM_GENERATION = 5;
    public static final int MIN_THROTTLE = 25, MAX_THROTTLE = 100;
    private static final int THROTTLE_STEP = 5;
    private static final int THROTTLE_WIDTH = 88;

    @Getter
    public final int maxTemperature, heatSpeed;
    @SaveField
    @Getter
    private int currentTemperature, throttle;
    @Nullable
    protected TickableSubscription temperatureSubs;
    /** Steam of the last cycle in mB of low pressure steam, and the part which didn't fit into the output hatches */
    private int steamGenerated, steamLost;
    /** Dense steam doesn't come out in whole mB, the rest waits here. Measured in mB of low pressure steam */
    @SaveField
    private int steamRemainder;

    /** Pressure in percent of the working pressure */
    public static final int NORMAL_PRESSURE = 100, VALVE_PRESSURE = 110, WARNING_PRESSURE = 125, BURST_PRESSURE = 150;
    /** Time from the working pressure to the explosion if the boiler runs at full power and nobody takes any steam */
    public static final int BURST_SECONDS = 60;
    /** Time from the moment the water is gone to the explosion */
    public static final int DRY_TICKS = 10 * 20;
    private static final float PRESSURE_RISE_PER_CYCLE = (float) (BURST_PRESSURE - NORMAL_PRESSURE) *
            TICKS_PER_STEAM_GENERATION / (BURST_SECONDS * 20);

    @SaveField
    @Getter
    private float pressure = 0;
    @SaveField
    private int dryTicks = 0;
    /** The plug melts after this time without water, long before the explosion */
    public static final int PLUG_TICKS = DRY_TICKS / 2;
    @SaveField
    public final CustomItemStackHandler plugSlot;
    @SaveField
    private boolean plugMelted = false;
    /** The best steam this boiler is strong enough for */
    @Getter
    private final SteamGrade maxSteamGrade;
    @SaveField
    private int steamGradeIndex = 0;

    /** The rest of the width is for the slot of the fusible plug */
    private static final int PANEL_WIDTH = MULTI_UI_TEXT_PANEL_WIDTH - 22;
    private static final int STATUS_PANEL_HEIGHT = 74;
    /** The player is warned if the water lasts for less than this */
    private static final int LOW_WATER_SECONDS = 30;

    public LargeBoilerMachine(BlockEntityCreationInfo info, int maxTemperature, int heatSpeed) {
        this(info, maxTemperature, heatSpeed, SteamGrade.LOW);
    }

    public LargeBoilerMachine(BlockEntityCreationInfo info, int maxTemperature, int heatSpeed,
                              SteamGrade maxSteamGrade) {
        super(info, new LargeBoilerRecipeLogic());
        this.maxSteamGrade = maxSteamGrade;
        this.plugSlot = new CustomItemStackHandler(1);
        this.plugSlot.setFilter(stack -> stack.is(GTItems.FUSIBLE_PLUG.get()));
        this.plugSlot.setOnContentsChanged(this::onPlugChanged);
        this.maxTemperature = maxTemperature;
        this.heatSpeed = heatSpeed;
        this.throttle = 100;
    }

    //////////////////////////////////////
    // ****** Recipe Logic ******//
    //////////////////////////////////////

    @Override
    public LargeBoilerMachine.LargeBoilerRecipeLogic getRecipeLogic() {
        return (LargeBoilerMachine.LargeBoilerRecipeLogic) super.getRecipeLogic();
    }

    @Override
    public void formStructure(@NotNull String substructureName) {
        super.formStructure(substructureName);
        updateSteamSubscription();
    }

    @Override
    public void invalidateStructure(String name) {
        super.invalidateStructure(name);
        // the steam is gone through the hole in the wall
        pressure = 0;
        dryTicks = 0;
        steamLost = 0;
        updateSteamSubscription();
    }

    @Override
    public void onUnload() {
        if (temperatureSubs != null) {
            temperatureSubs.unsubscribe();
            temperatureSubs = null;
        }
        super.onUnload();
    }

    protected void updateSteamSubscription() {
        if (currentTemperature > 0) {
            temperatureSubs = subscribeServerTick(temperatureSubs, this::updateCurrentTemperature);
        } else if (temperatureSubs != null) {
            temperatureSubs.unsubscribe();
            temperatureSubs = null;
        }
    }

    @SuppressWarnings("unchecked")
    protected void updateCurrentTemperature() {
        if (recipeLogic.isWorking()) {
            plugMelted = false;
            if (getOffsetTimer() % 10 == 0) {
                if (currentTemperature < getMaxTemperature()) {
                    currentTemperature = Mth.clamp(currentTemperature + heatSpeed * 10, 0, getMaxTemperature());
                }
            }
        } else if (currentTemperature > 0) {
            currentTemperature -= getCoolDownRate();
        }

        if (isFormed() && getOffsetTimer() % TICKS_PER_STEAM_GENERATION == 0) {
            var maxDrain = getWaterPerCycle();
            steamLost = 0;
            if (!isSteaming()) { // too cold, or the throttle is too low to use any water
                steamGenerated = 0;
                dryTicks = 0;
            } else {
                // drain water, both kinds are fine
                var drainWater = List.of(FluidIngredient.of(
                        List.of(Fluids.WATER, GTMaterials.DistilledWater.getFluid()), maxDrain, null));
                List<IRecipeHandler<?>> inputTanks = new ArrayList<>();
                inputTanks.addAll(getCapabilitiesFlat(IO.IN, FluidRecipeCapability.CAP));
                inputTanks.addAll(getCapabilitiesFlat(IO.BOTH, FluidRecipeCapability.CAP));
                for (IRecipeHandler<?> tank : inputTanks) {
                    drainWater = (List<FluidIngredient>) tank.handleRecipe(IO.IN, null, drainWater, false);
                    if (drainWater.isEmpty()) {
                        break;
                    }
                }
                var drained = drainWater.isEmpty() ? maxDrain : maxDrain - drainWater.get(0).getAmount();

                steamGenerated = drained * ConfigHolder.INSTANCE.machines.largeBoilers.steamPerWater;

                if (drained > 0) {
                    // fill steam
                    SteamGrade grade = getSteamGrade();
                    int total = steamGenerated + steamRemainder;
                    steamRemainder = total % grade.getDensity();
                    var fillSteam = List.of(FluidIngredient.of(grade.getFluid(total / grade.getDensity())));
                    List<IRecipeHandler<?>> outputTanks = new ArrayList<>();
                    outputTanks.addAll(getCapabilitiesFlat(IO.OUT, FluidRecipeCapability.CAP));
                    outputTanks.addAll(getCapabilitiesFlat(IO.BOTH, FluidRecipeCapability.CAP));
                    for (IRecipeHandler<?> tank : outputTanks) {
                        fillSteam = (List<FluidIngredient>) tank.handleRecipe(IO.OUT, null, fillSteam, false);
                        if (fillSteam.isEmpty()) break;
                    }
                    if (!fillSteam.isEmpty()) steamLost = fillSteam.get(0).getAmount() * grade.getDensity();
                }

                if (drained < maxDrain) {
                    dryTicks += TICKS_PER_STEAM_GENERATION;
                } else {
                    dryTicks = Math.max(0, dryTicks - 2 * TICKS_PER_STEAM_GENERATION);
                }
            }
            updatePressure();

            if (dryTicks >= PLUG_TICKS && !plugSlot.getStackInSlot(0).isEmpty()) {
                meltPlug();
            }
            boolean burst = pressure >= BURST_PRESSURE && ConfigHolder.INSTANCE.machines.pressureAccidents;
            if (burst || dryTicks >= DRY_TICKS) {
                explode();
                return;
            }
        }
        updateSteamSubscription();
    }

    /**
     * The pressure only depends on steam which nobody takes. A boiler which gets rid of its steam stays at 100%.
     */
    private void updatePressure() {
        if (!isSteaming()) {
            pressure = Math.max(0, pressure - 1);
        } else if (steamLost <= 0) {
            pressure = pressure < NORMAL_PRESSURE ? Math.min(NORMAL_PRESSURE, pressure + 1) :
                    Math.max(NORMAL_PRESSURE, pressure - 0.5f);
        } else if (pressure < NORMAL_PRESSURE) {
            pressure = Math.min(NORMAL_PRESSURE, pressure + 5);
        } else {
            pressure = Math.min(BURST_PRESSURE, pressure + getPressureRise());
        }

        if (pressure >= VALVE_PRESSURE && steamLost > 0) {
            SafetyValvePartMachine valve = getSafetyValve();
            if (valve != null) {
                pressure = VALVE_PRESSURE;
                valve.release();
            }
        }
        if (pressure >= WARNING_PRESSURE && getLevel().getGameTime() % 20 < TICKS_PER_STEAM_GENERATION) {
            whistle();
        }
    }

    private float getPressureRise() {
        float fullOutput = maxTemperature * TICKS_PER_STEAM_GENERATION;
        return PRESSURE_RISE_PER_CYCLE * Math.min(1, steamLost / fullOutput);
    }

    private @Nullable SafetyValvePartMachine getSafetyValve() {
        for (var part : getParts()) {
            if (part instanceof SafetyValvePartMachine valve) return valve;
        }
        return null;
    }

    /**
     * The plug in the wall of the firebox melts when no water cools it. Steam puts out the fire, the boiler is saved.
     * It stays off until the player replaces the plug, automatic fuel would heat it up again without any protection.
     */
    private void meltPlug() {
        plugSlot.setStackInSlot(0, ItemStack.EMPTY);
        plugMelted = true;
        currentTemperature = BOILING_TEMPERATURE / 2;
        pressure = 0;
        dryTicks = 0;
        steamLost = 0;
        recipeLogic.interruptRecipe();
        recipeLogic.setWorkingEnabled(false);
        setChanged();

        if (!(getLevel() instanceof ServerLevel serverLevel)) return;
        Vec3 pos = Vec3.atCenterOf(getBlockPos().below()).relative(getFrontFacing(), 0.6);
        serverLevel.sendParticles(ParticleTypes.CLOUD, pos.x, pos.y, pos.z, 60, 0.8, 0.3, 0.8, 0.15);
        if (ConfigHolder.INSTANCE.machines.machineSounds) {
            serverLevel.playSound(null, getBlockPos(), SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1.0f, 0.8f);
        }
    }

    private void onPlugChanged() {
        setChanged();
        if (plugMelted && !isRemote() && !plugSlot.getStackInSlot(0).isEmpty()) {
            plugMelted = false;
            recipeLogic.setWorkingEnabled(true);
        }
    }

    @Override
    public void onMachineDestroyed() {
        super.onMachineDestroyed();
        plugSlot.dropInventoryInWorld(getLevel(), getBlockPos());
    }

    private void whistle() {
        if (!(getLevel() instanceof ServerLevel serverLevel)) return;
        Vec3 pos = Vec3.atCenterOf(getBlockPos()).relative(getFrontFacing(), 0.6);
        serverLevel.sendParticles(ParticleTypes.CLOUD, pos.x, pos.y + 0.5, pos.z, 10, 0.5, 0.5, 0.5, 0.05);
        if (ConfigHolder.INSTANCE.machines.machineSounds) {
            serverLevel.playSound(null, getBlockPos(), SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 1.0f, 1.6f);
        }
    }

    private void explode() {
        GTUtil.doExplosion(getLevel(), getBlockPos(), 2f);
        var center = getBlockPos().below().relative(getFrontFacing().getOpposite());
        if (GTValues.RNG.nextInt(100) > 80) {
            GTUtil.doExplosion(getLevel(), center, 2f);
        }
        for (Direction x : Direction.Plane.HORIZONTAL) {
            for (Direction y : Direction.Plane.HORIZONTAL) {
                if (GTValues.RNG.nextInt(100) > 80) {
                    GTUtil.doExplosion(getLevel(), center.relative(x).relative(y), 2f);
                }
            }
        }
    }

    public SteamGrade getSteamGrade() {
        return SteamGrade.values()[Mth.clamp(steamGradeIndex, 0, maxSteamGrade.ordinal())];
    }

    /**
     * Choose the steam to make. The old steam is let out of the output hatches, the new one couldn't get in otherwise.
     */
    public void setSteamGrade(SteamGrade grade) {
        if (grade.ordinal() > maxSteamGrade.ordinal() || grade == getSteamGrade()) return;
        steamGradeIndex = grade.ordinal();
        steamRemainder = 0;
        forEachTank(IO.OUT, (tank, i) -> {
            if (GTFluid.getPressure(tank.getFluidInTank(i).getFluid()) > 0) tank.setFluidInTank(i, FluidStack.EMPTY);
        });
        setChanged();
    }

    protected int getCoolDownRate() {
        return 1;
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

    private void setThrottle(int newThrottle) {
        this.throttle = Mth.clamp(newThrottle, MIN_THROTTLE, MAX_THROTTLE);
        getRecipeLogic().setCurrentThrottle(throttle);
    }

    /**
     * Recipe Modifier for <b>Large Boiler Machines</b> - can be used as a valid {@link RecipeModifier}
     * <p>
     * Does not modify recipe. Real recipe duration is determined by
     * {@link LargeBoilerRecipeLogic#modifyFuelBurnTime(int)}
     * </p>
     * 
     * @param machine a {@link LargeBoilerMachine}
     * @param recipe  recipe
     * @return A {@link ModifierFunction} for the given Large Boiler and recipe
     */
    public static ModifierFunction recipeModifier(MetaMachine machine, GTRecipe recipe) {
        return ModifierFunction.IDENTITY;
    }

    @Override
    public void buildMainUI(ParentWidget<?> mainWidget, PosGuiData guiData, PanelSyncManager syncManager,
                            UISettings settings) {
        DoubleSyncValue water = new DoubleSyncValue(this::getWaterFill);
        syncManager.syncValue("boilerWaterFill", water);
        IntSyncValue throttle = new IntSyncValue(() -> this.throttle, this::setThrottle).allowC2S();
        syncManager.syncValue("throttle", throttle);

        Flow gauges = Flow.row()
                .coverChildren()
                .childPadding(8)
                .crossAxisAlignment(Alignment.CrossAxis.CENTER)
                .child(new ProgressWidget()
                        .size(14, GTBoilerWidgets.GAUGE_HEIGHT)
                        .texture(GTGuiTextures.PROGRESS_BAR_BOILER_EMPTY_STEEL,
                                GTGuiTextures.PROGRESS_BAR_BOILER_WATER, ProgressDrawable.Direction.UP)
                        .value(water)
                        .tooltipAutoUpdate(true)
                        .tooltipDynamic(t -> t.addLine(Component.translatable("gui.gtceu.machine.boiler.water_hatches",
                                Math.round(water.getDoubleValue() * 100)))))
                .child(GTBoilerWidgets.createThermometer(this, syncManager,
                        GTGuiTextures.PROGRESS_BAR_BOILER_EMPTY_STEEL))
                .child(GTBoilerWidgets.createSteamDial(this, syncManager, GTGuiTextures.BOILER_DIAL_STEEL,
                        "gui.gtceu.machine.boiler.pressure", BURST_PRESSURE))
                .child(Flow.col()
                        .width(THROTTLE_WIDTH)
                        .coverChildrenHeight()
                        .childPadding(4)
                        .crossAxisAlignment(Alignment.CrossAxis.START)
                        .child(Text.dynamic(() -> Component.translatable("gui.gtceu.machine.boiler.throttle",
                                throttle.getIntValue())).asWidget()
                                .tooltip(t -> t.addLine(
                                        Component.translatable("gui.gtceu.machine.large_boiler.throttle.tooltip"))))
                        .child(new SliderWidget()
                                .size(THROTTLE_WIDTH, 12)
                                .background(GTGuiTextures.SLOT_STEEL)
                                .bounds(MIN_THROTTLE, MAX_THROTTLE)
                                .stopper(THROTTLE_STEP)
                                .stopperTexture(null)
                                .value(throttle))
                        .childIf(maxSteamGrade != SteamGrade.LOW, () -> createGradeButton(syncManager)));

        mainWidget.child(Flow.col()
                .coverChildren()
                .margin(4, 2)
                .childPadding(4)
                .child(gauges)
                .child(Flow.row()
                        .coverChildren()
                        .childPadding(4)
                        .child(getMainTextPanel(syncManager, PANEL_WIDTH, STATUS_PANEL_HEIGHT))
                        .child(new ItemSlot()
                                .slot(new ModularSlot(plugSlot, 0).accessibility(true, true).singletonSlotGroup())
                                .backgroundOverlay(GTGuiTextures.FUSIBLE_PLUG_OVERLAY)
                                .tooltip(t -> t.addLine(
                                        Component.translatable("gui.gtceu.machine.boiler.plug_slot"))))));
    }

    private IWidget createGradeButton(PanelSyncManager syncManager) {
        EnumSyncValue<SteamGrade> grade = new EnumSyncValue<>(SteamGrade.class, this::getSteamGrade,
                this::setSteamGrade).allowC2S();
        syncManager.syncValue("steamGrade", grade);
        return new ButtonWidget<>()
                .size(THROTTLE_WIDTH, 16)
                .child(Text.dynamic(() -> Component.translatable("gui.gtceu.machine.boiler.grade",
                        grade.getValue().getPressure())).asWidget()
                        .color(Color.WHITE.main).shadow(true).center())
                .tooltipAutoUpdate(true)
                .tooltipDynamic(t -> {
                    t.addLine(grade.getValue().getTooltip());
                    t.addLine(Component.translatable("gui.gtceu.machine.boiler.grade.tooltip"));
                })
                .onMousePressed((context, button) -> {
                    grade.setValue(SteamGrade.values()[(grade.getValue().ordinal() + 1) %
                            (maxSteamGrade.ordinal() + 1)], true, true);
                    return true;
                });
    }

    @Override
    public List<IWidget> getWidgetsForDisplay(PanelSyncManager syncManager) {
        List<IWidget> widgets = new ArrayList<>();
        BooleanSyncValue isFormed = syncManager.getOrCreateSyncHandler("isFormed", BooleanSyncValue.class,
                () -> new BooleanSyncValue(this::isFormed));
        widgets.add(GTBoilerWidgets.createStatusLines(this, syncManager, PANEL_WIDTH - 12)
                .setEnabledIf(w -> isFormed.getBoolValue()));
        return widgets;
    }

    //////////////////////////////////////
    // ******** Readout *********//
    //////////////////////////////////////

    /**
     * @return water used every {@link #TICKS_PER_STEAM_GENERATION} ticks at the current temperature, in mB
     */
    private int getWaterPerCycle() {
        return currentTemperature * throttle * TICKS_PER_STEAM_GENERATION /
                (ConfigHolder.INSTANCE.machines.largeBoilers.steamPerWater * 100);
    }

    private boolean isSteaming() {
        return currentTemperature >= BOILING_TEMPERATURE && getWaterPerCycle() > 0;
    }

    /**
     * Sums up the amount and the capacity of all tanks which contain the given fluid.
     *
     * @param countEmpty if the capacity of empty tanks is included
     */
    private FluidSpace countFluid(IO io, Predicate<FluidStack> filter, boolean countEmpty) {
        long[] sum = new long[2];
        forEachTank(io, (tank, i) -> {
            FluidStack stack = tank.getFluidInTank(i);
            if (stack.isEmpty() ? !countEmpty : !filter.test(stack)) return;
            sum[0] += stack.getAmount();
            sum[1] += tank.getTankCapacity(i);
        });
        return new FluidSpace(sum[0], sum[1]);
    }

    private void forEachTank(IO io, ObjIntConsumer<NotifiableFluidTank> action) {
        for (IO handlerIO : new IO[] { io, IO.BOTH }) {
            for (IRecipeHandler<?> handler : getCapabilitiesFlat(handlerIO, FluidRecipeCapability.CAP)) {
                if (!(handler instanceof NotifiableFluidTank tank)) continue;
                for (int i = 0; i < tank.getTanks(); i++) {
                    action.accept(tank, i);
                }
            }
        }
    }

    private FluidSpace countWater() {
        return countFluid(IO.IN, stack -> stack.getFluid() == Fluids.WATER ||
                stack.getFluid() == GTMaterials.DistilledWater.getFluid(), false);
    }

    private double getWaterFill() {
        return countWater().fill();
    }

    @Override
    public double getSteamFill() {
        return pressure / BURST_PRESSURE;
    }

    @Override
    public int getSteamRateTenths() {
        return isSteaming() ? steamGenerated * 10 / TICKS_PER_STEAM_GENERATION / getSteamGrade().getDensity() : 0;
    }

    @Override
    public int getWaterSeconds() {
        if (!isSteaming()) return 0;
        return (int) (countWater().amount() / getWaterPerCycle() * TICKS_PER_STEAM_GENERATION / 20);
    }

    @Override
    public BoilerStatus getBoilerStatus() {
        if (plugMelted) return BoilerStatus.PLUG_MELTED;
        boolean burning = recipeLogic.isWorking();
        if (!isSteaming()) {
            if (!burning) return BoilerStatus.IDLE;
            return countWater().amount() > 0 ? BoilerStatus.HEATING : BoilerStatus.HEATING_NO_WATER;
        }
        if (dryTicks > 0) return BoilerStatus.OUT_OF_WATER;
        if (steamLost > 0) {
            if (getSafetyValve() != null) return BoilerStatus.VALVE_OPEN;
            return ConfigHolder.INSTANCE.machines.pressureAccidents ? BoilerStatus.OVERPRESSURE : BoilerStatus.FULL;
        }
        if (getWaterSeconds() < LOW_WATER_SECONDS) return BoilerStatus.LOW_WATER;
        if (!burning) return BoilerStatus.COOLING;
        return currentTemperature < getMaxTemperature() ? BoilerStatus.WARMING_UP : BoilerStatus.WORKING;
    }

    @Override
    public int getBoilerStatusSeconds() {
        return switch (getBoilerStatus()) {
            case HEATING, HEATING_NO_WATER -> getHeatingSeconds(BOILING_TEMPERATURE);
            case WARMING_UP -> getHeatingSeconds(getMaxTemperature());
            case COOLING -> (currentTemperature - BOILING_TEMPERATURE) / getCoolDownRate() / 20;
            case LOW_WATER -> getWaterSeconds();
            case OUT_OF_WATER -> (DRY_TICKS - dryTicks) / 20;
            case OVERPRESSURE -> (int) ((BURST_PRESSURE - Math.max(pressure, NORMAL_PRESSURE)) / getPressureRise() *
                    TICKS_PER_STEAM_GENERATION / 20);
            case IDLE, PLUG_MELTED, WORKING, FULL, VALVE_OPEN, DRY -> 0;
        };
    }

    private int getHeatingSeconds(int temperature) {
        return Math.max(0, temperature - currentTemperature) / heatSpeed / 20;
    }

    private record FluidSpace(long amount, long capacity) {

        double fill() {
            return capacity == 0 ? 0 : (double) amount / capacity;
        }
    }

    public static class LargeBoilerRecipeLogic extends RecipeLogic {

        @SaveField
        @SyncToClient
        @Getter
        int currentThrottle;

        public LargeBoilerRecipeLogic() {
            super();
            currentThrottle = 100;
        }

        @Override
        public LargeBoilerMachine getMachine() {
            return (LargeBoilerMachine) super.getMachine();
        }

        @Override
        protected List<Class<?>> validMachineClasses() {
            return List.of(LargeBoilerMachine.class);
        }

        public void setCurrentThrottle(int newThrottle) {
            this.modifyFuelBurnTime(newThrottle);
            this.currentThrottle = newThrottle;
            syncDataHolder.markClientSyncFieldDirty("currentThrottle");
        }

        @Override
        public void setupRecipe(GTRecipe recipe) {
            super.setupRecipe(recipe);
            if (lastRecipe != null) {
                setCurrentThrottle(getMachine().getThrottle());
            }
        }

        public void modifyFuelBurnTime(int newThrottle) {
            if (lastRecipe != null) {
                double newThrottleMultiplier = (double) currentThrottle / newThrottle;
                duration = (int) Math.round(lastRecipe.duration / (newThrottle / 100.0));
                progress = (int) Math.round(newThrottleMultiplier * progress);
            }
        }
    }
}
