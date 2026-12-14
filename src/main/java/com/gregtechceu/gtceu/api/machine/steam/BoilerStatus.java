package com.gregtechceu.gtceu.api.machine.steam;

import net.minecraft.ChatFormatting;

import lombok.Getter;

import java.util.Locale;

/**
 * What a boiler is doing right now, and what it needs from the player.
 */
public enum BoilerStatus {

    /** Cold and nothing burns */
    IDLE(ChatFormatting.GRAY),
    /** The boiler ran dry and its fusible plug put out the fire */
    PLUG_MELTED(ChatFormatting.GOLD),
    /** Below 100 °C, the time is until the first steam */
    HEATING(ChatFormatting.WHITE),
    /** Below 100 °C without water */
    HEATING_NO_WATER(ChatFormatting.GOLD),
    /** Makes steam and still gets hotter, the time is until full power */
    WARMING_UP(ChatFormatting.GREEN),
    /** Full power */
    WORKING(ChatFormatting.GREEN),
    /** Makes steam from the remaining heat, the time is until it stops */
    COOLING(ChatFormatting.WHITE),
    /** Nobody takes the steam and the surplus is lost */
    FULL(ChatFormatting.GOLD),
    /** Nobody takes the steam and the pressure rises, the time is until the explosion */
    OVERPRESSURE(ChatFormatting.RED),
    /** Nobody takes the steam, but a safety valve lets the surplus out */
    VALVE_OPEN(ChatFormatting.GOLD),
    /** A large boiler is dry, the time is until the explosion */
    OUT_OF_WATER(ChatFormatting.RED),
    /** Water is about to run out, the time is until it does */
    LOW_WATER(ChatFormatting.RED),
    /** Hot and dry: adding water now causes an explosion. The time is until it's safe, 0 while the fire burns */
    DRY(ChatFormatting.RED);

    @Getter
    private final ChatFormatting color;

    BoilerStatus(ChatFormatting color) {
        this.color = color;
    }

    public String getTranslationKey() {
        return "gui.gtceu.machine.boiler.status." + name().toLowerCase(Locale.ROOT);
    }
}
