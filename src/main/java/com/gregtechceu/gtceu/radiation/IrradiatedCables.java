package com.gregtechceu.gtceu.radiation;

import com.gregtechceu.gtceu.common.blockentity.CableBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The insulation of cables doesn't work in strong radiation, so they lose as much energy as bare wires. They aren't
 * damaged, it works again as soon as the radiation is gone.
 */
public final class IrradiatedCables {

    /** In mSv/h. */
    public static final double THRESHOLD = RadiationLevel.HIGH.limit;

    static final int CHECK_INTERVAL = 100;
    /** Weaker sources are only relevant if there are very many of them. */
    private static final double MIN_STRENGTH = THRESHOLD / 10;

    /** All loaded cables, but not bare wires and superconductors. Only on the server. */
    private static final Map<Level, Set<CableBlockEntity>> CABLES = new HashMap<>();

    private IrradiatedCables() {}

    public static void add(CableBlockEntity cable) {
        CABLES.computeIfAbsent(cable.getLevel(), level -> new ReferenceOpenHashSet<>()).add(cable);
    }

    public static void remove(CableBlockEntity cable) {
        Set<CableBlockEntity> cables = CABLES.get(cable.getLevel());
        if (cables != null) cables.remove(cable);
    }

    static void unload(Level level) {
        CABLES.remove(level);
    }

    static void tick(ServerLevel level) {
        if (level.getGameTime() % CHECK_INTERVAL == 0) check(level);
    }

    static void check(ServerLevel level) {
        Set<CableBlockEntity> cables = CABLES.get(level);
        if (cables == null || cables.isEmpty()) return;

        RadiationField field = RadiationField.get(level);
        List<IRadiationSource> strongSources = field.getSources().stream()
                .filter(source -> source.getRadiationStrength() >= MIN_STRENGTH)
                .toList();
        // changing a cable doesn't load or unload others
        for (CableBlockEntity cable : cables) {
            cable.setIrradiated(isIrradiated(field, strongSources, cable.getBlockPos()));
        }
    }

    private static boolean isIrradiated(RadiationField field, List<IRadiationSource> strongSources, BlockPos pos) {
        if (strongSources.isEmpty()) return false;
        Vec3 center = Vec3.atCenterOf(pos);
        // without walls first, because that's a lot faster and enough for nearly all cables
        double unshielded = 0;
        for (IRadiationSource source : strongSources) {
            Vec3 point = source.getRadiationShape().closestPoint(center);
            if (point == null) continue;
            unshielded += source.getRadiationStrength() / Math.max(1, point.distanceToSqr(center));
        }
        return unshielded > THRESHOLD && field.getRadiation(center, pos) > THRESHOLD;
    }
}
