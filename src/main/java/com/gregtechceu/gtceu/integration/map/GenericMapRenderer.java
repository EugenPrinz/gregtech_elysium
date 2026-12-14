package com.gregtechceu.gtceu.integration.map;

import com.gregtechceu.gtceu.api.data.worldgen.ores.GeneratedVeinMetadata;
import com.gregtechceu.gtceu.api.item.component.prospector.ProspectorMode;
import com.gregtechceu.gtceu.integration.map.layer.Layers;
import com.gregtechceu.gtceu.integration.map.layer.MapRenderLayer;
import com.gregtechceu.gtceu.radiation.RadiationLevel;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.awt.geom.Area;
import java.util.ArrayList;
import java.util.List;

/**
 * A map renderer designed to work with any map mod.
 */
@OnlyIn(Dist.CLIENT)
public abstract class GenericMapRenderer {

    protected List<MapRenderLayer> layers;

    public GenericMapRenderer() {
        this(true);
    }

    public GenericMapRenderer(boolean initializeLayers) {
        layers = new ArrayList<>();
        if (initializeLayers) {
            Layers.addLayersTo(layers, this);
        }
    }

    public abstract boolean addMarker(Component name, String id, ResourceKey<Level> dim, ChunkPos pos,
                                      ProspectorMode.FluidInfo fluid);

    public abstract boolean addMarker(Component name, ResourceKey<Level> dim, GeneratedVeinMetadata vein, String id);

    public abstract boolean removeMarker(ResourceKey<Level> dim, String id);

    /**
     * Show where the radiation is at least as dangerous as {@code level}, and replace the last such zone.
     *
     * @param area the area in blocks, its y coordinates are z coordinates in the level
     */
    public void setRadiationZone(ResourceKey<Level> dim, RadiationLevel level, Area area) {}

    public abstract boolean doShowLayer(String name);

    public abstract void setLayerActive(String name, boolean active);

    public abstract void clear();
}
