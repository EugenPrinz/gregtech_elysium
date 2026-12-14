package com.gregtechceu.gtceu.radiation.reactor;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.IControllable;
import com.gregtechceu.gtceu.api.capability.recipe.FluidRecipeCapability;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.capability.recipe.ItemRecipeCapability;
import com.gregtechceu.gtceu.api.machine.feature.IMuiMachine;
import com.gregtechceu.gtceu.api.machine.mui.MachineUIPanel;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.part.MultiblockPartMachine;
import com.gregtechceu.gtceu.api.machine.property.GTMachineModelProperties;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableFluidTank;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableItemStackHandler;
import com.gregtechceu.gtceu.api.machine.trait.recipe.RecipeLogic;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.api.sync_system.annotations.SyncToClient;
import com.gregtechceu.gtceu.api.transfer.item.CustomItemStackHandler;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.mui.GTGuiTextures;
import com.gregtechceu.gtceu.config.ConfigHolder;
import com.gregtechceu.gtceu.radiation.IRadiationSource;
import com.gregtechceu.gtceu.radiation.RadiationContent;
import com.gregtechceu.gtceu.radiation.RadiationField;
import com.gregtechceu.gtceu.radiation.RadiationShape;
import com.gregtechceu.gtceu.radiation.reactor.ReactorAssembly.Kind;
import com.gregtechceu.gtceu.radiation.reactor.ReactorAssembly.ReactorType;
import com.gregtechceu.gtceu.utils.GTUtil;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import net.minecraftforge.items.ItemHandlerHelper;

import brachy.modularui.api.drawable.Text;
import brachy.modularui.api.widget.IWidget;
import brachy.modularui.drawable.GuiDraw;
import brachy.modularui.factory.PosGuiData;
import brachy.modularui.screen.RichTooltip;
import brachy.modularui.screen.UISettings;
import brachy.modularui.utils.Alignment;
import brachy.modularui.value.sync.IntSyncValue;
import brachy.modularui.value.sync.ItemSlotSyncHandler;
import brachy.modularui.value.sync.PanelSyncManager;
import brachy.modularui.widget.ParentWidget;
import brachy.modularui.widgets.SliderWidget;
import brachy.modularui.widgets.SlotGroupWidget;
import brachy.modularui.widgets.layout.Flow;
import brachy.modularui.widgets.slot.ItemSlot;
import brachy.modularui.widgets.slot.ModularSlot;
import brachy.modularui.widgets.slot.SlotGroup;
import com.tterrag.registrate.util.entry.BlockEntry;
import lombok.Getter;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * A reactor whose core is arranged by the player, see {@link ReactorCore} for the rules.
 */
