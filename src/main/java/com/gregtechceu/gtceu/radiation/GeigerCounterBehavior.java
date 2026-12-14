package com.gregtechceu.gtceu.radiation;

import com.gregtechceu.gtceu.api.item.component.IItemLifeCycle;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Clicks faster the more radiation there is, and shows the radiation and the dose, while in hand. Marks dangerous
 * zones on the map while it is anywhere in the inventory.
 */
public class GeigerCounterBehavior implements IItemLifeCycle {

    private static final int DISPLAY_INTERVAL = 10;

    public static boolean isCarried(Player player) {
        return player.getInventory().hasAnyMatching(RadiationContent.GEIGER_COUNTER::isIn);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slotId, boolean isSelected) {
        if (!(entity instanceof ServerPlayer player) || !RadiationModule.isEnabled()) return;
        if (stack != player.getMainHandItem() && stack != player.getOffhandItem()) return;
        RadiationDose dose = RadiationDose.get(player);
        if (dose == null) return;

        if (player.getRandom().nextDouble() < getClickChance(dose.getRadiation())) {
            player.playNotifySound(SoundEvents.LEVER_CLICK, SoundSource.PLAYERS, 0.3f, 2);
        }
        if (player.tickCount % DISPLAY_INTERVAL == 0) {
            MutableComponent message = Component.translatable("gtceu.radiation.geiger_counter",
                    RadiationModule.formatRadiation(dose.getRadiation()),
                    RadiationModule.formatDose(dose.getDose()));
            if (dose.getProtection() > 0) {
                message.append(" | ").append(Component.translatable("gtceu.radiation.protection",
                        RadiationModule.formatPercent(dose.getProtection())));
            }
            player.displayClientMessage(message, true);
        }
    }

    /**
     * @return the chance of a click per tick: about 1 in 3 seconds without any radiation, every tick at the maximum
     */
    private static double getClickChance(double radiation) {
        double steps = Math.log10(Math.max(1, radiation)) / Math.log10(RadiationField.MAX_RADIATION);
        return Mth.lerp(steps, 0.017, 1);
    }
}
