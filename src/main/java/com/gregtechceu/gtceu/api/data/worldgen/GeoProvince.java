package com.gregtechceu.gtceu.api.data.worldgen;

import net.minecraft.util.StringRepresentable;

import com.mojang.serialization.Codec;

import java.util.Locale;

/**
 * A geological province: a region of the deep world type with its own rocks in the crust.
 * The rocks can be seen in cliffs and caves and tell which ores are common there.
 */
public enum GeoProvince implements StringRepresentable {

    /** Plains: flat beds of limestone and shale with coal, salt and lead-zinc. */
    SEDIMENTARY_BASIN,
    /** Mountains: andesite, tuff and basalt with copper. */
    VOLCANIC_BELT,
    /** Plains: granite and gneiss with iron and tin. */
    GRANITE_SHIELD,
    /** Mountains: steep beds of gneiss and marble with lead-zinc and gems. */
    FOLD_BELT,
    /** Under the oceans: basalt with nickel and massive sulfides. */
    OCEAN_FLOOR;

    public static final Codec<GeoProvince> CODEC = StringRepresentable.fromEnum(GeoProvince::values);

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String getTranslationKey() {
        return "gtceu.geo_province." + getSerializedName();
    }
}
