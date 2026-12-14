package com.gregtechceu.gtceu.radiation;

import com.gregtechceu.gtceu.api.item.IGTTool;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;

import org.jetbrains.annotations.Nullable;

/**
 * The dose that items receive. They emit radiation themselves because of it, and some become other items at a certain
 * dose, see {@link ItemConversions#IRRADIATION}.
 * <p>
 * Only these items and equipment receive a dose. Otherwise everything near a source would stop stacking.
 */
public final class ItemRadiation {

    /** Away from radiation, the dose is halved in this time. One in-game day. */
    public static final int HALF_LIFE_TICKS = 24_000;
    /** The highest dose of equipment. */
    public static final double MAX_EQUIPMENT_DOSE = 100_000;
    /** A lower dose is as good as none, the item can be stacked with clean items again. */
    public static final double CLEAN_DOSE = 100;

    /** Equipment only receives a dose from more radiation than this, in mSv/h. */
    private static final double MIN_EQUIPMENT_RADIATION = RadiationLevel.HIGH.limit;
    /** The radiation of one item for every mSv of its dose, in mSv/h. */
    private static final double STRENGTH_PER_DOSE = 1 / 2_500.0;

    private static final String TAG = "gtceu_radiation", DOSE = "dose", TIME = "time";

    private ItemRadiation() {}

    public static boolean hasDose(ItemStack stack) {
        return stack.getTagElement(TAG) != null;
    }

    /**
     * @param time the current game time
     * @return the dose of each item of the stack, in mSv
     */
    public static double getDose(ItemStack stack, long time) {
        CompoundTag tag = stack.getTagElement(TAG);
        if (tag == null) return 0;
        long age = Math.max(0, time - tag.getLong(TIME));
        return tag.getDouble(DOSE) * Math.pow(0.5, (double) age / HALF_LIFE_TICKS);
    }

    public static void setDose(ItemStack stack, double dose, long time) {
        if (dose < CLEAN_DOSE) {
            // also removes an empty tag
            if (hasDose(stack)) stack.removeTagKey(TAG);
            return;
        }
        CompoundTag tag = stack.getOrCreateTagElement(TAG);
        tag.putDouble(DOSE, dose);
        tag.putLong(TIME, time);
    }

    /**
     * @return the radiation of the whole stack, of its material and because of its dose
     */
    public static double getStrength(ItemStack stack, long time) {
        if (stack.getItem() instanceof ShieldedContainerItem container) {
            return RadiationContainers.getTransmission(stack) *
                    container.getContents(stack).stream().mapToDouble(content -> getStrength(content, time)).sum();
        }
        return RadioactiveMaterials.getStrength(stack) +
                getDose(stack, time) * STRENGTH_PER_DOSE * stack.getCount();
    }

    /**
     * @return the dose at which the item can't receive any more, or 0 if it never receives any
     */
    public static double getMaxDose(ItemStack stack) {
        ItemConversions.Conversion conversion = ItemConversions.IRRADIATION.find(stack);
        if (conversion != null) return conversion.amount();
        return isEquipment(stack) ? MAX_EQUIPMENT_DOSE : 0;
    }

    private static boolean isEquipment(ItemStack stack) {
        return stack.getMaxStackSize() == 1 &&
                (stack.isDamageableItem() || stack.getItem() instanceof ArmorItem || stack.getItem() instanceof IGTTool);
    }

    /**
     * Items that can become others share the radiation, so that a full chest isn't as fast as a single item. They share
     * it unevenly on purpose: more items take longer, but still give more in the same time.
     *
     * @param count the number of all such items in the same place
     * @return the part of the radiation that every one of them receives
     */
    public static double getShare(int count) {
        return 1 / Math.sqrt(Math.max(1, count));
    }

    /**
     * @return how many items of the stack share the radiation, see {@link #getShare}
     */
    static int getSharingCount(ItemStack stack) {
        return ItemConversions.IRRADIATION.contains(stack) ? stack.getCount() : 0;
    }

    /**
     * Expose the stack to radiation. Do this regularly while there is any.
     *
     * @param radiation in mSv/h, without the radiation that is only caused by the dose of other items. Otherwise items
     *                  would irradiate each other more and more.
     * @param sharing   the sum of {@link #getSharingCount} of all stacks in the same place
     * @param interval  the time between two calls, in ticks
     * @return the item that this stack becomes, or {@code null} if it stays the same. Its dose can be changed
     *         nevertheless.
     */
    static @Nullable ItemStack expose(ItemStack stack, double radiation, int sharing, long time, int interval) {
        if (stack.isEmpty()) return null;
        if (radiation > RadiationLevel.SAFE.limit) {
            ItemConversions.Conversion conversion = ItemConversions.IRRADIATION.find(stack);
            if (conversion != null) {
                double dose = getIncreasedDose(stack, radiation * getShare(sharing), time, interval);
                if (dose >= conversion.amount()) return conversion.result();
                setIncreasedDose(stack, dose, time);
                return null;
            }
            if (radiation > MIN_EQUIPMENT_RADIATION && isEquipment(stack)) {
                setIncreasedDose(stack,
                        Math.min(getIncreasedDose(stack, radiation, time, interval), MAX_EQUIPMENT_DOSE), time);
                return null;
            }
        }
        // cooled down
        if (hasDose(stack) && getDose(stack, time) < CLEAN_DOSE) setDose(stack, 0, time);
        return null;
    }

    private static double getIncreasedDose(ItemStack stack, double radiation, long time, int interval) {
        CompoundTag tag = stack.getTagElement(TAG);
        if (tag == null) return radiation * interval / 20 / RadiationField.SECONDS_PER_HOUR;
        long age = Math.max(0, time - tag.getLong(TIME));
        // it doesn't cool down while it is exposed
        double dose = age <= 2L * interval ? tag.getDouble(DOSE) : getDose(stack, time);
        return dose + radiation * Math.min(age, interval) / 20 / RadiationField.SECONDS_PER_HOUR;
    }

    /** Unlike {@link #setDose}, this also keeps low doses, because they are going to increase. */
    private static void setIncreasedDose(ItemStack stack, double dose, long time) {
        CompoundTag tag = stack.getOrCreateTagElement(TAG);
        tag.putDouble(DOSE, dose);
        tag.putLong(TIME, time);
    }

    /**
     * Give both stacks the average dose, so that they can be stacked.
     */
    public static void merge(ItemStack stack, ItemStack other, long time) {
        // equipment is never stacked, so it has to keep its own dose
        if (!stack.isStackable() || !hasDose(stack) || !hasDose(other) || !ItemStack.isSameItem(stack, other)) return;
        int count = stack.getCount() + other.getCount();
        double average = (getDose(stack, time) * stack.getCount() + getDose(other, time) * other.getCount()) / count;
        setIncreasedDose(stack, average, time);
        setIncreasedDose(other, average, time);
    }

    /**
     * @return the time until the item is clean, in ticks
     */
    public static long getCooldown(ItemStack stack, long time) {
        double dose = getDose(stack, time);
        return dose <= CLEAN_DOSE ? 0 :
                (long) Math.ceil(Math.log(dose / CLEAN_DOSE) / Math.log(2) * HALF_LIFE_TICKS);
    }
}
