package com.gregtechceu.gtceu.api.machine.steam;

/**
 * Values shown by the gauges of a boiler. All of them are only valid on the server.
 */
public interface IBoilerReadout {

    /** Water boils and steam appears at this temperature, in °C */
    int BOILING_TEMPERATURE = 100;

    BoilerStatus getBoilerStatus();

    /**
     * @return the seconds which belong to the current {@link BoilerStatus}, 0 if there is nothing to count down
     */
    int getBoilerStatusSeconds();

    /**
     * @return what to show while the boiler is cold and has nothing to heat it
     */
    default String getIdleTranslationKey() {
        return BoilerStatus.IDLE.getTranslationKey();
    }

    /** Current temperature in °C */
    int getCurrentTemperature();

    int getMaxTemperature();

    /** Produced steam in tenths of mB per tick, small boilers make less than 1 mB/t at first */
    int getSteamRateTenths();

    /** Seconds until the water runs out at the current temperature, 0 if no water is used */
    int getWaterSeconds();

    /** Position of the needle on the steam dial, from 0 to 1 */
    double getSteamFill();
}