public abstract class ReactorMachine extends MultiblockControllerMachine
                                     implements IMuiMachine, IControllable, IRadiationSource {

    /** The center of the core, behind the controller. */
    private static final int CORE_DISTANCE = 2;
    protected static final int UPDATE_INTERVAL = 20;
    private static final float MELTDOWN_POWER = 6;
    private static final double FIRE_CHANCE = 0.25, GRAPHITE_FIRE_CHANCE = 0.9;
    /** Both reactors fit into this around the center of their core, also with everything on top. */
    private static final int RADIUS = 3, HEIGHT = 4;
    private static final Set<BlockEntry<? extends Block>> CORE_BLOCKS = Set.of(GTBlocks.WATER_REACTOR_CORE,
            GTBlocks.CASING_TUNGSTENSTEEL_PIPE);
    private static final Set<BlockEntry<? extends Block>> OUTER_BLOCKS = Set.of(GTBlocks.CASING_WATER_REACTOR,
            GTBlocks.CASING_REACTOR, GTBlocks.CASING_LAMINATED_GLASS, GTBlocks.CONTROL_ROD_DRIVE, GTBlocks.REACTOR_PLUG,
            GTBlocks.CASING_TUNGSTENSTEEL_GEARBOX);

    @Getter
    @SaveField
    private final NotifiableItemStackHandler inventory;
    /** What was in cells whose assembly was exported, so that it can be replaced by the same one. */
    @SaveField
    private final CustomItemStackHandler replacements = new CustomItemStackHandler(ReactorCore.CELLS);

    @SaveField
    private boolean isWorkingEnabled;
    /** How far the absorbers are inserted, in percent. Redstone can insert them further. */
    @Getter
    @SaveField
    private int absorberDepth;

    @SaveField
    @SyncToClient
    private int[] temperatures = new int[ReactorCore.CELLS];
    @SaveField
    private int[] cellPower = new int[ReactorCore.CELLS];
    /** The heat of all fuel, in EU/t. */
    @Getter
    @SyncToClient
    private int power;
    /** In mB/t. */
    @Getter
    @SyncToClient
    private int coolantFlow;
    @SyncToClient
    private double radiation;

    protected final ReactorCore core;
    /** The radiation of fuel at its normal power, in mSv/h. Less than the neighbors get, because others are between. */
    private final double fuelRadiation;
    /** How much higher than the controller the center of the core is. */
    private final int coreHeight;
    private final List<NotifiableItemStackHandler> inputs = new ArrayList<>(), outputs = new ArrayList<>();
    private final List<NotifiableFluidTank> inputTanks = new ArrayList<>(), outputTanks = new ArrayList<>();
    private @Nullable RadiationShape shape;

    protected ReactorMachine(BlockEntityCreationInfo info, ReactorCore core, ReactorType type, double fuelRadiation,
                             int coreHeight) {
        super(info);
        this.core = core;
        this.fuelRadiation = fuelRadiation;
        this.coreHeight = coreHeight;
        inventory = attachTrait(new NotifiableItemStackHandler(ReactorCore.CELLS, IO.NONE, IO.NONE,
                slots -> new CustomItemStackHandler(slots) {

                    @Override
                    public int getSlotLimit(int slot) {
                        return 1;
                    }
                }));
        inventory.setFilter(stack -> {
            ReactorAssembly assembly = ReactorAssembly.get(stack);
            return assembly != null && assembly.reactors().contains(type);
        });
        Arrays.fill(temperatures, (int) core.getTemperature(0));
    }

    //////////////////////////////////////
    // ******** Life cycle *********//
    //////////////////////////////////////

    @Override
    public void onLoad() {
        super.onLoad();
        RadiationField.get(getLevel()).addSource(this);
        if (isRemote()) return;
        for (int cell = 0; cell < ReactorCore.CELLS; cell++) {
            core.setState(cell, temperatures[cell], cellPower[cell]);
        }
        subscribeServerTick(this::tick);
    }

    @Override
    public void onUnload() {
        super.onUnload();
        RadiationField.get(getLevel()).removeSource(this);
    }

    @Override
    public void formStructure(String substructureName) {
        super.formStructure(substructureName);
        clearHatches();
        for (MultiblockPartMachine part : getParts()) {
            for (var handlers : part.getRecipeHandlers()) {
                for (var handler : handlers.getCapability(ItemRecipeCapability.CAP)) {
                    if (handler instanceof NotifiableItemStackHandler items) {
                        if (items.getHandlerIO() == IO.IN) inputs.add(items);
                        if (items.getHandlerIO() == IO.OUT) outputs.add(items);
                    }
                }
                for (var handler : handlers.getCapability(FluidRecipeCapability.CAP)) {
                    if (handler instanceof NotifiableFluidTank tank) {
                        if (tank.getHandlerIO() == IO.IN) inputTanks.add(tank);
                        if (tank.getHandlerIO() == IO.OUT) outputTanks.add(tank);
                    }
                }
            }
        }
    }

    @Override
    public void invalidateStructure(String name) {
        super.invalidateStructure(name);
        clearHatches();
    }

    @Override
    public void onPartUnload() {
        super.onPartUnload();
        clearHatches();
    }

    private void clearHatches() {
        inputs.clear();
        outputs.clear();
        inputTanks.clear();
        outputTanks.clear();
    }

    @Override
    public void onMachineDestroyed() {
        super.onMachineDestroyed();
        inventory.dropInventoryInWorld();
    }

    //////////////////////////////////////
    // ********** Reactor **********//
    //////////////////////////////////////

    private void tick() {
        if (getOffsetTimer() % UPDATE_INTERVAL == 0) updateCore();
    }

    /** One second of the reactor. */
    void updateCore() {
        boolean formed = isFormed();
        ReactorAssembly[] cells = new ReactorAssembly[ReactorCore.CELLS];
        for (int cell = 0; cell < ReactorCore.CELLS; cell++) {
            cells[cell] = ReactorAssembly.get(inventory.getStackInSlot(cell));
        }

        double seconds = UPDATE_INTERVAL / 20.0;
        double maxCooling = formed ? getMaxCooling() : 0;
        double cooling = core.update(cells, formed && isWorkingEnabled, getTotalAbsorberDepth(), maxCooling, seconds);
        int flow = formed ? useCoolant(cooling) : 0;
        if (flow != coolantFlow) {
            coolantFlow = flow;
            syncDataHolder.markClientSyncFieldDirty("coolantFlow");
        }

        boolean changed = false;
        for (int cell = 0; cell < ReactorCore.CELLS; cell++) {
            double progress = core.getProgress(cells, cell, seconds);
            if (progress <= 0) continue;
            ItemStack stack = inventory.getStackInSlot(cell);
            ItemStack result = ReactorAssembly.addProgress(stack, cells[cell], progress);
            if (result != stack) {
                replacements.setStackInSlot(cell, new ItemStack(stack.getItem()));
                inventory.setStackInSlot(cell, result);
            }
            changed = true;
        }
        if (changed) inventory.onContentsChanged();
        if (formed) replaceAssemblies();

        syncState(cells);
        if (core.getHighestTemperature() >= ReactorCore.MELTING) meltDown();
    }

    /** Moves finished assemblies to the output buses, and puts new ones from the input buses in their place. */
    private void replaceAssemblies() {
        for (int cell = 0; cell < ReactorCore.CELLS; cell++) {
            ItemStack replacement = replacements.getStackInSlot(cell);
            if (replacement.isEmpty()) continue;

            ItemStack stack = inventory.getStackInSlot(cell);
            ReactorAssembly assembly = ReactorAssembly.get(stack);
            if (assembly != null && assembly.kind() == Kind.WASTE) {
                stack = insert(outputs, stack);
                inventory.setStackInSlot(cell, stack);
            }
            if (!stack.isEmpty()) {
                // the player put something else there
                if (assembly == null || assembly.kind() != Kind.WASTE) {
                    replacements.setStackInSlot(cell, ItemStack.EMPTY);
                }
                continue;
            }
            ItemStack next = extract(inputs, replacement);
            if (!next.isEmpty()) {
                inventory.setStackInSlot(cell, next);
                replacements.setStackInSlot(cell, ItemStack.EMPTY);
            }
        }
    }

    private static ItemStack insert(List<NotifiableItemStackHandler> handlers, ItemStack stack) {
        for (var handler : handlers) {
            stack = ItemHandlerHelper.insertItem(handler.storage, stack, false);
            if (stack.isEmpty()) return ItemStack.EMPTY;
        }
        return stack;
    }

    private static ItemStack extract(List<NotifiableItemStackHandler> handlers, ItemStack template) {
        for (var handler : handlers) {
            for (int slot = 0; slot < handler.getSlots(); slot++) {
                if (handler.getStackInSlot(slot).is(template.getItem())) {
                    return handler.extractItemInternal(slot, 1, false);
                }
            }
        }
        return ItemStack.EMPTY;
    }

    /**
     * @return how much heat the coolant in the hatches can take until the next update, in EU/t
     */
    protected abstract double getMaxCooling();

    /**
     * Heat the coolant, or boil it.
     *
     * @param heat in EU/t, never more than {@link #getMaxCooling}
     * @return what the window shows, in mB/t
     */
    protected abstract int useCoolant(double heat);

    /** The translation key of what {@link #useCoolant} returns. */
    protected abstract String getCoolantName();

    protected int countInput(Fluid fluid) {
        int amount = 0;
        for (var tank : inputTanks) {
            for (int i = 0; i < tank.getTanks(); i++) {
                if (tank.getFluidInTank(i).getFluid() == fluid) amount += tank.getFluidInTank(i).getAmount();
            }
        }
        return amount;
    }

    /**
     * @return how much of it there is space for, at most {@code amount}
     */
    protected int countSpace(Fluid fluid, int amount) {
        int space = 0;
        for (var tank : outputTanks) {
            if (space < amount) space += tank.fillInternal(new FluidStack(fluid, amount - space), FluidAction.SIMULATE);
        }
        return space;
    }

    /**
     * @return how much was really there
     */
    protected int drainInput(Fluid fluid, int amount) {
        int left = amount;
        for (var tank : inputTanks) {
            if (left > 0) left -= tank.drainInternal(new FluidStack(fluid, left), FluidAction.EXECUTE).getAmount();
        }
        return amount - left;
    }

    protected void fillOutput(Fluid fluid, int amount) {
        for (var tank : outputTanks) {
            if (amount > 0) amount -= tank.fillInternal(new FluidStack(fluid, amount), FluidAction.EXECUTE);
        }
    }

    private void syncState(@Nullable ReactorAssembly[] cells) {
        int[] newTemperatures = new int[ReactorCore.CELLS];
        double newRadiation = 0;
        for (int cell = 0; cell < ReactorCore.CELLS; cell++) {
            newTemperatures[cell] = (int) Math.round(core.getTemperature(cell));
            cellPower[cell] = (int) Math.round(core.getPower(cell));
            if (cells[cell] == null) continue;
            newRadiation += cells[cell].radiation();
            if (cells[cell].kind() == Kind.FUEL && cells[cell].heat() > 0) {
                newRadiation += fuelRadiation * core.getPower(cell) / cells[cell].heat();
            }
        }
        if (!Arrays.equals(temperatures, newTemperatures)) {
            temperatures = newTemperatures;
            syncDataHolder.markClientSyncFieldDirty("temperatures");
        }
        int newPower = (int) Math.round(core.getTotalPower());
        if (newPower != power) {
            power = newPower;
            syncDataHolder.markClientSyncFieldDirty("power");
            var status = power > 0 ? RecipeLogic.Status.WORKING : RecipeLogic.Status.IDLE;
            if (getRenderState().getValue(GTMachineModelProperties.RECIPE_LOGIC_STATUS) != status) {
                setRenderState(getRenderState().setValue(GTMachineModelProperties.RECIPE_LOGIC_STATUS, status));
            }
        }
        newRadiation = Math.min(newRadiation, RadiationField.MAX_RADIATION);
        if (newRadiation != radiation) {
            radiation = newRadiation;
            syncDataHolder.markClientSyncFieldDirty("radiation");
        }
        markAsChanged();
    }

    /**
     * The core becomes corium that melts through the bottom of the reactor, and an explosion opens the top. The reactor is
     * lost, and what is left of it radiates for a long time.
     */
    public void meltDown() {
        double fireChance = hasGraphite() ? GRAPHITE_FIRE_CHANCE : FIRE_CHANCE;
        for (int cell = 0; cell < ReactorCore.CELLS; cell++) {
            inventory.setStackInSlot(cell, ItemStack.EMPTY);
            replacements.setStackInSlot(cell, ItemStack.EMPTY);
            core.setState(cell, core.coolant, 0);
        }
        isWorkingEnabled = false;

        Level level = getLevel();
        BlockPos center = getCoreCenter();
        // only what belongs to a reactor, other blocks could be close
        List<BlockPos> core = new ArrayList<>(), outer = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-RADIUS, -RADIUS, -RADIUS),
                center.offset(RADIUS, HEIGHT, RADIUS))) {
            BlockState state = level.getBlockState(pos);
            boolean near = Math.max(Math.abs(pos.getX() - center.getX()), Math.abs(pos.getZ() - center.getZ())) <= 1;
            if (near && CORE_BLOCKS.stream().anyMatch(block -> block.has(state))) {
                core.add(pos.immutable());
            } else if (pos.equals(getBlockPos()) || level.getBlockEntity(pos) instanceof MultiblockPartMachine ||
                    Stream.concat(CORE_BLOCKS.stream(), OUTER_BLOCKS.stream()).anyMatch(block -> block.has(state))) {
                        outer.add(pos.immutable());
                    }
        }
        int bottom = Stream.concat(core.stream(), outer.stream()).mapToInt(BlockPos::getY).min().orElse(center.getY());
        int top = Stream.concat(core.stream(), outer.stream()).mapToInt(BlockPos::getY).max().orElse(center.getY());

        List<BlockPos> corium = new ArrayList<>(), destroyed = new ArrayList<>();
        for (BlockPos pos : core) {
            // it collects at the bottom
            double height = (double) (pos.getY() - bottom) / Math.max(1, top - bottom);
            (level.random.nextDouble() > 1.5 * height - 0.3 ? corium : destroyed).add(pos);
        }
        for (BlockPos pos : outer) {
            double height = (double) (pos.getY() - bottom) / Math.max(1, top - bottom);
            if (pos.equals(getBlockPos())) {
                destroyed.add(pos);
            } else if (level.random.nextDouble() < 0.3 + 0.6 * height) {
                (pos.getY() == bottom ? corium : destroyed).add(pos);
            }
        }
        if (ConfigHolder.INSTANCE.machines.doesExplosionDamagesTerrain) {
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    BlockPos ground = center.offset(x, bottom - center.getY() - 1, z);
                    if (!level.getBlockState(ground).isAir() && level.getBlockState(ground).getDestroySpeed(level,
                            ground) >= 0 && level.random.nextInt(3) > 0) {
                        corium.add(ground);
                    }
                }
            }
        }

        // this machine is gone after this
        destroyed.forEach(pos -> level.removeBlock(pos, false));
        for (BlockPos pos : corium) {
            level.setBlockAndUpdate(pos, RadiationContent.CORIUM.getDefaultState());
            if (level.getBlockEntity(pos) instanceof CoriumBlockEntity entity) {
                entity.setInitialStrength(RadiationField.MAX_RADIATION / corium.size());
            }
        }
        for (BlockPos pos : destroyed) {
            if (level.random.nextDouble() < fireChance && BaseFireBlock.canBePlacedAt(level, pos, Direction.UP)) {
                level.setBlockAndUpdate(pos, BaseFireBlock.getState(level, pos));
            }
        }
        GTUtil.doExplosion(level, center.above(), MELTDOWN_POWER);
    }

    /** Graphite burns. */
    private boolean hasGraphite() {
        for (int cell = 0; cell < ReactorCore.CELLS; cell++) {
            ReactorAssembly assembly = ReactorAssembly.get(inventory.getStackInSlot(cell));
            if (assembly != null && assembly.kind() == Kind.MODERATOR) return true;
        }
        return false;
    }

    private double getTotalAbsorberDepth() {
        int redstone = getLevel().getBestNeighborSignal(getBlockPos());
        return Math.max(absorberDepth / 100.0, redstone / 15.0);
    }

    public void setAbsorberDepth(int depth) {
        absorberDepth = Mth.clamp(depth, 0, 100);
        markAsChanged();
    }

    public int getHighestTemperature() {
        return Arrays.stream(temperatures).max().orElse(0);
    }

    @Override
    public int getAnalogOutputSignal() {
        return Mth.clamp((int) (getHighestTemperature() / ReactorCore.MELTING * 15), 0, 15);
    }

    @Override
    public boolean isWorkingEnabled() {
        return isWorkingEnabled;
    }

    @Override
    public void setWorkingEnabled(boolean workingEnabled) {
        isWorkingEnabled = workingEnabled;
        markAsChanged();
    }

    //////////////////////////////////////
    // ********* Radiation *********//
    //////////////////////////////////////

    private BlockPos getCoreCenter() {
        return getBlockPos().relative(getFrontFacing().getOpposite(), CORE_DISTANCE).above(coreHeight);
    }

    @Override
    public double getRadiationStrength() {
        return radiation;
    }

    @Override
    public RadiationShape getRadiationShape() {
        if (shape == null) shape = RadiationShape.point(getCoreCenter());
        return shape;
    }

    @Override
    public void onRotated(Direction oldFacing, Direction newFacing) {
        super.onRotated(oldFacing, newFacing);
        shape = null;
    }

    //////////////////////////////////////
    // ************ UI *************//
    //////////////////////////////////////

    private static final int SLOT_SIZE = 18, GRID_SIZE = ReactorCore.SIZE * SLOT_SIZE, MARGIN = 4;
    private static final int TEXT_WIDTH = MachineUIPanel.DEFAULT_CONTENT_WIDTH - GRID_SIZE - 3 * MARGIN;
    private static final int LINE_HEIGHT = 10;

    @Override
    public void buildMainUI(ParentWidget<?> mainWidget, PosGuiData guiData, PanelSyncManager syncManager,
                            UISettings settings) {
        mainWidget.child(Flow.row().width(MachineUIPanel.DEFAULT_CONTENT_WIDTH).height(GRID_SIZE + 2 * MARGIN)
                .child(createGrid(syncManager).marginLeft(MARGIN).marginRight(MARGIN))
                .child(Flow.col().size(TEXT_WIDTH, GRID_SIZE)
                        .child(createLine(() -> Component.translatable("gtceu.reactor.temperature")))
                        .child(createLine(() -> formatTemperature(getHighestTemperature())))
                        .child(createLine(() -> Component.translatable("gtceu.reactor.heat")))
                        .child(createLine(() -> Component.translatable("gtceu.reactor.heat.value",
                                formatNumber(power)).withStyle(ChatFormatting.DARK_GREEN)))
                        .child(createLine(() -> Component.translatable(getCoolantName())))
                        .child(createLine(() -> Component.translatable("gtceu.reactor.coolant.value",
                                formatNumber(coolantFlow)).withStyle(ChatFormatting.DARK_AQUA)))
                        .child(createLine(() -> Component.translatable("gtceu.reactor.absorbers")))
                        .child(new SliderWidget()
                                .value(new IntSyncValue(this::getAbsorberDepth, this::setAbsorberDepth).allowC2S())
                                .bounds(0, 100).stopper(5).stopperTexture(null)
                                .background(GTGuiTextures.FLUID_SLOT)
                                .size(TEXT_WIDTH, LINE_HEIGHT + 4)
                                .tooltipAutoUpdate(true)
                                .tooltipBuilder(this::addAbsorberTooltip))));
    }

    private void addAbsorberTooltip(RichTooltip tooltip) {
        tooltip.addLine(Component.translatable("gtceu.reactor.absorbers.tooltip"));
    }

    private static IWidget createLine(Supplier<Component> text) {
        // the size is fixed, because the text changes while the window is open
        return Text.dynamic(text).asWidget().size(TEXT_WIDTH, LINE_HEIGHT).textAlign(Alignment.CenterLeft);
    }

    private SlotGroupWidget createGrid(PanelSyncManager syncManager) {
        String[] matrix = new String[ReactorCore.SIZE];
        Arrays.fill(matrix, "C".repeat(ReactorCore.SIZE));
        SlotGroup group = new SlotGroup("core", ReactorCore.SIZE);
        return SlotGroupWidget.builder().matrix(matrix).key('C', cell -> {
            var handler = new ItemSlotSyncHandler(new ModularSlot(inventory.storage, cell).slotGroup(group));
            syncManager.syncValue("core", cell, handler);
            return new CellSlot(cell).syncHandler(handler)
                    .background(GTGuiTextures.SLOT, (context, x, y, width, height, theme) -> GuiDraw.drawRect(
                            context.getGraphics(), x + 1, y + 1, width - 2, height - 2,
                            getColor(temperatures[cell])));
        }).build();
    }

    private class CellSlot extends ItemSlot {

        private final int cell;

        private CellSlot(int cell) {
            this.cell = cell;
        }

        @Override
        public void buildTooltip(ItemStack stack, RichTooltip tooltip) {
            super.buildTooltip(stack, tooltip);
            if (stack.isEmpty()) return;
            tooltip.addLine(Component.translatable("gtceu.reactor.cell", formatTemperature(temperatures[cell])));
        }
    }

    /** Transparent if it's cold, then yellow and red. */
    private int getColor(int temperature) {
        if (temperature <= core.coolant) return 0;
        double warm = Mth.clamp((temperature - core.coolant) / (core.warm - core.coolant), 0, 1);
        double hot = Mth.clamp((temperature - core.warm) / (core.boiling - core.warm), 0, 1);
        int alpha = (int) (60 + 130 * warm), green = (int) (200 - 190 * hot);
        return alpha << 24 | 255 << 16 | green << 8 | 20;
    }

    private Component formatTemperature(int temperature) {
        ChatFormatting color = temperature < core.warm ? ChatFormatting.DARK_GREEN :
                temperature < core.boiling ? ChatFormatting.GOLD : ChatFormatting.RED;
        return Component.literal(formatNumber(temperature) + " °C").withStyle(color);
    }

    private static String formatNumber(int number) {
        return String.format(Locale.ROOT, "%,d", number).replace(',', ' ');
    }
}
