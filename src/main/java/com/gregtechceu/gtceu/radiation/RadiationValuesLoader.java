package com.gregtechceu.gtceu.radiation;

import com.gregtechceu.gtceu.GTCEu;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;

import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Predicate;

/**
 * Reads tables of numbers from data packs: {@code { "values": { "<id>": <number> } }}.
 * If several files have a value for the same id, the last file in alphabetical order wins.
 */
abstract class RadiationValuesLoader extends SimpleJsonResourceReloadListener {

    private final String directory;

    protected RadiationValuesLoader(String directory) {
        super(new Gson(), directory);
        this.directory = directory;
    }

    /** Like {@link #readValues}, but without tags and without ids that don't exist. */
    protected Map<ResourceLocation, Double> readIds(Map<ResourceLocation, JsonElement> files, double min, double max,
                                                    Predicate<ResourceLocation> exists) {
        Map<ResourceLocation, Double> result = new HashMap<>();
        readValues(files, min, max).forEach((key, value) -> {
            ResourceLocation id = ResourceLocation.tryParse(key);
            if (id != null && exists.test(id)) {
                result.put(id, value);
            } else {
                GTCEu.LOGGER.warn("Unknown id {} in {}", key, directory);
            }
        });
        return result;
    }

    protected Map<String, Double> readValues(Map<ResourceLocation, JsonElement> files, double min, double max) {
        Map<String, Double> result = new TreeMap<>();
        new TreeMap<>(files).forEach((file, json) -> {
            try {
                for (var entry : GsonHelper.getAsJsonObject(json.getAsJsonObject(), "values").entrySet()) {
                    String key = entry.getKey();
                    double value = GsonHelper.convertToDouble(entry.getValue(), key);
                    String id = key.startsWith("#") ? key.substring(1) : key;
                    if (!ResourceLocation.isValidResourceLocation(id) || !(value >= min && value <= max)) {
                        GTCEu.LOGGER.error("Ignoring invalid value \"{}\": {} in {}/{}", key, value, directory, file);
                        continue;
                    }
                    result.put(key, value);
                }
            } catch (JsonParseException | IllegalStateException e) {
                GTCEu.LOGGER.error("Couldn't read {}/{}", directory, file, e);
            }
        });
        return result;
    }
}
