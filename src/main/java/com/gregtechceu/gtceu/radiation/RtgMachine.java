package com.gregtechceu.gtceu.radiation;

import com.gregtechceu.gtceu.api.blockentity.BlockEntityCreationInfo;
import com.gregtechceu.gtceu.api.capability.GTCapabilityHelper;
import com.gregtechceu.gtceu.api.capability.recipe.IO;
import com.gregtechceu.gtceu.api.item.spoilage.SpoilContext;
import com.gregtechceu.gtceu.api.machine.TieredEnergyMachine;
import com.gregtechceu.gtceu.api.machine.feature.IMuiMachine;
import com.gregtechceu.gtceu.api.machine.mui.MachineUIPanel;
import com.gregtechceu.gtceu.api.machine.trait.notifiable.NotifiableItemStackHandler;
import com.gregtechceu.gtceu.api.sync_system.annotations.SaveField;
import com.gregtechceu.gtceu.api.sync_system.annotations.SyncToClient;
import com.gregtechceu.gtceu.api.transfer.item.CustomItemStackHandler;
import com.gregtechceu.gtceu.common.mui.GTMuiMachineUtil;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import brachy.modularui.api.drawable.Text;
import brachy.modularui.api.widget.IWidget;
import brachy.modularui.factory.PosGuiData;
import brachy.modularui.screen.UISettings;
import brachy.modularui.utils.Alignment;
import brachy.modularui.value.sync.PanelSyncManager;
import brachy.modularui.widget.ParentWidget;
import brachy.modularui.widgets.layout.Flow;
import lombok.Getter;

import java.util.Locale;
import java.util.function.Supplier;

/**
 * Radioisotope thermoelectric generator: turns the heat of decaying capsules into energy. It can't be switched off, and
 * the capsules also decay and emit radiation if nobody needs the energy. See {@link RtgFuel}.
 */
public class RtgMachine extends TieredEnergyMachine implements IMuiMachine, IRadiationSource {

    public static final int SLOTS = 4;

    private static final int UPDATE_INTERVAL = 20;

    @Getter
    @SaveField
    private final NotifiableItemStackHandler inventory;

    /** In EU/t. */
    @Getter
    @SyncToClient
    private double power;
    @SyncToClient
    private double radiation;
    /** Less than 1 EU that wasn't added to the energy container yet. */
    private double remainder;

    private final RadiationShape shape;

    public RtgMachine(BlockEntityCreationInfo info, int tier) {
        super(info, tier, true);
        energyContainer.setSideOutputCondition(side -> side == getFrontFacing());
        inventory = attachTrait(new CapsuleHandler());
        shape = RadiationShape.point(getBlockPos());
    }

    @Override
    public void onLoad() {
        super.onLoad();
        RadiationField.get(getLevel()).addSource(this);
        if (!isRemote()) {
            updateCapsules();
            subscribeServerTick(this::generateEnergy);
        }
    }

    @Override
    public void onUnload() {
        super.onUnload();
        RadiationField.get(getLevel()).removeSource(this);
    }

    private void generateEnergy() {
        if (getOffsetTimer() % UPDATE_INTERVAL == 0) updateCapsules();

        remainder += power;
        long energy = (long) remainder;
        remainder -= energy;
        // what doesn't fit is lost
        if (energy > 0) energyContainer.addEnergy(Math.min(energy, energyContainer.getEnergyCanBeInserted()));
    }

    private void updateCapsules() {
        double newPower = 0, newRadiation = 0;
        for (int slot = 0; slot < SLOTS; slot++) {
            // empty capsules stay in their slot until they are taken out
            var timer = GTCapabilityHelper.getSpoilable(inventory.getStackInSlot(slot));
            if (timer != null) timer.updateFreshness(new SpoilContext(this, inventory.storage, slot), true);

            newPower += RtgFuel.getPower(inventory.getStackInSlot(slot));
            newRadiation += RtgFuel.getStrength(inventory.getStackInSlot(slot));
        }
        if (newPower != power) {
            power = newPower;
            syncDataHolder.markClientSyncFieldDirty("power");
        }
        if (newRadiation != radiation) {
            radiation = newRadiation;
            syncDataHolder.markClientSyncFieldDirty("radiation");
        }
    }

    @Override
    public double getRadiationStrength() {
        return radiation;
    }

    @Override
    public RadiationShape getRadiationShape() {
        return shape;
    }

    @Override
    public void buildMainUI(ParentWidget<?> mainWidget, PosGuiData guiData, PanelSyncManager syncManager,
                            UISettings settings) {
        mainWidget.child(Flow.col().width(MachineUIPanel.DEFAULT_CONTENT_WIDTH).height(72)
                .child(GTMuiMachineUtil.createSlotGroupFromInventory(inventory.storage, "capsules", SLOTS, 'C',
                        syncManager, "CCCC").marginTop(8).marginBottom(8))
                .child(createLine(() -> Component.translatable("gtceu.machine.rtg.power", formatPower(power))))
                .child(createLine(() -> Component.translatable("gtceu.radiation.tooltip",
                        RadiationModule.formatRadiation(radiation)))));
    }

    /** The size is fixed, because the text changes while the window is open. */
    private static IWidget createLine(Supplier<Component> text) {
        return Text.dynamic(text).asWidget().size(MachineUIPanel.DEFAULT_CONTENT_WIDTH, 12)
                .textAlign(Alignment.Center);
    }

    public static String formatPower(double power) {
        return String.format(Locale.ROOT, power == Math.rint(power) ? "%.0f" : "%.1f", power);
    }

    /** Pipes and hoppers can only take out empty capsules. Players can also take out the others. */
    private static class CapsuleHandler extends NotifiableItemStackHandler {

        private CapsuleHandler() {
            super(SLOTS, IO.NONE, IO.BOTH, slots -> new CustomItemStackHandler(slots) {

                @Override
                public int getSlotLimit(int slot) {
                    return 1;
                }
            });
            setFilter(stack -> RtgFuel.get(stack) != null);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return RtgFuel.get(getStackInSlot(slot)) != null ? ItemStack.EMPTY :
                    super.extractItem(slot, amount, simulate);
        }
    }
}
