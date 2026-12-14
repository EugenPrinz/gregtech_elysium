package com.gregtechceu.gtceu.radiation;

import com.gregtechceu.gtceu.common.network.GTNetwork;
import com.gregtechceu.gtceu.config.ConfigHolder;

import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;
import net.minecraftforge.common.capabilities.ICapabilitySerializable;
import net.minecraftforge.common.util.LazyOptional;

import lombok.Getter;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The radiation dose a player has received, in mSv. Only known to the server.
 */
public class RadiationDose implements ICapabilitySerializable<CompoundTag> {

    public static final Capability<RadiationDose> CAPABILITY = CapabilityManager.get(new CapabilityToken<>() {});

    /** The first symptoms of radiation sickness. */
    public static final double SICKNESS = 1_000;
    /** Less health, slower mining. */
    public static final double SEVERE = 3_000;
    /** Constant damage, and the body can't recover on its own anymore. */
    public static final double CRITICAL = 6_000;
    /** The highest dose, which is also deadly. */
    public static final double LETHAL = 10_000;

    /** Dropped items further away than this are ignored, in blocks. */
    private static final double MAX_ITEM_DISTANCE = 16;
    /**
     * How often items receive a dose, in ticks. Has to be a multiple of {@link RadiationModule#UPDATE_INTERVAL}.
     * Not more often, because the hand of the player moves every time.
     */
    private static final int ITEM_INTERVAL = 100;

    @Getter
    private double dose;
    /** The radiation around the player during the last update, in mSv/h. */
    @Getter
    private double radiation;
    /** The part of it that was stopped by the player's armor, from 0 to 1. */
    @Getter
    private double protection;

    private final LazyOptional<RadiationDose> holder = LazyOptional.of(() -> this);

    @Nullable
    public static RadiationDose get(Player player) {
        return player.getCapability(CAPABILITY).orElse(null);
    }

    public void setDose(double dose) {
        this.dose = Mth.clamp(dose, 0, LETHAL);
    }

    /**
     * Measure the radiation at the player's position and in their inventory, and apply one second of it.
     */
    void update(ServerPlayer player) {
        if (player.tickCount % ITEM_INTERVAL == 0) exposeItems(player);
        radiation = Math.min(RadiationField.MAX_RADIATION,
                RadiationField.get(player.serverLevel()).getRadiation(player.getEyePosition()) +
                        getCarriedRadiation(player) + getDroppedRadiation(player));
        protection = RadiationArmor.getProtection(player);
        GTNetwork.sendToPlayer(player, new SPacketPlayerRadiation(radiation));
        if (player.isCreative() || player.isSpectator()) return;

        receive(radiation * (1 - protection), 1);
        RadiationSickness.apply(player, dose);
    }

    /**
     * Receive {@code radiation} mSv/h for {@code seconds} real-life seconds, and recover from some of the dose.
     */
    public void receive(double radiation, double seconds) {
        double recovery = dose < CRITICAL ? ConfigHolder.INSTANCE.radiation.recovery : 0;
        setDose(dose + (radiation - recovery) * seconds / RadiationField.SECONDS_PER_HOUR);
    }

    /**
     * Carried items irradiate the player as if they were 1 block away.
     */
    public static double getCarriedRadiation(Player player) {
        Inventory inventory = player.getInventory();
        double result = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            result += ItemRadiation.getStrength(inventory.getItem(slot), player.level().getGameTime());
        }
        return result;
    }

    /** Gives a dose to the items that the player carries, and to dropped items. */
    private static void exposeItems(ServerPlayer player) {
        RadiationField field = RadiationField.get(player.serverLevel());
        long time = player.level().getGameTime();

        for (ItemEntity entity : getDroppedItems(player)) {
            ItemStack stack = entity.getItem().copy();
            double radiation = RadioactiveMaterials.getStrength(stack) +
                    field.getPrimaryRadiation(entity.getBoundingBox().getCenter(), null);
            ItemStack result = ItemRadiation.expose(stack, radiation, ItemRadiation.getSharingCount(stack), time,
                    ITEM_INTERVAL);
            if (result != null) {
                entity.setItem(result);
            } else if (!ItemStack.matches(stack, entity.getItem())) {
                entity.setItem(stack);
            }
        }

        if (player.isCreative() || player.isSpectator()) return;
        Inventory inventory = player.getInventory();
        double radiation = field.getPrimaryRadiation(player.getEyePosition(), null);
        int sharing = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            radiation += RadioactiveMaterials.getStrength(inventory.getItem(slot));
            sharing += ItemRadiation.getSharingCount(inventory.getItem(slot));
        }
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack result = ItemRadiation.expose(inventory.getItem(slot), radiation, sharing, time, ITEM_INTERVAL);
            if (result != null) inventory.setItem(slot, result);
        }
    }

    private static List<ItemEntity> getDroppedItems(ServerPlayer player) {
        return player.level().getEntitiesOfClass(ItemEntity.class,
                player.getBoundingBox().inflate(MAX_ITEM_DISTANCE));
    }

    private static double getDroppedRadiation(ServerPlayer player) {
        RadiationField field = RadiationField.get(player.serverLevel());
        double result = 0;
        for (ItemEntity entity : getDroppedItems(player)) {
            double strength = ItemRadiation.getStrength(entity.getItem(), player.level().getGameTime());
            if (strength == 0) continue;
            RadiationShape shape = new RadiationShape.Point(entity.getBoundingBox().getCenter());
            result += field.getRadiationFrom(new DroppedItem(strength, shape), player.getEyePosition());
        }
        return result;
    }

    private record DroppedItem(double getRadiationStrength, RadiationShape getRadiationShape)
            implements IRadiationSource {}

    void copyFrom(RadiationDose other) {
        this.dose = other.dose;
        this.radiation = other.radiation;
    }

    @Override
    public <T> @NotNull LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        return CAPABILITY.orEmpty(cap, holder);
    }

    @Override
    public CompoundTag serializeNBT() {
        CompoundTag tag = new CompoundTag();
        tag.putDouble("dose", dose);
        return tag;
    }

    @Override
    public void deserializeNBT(CompoundTag tag) {
        setDose(tag.getDouble("dose"));
    }
}
