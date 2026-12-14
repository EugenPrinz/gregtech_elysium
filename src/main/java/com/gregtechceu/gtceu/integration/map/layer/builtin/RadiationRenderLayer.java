package com.gregtechceu.gtceu.integration.map.layer.builtin;

import com.gregtechceu.gtceu.integration.map.GenericMapRenderer;
import com.gregtechceu.gtceu.integration.map.layer.MapRenderLayer;
import com.gregtechceu.gtceu.radiation.RadiationLevel;
import com.gregtechceu.gtceu.radiation.RadiationModule;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

public class RadiationRenderLayer extends MapRenderLayer {

    public static final String KEY = "radiation";

    public RadiationRenderLayer(String key, GenericMapRenderer renderer) {
        super(key, renderer);
    }

    /** Every zone can consist of several parts, they have a number after this. */
    public static String getIdPrefix(ResourceKey<Level> dimension, RadiationLevel level) {
        return KEY + "@" + dimension.location() + "@" + level.name() + "@";
    }

    public static Component getTooltip(RadiationLevel level) {
        double minimum = RadiationLevel.values()[level.ordinal() - 1].limit;
        return Component.translatable("gtceu.radiation.zone", RadiationModule.formatRadiation(minimum));
    }
}
