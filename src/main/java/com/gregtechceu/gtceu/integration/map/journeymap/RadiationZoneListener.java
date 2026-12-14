package com.gregtechceu.gtceu.integration.map.journeymap;

import com.gregtechceu.gtceu.radiation.RadiationLevel;
import com.gregtechceu.gtceu.radiation.client.RadiationMap;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import journeymap.client.api.display.Context;
import journeymap.client.api.display.IOverlayListener;
import journeymap.client.api.display.ModPopupMenu;
import journeymap.client.api.display.PolygonOverlay;
import journeymap.client.api.util.UIState;

import java.awt.Polygon;
import java.awt.geom.Point2D;
import java.util.EnumSet;

/**
 * Only shows the title of a zone if the mouse is really there. JourneyMap shows it everywhere in the bounding box, and
 * the titles of all zones around it, too.
 */
class RadiationZoneListener implements IOverlayListener {

    private final ResourceKey<Level> dimension;
    private final RadiationLevel level;
    private final PolygonOverlay overlay;
    private final Polygon outline = new Polygon();

    RadiationZoneListener(ResourceKey<Level> dimension, RadiationLevel level, PolygonOverlay overlay) {
        this.dimension = dimension;
        this.level = level;
        this.overlay = overlay;
        for (BlockPos point : overlay.getOuterArea().getPoints()) {
            outline.addPoint(point.getX(), point.getZ());
        }
        setTitleVisible(false);
    }

    private void setTitleVisible(boolean visible) {
        overlay.getTextProperties()
                .setActiveUIs(visible ? EnumSet.of(Context.UI.Any) : EnumSet.noneOf(Context.UI.class));
    }

    @Override
    public void onMouseMove(UIState mapState, Point2D.Double mousePosition, BlockPos pos) {
        setTitleVisible(RadiationMap.getShownLevel(dimension, pos) == level &&
                outline.contains(pos.getX() + 0.5, pos.getZ() + 0.5));
    }

    @Override
    public void onMouseOut(UIState mapState, Point2D.Double mousePosition, BlockPos pos) {
        setTitleVisible(false);
    }

    @Override
    public void onActivate(UIState mapState) {}

    @Override
    public void onDeactivate(UIState mapState) {}

    @Override
    public boolean onMouseClick(UIState mapState, Point2D.Double mousePosition, BlockPos pos, int button,
                                boolean doubleClick) {
        // other overlays can handle it, too
        return true;
    }

    @Override
    public void onOverlayMenuPopup(UIState mapState, Point2D.Double mousePosition, BlockPos pos, ModPopupMenu menu) {}
}
