package com.gregtechceu.gtceu.radiation.reactor;

import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** An assembly for the core of a reactor. Its bar shows how much fuel is left, or how much of it is converted. */
public class ReactorAssemblyItem extends Item {

    private static final int FUEL_COLOR = 0xFF9A3C, BLANKET_COLOR = 0x5FD068;

    public ReactorAssemblyItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return ReactorAssembly.getProgress(stack) > 0;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        double progress = ReactorAssembly.getProgress(stack);
        return Mth.ceil(MAX_BAR_WIDTH * (isFuel(stack) ? 1 - progress : progress));
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return isFuel(stack) ? FUEL_COLOR : BLANKET_COLOR;
    }

    private static boolean isFuel(ItemStack stack) {
        ReactorAssembly assembly = ReactorAssembly.get(stack);
        return assembly != null && assembly.kind() == ReactorAssembly.Kind.FUEL;
    }
}
