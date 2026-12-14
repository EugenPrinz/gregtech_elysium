package com.gregtechceu.gtceu.radiation.reactor;

import com.gregtechceu.gtceu.radiation.RadiationField;
import com.gregtechceu.gtceu.radiation.reactor.ReactorAssembly.Kind;

import org.jetbrains.annotations.Nullable;

import java.util.Arrays;

/**
 * The physics of a square reactor core, without anything from the world. Every cell only affects the four next to it:
 * fuel irradiates blankets, and heat flows from hot cells to colder ones until it reaches a coolant channel.
 * <p>
 * This one has fast neutrons: fuel and reflectors make fuel stronger, absorbers make it weaker. See
 * {@link WaterReactorCore} for the other one.
 * <p>
 * Power and heat flow are in EU/t, temperatures in °C.
 */
public class ReactorCore {

    public static final int SIZE = 5, CELLS = SIZE * SIZE;

    /** The limits of the reactor with fast neutrons, see {@link #warm} and {@link #boiling}. */
    public static final double WARM = 550;
    public static final double BOILING = 883;
    public static final double MELTING = 1_200;
    public static final double COOLANT = 200;

    private static final double ENVIRONMENT = 20;
    private static final double NEIGHBOR_BONUS = 0.25;
    /** The part of the power that an absorber takes, if it is inserted completely. */
    private static final double ABSORPTION = 0.6;
    /** How much heat flows between two cells per °C. */
    private static final double CONDUCTANCE = 3;
    private static final double COOLANT_CONDUCTANCE = 10;
    private static final double LOSS = 0.03;
    /** The energy that makes a cell 1 °C warmer, in EU. */
    private static final double HEAT_CAPACITY = 2_000;
    /** The power doesn't change at once. This also makes the core stay hot for some time after it's switched off. */
    private static final double POWER_CHANGE_SECONDS = 15;
    private static final double STEP_SECONDS = 0.25;

    private final double[] temperatures = new double[CELLS];
    private final double[] power = new double[CELLS];

    /** Fuel lasts shorter above this. */
    public final double warm;
    /** Above this, the coolant boils and takes nearly no heat anymore. */
    public final double boiling;
    /** The temperature of the coolant that flows in. */
    public final double coolant;

    public ReactorCore() {
        this(WARM, BOILING, COOLANT);
    }

    protected ReactorCore(double warm, double boiling, double coolant) {
        this.warm = warm;
        this.boiling = boiling;
        this.coolant = coolant;
        Arrays.fill(temperatures, ENVIRONMENT);
    }

    public double getTemperature(int cell) {
        return temperatures[cell];
    }

    /**
     * @return the heat that the fuel in a cell currently makes
     */
    public double getPower(int cell) {
        return power[cell];
    }

    public double getTotalPower() {
        return Arrays.stream(power).sum();
    }

    public double getHighestTemperature() {
        return Arrays.stream(temperatures).max().orElse(ENVIRONMENT);
    }

    void setState(int cell, double temperature, double power) {
        temperatures[cell] = temperature;
        this.power[cell] = power;
    }

    /**
     * @param absorberDepth how far the absorbers are inserted, from 0 to 1
     * @return how strong the fuel in a cell is because of its neighbors, 1 without any
     */
    public double getMultiplier(@Nullable ReactorAssembly[] cells, int cell, double absorberDepth) {
        if (cells[cell] == null || cells[cell].kind() != Kind.FUEL) return 0;
        double bonus = 1, absorption = 1;
        for (int neighbor : getNeighbors(cell)) {
            if (cells[neighbor] == null) continue;
            switch (cells[neighbor].kind()) {
                case FUEL, REFLECTOR -> bonus += NEIGHBOR_BONUS;
                case ABSORBER -> absorption *= 1 - ABSORPTION * absorberDepth;
                default -> {}
            }
        }
        return bonus * absorption;
    }

    /**
     * @return the radiation in a cell from the fuel next to it, in mSv/h
     */
    public double getFlux(@Nullable ReactorAssembly[] cells, int cell) {
        double flux = 0;
        for (int neighbor : getNeighbors(cell)) {
            ReactorAssembly assembly = cells[neighbor];
            if (assembly != null && assembly.kind() == Kind.FUEL && assembly.heat() > 0) {
                flux += assembly.flux() * power[neighbor] / assembly.heat();
            }
        }
        return flux;
    }

