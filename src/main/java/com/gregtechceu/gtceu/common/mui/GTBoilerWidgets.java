package com.gregtechceu.gtceu.common.mui;

import com.gregtechceu.gtceu.api.machine.steam.BoilerStatus;
import com.gregtechceu.gtceu.api.machine.steam.IBoilerReadout;
import com.gregtechceu.gtceu.common.mui.widgets.SteamDialWidget;
import com.gregtechceu.gtceu.utils.lang.FormattingUtil;

import net.minecraft.network.chat.Component;

import brachy.modularui.api.drawable.Text;
import brachy.modularui.drawable.Rectangle;
import brachy.modularui.drawable.UITexture;
import brachy.modularui.drawable.progress.ProgressDrawable;
import brachy.modularui.utils.Alignment;
import brachy.modularui.utils.Color;
import brachy.modularui.value.sync.DoubleSyncValue;
import brachy.modularui.value.sync.EnumSyncValue;
import brachy.modularui.value.sync.IntSyncValue;
import brachy.modularui.value.sync.PanelSyncManager;
import brachy.modularui.widget.ParentWidget;
import brachy.modularui.widget.Widget;
import brachy.modularui.widgets.ProgressWidget;

/**
 * Gauges shared by the windows of small and large boilers.
 */
public class GTBoilerWidgets {

    public static final int GAUGE_HEIGHT = 54;
    private static final int DIAL_SIZE = 48;
    private static final int NEEDLE_LENGTH = 16;
    private static final int NEEDLE_WIDTH = 4;
    /** Four lines */
    private static final int STATUS_TEXT_HEIGHT = 40;

    /**
     * A round gauge, the needle goes from the left (empty) to the right (full).
     *
     * @param fullScale the value shown in the tooltip when the needle is at its right end
     */
    public static Widget<?> createSteamDial(IBoilerReadout boiler, PanelSyncManager syncManager, UITexture texture,
                                            String tooltipKey, int fullScale) {
        DoubleSyncValue fill = new DoubleSyncValue(boiler::getSteamFill);
        syncManager.syncValue("boilerSteamFill", fill);

        return new ParentWidget<>()
                .size(DIAL_SIZE)
                .background(texture)
                .tooltipAutoUpdate(true)
                .tooltipDynamic(t -> t.addLine(Component.translatable(tooltipKey,
                        Math.round(fill.getDoubleValue() * fullScale))))
                .child(new SteamDialWidget(fill)
                        .setMinAngle((float) Math.PI)
                        .setMaxAngle(0)
                        .setColor(Color.BLACK.brighterSafe(4))
                        .asWidget().decoration()
                        .size(NEEDLE_LENGTH, NEEDLE_WIDTH)
                        .left(DIAL_SIZE / 2).top(DIAL_SIZE / 2));
    }

    /**
     * A thermometer with a mark at the temperature at which steam appears.
     */
    public static Widget<?> createThermometer(IBoilerReadout boiler, PanelSyncManager syncManager, UITexture empty) {
        IntSyncValue temperature = new IntSyncValue(boiler::getCurrentTemperature);
        syncManager.syncValue("boilerTemperature", temperature);
        int maxTemperature = boiler.getMaxTemperature();
        int markOffset = (GAUGE_HEIGHT - 2) * IBoilerReadout.BOILING_TEMPERATURE / maxTemperature;

        return new ParentWidget<>()
                .size(14, GAUGE_HEIGHT)
                .tooltipAutoUpdate(true)
                .tooltipDynamic(t -> {
                    t.addLine(Component.translatable("gui.gtceu.machine.boiler.temperature",
                            temperature.getIntValue(), maxTemperature));
                    t.addLine(Component.translatable("gui.gtceu.machine.boiler.temperature_mark",
                            IBoilerReadout.BOILING_TEMPERATURE));
                })
                .child(new ProgressWidget()
                        .size(10, GAUGE_HEIGHT).left(2)
                        .texture(empty, GTGuiTextures.PROGRESS_BAR_BOILER_HEAT, ProgressDrawable.Direction.UP)
                        .value(new DoubleSyncValue(
                                () -> Math.min(1.0, (double) boiler.getCurrentTemperature() / maxTemperature)))
                        .decoration())
                .child(new Rectangle().color(Color.WHITE.main).asWidget()
                        .size(14, 1).left(0).bottom(1 + markOffset)
                        .decoration());
    }

    /**
     * Says in words what the boiler is doing, how much steam it makes and for how long the water will last.
     */
    public static Widget<?> createStatusLines(IBoilerReadout boiler, PanelSyncManager syncManager, int width) {
        EnumSyncValue<BoilerStatus> status = new EnumSyncValue<>(BoilerStatus.class, boiler::getBoilerStatus);
        IntSyncValue seconds = new IntSyncValue(boiler::getBoilerStatusSeconds);
        IntSyncValue steamRate = new IntSyncValue(boiler::getSteamRateTenths);
        IntSyncValue waterSeconds = new IntSyncValue(boiler::getWaterSeconds);
        syncManager.syncValue("boilerStatus", status);
        syncManager.syncValue("boilerStatusSeconds", seconds);
        syncManager.syncValue("boilerSteamRate", steamRate);
        syncManager.syncValue("boilerWaterSeconds", waterSeconds);

        // a single text: long translations take two lines, and the second message has to move down with them
        return Text.dynamic(() -> Component.empty()
                .append(getStatusText(boiler, status.getValue(), seconds.getIntValue()))
                .append("\n")
                .append(getOutputText(steamRate.getIntValue(), waterSeconds.getIntValue())))
                .asWidget()
                .alignment(Alignment.TopLeft)
                .size(width, STATUS_TEXT_HEIGHT);
    }

    private static Component getStatusText(IBoilerReadout boiler, BoilerStatus status, int seconds) {
        String key = status == BoilerStatus.IDLE ? boiler.getIdleTranslationKey() : status.getTranslationKey();
        if (status == BoilerStatus.DRY && seconds <= 0) key += ".burning";
        return Component.translatable(key, formatTime(seconds)).withStyle(status.getColor());
    }

    private static Component getOutputText(int steamRateTenths, int waterSeconds) {
        Component rate = Component.literal(FormattingUtil.formatNumbers(steamRateTenths / 10.0));
        if (waterSeconds <= 0) {
            return Component.translatable("gui.gtceu.machine.boiler.output", rate);
        }
        return Component.translatable("gui.gtceu.machine.boiler.output_and_water", rate, formatTime(waterSeconds));
    }

    public static Component formatTime(int seconds) {
        if (seconds >= 3600) {
            return Component.translatable("gui.gtceu.machine.boiler.hours", seconds / 3600, seconds % 3600 / 60);
        }
        return Component.literal("%d:%02d".formatted(seconds / 60, seconds % 60));
    }

    private GTBoilerWidgets() {}
}
