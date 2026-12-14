package com.gregtechceu.gtceu.radiation;

import com.gregtechceu.gtceu.common.data.GTDamageTypes;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.UUID;

/**
 * What a dose does to the player. Called once per second.
 */
final class RadiationSickness {

    private static final UUID HEALTH_MODIFIER_ID = UUID.fromString("5d3cbb6c-5d0a-4f0c-9a0b-0f0f5f2a7c11");

    /** The part of the maximum health that is gone at {@link RadiationDose#CRITICAL}. */
    private static final double MAX_HEALTH_LOSS = 0.5;

    private static final int NAUSEA_INTERVAL = 60 * 20, NAUSEA_DURATION = 7 * 20;
    private static final int DAMAGE_INTERVAL = 4 * 20;

    private RadiationSickness() {}

    static void apply(ServerPlayer player, double dose) {
        updateHealthModifier(player, dose);
        if (dose < RadiationDose.SICKNESS || !player.isAlive()) return;

        if (dose >= RadiationDose.LETHAL) {
            player.hurt(GTDamageTypes.RADIATION.source(player.level()), Float.MAX_VALUE);
            return;
        }

        addEffect(player, MobEffects.WEAKNESS, 3 * 20);
        if (isDue(player, NAUSEA_INTERVAL)) addEffect(player, MobEffects.CONFUSION, NAUSEA_DURATION);
        if (dose >= RadiationDose.SEVERE) addEffect(player, MobEffects.DIG_SLOWDOWN, 3 * 20);
        if (dose >= RadiationDose.CRITICAL && isDue(player, DAMAGE_INTERVAL)) {
            player.hurt(GTDamageTypes.RADIATION.source(player.level()), 1);
        }
    }

    static void clear(ServerPlayer player) {
        updateHealthModifier(player, 0);
    }

    /**
     * Grows from nothing to {@link #MAX_HEALTH_LOSS}, in steps of 10% of it.
     */
    private static void updateHealthModifier(ServerPlayer player, double dose) {
        AttributeInstance maxHealth = player.getAttribute(Attributes.MAX_HEALTH);
        if (maxHealth == null) return;

        double severity = Mth.clamp(Mth.inverseLerp(dose, RadiationDose.SEVERE, RadiationDose.CRITICAL), 0, 1);
        double loss = MAX_HEALTH_LOSS * Math.ceil(severity * 10) / 10;

        AttributeModifier current = maxHealth.getModifier(HEALTH_MODIFIER_ID);
        if ((current == null ? 0 : -current.getAmount()) == loss) return;
        if (current != null) maxHealth.removeModifier(HEALTH_MODIFIER_ID);
        if (loss == 0) return;

        maxHealth.addTransientModifier(new AttributeModifier(HEALTH_MODIFIER_ID, "Radiation sickness", -loss,
                AttributeModifier.Operation.MULTIPLY_TOTAL));
        if (player.getHealth() > player.getMaxHealth()) player.setHealth(player.getMaxHealth());
    }

    private static void addEffect(ServerPlayer player, MobEffect effect, int duration) {
        player.addEffect(new MobEffectInstance(effect, duration, 0, true, false, true));
    }

    /** The player is only updated once per update interval, so this is true for exactly one update. */
    private static boolean isDue(ServerPlayer player, int interval) {
        return player.tickCount % interval < RadiationModule.UPDATE_INTERVAL;
    }
}
