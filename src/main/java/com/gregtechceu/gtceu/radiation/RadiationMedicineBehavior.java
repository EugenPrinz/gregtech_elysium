package com.gregtechceu.gtceu.radiation;

import com.gregtechceu.gtceu.api.item.component.IAddInformation;
import com.gregtechceu.gtceu.api.item.component.IInteractionItem;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Removes a part of the radiation dose after eating the item. Another component has to make the item edible.
 *
 * @param amount how much of the dose is removed, in mSv
 */
public record RadiationMedicineBehavior(double amount) implements IInteractionItem, IAddInformation {

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity livingEntity) {
        // the item is already eaten by the other component
        if (!level.isClientSide && RadiationModule.isEnabled() && livingEntity instanceof Player player) {
            RadiationDose dose = RadiationDose.get(player);
            if (dose != null) dose.setDose(dose.getDose() - amount);
        }
        return stack;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltipComponents,
                                TooltipFlag isAdvanced) {
        if (!RadiationModule.isEnabled()) return;
        tooltipComponents.add(Component.translatable("gtceu.radiation.medicine", RadiationModule.formatDose(amount)));
    }
}