    /**
     * @return the part of its life that the assembly in a cell uses up in this time: how far fuel burns, or how far a
     *         blanket is converted
     */
    public double getProgress(@Nullable ReactorAssembly[] cells, int cell, double seconds) {
        ReactorAssembly assembly = cells[cell];
        if (assembly == null || assembly.life() <= 0) return 0;
        double hours = seconds / RadiationField.SECONDS_PER_HOUR;
        return switch (assembly.kind()) {
            case FUEL -> assembly.heat() <= 0 ? 0 : power[cell] / assembly.heat() * hours / assembly.life() *
                    (1 + Math.max(0, temperatures[cell] - warm) / (boiling - warm));
            case BLANKET -> getFlux(cells, cell) * hours / assembly.life();
            default -> 0;
        };
    }

    /**
     * Let some time pass.
     *
     * @param cells         what is in every cell, {@code null} if it's empty
     * @param running       otherwise all fuel is switched off
     * @param absorberDepth from 0 to 1
     * @param maxCooling    how much heat the available coolant can take
     * @return how much heat the coolant has taken on average
     */
    public double update(@Nullable ReactorAssembly[] cells, boolean running, double absorberDepth, double maxCooling,
                         double seconds) {
        double cooled = 0;
        int steps = Math.max(1, (int) Math.round(seconds / STEP_SECONDS));
        double stepSeconds = seconds / steps;
        for (int step = 0; step < steps; step++) {
            cooled += updateStep(cells, running, absorberDepth, maxCooling, stepSeconds) / steps;
        }
        return cooled;
    }

    private double updateStep(@Nullable ReactorAssembly[] cells, boolean running, double absorberDepth,
                              double maxCooling, double seconds) {
        double[] heat = new double[CELLS], cooling = new double[CELLS];
        double totalCooling = 0;
        for (int cell = 0; cell < CELLS; cell++) {
            if (cells[cell] == null || cells[cell].kind() != Kind.FUEL) {
                power[cell] = 0;
            } else {
                double target = running ? cells[cell].heat() * getMultiplier(cells, cell, absorberDepth) : 0;
                power[cell] += (target - power[cell]) * Math.min(1, seconds / POWER_CHANGE_SECONDS);
            }
            heat[cell] = power[cell] - LOSS * (temperatures[cell] - ENVIRONMENT);
            if (cells[cell] == null) continue;

            for (int neighbor : getNeighbors(cell)) {
                if (cells[neighbor] != null) {
                    heat[cell] += CONDUCTANCE * (temperatures[neighbor] - temperatures[cell]);
                }
            }
            if (cells[cell].kind() == Kind.COOLANT && temperatures[cell] > coolant) {
                cooling[cell] = COOLANT_CONDUCTANCE * (temperatures[cell] - coolant) *
                        (temperatures[cell] >= boiling ? 0.1 : 1);
                totalCooling += cooling[cell];
            }
        }
        // the channels share the coolant if there isn't enough
        double part = totalCooling > maxCooling ? maxCooling / totalCooling : 1;
        updateCoolant(maxCooling <= 0 ? 0 : part, seconds);
        for (int cell = 0; cell < CELLS; cell++) {
            temperatures[cell] += (heat[cell] - cooling[cell] * part) * 20 * seconds / HEAT_CAPACITY;
        }
        return totalCooling * part;
    }

    /**
     * @param part how much of the coolant that the channels need is there, from 0 to 1
     */
    protected void updateCoolant(double part, double seconds) {}

    private static final int[][] NEIGHBORS = new int[CELLS][];

    static {
        for (int cell = 0; cell < CELLS; cell++) {
            int x = cell % SIZE, y = cell / SIZE, count = 0;
            int[] neighbors = new int[4];
            if (x > 0) neighbors[count++] = cell - 1;
            if (x < SIZE - 1) neighbors[count++] = cell + 1;
            if (y > 0) neighbors[count++] = cell - SIZE;
            if (y < SIZE - 1) neighbors[count++] = cell + SIZE;
            NEIGHBORS[cell] = Arrays.copyOf(neighbors, count);
        }
    }

    protected static int[] getNeighbors(int cell) {
        return NEIGHBORS[cell];
    }
}
