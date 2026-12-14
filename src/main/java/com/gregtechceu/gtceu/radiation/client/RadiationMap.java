package com.gregtechceu.gtceu.radiation.client;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.integration.map.GroupingMapRenderer;
import com.gregtechceu.gtceu.integration.map.layer.builtin.RadiationRenderLayer;
import com.gregtechceu.gtceu.radiation.GeigerCounterBehavior;
import com.gregtechceu.gtceu.radiation.GroundFinder;
import com.gregtechceu.gtceu.radiation.RadiationField;
import com.gregtechceu.gtceu.radiation.RadiationLevel;
import com.gregtechceu.gtceu.radiation.RadiationModule;
import com.gregtechceu.gtceu.radiation.RadiationZones;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;

/**
 * Measures the radiation on the surface around the player, and shows where it isn't safe on the map. Only if the
 * player carries a Geiger counter.
 * <p>
 * Zones stay on the map after the player leaves, until the player disconnects. They are measured again whenever the
 * player is close. In dimensions with a ceiling, the ground at the height of the player is used as the surface.
 */
@Mod.EventBusSubscriber(modid = GTCEu.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class RadiationMap {

    private static final double EYE_HEIGHT = 1.62;
    /** How far away from the player the radiation is measured, in cells. */
    private static final int RADIUS = 160 / RadiationZones.CELL_SIZE, DIAMETER = 2 * RADIUS + 1;
    private static final int PAUSE_TICKS = 40;
    private static final long MAX_NANOS_PER_TICK = 2_000_000;

    private static final Map<ResourceKey<Level>, RadiationZones> ZONES = new HashMap<>();

    /** The next cell to measure, or -1 during the pause between two scans. */
    private static int nextCell = -1;
    private static int pause;
    private static int centerX, centerZ;
    private static boolean changed;
    private static ClientLevel scannedLevel;

    private RadiationMap() {}

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (event.phase != TickEvent.Phase.END || player == null || !RadiationModule.isEnabled()) return;
        if (!GroupingMapRenderer.getInstance().doShowLayer(RadiationRenderLayer.KEY)) return;

        if (player.clientLevel != scannedLevel) {
            scannedLevel = player.clientLevel;
            nextCell = -1;
            pause = 0;
        }
        if (nextCell < 0) {
            if (pause-- > 0) return;
            if (!GeigerCounterBehavior.isCarried(player)) {
                pause = PAUSE_TICKS;
                return;
            }
            nextCell = 0;
            changed = false;
            centerX = Math.floorDiv(player.getBlockX(), RadiationZones.CELL_SIZE);
            centerZ = Math.floorDiv(player.getBlockZ(), RadiationZones.CELL_SIZE);
        }

        RadiationField field = RadiationField.get(scannedLevel);
        RadiationZones zones = ZONES.computeIfAbsent(scannedLevel.dimension(), dimension -> new RadiationZones());
        boolean nothingToDo = field.getSources().isEmpty() && zones.isEmpty();
        long start = System.nanoTime();
        while (!nothingToDo && nextCell < DIAMETER * DIAMETER && System.nanoTime() - start < MAX_NANOS_PER_TICK) {
            measureCell(player, field, zones, centerX - RADIUS + nextCell % DIAMETER,
                    centerZ - RADIUS + nextCell / DIAMETER);
            nextCell++;
        }

        if (nothingToDo || nextCell >= DIAMETER * DIAMETER) {
            if (changed) showZones(scannedLevel.dimension(), zones);
            nextCell = -1;
            pause = PAUSE_TICKS;
        }
    }

    private static void measureCell(LocalPlayer player, RadiationField field, RadiationZones zones, int cellX,
                                    int cellZ) {
        int x = cellX * RadiationZones.CELL_SIZE + RadiationZones.CELL_SIZE / 2;
        int z = cellZ * RadiationZones.CELL_SIZE + RadiationZones.CELL_SIZE / 2;
        ClientLevel level = player.clientLevel;
        if (!level.hasChunk(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(z))) return;

        double ground = level.dimensionType().hasCeiling() ?
                GroundFinder.findGround(level, x, player.getEyeY(), z) :
                level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
        double radiation = Double.isNaN(ground) ? 0 : field.getRadiation(new Vec3(x, ground + EYE_HEIGHT, z));
        changed |= zones.set(cellX, cellZ, RadiationLevel.of(radiation));
    }

    /**
     * @return the level that is shown on the map at this position
     */
    public static RadiationLevel getShownLevel(ResourceKey<Level> dimension, BlockPos pos) {
        RadiationZones zones = ZONES.get(dimension);
        return zones == null ? RadiationLevel.SAFE : zones.get(Math.floorDiv(pos.getX(), RadiationZones.CELL_SIZE),
                Math.floorDiv(pos.getZ(), RadiationZones.CELL_SIZE));
    }

    private static void showZones(ResourceKey<Level> dimension, RadiationZones zones) {
        for (RadiationLevel level : RadiationLevel.values()) {
            if (level == RadiationLevel.SAFE) continue;
            GroupingMapRenderer.getInstance().setRadiationZone(dimension, level, zones.getArea(level));
        }
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        ZONES.clear();
        scannedLevel = null;
    }
}
