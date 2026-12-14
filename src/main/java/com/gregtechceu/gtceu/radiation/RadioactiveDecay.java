package com.gregtechceu.gtceu.radiation;

import com.gregtechceu.gtceu.api.item.spoilage.SpoilContext;
import com.gregtechceu.gtceu.api.item.spoilage.SpoilableItemStack;
import com.gregtechceu.gtceu.utils.lang.FormattingUtil;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Radioactive items that become other items after some time, see {@link ItemConversions#DECAY}. Uses the spoilage
 * system, so it also continues in unloaded chunks and other mods' storages.
 */
class RadioactiveDecay extends SpoilableItemStack {

    RadioactiveDecay(ItemStack stack) {
        super(stack);
    }

    private @Nullable ItemConversions.Conversion getConversion() {
        return ItemConversions.DECAY.find(getStack());
    }

    @Override
    public boolean shouldSpoil() {
        return RadiationModule.isEnabled() && getConversion() != null;
    }

    @Override
    public long getSpoilTicks() {
        ItemConversions.Conversion conversion = getConversion();
        // far away, but without an overflow when the current time is added
        return conversion == null ? Long.MAX_VALUE / 4 :
                (long) (conversion.amount() * RadiationField.SECONDS_PER_HOUR * 20);
    }

    @Override
    public ItemStack getSpoilResult(SpoilContext spoilContext, long ticksOverdue, boolean simulate) {
        ItemConversions.Conversion conversion = getConversion();
        return conversion == null ? getStack() : conversion.result();
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltipComponents,
                                TooltipFlag isAdvanced) {
        if (!shouldSpoil()) return;
        // the timer starts in the world, not for example in the creative menu
        boolean started = stack.hasTag() && stack.getOrCreateTag().contains(CREATION_TICK_KEY);
        long time = Math.max(0, started ? getTicksUntilSpoiled() : getSpoilTicks());
        tooltipComponents.add(Component.translatable("gtceu.radiation.decay",
                Component.literal(FormattingUtil.formatTime(time).trim()).withStyle(ChatFormatting.AQUA),
                getSpoilResult(SpoilContext.EMPTY, -1, true).getHoverName().copy().withStyle(ChatFormatting.WHITE))
                .withStyle(ChatFormatting.GRAY));
    }
}
