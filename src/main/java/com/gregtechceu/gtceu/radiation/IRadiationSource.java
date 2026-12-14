package com.gregtechceu.gtceu.radiation;

/**
 * Something in the world that emits radiation. Add it to the {@link RadiationField} of its level while it is loaded.
 */
public interface IRadiationSource {

    /**
     * @return the dose rate 1 block away from the source, in mSv/h
     */
    double getRadiationStrength();

    /**
     * @return the part of the strength that isn't only caused by the dose of items, see {@link ItemRadiation}
     */
    default double getPrimaryStrength() {
        return getRadiationStrength();
    }

    RadiationShape getRadiationShape();
}
