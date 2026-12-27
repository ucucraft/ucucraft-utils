package com.ucucraft.utils.modules;

import org.bukkit.World;
import org.bukkit.plugin.Plugin;
import org.dynmap.DynmapAPI;
import org.dynmap.markers.Marker;
import org.dynmap.markers.MarkerAPI;
import org.dynmap.markers.MarkerSet;

/** The starting places as a layer on the Dynmap web map. Only loaded when Dynmap is on the server. */
final class DynmapStarts {

    private static final String SET = "ucucraft_starts";

    private final MarkerAPI api;
    private final MarkerSet set;

    private DynmapStarts(MarkerAPI api, MarkerSet set) {
        this.api = api;
        this.set = set;
    }

    /** An empty layer on the running Dynmap, or null when it has no markers. */
    static DynmapStarts create(Plugin dynmap, String title) {
        MarkerAPI api = dynmap instanceof DynmapAPI running ? running.getMarkerAPI() : null;
        if (api == null) return null;
        MarkerSet old = api.getMarkerSet(SET);
        if (old != null) old.deleteMarkerSet();
        MarkerSet set = api.createMarkerSet(SET, title, null, false);
        if (set == null) return null;
        set.setLabelShow(true);
        return new DynmapStarts(api, set);
    }

    /** False when Dynmap refused the marker. */
    boolean add(String id, String name, String html, World world, int x, int y, int z) {
        Marker marker = set.createMarker(id, name, false, world.getName(), x + 0.5, y, z + 0.5,
                api.getMarkerIcon("greenflag"), false);
        if (marker == null) return false;
        marker.setDescription(html);
        return true;
    }

    void remove() {
        set.deleteMarkerSet();
    }
}
