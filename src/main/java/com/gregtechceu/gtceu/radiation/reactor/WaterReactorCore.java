package com.gregtechceu.gtceu.radiation.reactor;

import com.gregtechceu.gtceu.radiation.reactor.ReactorAssembly.Kind;

import org.jetbrains.annotations.Nullable;

/**
 * A core with slow neutrons. Other fuel doesn't help, but the moderators next to fuel do: graphite always, water only
 * while there is any. So fuel between water channels stops on its own if the water is gone, and fuel beside graphite
 * gets hotter and hotter.
 */
public class WaterReactorCore extends ReactorCore {

    /** Fuel lasts shorter above this. */
    public static final double WARM = 350;
    /** Water boils all the time, that's what it is for. There is nothing left to boil long before this. */
    private static final double DRY = 800;
    private static final double WATER = 100;

    /** The power of fuel without any moderator. */
    private static final double BASE_POWER = 0.1;
    private static final double GRAPHITE_BONUS = 0.5, WATER_BONUS = 0.3;
    private static final double ABSORPTION = 0.8;
    /** How long it takes until the channels are dry. */
    private static final double DRYING_SECONDS = 20;

    /** How full the channels are, from 0 to 1. */
    private double water = 1;

    public WaterReactorCore() {
        super(WARM, DRY, WATER);
    }

    public double getWater() {
        return water;
    }

    void setWater(double water) {
        this.water = water;
    }

    @Override
    public double getMultiplier(@Nullable ReactorAssembly[] cells, int cell, double absorberDepth) {
        if (cells[cell] == null || cells[cell].kind() != Kind.FUEL) return 0;
        double moderation = BASE_POWER, absorption = 1;
        for (int neighbor : getNeighbors(cell)) {
            if (cells[neighbor] == null) continue;
            switch (cells[neighbor].kind()) {
                case MODERATOR -> moderation += GRAPHITE_BONUS;
                case COOLANT -> moderation += WATER_BONUS * water;
                case ABSORBER -> absorption *= 1 - ABSORPTION * absorberDepth;
                default -> {}
            }
        }
        return moderation * absorption;
    }

    @Override
    protected void updateCoolant(double part, double seconds) {
        water += (part - water) * Math.min(1, seconds / DRYING_SECONDS);
    }
}
