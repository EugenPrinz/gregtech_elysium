package com.gregtechceu.gtceu.radiation;

import com.gregtechceu.gtceu.api.item.ComponentItem;
import com.gregtechceu.gtceu.api.item.component.IAddInformation;
import com.gregtechceu.gtceu.api.mui.IItemUIHolder;
import com.gregtechceu.gtceu.api.transfer.item.CustomItemStackHandler;
import com.gregtechceu.gtceu.common.mui.GTGuiTextures;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import brachy.modularui.api.drawable.Text;
import brachy.modularui.factory.PlayerInventoryGuiData;
import brachy.modularui.screen.ModularPanel;
import brachy.modularui.screen.UISettings;
import brachy.modularui.utils.Alignment;
import brachy.modularui.value.sync.ItemSlotSyncHandler;
import brachy.modularui.value.sync.PanelSyncManager;
import brachy.modularui.widgets.SlotGroupWidget;
import brachy.modularui.widgets.slot.ItemSlot;
import brachy.modularui.widgets.slot.ModularSlot;
import brachy.modularui.widgets.slot.SlotGroup;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Carries radioactive items, and lets only a part of their radiation out. How much is in
 * {@code data/gtceu/radiation/containers}, together with the blocks.
 */
public class ShieldedContainerItem extends ComponentItem {

    private static final String CONTENTS = "gtceu_contents";
    private static final int PANEL_WIDTH = 176, PANEL_HEIGHT = 144, SLOT_SIZE = 18;

    private final int slots;

    public ShieldedContainerItem(Properties properties, int slots) {
        super(properties.stacksTo(1));
        this.slots = slots;
        attachComponents(new Behavior());
    }

    /** Only for what it's made for, it shouldn't replace a backpack. */
    static boolean canContain(ItemStack stack) {
        return !(stack.getItem() instanceof ShieldedContainerItem) &&
                (RadioactiveMaterials.getStrength(stack) > 0 || ItemRadiation.hasDose(stack));
    }

    /** Reads the items inside. Changes are only saved by {@link #save}. */
    CustomItemStackHandler load(ItemStack container) {
        CustomItemStackHandler contents = new CustomItemStackHandler(slots);
        contents.setFilter(ShieldedContainerItem::canContain);
        if (container.hasTag() && container.getOrCreateTag().contains(CONTENTS)) {
            contents.deserializeNBT(container.getOrCreateTag().getCompound(CONTENTS).copy());
        }
        return contents;
    }

    static void save(ItemStack container, CustomItemStackHandler contents) {
        if (contents.toList().stream().allMatch(ItemStack::isEmpty)) {
            // also removes an empty tag
            container.removeTagKey(CONTENTS);
            return;
        }
        CompoundTag tag = contents.serializeNBT();
        container.getOrCreateTag().put(CONTENTS, tag);
    }

    /**
     * @return the items inside, without empty slots
     */
    List<ItemStack> getContents(ItemStack container) {
        if (!container.hasTag() || !container.getOrCreateTag().contains(CONTENTS)) return List.of();
        List<ItemStack> result = new ArrayList<>(load(container).toList());
        result.removeIf(ItemStack::isEmpty);
        return result;
    }

    @Override
    public boolean canFitInsideContainerItems() {
        return false;
    }

    @Override
    public void onDestroyed(ItemEntity entity) {
        ItemUtils.onContainerDestroyed(entity, getContents(entity.getItem()).stream());
    }

    private class Behavior implements IItemUIHolder, IAddInformation {

        @Override
        public ModularPanel<?> buildUI(PlayerInventoryGuiData<?> data, PanelSyncManager syncManager,
                                       UISettings settings) {
            CustomItemStackHandler contents = load(data.getUsedItemStack());
            contents.setOnContentsChanged(() -> {
                ItemStack container = data.getUsedItemStack();
                // the slot is locked while this is open, this is only a precaution
                if (container.is(ShieldedContainerItem.this)) save(container, contents);
            });

            SlotGroup group = new SlotGroup("contents", slots);
            SlotGroupWidget slotWidget = SlotGroupWidget.builder().matrix("S".repeat(slots)).key('S', index -> {
                ModularSlot slot = new ModularSlot(contents, index).slotGroup(group);
                var handler = new ItemSlotSyncHandler(slot);
                syncManager.syncValue("contents", index, handler);
                return new ItemSlot().syncHandler(handler).background(GTGuiTextures.SLOT);
            }).build();

            return new ModularPanel<>("shielded_container")
                    .size(PANEL_WIDTH, PANEL_HEIGHT)
                    .background(GTGuiTextures.BACKGROUND)
                    .child(Text.comp(data.getUsedItemStack().getHoverName()).asWidget().left(7).top(6))
                    .child(slotWidget.top(20).left((PANEL_WIDTH - slots * SLOT_SIZE) / 2))
                    .child(Text.dynamic(() -> Component.translatable("gtceu.radiation.container.outside",
                            RadiationModule.formatRadiation(RadioactiveMaterials.getStrength(data.getUsedItemStack()))))
                            .asWidget().left(7).top(42).size(PANEL_WIDTH - 14, 10).textAlign(Alignment.Center))
                    .child(SlotGroupWidget.playerInventory(false).left(7).bottom(7));
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltips,
                                    TooltipFlag isAdvanced) {
            tooltips.add(Component.translatable("gtceu.radiation.container.tooltip", slots,
                    RadiationModule.formatPercent(1 - RadiationContainers.getTransmission(stack)))
                    .withStyle(ChatFormatting.GRAY));
            for (ItemStack content : getContents(stack)) {
                tooltips.add(Component.translatable("gtceu.radiation.container.content", content.getCount(),
                        content.getHoverName()).withStyle(ChatFormatting.DARK_GRAY));
            }
        }
    }
}
