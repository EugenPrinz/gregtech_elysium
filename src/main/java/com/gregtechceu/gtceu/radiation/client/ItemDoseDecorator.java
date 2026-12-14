package com.gregtechceu.gtceu.radiation.client;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.item.IGTTool;
import com.gregtechceu.gtceu.client.renderer.item.ToolChargeBarRenderer;
import com.gregtechceu.gtceu.radiation.ItemRadiation;
import com.gregtechceu.gtceu.radiation.RadiationLevel;
import com.gregtechceu.gtceu.radiation.RadiationModule;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.IItemDecorator;
import net.minecraftforge.client.event.RegisterItemDecorationsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** A bar that shows how much of its highest dose an item has received, from green to red. */
@Mod.EventBusSubscriber(modid = GTCEu.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ItemDoseDecorator implements IItemDecorator {

    private static final int WIDTH = 13;

    private ItemDoseDecorator() {}

    @SubscribeEvent
    public static void registerDecorations(RegisterItemDecorationsEvent event) {
        ItemDoseDecorator decorator = new ItemDoseDecorator();
        for (Item item : ForgeRegistries.ITEMS) {
            event.register(item, decorator);
        }
    }

    @Override
    public boolean render(GuiGraphics graphics, Font font, ItemStack stack, int x, int y) {
        var level = Minecraft.getInstance().level;
        if (level == null || !ItemRadiation.hasDose(stack) || !RadiationModule.isEnabled()) return false;
        double maximum = ItemRadiation.getMaxDose(stack);
        if (maximum == 0) return false;

        float part = (float) Mth.clamp(ItemRadiation.getDose(stack, level.getGameTime()) / maximum, 0, 1);
        int color = FastColor.ARGB32.lerp(part, RadiationColors.getColor(RadiationLevel.SAFE),
                RadiationColors.getColor(RadiationLevel.EXTREME));
        // above the bars for durability and energy
        int offset = (stack.isBarVisible() ? 2 : 0) +
                (stack.getItem() instanceof IGTTool tool && tool.isElectric() ? 2 : 0);
        ToolChargeBarRenderer.render(graphics, Math.round(part * WIDTH), x, y, offset, true, color, color, false);
        return true;
    }
}
